"""ZooID (MABIS) - FastAPI 1:N Kimlik Tespiti ve Açık-Küme Ret Uç Noktası (Identification Router).

FR-08, FR-15 ve AGENTS.md gereksinimlerine uygun olarak 1:N biyometrik tanıma ve açık-küme ret yapar:
POST /identify -> {"match": str|null, "score": float, "known": bool}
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
from api.schemas import IdentifyResponse
from src.features.hybrid_extractor import ExtractHybridFeatureBundle
from src.matching.matcher import UNKNOWN_ANIMAL_LABEL
from src.utils.config import METHOD_HYBRID, METHOD_ORB, VALID_SPECIES
from src.utils.logger import GetLogger

loggerInstance = GetLogger("ApiIdentification")
router = APIRouter(prefix="", tags=["Identification"])


def _ProcessIdentifyImageBytes(
    imageBytes: bytes,
    cleanSpecies: str,
    threshold: Optional[float],
    method: Optional[str],
) -> IdentifyResponse:
    """Görüntü çözme, kalite, segmentasyon ve 1:N eşleştirmeyi işçi thread'inde yürütür."""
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
            engine.GetHybridUnknownThreshold(cleanSpecies)
            if activeMethod == METHOD_HYBRID
            else engine.GetUnknownThreshold(cleanSpecies)
        )
    )

    qualityGate = GetWorkerQualityGate()
    qualityResult = qualityGate.AssessQuality(decodedImage, speciesName=cleanSpecies)
    if not qualityResult.isPassed:
        loggerInstance.warning(
            f"Tanımlama görüntüsü kalite/biyometrik kapısından elendi: {qualityResult.rejectionReasons}"
        )
        return IdentifyResponse(
            match=None,
            score=0.0,
            known=False,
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
                f"Kedi yüz kaskadı kutu bulamadı; kalite+tür onaylı olduğu için merkez yedek ROI kullanılıyor: {segmentationReason}"
            )
        else:
            loggerInstance.warning(
                f"Segmentasyon konturu bulunamadı ({cleanSpecies}): {segmentationReason}"
            )
            return IdentifyResponse(
                match=None,
                score=0.0,
                known=False,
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
        matchedCandidates = engine.IdentifyHybrid(
            queryFeatures=hybridBundle,
            speciesName=cleanSpecies,
            topK=1,
            minConfidenceThreshold=appliedThreshold,
        )
    else:
        features = featureExtractor.ExtractFeatures(preprocessedRoi, method=activeMethod)
        matchedCandidates = engine.Identify(
            featureVector=features,
            speciesName=cleanSpecies,
            topK=1,
            minConfidenceThreshold=appliedThreshold,
        )

    if not matchedCandidates or matchedCandidates[0][0] == UNKNOWN_ANIMAL_LABEL:
        candidateScore = matchedCandidates[0][1] if matchedCandidates else 0.0
        loggerInstance.info(
            f"1:N Tanıma kararı ({cleanSpecies}): Kayıtsız/Bilinmeyen birey (Skor={candidateScore:.4f}, Eşik={appliedThreshold:.4f})"
        )
        return IdentifyResponse(
            match=None,
            score=round(candidateScore, 4),
            known=False,
            species=cleanSpecies,
            threshold=round(appliedThreshold, 4),
        )

    bestCandidateId, bestScore = matchedCandidates[0]
    loggerInstance.info(
        f"1:N Tanıma kararı ({cleanSpecies}): Eşleşti -> {bestCandidateId} (Skor={bestScore:.4f}, Eşik={appliedThreshold:.4f})"
    )
    return IdentifyResponse(
        match=bestCandidateId,
        score=round(bestScore, 4),
        known=True,
        species=cleanSpecies,
        threshold=round(appliedThreshold, 4),
    )


@router.post(
    "/identify",
    response_model=IdentifyResponse,
    status_code=status.HTTP_200_OK,
    summary="1:N Hayvan Biyometrik Kimlik Tespiti ve Açık-Küme Ret",
    description="Sorgu görselini galerideki kayıtlarla eşleştirir. Kayıtsız/eşik altı ise 'unknown' (match=null, known=false) döner.",
)
async def IdentifyAnimalEndpoint(
    species: str = Form(..., description="Hayvan türü ('cattle', 'dog', 'cat')"),
    image: UploadFile = File(..., description="Tanımlanacak biyometrik fotoğraf"),
    threshold: Optional[float] = Form(None, description="Özel karar eşiği (None ise konfigürasyondan okunur)"),
    method: Optional[str] = Form(None, description="Öznitelik yöntemi (None ise varsayılan: 'hybrid' | 'orb' | 'sift' vb.)"),
) -> IdentifyResponse:
    """1:N biyometrik kimliklendirme ve açık-küme ret (Identification) işlemini gerçekleştirir."""
    cleanSpecies = species.strip().lower()
    if cleanSpecies not in VALID_SPECIES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Geçersiz tür '{species}'. Desteklenenler: {VALID_SPECIES}",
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
            _ProcessIdentifyImageBytes,
            imageBytes,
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
            detail=f"Kimliklendirme sırasında sunucu hatası: {errorText}",
        )
    except Exception as identifyError:
        loggerInstance.error(f"Kimliklendirme API hatası: {identifyError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Kimliklendirme sırasında sunucu hatası: {str(identifyError)}",
        )
