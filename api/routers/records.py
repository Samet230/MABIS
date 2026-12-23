"""ZooID (MABIS) - FastAPI Kayıt Yönetimi ve Denetim İzi Uç Noktaları (Records & Audit Router).

FR-10 gereksinimine uygun olarak veritabanındaki hayvan kayıtlarını silme, güncelleme ve
tüm sistem işlemlerinin tarihli/operatörlü denetim izini (audit log) sunma işlevlerini sağlar:
DELETE /animals/{animal_id} -> Hayvan ve öznitelik kayıtlarını sil
PUT /animals/{animal_id}    -> Hayvan kimliği ve meta verilerini güncelle
GET /audit-logs             -> Denetim izi kayıtlarını listele
"""

from typing import Any, Dict, List, Optional
from fastapi import APIRouter, Depends, File, HTTPException, Query, UploadFile, status
from fastapi.responses import FileResponse
from starlette.concurrency import run_in_threadpool

from api.schemas import (
    AnimalPhotosUploadResponse,
    AnimalPublicProfileResponse,
    AuditLogEntry,
    AuditLogResponse,
    DeleteAnimalResponse,
    ReportExportResponse,
    UpdateAnimalRequest,
    UpdateAnimalResponse,
)
from src.database.db_manager import DatabaseManager
from src.utils.animal_media import (
    DecodeAndResizeAnimalPhoto,
    MAX_ANIMAL_PASSPORT_PHOTOS,
    ResolveAnimalPhotoPath,
    SaveAnimalPassportPhotos,
)
from src.utils.config import VALID_SPECIES
from src.utils.logger import GetLogger
from src.utils.security import BuildOwnedAliases, RequireAuthenticatedUser

loggerInstance = GetLogger("ApiRecords")
router = APIRouter(prefix="", tags=["Record Management & Audit"])
dbManagerInstance = DatabaseManager()


@router.delete(
    "/animals/{animal_id}",
    response_model=DeleteAnimalResponse,
    status_code=status.HTTP_200_OK,
    summary="Hayvan Biyometrik Kayıtlarını Sil (FR-10)",
    description="Belirtilen hayvan kimliğine ait tüm biyometrik kayıtları siler ve denetim izine kaydeder.",
)
async def DeleteAnimalEndpoint(
    animal_id: str,
    species: Optional[str] = Query(None, description="Opsiyonel tür filtresi ('cattle', 'dog', 'cat')"),
    operator_id: str = Query("system", description="İşlemi gerçekleştiren operatör ID"),
    reason: str = Query("manual_deletion", description="Silme gerekçesi"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> DeleteAnimalResponse:
    """Hayvan kaydını siler ve audit log üretir."""
    effectiveOperatorId = (
        authenticatedUser.get("userId", "system")
        if operator_id.strip() == "system"
        else operator_id.strip()
    )
    cleanAnimalId = animal_id.strip()
    if not cleanAnimalId:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz animal_id.",
        )

    cleanSpecies = species.strip().lower() if species else None
    if cleanSpecies and cleanSpecies not in VALID_SPECIES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Geçersiz tür '{species}'. Desteklenenler: {VALID_SPECIES}",
        )

    try:
        deletedCount = await run_in_threadpool(
            dbManagerInstance.DeleteAnimal,
            animalId=cleanAnimalId,
            speciesName=cleanSpecies,
            operatorId=effectiveOperatorId,
            reason=reason.strip(),
        )

        if deletedCount == 0:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"'{cleanAnimalId}' kimlikli hayvan bulunamadı veya daha önce silinmiş.",
            )

        return DeleteAnimalResponse(
            success=True,
            animalId=cleanAnimalId,
            deletedRecordsCount=deletedCount,
            statusMessage=f"Hayvan '{cleanAnimalId}' için {deletedCount} adet biyometrik kayıt silindi.",
        )
    except HTTPException:
        raise
    except Exception as exception:
        loggerInstance.error(f"Hayvan silme hatası ({cleanAnimalId}): {exception}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Silme işlemi sırasında hata oluştu: {exception}",
        )


