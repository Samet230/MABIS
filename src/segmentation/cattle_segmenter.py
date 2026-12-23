"""ZooID (MABIS) - Sığır Burun Bölgesi Segmentasyon Modülü (Cattle Muzzle Segmenter).

D1 (zaten kırpılmış burun) ve D2 (Pakistan tam yüz) fotoğraflarından burun desenini (ROI)
eşikleme, morfolojik işlemler ve anatomik kontur analiziyle izole eder.
Başarı/başarısızlık durumunu ve elenme nedenlerini izler.
"""

from typing import Final, Optional, Tuple
import cv2
import numpy as np

from src.utils.config import ROI_TARGET_HEIGHT, ROI_TARGET_WIDTH
from src.utils.logger import GetLogger

loggerInstance = GetLogger("CattleSegmenter")

# Sabitler (Magic Numbers Engellendi)
DEFAULT_MIN_CONTOUR_AREA: Final[float] = 400.0
DEFAULT_MORPHOLOGY_KERNEL_SIZE: Final[int] = 5
DEFAULT_CENTER_CROP_RATIO: Final[float] = 0.65

# D2 Tam Yüz İçin Arama Pencereleri (Anatomik Sığır Oranları)
FULL_FACE_ASPECT_RATIO_THRESHOLD: Final[float] = 1.25
FULL_FACE_Y_MIN_RATIO: Final[float] = 0.35
FULL_FACE_Y_MAX_RATIO: Final[float] = 0.88
FULL_FACE_X_MIN_RATIO: Final[float] = 0.15
FULL_FACE_X_MAX_RATIO: Final[float] = 0.85


