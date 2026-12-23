"""ZooID (MABIS) - Sokak Hayvanları ve Hiyerarşik Eşleştirme Uç Noktaları (Stray Router).

Bu modül sahipsiz kedi ve köpekler için kademeli arama (Mahalle -> İlçe -> İl -> Ülke),
belediye resmi kayıt/ihbar bildirimleri ve coğrafi hiyerarşi API işlevlerini sunar.
"""

import datetime
import uuid
from typing import Any, Dict, List, Optional, Tuple
import cv2
from fastapi import APIRouter, File, Form, HTTPException, UploadFile, status
import numpy as np
from starlette.concurrency import run_in_threadpool

from api.runtime import (
    GetWorkerFeatureExtractor,
    GetWorkerMatchingEngine,
    GetWorkerPreprocessor,
    GetWorkerSegmentationRouter,
    ReadUploadBytesWithLimit,
)
from api.schemas import (
    HierarchicalSearchResponse,
    MunicipalReportRequest,
    MunicipalReportResponse,
    SearchStepDetail,
)
from src.database.admin_store import globalAdminStore
from src.database.db_manager import DatabaseManager
from src.matching.matcher import MatchingEngine
from src.utils.config import METHOD_ORB
from src.utils.geo_hierarchy import GEO_HIERARCHY_DATA
from src.utils.image_io import ValidateSpecies
from src.utils.logger import GetLogger

loggerInstance = GetLogger("ApiStray")
router = APIRouter(prefix="/stray", tags=["Stray Animals & Municipal Services"])
databaseManagerInstance = DatabaseManager()


@router.get(
    "/geo-hierarchy",
    summary="5 İl ve 12 İlçe Coğrafi Veritabanı",
    description="Sistemdeki 5 il, her il için 12 ilçe ve örnek mahallelerin hiyerarşik listesini döner.",
)
async def GetGeoHierarchyEndpoint() -> Dict[str, Any]:
    """Coğrafi hiyerarşi veritabanını döner."""
    return {
        "success": True,
        "provincesCount": len(GEO_HIERARCHY_DATA),
        "data": GEO_HIERARCHY_DATA,
    }


def _EvaluateTierCandidates(
    tierCandidates: List[Tuple[str, np.ndarray, Dict[str, Any]]],
    queryFeatures: Optional[np.ndarray],
    targetAnimalId: Optional[str],
    matchingEngine: MatchingEngine,
    confidenceThreshold: float,
) -> Tuple[bool, float, Optional[Tuple[str, np.ndarray, Dict[str, Any]]]]:
    """Belirtilen coğrafi kademedeki adayları gerçek biyometrik öznitelik veya kimlik ile değerlendirir."""
    if not tierCandidates:
        return False, 0.0, None

    if targetAnimalId:
        cleanTargetId = targetAnimalId.strip().lower()
        for candidateTuple in tierCandidates:
            if candidateTuple[0].strip().lower() == cleanTargetId:
                return True, 1.0, candidateTuple

    if queryFeatures is not None and queryFeatures.size > 0:
        if queryFeatures.ndim == 1:
            rankedMatches = matchingEngine.MatchHistogramVector(
                queryVector=queryFeatures,
                candidateRecords=tierCandidates,
                topK=1,
            )
        elif queryFeatures.ndim == 2:
            rankedMatches = matchingEngine.MatchDescriptors(
                queryDescriptors=queryFeatures,
                candidateRecords=tierCandidates,
                topK=1,
            )
        else:
            rankedMatches = []

        if rankedMatches:
            bestAnimalId, bestScore = rankedMatches[0]
            if bestScore >= confidenceThreshold:
                matchedTuple = next(
                    (cand for cand in tierCandidates if cand[0] == bestAnimalId),
                    None,
                )
                return True, round(float(bestScore), 4), matchedTuple
            return False, round(float(bestScore), 4), None

    return False, 0.0, None