@router.put(
    "/animals/{animal_id}",
    response_model=UpdateAnimalResponse,
    status_code=status.HTTP_200_OK,
    summary="Hayvan Bilgilerini Güncelle (FR-10)",
    description="Hayvan kimliğini (küpe no) veya pasaport/meta verilerini günceller ve denetim izine kaydeder.",
)
async def UpdateAnimalEndpoint(
    animal_id: str,
    request: UpdateAnimalRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> UpdateAnimalResponse:
    """Hayvan kimliğini veya meta verilerini günceller."""
    effectiveOperatorId = (
        authenticatedUser.get("userId", "system")
        if request.operatorId.strip() == "system"
        else request.operatorId.strip()
    )
    cleanAnimalId = animal_id.strip()
    if not cleanAnimalId:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz animal_id.",
        )

    cleanSpecies = request.species.strip().lower() if request.species else None
    if cleanSpecies and cleanSpecies not in VALID_SPECIES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Geçersiz tür '{request.species}'. Desteklenenler: {VALID_SPECIES}",
        )

    cleanNewAnimalId = request.newAnimalId.strip() if request.newAnimalId else None

    try:
        updatedCount = await run_in_threadpool(
            dbManagerInstance.UpdateAnimal,
            animalId=cleanAnimalId,
            newAnimalId=cleanNewAnimalId,
            metadataUpdates=request.metadataUpdates,
            speciesName=cleanSpecies,
            operatorId=effectiveOperatorId,
        )

        if updatedCount == 0:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"'{cleanAnimalId}' kimlikli hayvan bulunamadı.",
            )

        targetId = cleanNewAnimalId or cleanAnimalId
        return UpdateAnimalResponse(
            success=True,
            oldAnimalId=cleanAnimalId,
            newAnimalId=targetId,
            updatedRecordsCount=updatedCount,
            statusMessage=f"Hayvan '{cleanAnimalId}' için {updatedCount} adet kayıt güncellendi.",
        )
    except HTTPException:
        raise
    except Exception as exception:
        loggerInstance.error(f"Hayvan güncelleme hatası ({cleanAnimalId}): {exception}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Güncelleme işlemi sırasında hata oluştu: {exception}",
        )


