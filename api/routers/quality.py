"""ZooID (MABIS) - Kalite Kapisi API Yonlendiricisi (Quality Router).

FR-15 / AGENTS.md gereksinimlerine uygun olarak gorsel kalite denetimini saglar.
Goruntu isleme mantigi icermez; islemi threadpool uzerinden saf 'src/' modullerine delege eder.
"""

from typing import Optional
import cv2
from fastapi import APIRouter, File, Form, HTTPException, UploadFile, status
import numpy as np
from starlette.concurrency import run_in_threadpool

from api.runtime import GetWorkerQualityGate, ReadUploadBytesWithLimit
from api.schemas import QualityCheckResponse
from src.utils.logger import GetLogger

loggerInstance = GetLogger("ApiQualityRouter")
router = APIRouter(prefix="", tags=["Quality"])


def _EvaluateQualityBytes(
    fileBytes: bytes,
    species: Optional[str],
) -> QualityCheckResponse:
    """OpenCV decode ve kalite değerlendirmesini işçi thread'inde çalıştırır."""
    numpyByteArray = np.frombuffer(fileBytes, dtype=np.uint8)
    decodedImage = cv2.imdecode(numpyByteArray, cv2.IMREAD_COLOR)

    if decodedImage is None or decodedImage.size == 0:
        return QualityCheckResponse(
            ok=False,
            reasons=["Gorsel dosyasi cozumlenemedi veya bozuk."],
        )

    assessmentResult = GetWorkerQualityGate().AssessQuality(decodedImage, speciesName=species)
    return QualityCheckResponse(
        ok=assessmentResult.isPassed,
        reasons=assessmentResult.rejectionReasons,
    )


@router.post(
    "/quality",
    response_model=QualityCheckResponse,
    status_code=status.HTTP_200_OK,
    summary="Biyometrik Goruntu Kalite Denetimi",
    description="Yuklenen gorselin netlik, parlaklik ve cozunurluk kriterlerine uygunlugunu denetler.",
)
async def CheckImageQualityEndpoint(
    file: Optional[UploadFile] = File(
        None, description="Denetlenecek gorsel dosyasi (JPEG, PNG)"
    ),
    image: Optional[UploadFile] = File(
        None, description="Denetlenecek gorsel dosyasi (alternatif alan adi)"
    ),
    species: Optional[str] = Form(
        None, description="Hayvan turu ('cattle', 'dog', 'cat')"
    ),
) -> QualityCheckResponse:
    """Kalite kontrol uc noktasi."""
    targetFile = file or image
    if targetFile is None:
        loggerInstance.info("Kalite ucbirimi stub cagrisi alindi (dosyasiz).")
        return QualityCheckResponse(ok=True, reasons=[])

    try:
        fileBytes = await ReadUploadBytesWithLimit(targetFile)
        if not fileBytes:
            return QualityCheckResponse(
                ok=False,
                reasons=["Gonderilen dosya bos."],
            )
        return await run_in_threadpool(_EvaluateQualityBytes, fileBytes, species)
    except HTTPException:
        raise
    except Exception as qualityEvaluationError:
        loggerInstance.error(
            f"Kalite denetimi sirasinda hata olustu: {qualityEvaluationError}"
        )
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail="Kalite denetimi sirasinda sunucu hatasi olustu.",
        )
