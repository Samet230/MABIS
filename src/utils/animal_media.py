"""ZooID (MABIS) - Hayvan Pasaport Fotoğrafı Saklama Yardımcıları.

Kayıtlı hayvanların en fazla 3 pasaport/kimlik fotoğrafını güvenli biçimde
'data/uploads/animals/<safe_key>/photo_{0,1,2}.jpg' altında saklar ve
path-traversal korumalı dosya erişim yolu çözümler.
"""

import hashlib
from pathlib import Path
import re
from typing import List, Optional
import cv2
import numpy as np

from src.utils.logger import GetLogger

loggerInstance = GetLogger("AnimalMedia")

ANIMAL_PHOTOS_ROOT_DIR = Path("data/uploads/animals")
MAX_ANIMAL_PASSPORT_PHOTOS = 3
MAX_ANIMAL_PHOTO_WIDTH = 1280
MAX_ANIMAL_PHOTO_BYTES = 5 * 1024 * 1024
ANIMAL_PHOTO_JPEG_QUALITY = 86
ANIMAL_PHOTO_FILENAME_PATTERN = re.compile(r"^photo_[0-2]\.jpg$")
_SAFE_KEY_ALLOWED_PATTERN = re.compile(r"[^A-Za-z0-9_-]+")
_HASH_SUFFIX_PATTERN = re.compile(r"^[A-Za-z0-9_-]+$")


def SanitizeAnimalStorageKey(animalId: str) -> str:
    """Hayvan kimliğini disk yolu için güvenli ve çakışmasız klasör adına dönüştürür."""
    cleanId = (animalId or "").strip()
    if not cleanId:
        raise ValueError("Hayvan kimliği boş olamaz.")

    if _HASH_SUFFIX_PATTERN.match(cleanId) and ".." not in cleanId:
        return cleanId[:96]

    sanitizedBase = _SAFE_KEY_ALLOWED_PATTERN.sub("_", cleanId).strip("_") or "animal"
    shortHash = hashlib.sha1(cleanId.encode("utf-8")).hexdigest()[:8]
    return f"{sanitizedBase[:72]}_{shortHash}"


def DecodeAndResizeAnimalPhoto(rawBytes: bytes) -> Optional[np.ndarray]:
    """Ham görüntü baytlarını OpenCV ile doğrular ve azami genişliğe yeniden boyutlandırır."""
    if not rawBytes or len(rawBytes) > MAX_ANIMAL_PHOTO_BYTES:
        return None
    try:
        imageBuffer = np.frombuffer(rawBytes, dtype=np.uint8)
        decodedImage = cv2.imdecode(imageBuffer, cv2.IMREAD_COLOR)
        if decodedImage is None or decodedImage.size == 0:
            return None
        return ResizeAnimalPhoto(decodedImage)
    except Exception as decodeError:
        loggerInstance.warning(f"Hayvan fotoğrafı çözümlenemedi: {decodeError}")
        return None


def ResizeAnimalPhoto(imageMatrix: np.ndarray) -> np.ndarray:
    """Görüntü genişliği sınırı aşıyorsa en-boy oranını koruyarak küçültür."""
    heightPx, widthPx = imageMatrix.shape[:2]
    if widthPx <= MAX_ANIMAL_PHOTO_WIDTH:
        return imageMatrix
    scaleRatio = MAX_ANIMAL_PHOTO_WIDTH / float(widthPx)
    newHeightPx = max(1, int(heightPx * scaleRatio))
    return cv2.resize(
        imageMatrix,
        (MAX_ANIMAL_PHOTO_WIDTH, newHeightPx),
        interpolation=cv2.INTER_AREA,
    )


def ListExistingAnimalPhotoUrls(animalId: str) -> List[str]:
    """Belirtilen hayvan için diskte mevcut pasaport fotoğraf URL listesini döner."""
    try:
        storageKey = SanitizeAnimalStorageKey(animalId)
    except ValueError:
        return []
    animalDir = (ANIMAL_PHOTOS_ROOT_DIR / storageKey).resolve()
    rootDir = ANIMAL_PHOTOS_ROOT_DIR.resolve()
    if rootDir not in animalDir.parents or not animalDir.is_dir():
        return []

    foundUrls: List[str] = []
    for photoIndex in range(MAX_ANIMAL_PASSPORT_PHOTOS):
        fileName = f"photo_{photoIndex}.jpg"
        candidatePath = (animalDir / fileName).resolve()
        if animalDir in candidatePath.parents and candidatePath.is_file():
            foundUrls.append(f"/animals/{storageKey}/photos/{fileName}")
    return foundUrls


def SaveAnimalPassportPhotos(
    animalId: str,
    decodedImages: List[np.ndarray],
    overwriteExisting: bool = False,
) -> List[str]:
    """Doğrulanmış en fazla 3 pasaport fotoğrafını JPEG olarak diske kaydeder."""
    storageKey = SanitizeAnimalStorageKey(animalId)
    rootDir = ANIMAL_PHOTOS_ROOT_DIR.resolve()
    animalDir = (rootDir / storageKey).resolve()
    if rootDir not in animalDir.parents:
        raise ValueError("Geçersiz hayvan kayıt yolu.")

    animalDir.mkdir(parents=True, exist_ok=True)
    if overwriteExisting:
        for photoIndex in range(MAX_ANIMAL_PASSPORT_PHOTOS):
            oldPath = animalDir / f"photo_{photoIndex}.jpg"
            if oldPath.is_file():
                try:
                    oldPath.unlink()
                except OSError as removeError:
                    loggerInstance.warning(f"Eski hayvan fotoğrafı silinemedi ({oldPath}): {removeError}")

    savedUrls: List[str] = []
    for photoIndex, imageMatrix in enumerate(decodedImages[:MAX_ANIMAL_PASSPORT_PHOTOS]):
        if imageMatrix is None or imageMatrix.size == 0:
            continue
        resizedImage = ResizeAnimalPhoto(imageMatrix)
        fileName = f"photo_{photoIndex}.jpg"
        targetPath = (animalDir / fileName).resolve()
        if animalDir not in targetPath.parents:
            continue
        try:
            writeSuccess = cv2.imwrite(
                str(targetPath),
                resizedImage,
                [cv2.IMWRITE_JPEG_QUALITY, ANIMAL_PHOTO_JPEG_QUALITY],
            )
            if writeSuccess and targetPath.is_file():
                savedUrls.append(f"/animals/{storageKey}/photos/{fileName}")
        except Exception as writeError:
            loggerInstance.warning(f"Hayvan fotoğrafı kaydedilemedi ({targetPath}): {writeError}")

    return ListExistingAnimalPhotoUrls(animalId) if not overwriteExisting else savedUrls


def ResolveAnimalPhotoPath(animalId: str, filename: str) -> Optional[Path]:
    """Path-traversal korumalı biçimde hayvan pasaport fotoğrafının dosya yolunu döner."""
    cleanName = (filename or "").strip()
    if not ANIMAL_PHOTO_FILENAME_PATTERN.match(cleanName):
        return None
    try:
        storageKey = SanitizeAnimalStorageKey(animalId)
    except ValueError:
        return None

    rootDir = ANIMAL_PHOTOS_ROOT_DIR.resolve()
    resolvedPath = (rootDir / storageKey / cleanName).resolve()
    if rootDir not in resolvedPath.parents or not resolvedPath.is_file():
        return None
    return resolvedPath