def _ExecuteHierarchicalSearch(
    normalizedSpecies: str,
    province: str,
    district: str,
    neighborhood: str,
    targetAnimalId: Optional[str],
    imageBytes: Optional[bytes],
) -> HierarchicalSearchResponse:
    """Kademeli biyometrik aramayı OpenCV ve SQLite ile işçi thread'inde yürütür."""
    queryFeatures: Optional[np.ndarray] = None
    if imageBytes:
        numpyBuffer = np.frombuffer(imageBytes, dtype=np.uint8)
        decodedImage = cv2.imdecode(numpyBuffer, cv2.IMREAD_COLOR)
        if decodedImage is not None and decodedImage.size > 0:
            segmenterRouter = GetWorkerSegmentationRouter()
            roiMatrix, isSegOk, _ = segmenterRouter.SegmentRoiWithStatus(
                decodedImage, normalizedSpecies
            )
            if isSegOk:
                preprocessor = GetWorkerPreprocessor()
                preprocessedRoi = preprocessor.ProcessImage(roiMatrix)
                featureExtractor = GetWorkerFeatureExtractor()
                queryFeatures = featureExtractor.ExtractFeatures(
                    preprocessedRoi, method=METHOD_ORB
                )

    matchingEngine = GetWorkerMatchingEngine(databaseManager=databaseManagerInstance)
    confidenceThreshold = matchingEngine.GetUnknownThreshold(normalizedSpecies)

    allSpeciesRecords = databaseManagerInstance.GetRecordsBySpecies(normalizedSpecies)

    cleanNeighborhood = neighborhood.strip().lower()
    cleanDistrict = district.strip().lower()
    cleanProvince = province.strip().lower()

    neighborhoodCandidates = [
        recordTuple for recordTuple in allSpeciesRecords
        if recordTuple[2].get("neighborhood", "").strip().lower() == cleanNeighborhood
        and recordTuple[2].get("district", "").strip().lower() == cleanDistrict
    ]
    districtCandidates = [
        recordTuple for recordTuple in allSpeciesRecords
        if recordTuple[2].get("district", "").strip().lower() == cleanDistrict
        and recordTuple[2].get("province", "").strip().lower() == cleanProvince
    ]
    provinceCandidates = [
        recordTuple for recordTuple in allSpeciesRecords
        if recordTuple[2].get("province", "").strip().lower() == cleanProvince
    ]

    searchTiers = [
        (
            "neighborhood",
            "1. Mahalle",
            "1. Mahalle Veritabanı",
            f"{province} / {district} / {neighborhood}",
            neighborhoodCandidates,
        ),
        (
            "district",
            "2. İlçe",
            "2. İlçe Veritabanı",
            f"{province} / {district} Geneli",
            districtCandidates,
        ),
        (
            "province",
            "3. İl",
            "3. İl Veritabanı",
            f"{province} İl Veritabanı",
            provinceCandidates,
        ),
        (
            "country",
            "4. Ülke Geneli",
            "4. Ülke Geneli Veritabanı",
            "Türkiye Geneli (Tüm İller)",
            allSpeciesRecords,
        ),
    ]

    stepsList: List[SearchStepDetail] = []
    matchedRecord: Optional[Dict[str, Any]] = None
    matchedLevel: Optional[str] = None
    matchedLevelLabel: Optional[str] = None
    highestScore: float = 0.0
    matchedCandidateTuple: Optional[Tuple[str, np.ndarray, Dict[str, Any]]] = None

    for tierKey, tierShortLabel, tierFullLabel, tierScope, tierCandidates in searchTiers:
        isTierMatched, tierBestScore, matchedTuple = _EvaluateTierCandidates(
            tierCandidates=tierCandidates,
            queryFeatures=queryFeatures,
            targetAnimalId=targetAnimalId,
            matchingEngine=matchingEngine,
            confidenceThreshold=confidenceThreshold,
        )

        stepsList.append(
            SearchStepDetail(
                level=tierKey,
                levelLabel=tierShortLabel,
                checkedScope=tierScope,
                matched=isTierMatched,
                candidatesChecked=len(tierCandidates),
                bestScore=tierBestScore,
            )
        )

        if isTierMatched:
            matchedLevel = tierKey
            matchedLevelLabel = tierFullLabel
            highestScore = tierBestScore
            matchedCandidateTuple = matchedTuple
            break

    if matchedLevel is not None and matchedCandidateTuple is not None:
        matchedId, _, matchedMetadata = matchedCandidateTuple
        matchedRecord = {
            "animalId": matchedId,
            "name": matchedMetadata.get("animalName") or matchedMetadata.get("name") or matchedId,
            "species": normalizedSpecies,
            "breed": matchedMetadata.get("breed", "Belirtilmemiş"),
            "healthStatus": matchedMetadata.get("healthStatus", "healthy"),
            "qualityScore": highestScore,
            "province": matchedMetadata.get("province", province),
            "district": matchedMetadata.get("district", district),
            "neighborhood": matchedMetadata.get("neighborhood", neighborhood),
            "isNeutered": bool(matchedMetadata.get("isNeutered", False)),
            "vaccinationDate": matchedMetadata.get("vaccinationDate", ""),
            "territoryRadiusMeters": float(matchedMetadata.get("territoryRadiusMeters", 150.0)),
            "municipalityTag": matchedMetadata.get("municipalityTag", ""),
            "notes": matchedMetadata.get("notes", ""),
        }

    return HierarchicalSearchResponse(
        matched=(matchedLevel is not None),
        matchedLevel=matchedLevel,
        matchedLevelLabel=matchedLevelLabel,
        matchScore=highestScore,
        animalRecord=matchedRecord,
        steps=stepsList,
        promptMunicipalReport=(matchedLevel is None),
    )