class CattleMuzzleSegmenter:
    """Sığır ve manda burun desenini eşikleme ve morfolojik analizle segmente eden sınıf."""

    def __init__(
        self,
        targetWidth: int = ROI_TARGET_WIDTH,
        targetHeight: int = ROI_TARGET_HEIGHT,
        minContourArea: float = DEFAULT_MIN_CONTOUR_AREA,
    ) -> None:
        """Sığır segmentasyon nesnesini başlatır.

        Args:
            targetWidth: Çıktı ROI hedef genişliği (300).
            targetHeight: Çıktı ROI hedef yüksekliği (300).
            minContourArea: Dikkate alınacak minimum kontur alanı.
        """
        self.targetWidth = targetWidth
        self.targetHeight = targetHeight
        self.minContourArea = minContourArea
        self.morphologyKernel = cv2.getStructuringElement(
            cv2.MORPH_RECT,
            (DEFAULT_MORPHOLOGY_KERNEL_SIZE, DEFAULT_MORPHOLOGY_KERNEL_SIZE),
        )

    def CropSquareRegion(
        self,
        inputImage: np.ndarray,
        centerCoordinateX: int,
        centerCoordinateY: int,
        squareSideLength: int,
    ) -> np.ndarray:
        """Belirtilen merkez etrafında kare bir bölgeyi sınır aşımı olmadan kırpar ve normalize eder.

        Args:
            inputImage: Kaynak görüntü matrisi.
            centerCoordinateX: Merkez X koordinatı.
            centerCoordinateY: Merkez Y koordinatı.
            squareSideLength: Kırpılacak karenin kenar uzunluğu.

        Returns:
            np.ndarray: Hedef boyutta (targetWidth x targetHeight) kare ROI.
        """
        imageHeight, imageWidth = inputImage.shape[:2]

        halfSide = squareSideLength // 2
        boxLeft = max(0, centerCoordinateX - halfSide)
        boxTop = max(0, centerCoordinateY - halfSide)
        boxRight = min(imageWidth, boxLeft + squareSideLength)
        boxBottom = min(imageHeight, boxTop + squareSideLength)

        # Genişlik veya yükseklik sınır dışına taştıysa başlangıç noktasını ayarla
        if (boxRight - boxLeft) < squareSideLength:
            boxLeft = max(0, boxRight - squareSideLength)
        if (boxBottom - boxTop) < squareSideLength:
            boxTop = max(0, boxBottom - squareSideLength)

        croppedRegion = inputImage[boxTop:boxBottom, boxLeft:boxRight]
        interpolationMethod = (
            cv2.INTER_AREA
            if (boxRight - boxLeft) > self.targetWidth
            else cv2.INTER_CUBIC
        )
        resizedRoi = cv2.resize(
            croppedRegion,
            (self.targetWidth, self.targetHeight),
            interpolation=interpolationMethod,
        )
        return resizedRoi

    def FallbackCenterCrop(self, inputImage: np.ndarray) -> np.ndarray:
        """Kontur tespit edilemediğinde görüntünün merkezinden kare bir ROI çıkarır.

        Args:
            inputImage: Kaynak görüntü matrisi.

        Returns:
            np.ndarray: Merkez kare ROI.
        """
        imageHeight, imageWidth = inputImage.shape[:2]
        centerCoordinateX = imageWidth // 2
        centerCoordinateY = imageHeight // 2
        squareSideLength = int(
            min(imageWidth, imageHeight) * DEFAULT_CENTER_CROP_RATIO
        )

        return self.CropSquareRegion(
            inputImage,
            centerCoordinateX,
            centerCoordinateY,
            squareSideLength,
        )

    def SegmentMuzzleWithDetails(
        self, inputImage: np.ndarray
    ) -> Tuple[np.ndarray, bool, Optional[str], Optional[Tuple[int, int, int, int]]]:
        """Görüntüden burun desenini çıkarır, başarı durumunu ve tespit edilen kutuyu bildirir.

        Args:
            inputImage: BGR veya Gri seviye matris.

        Returns:
            Tuple[np.ndarray, bool, Optional[str], Optional[Tuple[int, int, int, int]]]:
                (roiMatrisi, basariliMi, hataNedeni, (boxLeft, boxTop, boxWidth, boxHeight)).
        """
        if inputImage is None or inputImage.size == 0:
            raise ValueError("Girdi görüntüsü boş veya geçersiz.")

        try:
            if len(inputImage.shape) == 3:
                grayImage = cv2.cvtColor(inputImage, cv2.COLOR_BGR2GRAY)
            else:
                grayImage = inputImage

            imageHeight, imageWidth = grayImage.shape[:2]

            # Tam yüz (D2) mü yoksa yakın çekim kırpılmış burun (D1) mi tespiti
            isPortraitFullFace = (
                (imageHeight / max(1, imageWidth)) > FULL_FACE_ASPECT_RATIO_THRESHOLD
                or max(imageHeight, imageWidth) > 1200
            )

            # 1. Hızlı işlem için ölçekleme (büyük çözünürlüklerde performansı korur)
            scaleFactor = 1.0
            if max(imageHeight, imageWidth) > 800:
                scaleFactor = 800.0 / float(max(imageHeight, imageWidth))
                scaledWidth = int(imageWidth * scaleFactor)
                scaledHeight = int(imageHeight * scaleFactor)
                workingGray = cv2.resize(
                    grayImage, (scaledWidth, scaledHeight), interpolation=cv2.INTER_AREA
                )
            else:
                workingGray = grayImage
                scaledWidth = imageWidth
                scaledHeight = imageHeight

            # 2. Arama Penceresi Belirleme
            if isPortraitFullFace:
                # D2: Burun tam yüzün alt-orta bölgesindedir
                ySearchMin = int(scaledHeight * FULL_FACE_Y_MIN_RATIO)
                ySearchMax = int(scaledHeight * FULL_FACE_Y_MAX_RATIO)
                xSearchMin = int(scaledWidth * FULL_FACE_X_MIN_RATIO)
                xSearchMax = int(scaledWidth * FULL_FACE_X_MAX_RATIO)
            else:
                # D1: Görüntü zaten burun desenidir; kenarlardan %8 pay bırak
                ySearchMin = int(scaledHeight * 0.08)
                ySearchMax = int(scaledHeight * 0.92)
                xSearchMin = int(scaledWidth * 0.08)
                xSearchMax = int(scaledWidth * 0.92)

            searchRoi = workingGray[ySearchMin:ySearchMax, xSearchMin:xSearchMax]

            # 3. Otsu Eşikleme ve Morfolojik Filtreleme
            _, binaryMask = cv2.threshold(
                searchRoi,
                0,
                255,
                cv2.THRESH_BINARY_INV + cv2.THRESH_OTSU,
            )

            cleanedBinary = cv2.morphologyEx(
                binaryMask, cv2.MORPH_CLOSE, self.morphologyKernel
            )
            cleanedBinary = cv2.morphologyEx(
                cleanedBinary, cv2.MORPH_OPEN, self.morphologyKernel
            )

            # 4. Kontur Analizi
            contours, _ = cv2.findContours(
                cleanedBinary, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE
            )

            bestContour = None
            maxArea = 0.0
            minAreaThreshold = self.minContourArea * (scaleFactor * scaleFactor)

            for candidate in contours:
                area = cv2.contourArea(candidate)
                if area < minAreaThreshold:
                    continue

                boundingBox = cv2.boundingRect(candidate)
                boxCandidateWidth = boundingBox[2]
                boxCandidateHeight = boundingBox[3]
                aspectRatio = boxCandidateWidth / max(1, boxCandidateHeight)

                # Burun deseni konturları genellikle basık elips şeklindedir
                if 0.6 <= aspectRatio <= 3.2 and area > maxArea:
                    maxArea = area
                    bestContour = candidate

            if bestContour is not None:
                contourX, contourY, contourWidth, contourHeight = cv2.boundingRect(bestContour)

                # Arama penceresinden orijinal koordinatlara geri dönüştür
                globalCenterX = int((xSearchMin + contourX + contourWidth // 2) / scaleFactor)
                globalCenterY = int((ySearchMin + contourY + contourHeight // 2) / scaleFactor)

                # Bounding box kenarını güvenli marjin ile genişlet
                scaledSideLength = int(max(contourWidth, contourHeight) * 1.3 / scaleFactor)
                minAllowedSide = int(min(imageWidth, imageHeight) * 0.35)
                maxAllowedSide = int(min(imageWidth, imageHeight) * 0.85)
                finalSideLength = min(maxAllowedSide, max(minAllowedSide, scaledSideLength))

                halfSide = finalSideLength // 2
                boxLeft = max(0, globalCenterX - halfSide)
                boxTop = max(0, globalCenterY - halfSide)
                boxRight = min(imageWidth, boxLeft + finalSideLength)
                boxBottom = min(imageHeight, boxTop + finalSideLength)
                if (boxRight - boxLeft) < finalSideLength:
                    boxLeft = max(0, boxRight - finalSideLength)
                if (boxBottom - boxTop) < finalSideLength:
                    boxTop = max(0, boxBottom - finalSideLength)

                detectedBoundingBox = (boxLeft, boxTop, boxRight - boxLeft, boxBottom - boxTop)
                croppedRoi = self.CropSquareRegion(
                    grayImage, globalCenterX, globalCenterY, finalSideLength
                )
                return croppedRoi, True, None, detectedBoundingBox

            # Kontur bulunamazsa fallback uygula ve durumu bildir
            failureExplanation = (
                "Belirgin burun konturu tespit edilemedi; merkez kırpma uygulandı."
            )
            loggerInstance.debug(failureExplanation)

            if isPortraitFullFace:
                fallbackCenterX = imageWidth // 2
                fallbackCenterY = int(imageHeight * 0.60)
                fallbackSide = int(min(imageWidth, imageHeight) * 0.50)
                halfSide = fallbackSide // 2
                boxLeft = max(0, fallbackCenterX - halfSide)
                boxTop = max(0, fallbackCenterY - halfSide)
                boxRight = min(imageWidth, boxLeft + fallbackSide)
                boxBottom = min(imageHeight, boxTop + fallbackSide)
                if (boxRight - boxLeft) < fallbackSide:
                    boxLeft = max(0, boxRight - fallbackSide)
                if (boxBottom - boxTop) < fallbackSide:
                    boxTop = max(0, boxBottom - fallbackSide)
                fallbackBox = (boxLeft, boxTop, boxRight - boxLeft, boxBottom - boxTop)
                fallbackRoi = self.CropSquareRegion(
                    grayImage, fallbackCenterX, fallbackCenterY, fallbackSide
                )
            else:
                fallbackCenterX = imageWidth // 2
                fallbackCenterY = imageHeight // 2
                fallbackSide = int(min(imageWidth, imageHeight) * DEFAULT_CENTER_CROP_RATIO)
                halfSide = fallbackSide // 2
                boxLeft = max(0, fallbackCenterX - halfSide)
                boxTop = max(0, fallbackCenterY - halfSide)
                boxRight = min(imageWidth, boxLeft + fallbackSide)
                boxBottom = min(imageHeight, boxTop + fallbackSide)
                fallbackBox = (boxLeft, boxTop, boxRight - boxLeft, boxBottom - boxTop)
                fallbackRoi = self.FallbackCenterCrop(grayImage)

            return fallbackRoi, False, failureExplanation, fallbackBox

        except Exception as errorDetails:
            loggerInstance.error(f"Sığır segmentasyon hatası: {errorDetails}")
            if len(inputImage.shape) == 3:
                grayFallback = cv2.cvtColor(inputImage, cv2.COLOR_BGR2GRAY)
            else:
                grayFallback = inputImage
            return self.FallbackCenterCrop(grayFallback), False, str(errorDetails), None

    def SegmentMuzzleWithStatus(
        self, inputImage: np.ndarray
    ) -> Tuple[np.ndarray, bool, Optional[str]]:
        """Görüntüden burun desenini çıkarır ve başarı durumunu bildirir.

        Args:
            inputImage: BGR veya Gri seviye matris.

        Returns:
            Tuple[np.ndarray, bool, Optional[str]]: (roiMatrisi, basariliMi, hataNedeni).
        """
        roiMatrix, isSuccess, failureReason, _ = self.SegmentMuzzleWithDetails(inputImage)
        return roiMatrix, isSuccess, failureReason

    def SegmentMuzzle(self, inputImage: np.ndarray) -> np.ndarray:
        """Standart sözleşme: (300, 300) ROI çıktısı döndürür."""
        roiResult, _, _ = self.SegmentMuzzleWithStatus(inputImage)
        return roiResult
