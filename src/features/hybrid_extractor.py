"""ZooID (MABIS) - Klasik Hibrit Oznitelik Cikarici ve Sikistirma Yardimcilari.

Varyant A: Saf klasik bilgisayarli goru (ORB+RANSAC + SIFT_ROI+RANSAC + SIFT_FULL+RANSAC).
Derin ogrenme kütüphanesi kullanmaz; SIFT tanimlayicilari SQLite boyutunu dusurmek icin
kayipsiz uint8 + zlib biciminde paketlenir.
"""

import struct
from typing import Dict, Final, Tuple
import zlib
import cv2
import numpy as np

from src.features.feature_extractor import UnifiedFeatureExtractor
from src.preprocessing.preprocessor import ImagePreprocessor
from src.utils.config import (
    METHOD_ORB,
    METHOD_SIFT,
    ROI_TARGET_HEIGHT,
    ROI_TARGET_WIDTH,
)

HYBRID_KEY_ORB_ROI: Final[str] = "orb_roi"
HYBRID_KEY_SIFT_ROI: Final[str] = "sift_roi"
HYBRID_KEY_SIFT_FULL: Final[str] = "sift_full"
SIFT_PACKED_WIDTH: Final[int] = 130
ZLIB_COMPRESSION_LEVEL: Final[int] = 4


def PackCompactSift(packedSift: np.ndarray) -> Tuple[bytes, str, str]:
    """(N, 130) float32 SIFT matrisini kompakt zlib blob'a donusturur (coords f32 + desc u8)."""
    if packedSift is None or packedSift.size == 0 or packedSift.ndim != 2:
        emptyBytes = zlib.compress(b"", level=ZLIB_COMPRESSION_LEVEL)
        return emptyBytes, "[0, 130]", "sift_u8_zlib"
    if packedSift.shape[1] != SIFT_PACKED_WIDTH:
        rawBytes = zlib.compress(packedSift.astype(np.float32).tobytes(), level=ZLIB_COMPRESSION_LEVEL)
        return rawBytes, f"[{packedSift.shape[0]}, {packedSift.shape[1]}]", "float32_zlib"

    rowCount = int(packedSift.shape[0])
    coordsBytes = np.ascontiguousarray(packedSift[:, :2], dtype=np.float32).tobytes()
    descBytes = np.ascontiguousarray(
        np.clip(np.rint(packedSift[:, 2:]), 0, 255),
        dtype=np.uint8,
    ).tobytes()
    header = struct.pack("<I", rowCount)
    compressed = zlib.compress(header + coordsBytes + descBytes, level=ZLIB_COMPRESSION_LEVEL)
    return compressed, f"[{rowCount}, {SIFT_PACKED_WIDTH}]", "sift_u8_zlib"


def UnpackCompactSift(rawBytes: bytes, shapeList: list[int], dtypeTag: str) -> np.ndarray:
    """Paketlenmis SIFT blob'unu (N, 130) float32 matrisine geri cozer."""
    if not rawBytes:
        return np.zeros((1, SIFT_PACKED_WIDTH), dtype=np.float32)

    if dtypeTag == "sift_u8_zlib":
        payload = zlib.decompress(rawBytes)
        if len(payload) < 4:
            return np.zeros((1, SIFT_PACKED_WIDTH), dtype=np.float32)
        (rowCount,) = struct.unpack("<I", payload[:4])
        if rowCount <= 0:
            return np.zeros((1, SIFT_PACKED_WIDTH), dtype=np.float32)
        coordsEnd = 4 + (rowCount * 2 * 4)
        coordsArr = np.frombuffer(payload[4:coordsEnd], dtype=np.float32).reshape(rowCount, 2)
        descArr = np.frombuffer(payload[coordsEnd:], dtype=np.uint8).reshape(rowCount, 128)
        return np.hstack([coordsArr, descArr.astype(np.float32)]).astype(np.float32)

    if dtypeTag == "float32_zlib":
        payload = zlib.decompress(rawBytes)
        return np.frombuffer(payload, dtype=np.float32).reshape(tuple(shapeList))

    return np.frombuffer(rawBytes, dtype=np.dtype(dtypeTag)).reshape(tuple(shapeList))


def ExtractHybridFeatureBundle(
    originalBgrImage: np.ndarray,
    preprocessedRoi: np.ndarray,
    preprocessor: ImagePreprocessor,
    featureExtractor: UnifiedFeatureExtractor,
) -> Dict[str, np.ndarray]:
    """Hibrit klasik eslestirici icin ORB_ROI, SIFT_ROI ve SIFT_FULL tanimlayicilarini cikarir."""
    orbRoi = featureExtractor.ExtractFeatures(preprocessedRoi, method=METHOD_ORB)
    siftRoi = featureExtractor.ExtractFeatures(preprocessedRoi, method=METHOD_SIFT)

    fullResized = cv2.resize(
        originalBgrImage,
        (ROI_TARGET_WIDTH, ROI_TARGET_HEIGHT),
        interpolation=cv2.INTER_AREA,
    )
    preprocessedFull = preprocessor.ProcessImage(fullResized)
    siftFull = featureExtractor.ExtractFeatures(preprocessedFull, method=METHOD_SIFT)

    return {
        HYBRID_KEY_ORB_ROI: orbRoi,
        HYBRID_KEY_SIFT_ROI: siftRoi,
        HYBRID_KEY_SIFT_FULL: siftFull,
    }