@router.post(
    "/hierarchical-search",
    response_model=HierarchicalSearchResponse,
    status_code=status.HTTP_200_OK,
    summary="Kademeli Biyometrik Arama (Mahalle -> İlçe -> İl -> Ülke)",
    description="Sokak hayvanının kaydını sırasıyla mahalle, ilçe, il ve ülke genelinde gerçek biyometrik öznitelik veya kimlik eşleştirmesi ile arar.",
)
async def HierarchicalSearchEndpoint(
    species: str = Form("dog"),
    province: str = Form("İstanbul"),
    district: str = Form("Kadıköy"),
    neighborhood: str = Form("Moda"),
    targetAnimalId: Optional[str] = Form(None),
    image: Optional[UploadFile] = File(None),
) -> HierarchicalSearchResponse:
    """Kademeli biyometrik arama sürecini gerçek veritabanı ve öznitelik motoru ile yürütür."""
    try:
        normalizedSpecies = species.strip().lower()
        if not ValidateSpecies(normalizedSpecies) or normalizedSpecies == "cattle":
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Sokak hayvanı araması yalnızca 'dog' veya 'cat' türlerini destekler. Verilen: {species}",
            )

        imageBytes: Optional[bytes] = None
        if image is not None:
            imageBytes = await ReadUploadBytesWithLimit(image)

        return await run_in_threadpool(
            _ExecuteHierarchicalSearch,
            normalizedSpecies,
            province,
            district,
            neighborhood,
            targetAnimalId,
            imageBytes,
        )

    except HTTPException:
        raise
    except Exception as generalException:
        loggerInstance.error(f"Hiyerarşik arama hatası: {generalException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Kademeli arama sırasında hata oluştu: {str(generalException)}",
        )


