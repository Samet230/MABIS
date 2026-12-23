"""ZooID (MABIS) - FastAPI Çalışma Zamanı Yardımcıları (Upload Guard & Worker Thread Singletons).

Dosya yükleme boyut sınırlarını uygular ve görüntü işleme / eşleştirme motorlarını
Starlette thread-pool işçi iş parçacıkları (worker threads) bazında bir kez başlatıp önbellekler.
"""

import threading
from typing import Final
from fastapi import HTTPException, UploadFile, status

from src.database.db_manager import DatabaseManager, _defaultDatabaseManager
from src.enrollment.enrollment_manager import EnrollmentManager
from src.features.feature_extractor import UnifiedFeatureExtractor
from src.matching.matcher import MatchingEngine
from src.preprocessing.preprocessor import ImagePreprocessor
from src.quality.gate import QualityGate
from src.segmentation.router import SegmentationRouter

MAX_UPLOAD_BYTES: Final[int] = 10 * 1024 * 1024  # 10 MB üst sınır
UPLOAD_READ_CHUNK_BYTES: Final[int] = 256 * 1024  # 256 KB parçalı okuma

_workerThreadLocal = threading.local()


async def ReadUploadBytesWithLimit(
    uploadFile: UploadFile,
    maxBytes: int = MAX_UPLOAD_BYTES,
) -> bytes:
    """Yüklenen dosyayı parça parça asenkron okuyarak azami bayt sınırını (10 MB) zorunlu kılar."""
    collectedChunks: list[bytes] = []
    totalBytesRead = 0

    while True:
        chunk = await uploadFile.read(UPLOAD_READ_CHUNK_BYTES)
        if not chunk:
            break
        totalBytesRead += len(chunk)
        if totalBytesRead > maxBytes:
            maxMegabytes = round(maxBytes / (1024 * 1024), 1)
            raise HTTPException(
                status_code=status.HTTP_413_CONTENT_TOO_LARGE
                if hasattr(status, "HTTP_413_CONTENT_TOO_LARGE")
                else status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                detail=f"Yüklenen dosya boyutu {maxMegabytes} MB üst sınırını aşıyor.",
            )
        collectedChunks.append(chunk)

    return b"".join(collectedChunks)


def GetWorkerQualityGate() -> QualityGate:
    """Aktif worker iş parçacığı için önbellekli QualityGate örneğini döndürür."""
    instance = getattr(_workerThreadLocal, "qualityGate", None)
    if instance is None:
        instance = QualityGate()
        _workerThreadLocal.qualityGate = instance
    return instance


def GetWorkerSegmentationRouter() -> SegmentationRouter:
    """Aktif worker iş parçacığı için önbellekli SegmentationRouter örneğini döndürür."""
    instance = getattr(_workerThreadLocal, "segmentationRouter", None)
    if instance is None:
        instance = SegmentationRouter()
        _workerThreadLocal.segmentationRouter = instance
    return instance


def GetWorkerPreprocessor() -> ImagePreprocessor:
    """Aktif worker iş parçacığı için önbellekli ImagePreprocessor örneğini döndürür."""
    instance = getattr(_workerThreadLocal, "preprocessor", None)
    if instance is None:
        instance = ImagePreprocessor.FromConfigFile()
        _workerThreadLocal.preprocessor = instance
    return instance


def GetWorkerFeatureExtractor() -> UnifiedFeatureExtractor:
    """Aktif worker iş parçacığı için önbellekli UnifiedFeatureExtractor örneğini döndürür."""
    instance = getattr(_workerThreadLocal, "featureExtractor", None)
    if instance is None:
        instance = UnifiedFeatureExtractor()
        _workerThreadLocal.featureExtractor = instance
    return instance


def GetWorkerMatchingEngine(
    databaseManager: DatabaseManager = _defaultDatabaseManager,
) -> MatchingEngine:
    """Aktif worker iş parçacığı için önbellekli MatchingEngine örneğini döndürür."""
    if databaseManager is _defaultDatabaseManager:
        instance = getattr(_workerThreadLocal, "matchingEngine", None)
        if instance is None:
            instance = MatchingEngine(databaseManager=databaseManager)
            _workerThreadLocal.matchingEngine = instance
        return instance
    return MatchingEngine(databaseManager=databaseManager)


def GetWorkerEnrollmentManager() -> EnrollmentManager:
    """Aktif worker iş parçacığı için önbellekli EnrollmentManager örneğini döndürür."""
    instance = getattr(_workerThreadLocal, "enrollmentManager", None)
    if instance is None:
        instance = EnrollmentManager(
            databaseManager=_defaultDatabaseManager,
            qualityGate=GetWorkerQualityGate(),
            segmenterRouter=GetWorkerSegmentationRouter(),
            preprocessor=GetWorkerPreprocessor(),
            featureExtractor=GetWorkerFeatureExtractor(),
        )
        _workerThreadLocal.enrollmentManager = instance
    return instance
