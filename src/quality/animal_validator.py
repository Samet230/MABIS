"""ZooID (MABIS) - Hayvan Varlığı ve Biyometrik Doku Doğrulayıcı (Animal Biometric Validator).

FR-01, FR-08 ve AGENTS.md gereksinimlerine uygun olarak;
rastgele nesnelerin (masa, duvar, klavye, insan yüzü, ekran, fatura vb.)
hayvan burun deseni sanılmasını önleyen klasik görüntü işleme tabanlı doğrulayıcı.
"""

from typing import Final, Optional, Tuple
import cv2
import numpy as np

from src.utils.logger import GetLogger

loggerInstance = GetLogger("AnimalBiometricValidator")

MAX_SCALED_DIMENSION: Final[int] = 800
MIN_EDGE_DENSITY_THRESHOLD: Final[float] = 0.0030
MIN_OTSU_DARK_RATIO: Final[float] = 0.02
MAX_OTSU_DARK_RATIO: Final[float] = 0.98
MIN_LOCAL_BLOCK_STD: Final[float] = 2.4
BLOCK_SIZE_PX: Final[int] = 16
MAX_NEON_SATURATION_VALUE: Final[int] = 215
MAX_NEON_PIXEL_RATIO: Final[float] = 0.35


class AnimalBiometricValidator:
    """Görüntünün gerçek bir hayvan burun deseni veya yüzü içerip içermediğini denetler."""

    def __init__(self) -> None:
        """Haar kaskadlarını ve doğrulama parametrelerini başlatır."""
        self.catCascade: Optional[cv2.CascadeClassifier] = None
        try:
            if hasattr(cv2, "data") and hasattr(cv2.data, "haarcascades"):
                catCascadePath = cv2.data.haarcascades + "haarcascade_frontalcatface.xml"
                cascadeObj = cv2.CascadeClassifier(catCascadePath)
                if not cascadeObj.empty():
                    self.catCascade = cascadeObj
        except Exception as cascadeError:
            loggerInstance.debug(f"Kedi kaskadı yüklenemedi: {cascadeError}")

    def ValidateAnimalPresence(
        self,
        imageMatrix: np.ndarray,
        speciesName: str = "cattle"
    ) -> Tuple[bool, Optional[str]]:
        """Görüntüde hedeflenen türe ait biyometrik desen olup olmadığını denetler.

        Args:
            imageMatrix: BGR veya Gri seviye görüntü matrisi.
            speciesName: Hedef hayvan türü ('cattle', 'dog', 'cat').

        Returns:
            Tuple[bool, Optional[str]]: (gecerliMi, retNedeni).
        """
        if imageMatrix is None or imageMatrix.size == 0:
            return False, "Görüntü boş veya geçersiz."

        imageHeight, imageWidth = imageMatrix.shape[:2]
        if imageHeight < 100 or imageWidth < 100:
            return False, "Görüntü çözünürlüğü biyometrik analiz için yetersiz."

        # 1. Ölçekleme (Yüksek çözünürlüklerde normalize edge density için)
        scaleFactor = 1.0
        maxDim = max(imageHeight, imageWidth)
        if maxDim > MAX_SCALED_DIMENSION:
            scaleFactor = float(MAX_SCALED_DIMENSION) / float(maxDim)
            scaledWidth = int(imageWidth * scaleFactor)
            scaledHeight = int(imageHeight * scaleFactor)
            workingImage = cv2.resize(imageMatrix, (scaledWidth, scaledHeight), interpolation=cv2.INTER_AREA)
        else:
            workingImage = imageMatrix

        if workingImage.ndim == 3:
            grayImage = cv2.cvtColor(workingImage, cv2.COLOR_BGR2GRAY)
        else:
            grayImage = workingImage

        normalizedSpecies = speciesName.strip().lower()

        # 2. Kedi Yüzü Özel Doğrulaması (Haar Cascade)
        if normalizedSpecies == "cat" and self.catCascade is not None:
            detectedCatFaces = self.catCascade.detectMultiScale(
                grayImage,
                scaleFactor=1.1,
                minNeighbors=2,
                minSize=(40, 40)
            )
            if len(detectedCatFaces) > 0:
                return True, None

        # 3. Kenar Dağılımı ve Yoğunluğu (Canny)
        # Düz duvarlar, masalar, kağıtlar, tekdüze ekranlar kenar içermez
        cannyEdges = cv2.Canny(grayImage, 40, 140)
        calculatedEdgeDensity = float(np.mean(cannyEdges > 0))
        if calculatedEdgeDensity < MIN_EDGE_DENSITY_THRESHOLD:
            return (
                False,
                "Biyometrik desen tespit edilemedi: Görüntüde organik burun veya yüz dokusu bulunmuyor (Düz yüzey veya cansız nesne)."
            )

        # 4. Otsu Eşikleme İki-Kutuplu Denge (Bi-Level Structure)
        # Burun deseni oluklar (koyu) ve papilla sırtları (aydınlık) arasında dengeli dağılır
        # Saf metin, boş sayfa, ışık yansıması veya tekdüze karanlık bu dengeyi bozar
        gaussianBlurred = cv2.GaussianBlur(grayImage, (7, 7), 0)
        _, binaryOtsu = cv2.threshold(
            gaussianBlurred,
            0,
            255,
            cv2.THRESH_BINARY_INV + cv2.THRESH_OTSU
        )
        darkPixelRatio = float(np.mean(binaryOtsu > 0))
        if darkPixelRatio < MIN_OTSU_DARK_RATIO or darkPixelRatio > MAX_OTSU_DARK_RATIO:
            return (
                False,
                "Geçersiz desen kontrastı: Burun gözenek ve sırt yapısı tespit edilemedi (Aşırı tekdüze ton veya arka plan)."
            )

        # 5. Blok Bazlı Yerel Doku Varyansı (Organik Papilla Detayı)
        # Sentetik çizgiler veya pürüzsüz boyalı yüzeyler blok varyans testinden elenir
        hGray, wGray = grayImage.shape[:2]
        numBlocksY = hGray // BLOCK_SIZE_PX
        numBlocksX = wGray // BLOCK_SIZE_PX
        if numBlocksY > 2 and numBlocksX > 2:
            reshapedGrid = grayImage[
                :numBlocksY * BLOCK_SIZE_PX,
                :numBlocksX * BLOCK_SIZE_PX
            ].reshape(numBlocksY, BLOCK_SIZE_PX, numBlocksX, BLOCK_SIZE_PX)
            blockVariances = reshapedGrid.std(axis=(1, 3))
            meanBlockStd = float(np.mean(blockVariances))
            if meanBlockStd < MIN_LOCAL_BLOCK_STD:
                return (
                    False,
                    "Yetersiz yüzey detayları: Burun deseni papilla ve sırt mikro dokusu bulunamadı."
                )

        # 6. Doğal Olmayan Sentetik/Neon Renk Filtresi (Ekranlar ve Floresan Yüzeyler)
        if workingImage.ndim == 3 and workingImage.shape[2] == 3:
            hsvImage = cv2.cvtColor(workingImage, cv2.COLOR_BGR2HSV)
            saturationChannel = hsvImage[:, :, 1]
            neonRatio = float(np.mean(saturationChannel > MAX_NEON_SATURATION_VALUE))
            if neonRatio > MAX_NEON_PIXEL_RATIO:
                return (
                    False,
                    "Doğal olmayan neon renk doygunluğu: Ekran veya sentetik ışık yansıması tespit edildi."
                )

        return True, None