@router.post(
    "/municipal-reports",
    response_model=MunicipalReportResponse,
    status_code=status.HTTP_201_CREATED,
    summary="Belediyeye Resmi Sokak Hayvanı Kayıt / İhbar Formu Gönder",
    description="Sistemde kaydı bulunmayan veya sağlık müdahalesi gereken hayvan için belediyeye resmi kayıt talebi açar.",
)
async def SubmitMunicipalReportEndpoint(
    reportRequest: MunicipalReportRequest,
) -> MunicipalReportResponse:
    """Belediye kayıt/ihbar formunu sisteme kaydeder ve takip kodu üretir."""
    from api.routers.map import NEARBY_INSTITUTION_RADIUS_KM, ValidateAndResolveInstitutionsWithinRadius

    resolvedFacilityIds: List[str] = []
    resolvedInstitutionNames: List[str] = []
    if reportRequest.targetFacilityIds:
        registeredInstitutions = await run_in_threadpool(databaseManagerInstance.GetRegisteredInstitutions)
        resolvedLat = reportRequest.latitude if reportRequest.latitude is not None else 40.991
        resolvedLon = reportRequest.longitude if reportRequest.longitude is not None else 29.027
        resolvedFacilityIds, resolvedInstitutionNames = ValidateAndResolveInstitutionsWithinRadius(
            latitude=resolvedLat,
            longitude=resolvedLon,
            requestedIds=reportRequest.targetFacilityIds,
            registeredInstitutions=registeredInstitutions,
            maxDistanceKm=NEARBY_INSTITUTION_RADIUS_KM,
        )

    try:
        reportUniqueId = f"rep_{uuid.uuid4().hex[:8]}"
        numericSuffix = (int.from_bytes(uuid.uuid4().bytes[:2], "big") % 9000) + 1000
        trackingNumber = f"MUNI-2026-{numericSuffix}"
        currentTimestamp = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")

        reportRecord = {
            "reportId": reportUniqueId,
            "trackingNumber": trackingNumber,
            "species": reportRequest.species,
            "province": reportRequest.province,
            "district": reportRequest.district,
            "neighborhood": reportRequest.neighborhood,
            "latitude": reportRequest.latitude or 41.0082,
            "longitude": reportRequest.longitude or 28.9784,
            "healthStatus": reportRequest.healthStatus,
            "notes": reportRequest.notes,
            "reporterName": reportRequest.reporterName or "Anonim Vatandaş",
            "reporterPhone": reportRequest.reporterPhone or "",
            "targetFacilityIds": resolvedFacilityIds,
            "targetInstitutionNames": resolvedInstitutionNames,
            "status": "pending_inspection",
            "submittedAt": currentTimestamp,
        }

        globalAdminStore.AddCitizenReport(reportRecord)

        # Audit Log
        databaseManagerInstance.LogAudit(
            actionType="REGISTER",
            animalId=trackingNumber,
            species=reportRequest.species,
            operatorId=reportRequest.reporterName or "citizen_reporter",
            details={
                "type": "MUNICIPAL_STRAY_REPORT",
                "location": f"{reportRequest.province}/{reportRequest.district}/{reportRequest.neighborhood}",
                "health": reportRequest.healthStatus,
                "targetFacilityIds": resolvedFacilityIds,
            },
        )

        targetLocationString = f"{reportRequest.neighborhood}, {reportRequest.district} / {reportRequest.province}"
        statusText = (
            f"Bildiriminiz seçilen {len(resolvedInstitutionNames)} kurumsal birime ({', '.join(resolvedInstitutionNames)}) iletildi."
            if resolvedInstitutionNames
            else "Belediye Veteriner İşleri Müdürlüğü'ne kayıt ve kontrol talebiniz başarıyla iletildi."
        )

        return MunicipalReportResponse(
            success=True,
            reportId=reportUniqueId,
            trackingNumber=trackingNumber,
            species=reportRequest.species,
            targetLocation=targetLocationString,
            submittedAt=currentTimestamp,
            statusMessage=statusText,
        )

    except HTTPException:
        raise
    except Exception as reportException:
        loggerInstance.error(f"Belediye ihbar formu hatası: {reportException}")
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"İhbar formu iletilemedi: {str(reportException)}",
        )


@router.get(
    "/municipal-reports",
    summary="Kayıtlı Belediye İhbar ve Bildirimlerini Listele",
    description="Vatandaşlar ve ekipler tarafından iletilen resmi ihbar kayıtlarını döndürür.",
)
async def ListMunicipalReportsEndpoint(
    province: Optional[str] = None,
    district: Optional[str] = None,
) -> Dict[str, Any]:
    """İhbar kayıtlarını döndürür."""
    filteredReports = globalAdminStore.GetCitizenReports(
        provinceFilter=province,
        districtFilter=district,
    )

    return {
        "success": True,
        "total": len(filteredReports),
        "reports": filteredReports,
    }
