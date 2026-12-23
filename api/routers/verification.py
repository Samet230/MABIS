"""ZooID (MABIS) - FastAPI 1:1 Doğrulama Uç Noktası (Verification Router).

FR-15 ve AGENTS.md gereksinimlerine uygun olarak 1:1 biyometrik doğrulama yapar:
POST /verify -> {"same": bool, "score": float}
Görüntü işleme mantığı 'src/' modüllerine delege edilir; ağır işler threadpool'da çalıştırılır.
"""

from typing import Optional
import cv2
from fastapi import APIRouter, File, Form, HTTPException, UploadFile, status
import numpy as np
from starlette.concurrency import run_in_threadpool

from api.runtime import (
    GetWorkerEnrollmentManager,
    GetWorkerFeatureExtractor,
    GetWorkerMatchingEngine,
    GetWorkerPreprocessor,
    GetWorkerQualityGate,
    GetWorkerSegmentationRouter,
    ReadUploadBytesWithLimit,
)
from api.schemas import VerifyResponse
from src.features.hybrid_extractor import ExtractHybridFeatureBundle
from src.utils.config import METHOD_HYBRID, METHOD_ORB, VALID_SPECIES
from src.utils.logger import GetLogger

loggerInstance = GetLogger("ApiVerification")
router = APIRouter(prefix="", tags=["Verification"])


def _ProcessVerifyImageBytes(
    imageBytes: bytes,
    cleanAnimalId: str,
    cleanSpecies: str,
    threshold: Optional[float],
    method: Optional[str],
) -> VerifyResponse:
    """1:1 doğrulama görüntü çözümleme ve öznitelik karşılaştırmasını işçi thread'inde yürütür."""
    numpyBuffer = np.frombuffer(imageBytes, dtype=np.uint8)
    decodedImage = cv2.imdecode(numpyBuffer, cv2.IMREAD_COLOR)
    if decodedImage is None or decodedImage.size == 0:
        raise ValueError("DECODE_ERROR:Görüntü dosyası çözümlenemedi.")

    engine = GetWorkerMatchingEngine()
    activeMethod = (
        method.strip().lower()
        if method and method.strip()
        else GetWorkerEnrollmentManager().defaultFeatureMethod or METHOD_ORB
    )
    appliedThreshold = (
        threshold
        if threshold is not None
        else (
            engine.GetHybridDefaultThreshold(cleanSpecies)
            if activeMethod == METHOD_HYBRID
            else engine.GetDefaultThreshold(cleanSpecies)
        )
    )

    qualityGate = GetWorkerQualityGate()
    qualityResult = qualityGate.AssessQuality(decodedImage, speciesName=cleanSpecies)
    if not qualityResult.isPassed:
        loggerInstance.warning(
            f"Doğrulama görüntüsü kalite/biyometrik kapısından elendi: {qualityResult.rejectionReasons}"
        )
        return VerifyResponse(
            same=False,
            score=0.0,
            animalId=cleanAnimalId,
            species=cleanSpecies,
            threshold=round(appliedThreshold, 4),
        )

    segmenterRouter = GetWorkerSegmentationRouter()
    roiMatrix, isSegmentationSuccess, segmentationReason = segmenterRouter.SegmentRoiWithStatus(
        decodedImage, cleanSpecies
    )
    if not isSegmentationSuccess:
        if cleanSpecies == "cat":
            loggerInstance.info(
                f"Doğrulama kedi yüz kaskadı kutu bulamadı; kalite+tür onaylı olduğu için merkez yedek ROI kullanılıyor: {segmentationReason}"
            )
        else:
            loggerInstance.warning(
                f"Doğrulama segmentasyon konturu bulunamadı ({cleanSpecies}): {segmentationReason}"
            )
            return VerifyResponse(
                same=False,
                score=0.0,
                animalId=cleanAnimalId,
                species=cleanSpecies,
                threshold=round(appliedThreshold, 4),
            )

    preprocessor = GetWorkerPreprocessor()
    preprocessedRoi = preprocessor.ProcessImage(roiMatrix)

    featureExtractor = GetWorkerFeatureExtractor()
    if activeMethod == METHOD_HYBRID:
        hybridBundle = ExtractHybridFeatureBundle(
            originalBgrImage=decodedImage,
            preprocessedRoi=preprocessedRoi,
            preprocessor=preprocessor,
            featureExtractor=featureExtractor,
        )
        isAccepted, confidenceScore = engine.VerifyHybrid(
            queryFeatures=hybridBundle,
            claimedAnimalId=cleanAnimalId,
            speciesName=cleanSpecies,
            verificationThreshold=appliedThreshold,
        )
    else:
        features = featureExtractor.ExtractFeatures(preprocessedRoi, method=activeMethod)
        isAccepted, confidenceScore = engine.Verify(
            featureVector=features,
            claimedAnimalId=cleanAnimalId,
            speciesName=cleanSpecies,
            verificationThreshold=appliedThreshold,
        )

    return VerifyResponse(
        same=isAccepted,
        score=round(confidenceScore, 4),
        animalId=cleanAnimalId,
        species=cleanSpecies,
        threshold=round(appliedThreshold, 4),
    )


@router.post(
    "/verify",
    response_model=VerifyResponse,
    status_code=status.HTTP_200_OK,
    summary="1:1 Hayvan Biyometrik Doğrulaması Yap",
    description="Sorgu görselinin, iddia edilen hayvan kimliğine ait olup olmadığını doğrular.",
)
async def VerifyAnimalEndpoint(
    animal_id: str = Form(..., description="İddia edilen hayvan kimliği / küpe numarası"),
    species: str = Form(..., description="Hayvan türü ('cattle', 'dog', 'cat')"),
    image: UploadFile = File(..., description="Doğrulanacak biyometrik fotoğraf"),
    threshold: Optional[float] = Form(None, description="Özel karar eşiği (None ise konfigürasyondan okunur)"),
    method: Optional[str] = Form(None, description="Öznitelik yöntemi (None ise varsayılan: 'hybrid' | 'orb' | 'sift' vb.)"),
) -> VerifyResponse:
    """1:1 biyometrik doğrulama (Verification) işlemini gerçekleştirir."""
    cleanSpecies = species.strip().lower()
    if cleanSpecies not in VALID_SPECIES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Geçersiz tür '{species}'. Desteklenenler: {VALID_SPECIES}",
        )

    cleanAnimalId = animal_id.strip()
    if not cleanAnimalId:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="animal_id boş olamaz.",
        )

    try:
        imageBytes = await ReadUploadBytesWithLimit(image)
        if not imageBytes:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Yüklenen dosya boş.",
            )
    except HTTPException:
        raise
    except Exception as readError:
        loggerInstance.error(f"Görüntü okuma hatası: {readError}")
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Görüntü okuma hatası: {str(readError)}",
        )

    try:
        return await run_in_threadpool(
            _ProcessVerifyImageBytes,
            imageBytes,
            cleanAnimalId,
            cleanSpecies,
            threshold,
            method,
        )
    except ValueError as valueError:
        errorText = str(valueError)
        if errorText.startswith("DECODE_ERROR:"):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=errorText.split(":", 1)[1],
            )
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Doğrulama sırasında sunucu hatası: {errorText}",
        )
    except Exception as verificationError:
        loggerInstance.error(f"Doğrulama API hatası: {verificationError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Doğrulama sırasında sunucu hatası: {str(verificationError)}",
        )