@router.get(
    "/audit-logs",
    response_model=AuditLogResponse,
    status_code=status.HTTP_200_OK,
    summary="Sistem Denetim İzi Loglarını Listele (FR-10)",
    description="Kayıt ekleme, silme ve güncelleme gibi tüm işlemlerin tarihli ve operatörlü geçmişini döner.",
)
async def GetAuditLogsEndpoint(
    animal_id: Optional[str] = Query(None, description="Filtrelenecek hayvan kimliği"),
    action_type: Optional[str] = Query(None, description="Filtrelenecek eylem türü ('REGISTER', 'UPDATE', 'DELETE')"),
    limit: int = Query(100, ge=1, le=1000, description="Döndürülecek maksimum kayıt adedi"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> AuditLogResponse:
    """Denetim izi log kayıtlarını döndürür."""
    _ = authenticatedUser
    try:
        rawLogs = await run_in_threadpool(
            dbManagerInstance.GetAuditLogs,
            animalId=animal_id.strip() if animal_id else None,
            actionType=action_type.strip().upper() if action_type else None,
            limit=limit,
        )

        logEntries = [
            AuditLogEntry(
                logId=log["logId"],
                timestamp=str(log["timestamp"]),
                actionType=log["actionType"],
                animalId=log["animalId"],
                species=log["species"],
                operatorId=log["operatorId"],
                details=log["details"],
            )
            for log in rawLogs
        ]

        return AuditLogResponse(
            total=len(logEntries),
            logs=logEntries,
        )
    except Exception as exception:
        loggerInstance.error(f"Audit logları sorgulama hatası: {exception}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Audit logları alınırken hata oluştu: {exception}",
        )


@router.get(
    "/records/export-report",
    response_model=ReportExportResponse,
    summary="Resmi Hayvan Sağlık ve Biyometrik Raporunu Dışa Aktar",
    description="Seçilen bölge veya işletme için SQLite veritabanındaki gerçek kayıtlar üzerinden resmi CSV raporu ve özet istatistiklerini oluşturur.",
)
async def ExportReportEndpoint(
    region: str = Query("Osmangazi / Bursa", description="Rapor bölgesi veya işletme adı"),
    period: str = Query("last_30_days", description="Rapor dönemi"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> ReportExportResponse:
    """Veritabanındaki gerçek hayvan kayıtlarından resmi rapor verisi üretir."""
    import datetime
    _ = authenticatedUser

    try:
        generatedDateStr = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")
        animalSummaries = await run_in_threadpool(
            dbManagerInstance.GetAnimalReportSummaries,
            regionFilter=region,
        )

        speciesLabelMap = {
            "cattle": "Sığır",
            "dog": "Köpek",
            "cat": "Kedi",
        }
        healthLabelMap = {
            "healthy": "Sağlıklı",
            "treatment": "Tedavi Sürecinde",
            "injured": "Yaralı / Müdahale",
            "sick": "Hasta / Karantina",
            "lost": "Kayıp İhbarlı",
            "needs_neutering": "Kısırlaştırma Bekliyor",
        }

        totalRecords = len(animalSummaries)
        healthyCount = 0
        treatmentCount = 0
        vaccinatedCount = 0

        csvHeader = "Hayvan ID,Tür,Sağlık Durumu,Aşı Durumu,Tescil Tarihi,Sorumlu\n"
        csvRows: list[str] = []

        for summaryItem in animalSummaries:
            rawHealth = str(summaryItem.get("healthStatus", "healthy")).strip().lower()
            rawVaccination = str(summaryItem.get("vaccinationStatus", "Tamamlandı")).strip()
            speciesTr = speciesLabelMap.get(summaryItem["species"], summaryItem["species"])
            healthTr = healthLabelMap.get(rawHealth, rawHealth)

            if rawHealth in ("healthy", "sağlıklı"):
                healthyCount += 1
            else:
                treatmentCount += 1

            if rawVaccination and rawVaccination.lower() not in ("yok", "none", "eksik", "bekliyor"):
                vaccinatedCount += 1

            safeRow = (
                f"{summaryItem['animalId']},{speciesTr},{healthTr},"
                f"{rawVaccination},{summaryItem['createdAt']},{summaryItem['operatorId']}"
            )
            csvRows.append(safeRow)

        csvContent = csvHeader + "\n".join(csvRows)

        healthyRatio = (healthyCount * 100 // totalRecords) if totalRecords > 0 else 0
        treatmentRatio = (treatmentCount * 100 // totalRecords) if totalRecords > 0 else 0
        vaccinatedRatio = (vaccinatedCount * 100 // totalRecords) if totalRecords > 0 else 0

        auditLogs = await run_in_threadpool(dbManagerInstance.GetAuditLogs, limit=500)
        verifyLogs = [logItem for logItem in auditLogs if logItem.get("actionType") == "VERIFY"]
        verifySummaryLine = (
            f"Kaydedilen Doğrulama İşlemi Sayısı: {len(verifyLogs)}"
            if verifyLogs
            else "Kaydedilen Doğrulama İşlemi Sayısı: Henüz doğrulama kaydı yok"
        )

        summaryText = (
            f"MABIS Biyometrik Tanıma ve Sağlık Takip Sistemi\n"
            f"Resmi İnceleme Raporu ({region} - {period})\n"
            f"Oluşturulma Tarihi: {generatedDateStr}\n"
            f"-----------------------------------------\n"
            f"Toplam Kayıtlı Benzersiz Hayvan: {totalRecords}\n"
            f"Sağlıklı: {healthyCount} (%{healthyRatio})\n"
            f"Tedavi / Gözlem Altında: {treatmentCount} (%{treatmentRatio})\n"
            f"Aşı Kaydı Mevcut: {vaccinatedCount} (%{vaccinatedRatio})\n"
            f"{verifySummaryLine}"
        )

        return ReportExportResponse(
            success=True,
            reportTitle=f"Resmi Hayvan Sağlık ve Biyometrik Durum Raporu - {region}",
            generatedAt=generatedDateStr,
            region=region,
            totalRegistered=totalRecords,
            healthyCount=healthyCount,
            treatmentCount=treatmentCount,
            vaccinatedCount=vaccinatedCount,
            csvContent=csvContent,
            summaryText=summaryText,
        )
    except Exception as reportException:
        loggerInstance.error(f"Rapor dışa aktarma hatası: {reportException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Resmi rapor oluşturulamadı: {reportException}",
        )


@router.get(
    "/animals/{animal_id}/photos/{filename}",
    summary="Hayvan Pasaport Fotoğrafını Getir",
    description="Kayıtlı hayvanın en fazla 3 pasaport fotoğrafından birini path-traversal korumalı biçimde döner.",
)
async def GetAnimalPassportPhotoEndpoint(animal_id: str, filename: str) -> FileResponse:
    """Hayvan pasaport fotoğrafı güvenli sunumu (misafir ve sahip dışı görüntülemeye açık)."""
    resolvedPath = ResolveAnimalPhotoPath(animalId=animal_id, filename=filename)
    if resolvedPath is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Hayvan pasaport fotoğrafı bulunamadı.",
        )
    return FileResponse(path=str(resolvedPath), media_type="image/jpeg")


@router.post(
    "/animals/{animal_id}/photos",
    response_model=AnimalPhotosUploadResponse,
    status_code=status.HTTP_200_OK,
    summary="Hayvan Pasaport Fotoğraflarını Yükle / Güncelle",
    description="Kayıt sahibi veya yetkili kurumun hayvan için en fazla 3 pasaport fotoğrafı yüklemesini sağlar.",
)
async def UploadAnimalPassportPhotosEndpoint(
    animal_id: str,
    images: List[UploadFile] = File(..., description="En fazla 3 JPEG/PNG/WEBP fotoğraf"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> AnimalPhotosUploadResponse:
    """Sahip veya yönetici tarafından hayvan pasaport fotoğraflarını diske ve meta veriye işler."""
    cleanAnimalId = animal_id.strip()
    if not cleanAnimalId:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz animal_id.",
        )
    if not images:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="En az 1 fotoğraf yüklenmelidir.",
        )

    existingProfile = await run_in_threadpool(
        dbManagerInstance.GetAnimalPublicProfile,
        cleanAnimalId,
    )
    if existingProfile is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"'{cleanAnimalId}' kimlikli hayvan bulunamadı.",
        )

    callerRole = str(authenticatedUser.get("role") or "user").strip().lower()
    ownerUserId = str(existingProfile.get("ownerUserId") or "").strip().lower()
    ownerEmail = str(existingProfile.get("contactEmail") or "").strip().lower()
    facilityId = str(existingProfile.get("facilityId") or "").strip().lower()
    if callerRole != "admin" and (ownerUserId or ownerEmail or facilityId):
        ownedAliases = BuildOwnedAliases(authenticatedUser)
        isAuthorizedOwner = (
            (ownerUserId and ownerUserId in ownedAliases)
            or (ownerEmail and ownerEmail in ownedAliases)
            or (facilityId and facilityId in ownedAliases)
        )
        if not isAuthorizedOwner:
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail="Bu hayvanın pasaport fotoğraflarını yalnızca kayıt sahibi veya yetkili kurum güncelleyebilir.",
            )

    decodedPhotos = []
    for uploadItem in images[:MAX_ANIMAL_PASSPORT_PHOTOS]:
        try:
            rawBytes = await uploadItem.read()
            decodedImage = DecodeAndResizeAnimalPhoto(rawBytes)
            if decodedImage is not None:
                decodedPhotos.append(decodedImage)
        except Exception as readError:
            loggerInstance.warning(f"Hayvan fotoğrafı okunamadı ({uploadItem.filename}): {readError}")

    if not decodedPhotos:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçerli bir JPEG/PNG fotoğrafı okunamadı.",
        )

    try:
        savedUrls = await run_in_threadpool(
            SaveAnimalPassportPhotos,
            cleanAnimalId,
            decodedPhotos,
            True,
        )
        await run_in_threadpool(
            dbManagerInstance.UpdateAnimal,
            animalId=cleanAnimalId,
            metadataUpdates={"photoUrls": savedUrls},
            speciesName=existingProfile.get("species"),
            operatorId=str(authenticatedUser.get("userId") or "system"),
        )
        return AnimalPhotosUploadResponse(
            success=True,
            animalId=cleanAnimalId,
            photoUrls=savedUrls,
            uploadedCount=len(savedUrls),
        )
    except Exception as uploadError:
        loggerInstance.error(f"Hayvan fotoğraf yükleme hatası ({cleanAnimalId}): {uploadError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Fotoğraflar kaydedilemedi: {uploadError}",
        )


@router.get(
    "/animals/{animal_id}/public-profile",
    response_model=AnimalPublicProfileResponse,
    status_code=status.HTTP_200_OK,
    summary="Hayvanın Salt Okunur Genel Bilgi Kartını Getir",
    description="Tarama, harita bildirimi veya yakın hayvan listesinde sahip olmayan ve misafir kullanıcılara 3 fotoğraf ve iletişim bilgilerini döner.",
)
async def GetAnimalPublicProfileEndpoint(
    animal_id: str,
    species: Optional[str] = Query(None, description="Opsiyonel tür filtresi ('cattle', 'dog', 'cat')"),
) -> AnimalPublicProfileResponse:
    """Hayvanın 3 fotoğraf ve sahip/kurum iletişim bilgilerini salt okunur olarak döner."""
    cleanAnimalId = animal_id.strip()
    if not cleanAnimalId:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz animal_id.",
        )
    cleanSpecies = species.strip().lower() if species else None
    if cleanSpecies and cleanSpecies not in VALID_SPECIES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Geçersiz tür '{species}'. Desteklenenler: {VALID_SPECIES}",
        )

    try:
        profileData = await run_in_threadpool(
            dbManagerInstance.GetAnimalPublicProfile,
            cleanAnimalId,
            cleanSpecies,
        )
        if profileData is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"'{cleanAnimalId}' kimlikli hayvan bulunamadı.",
            )
        return AnimalPublicProfileResponse(**profileData)
    except HTTPException:
        raise
    except Exception as profileException:
        loggerInstance.error(f"Genel hayvan profili alınamadı ({cleanAnimalId}): {profileException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Hayvan profili alınamadı: {profileException}",
        )

