from pathlib import Path
from typing import Final, Optional, Tuple
import cv2
import numpy as np

from src.utils.config import ROI_TARGET_HEIGHT, ROI_TARGET_WIDTH
from src.utils.logger import GetLogger

loggerInstance = GetLogger("CatSegmenter")

CASCADE_PATH_DEFAULT: Final[Path] = (
    Path(__file__).resolve().parent / "cascades" / "haarcascade_frontalcatface.xml"
)
DEFAULT_CAT_FACE_SCALE_FACTOR: Final[float] = 1.08
DEFAULT_CAT_FACE_MIN_NEIGHBORS: Final[int] = 4
DEFAULT_FACE_EXPANSION_RATIO: Final[float] = 1.15
DEFAULT_TILT_ANGLES_DEG: Final[Tuple[int, ...]] = (0, -12, 12)


class CatFaceSegmenter:
    """Kedi yüz ve kafa bölgesini çift Haar cascade, CLAHE ve açı toleransıyla segmente eder."""

    def __init__(
        self,
        targetWidth: int = ROI_TARGET_WIDTH,
        targetHeight: int = ROI_TARGET_HEIGHT,
        cascadeFilePath: Path = CASCADE_PATH_DEFAULT,
    ) -> None:
        """Kedi yüz segmentasyon modülünü başlatır."""
        self.targetWidth = targetWidth
        self.targetHeight = targetHeight
        self.cascadeClassifier: Optional[cv2.CascadeClassifier] = None
        self.extendedCascadeClassifier: Optional[cv2.CascadeClassifier] = None

        resolvedCascade = Path(cascadeFilePath).resolve()
        if hasattr(cv2, "CascadeClassifier") and resolvedCascade.is_file():
            try:
                self.cascadeClassifier = cv2.CascadeClassifier(str(resolvedCascade))
                if self.cascadeClassifier.empty():
                    loggerInstance.warning(f"Haar cascade dosyası yüklenemedi: {resolvedCascade}")
                    self.cascadeClassifier = None
            except Exception as cascadeException:
                loggerInstance.warning(f"Cascade başlatma hatası: {cascadeException}")
                self.cascadeClassifier = None
        else:
            loggerInstance.warning(
                f"Kedi yüz cascade kullanılamıyor (Dosya: {resolvedCascade.is_file()}, Destek: {hasattr(cv2, 'CascadeClassifier')})"
            )

        if hasattr(cv2, "data") and hasattr(cv2.data, "haarcascades"):
            extPath = Path(cv2.data.haarcascades) / "haarcascade_frontalcatface_extended.xml"
            if extPath.is_file():
                try:
                    extLoaded = cv2.CascadeClassifier(str(extPath))
                    if not extLoaded.empty():
                        self.extendedCascadeClassifier = extLoaded
                except Exception as extException:
                    loggerInstance.debug(f"Genişletilmiş kedi kaskadı yüklenemedi: {extException}")

    def CropSquareRegion(
        self,
        inputImage: np.ndarray,
        centerCoordinateX: int,
        centerCoordinateY: int,
        squareSideLength: int,
    ) -> np.ndarray:
        """Belirtilen merkez etrafında kare bir bölgeyi sınır aşımı olmadan kırpar ve normalize eder."""
        imageHeight = inputImage.shape[0]
        imageWidth = inputImage.shape[1]

        halfSide = squareSideLength // 2
        boxLeft = max(0, centerCoordinateX - halfSide)
        boxTop = max(0, centerCoordinateY - halfSide)
        boxRight = min(imageWidth, boxLeft + squareSideLength)
        boxBottom = min(imageHeight, boxTop + squareSideLength)

        if (boxRight - boxLeft) < squareSideLength:
            boxLeft = max(0, boxRight - squareSideLength)
        if (boxBottom - boxTop) < squareSideLength:
            boxTop = max(0, boxBottom - squareSideLength)

        croppedRegion = inputImage[boxTop:boxBottom, boxLeft:boxRight]
        resizedRoi = cv2.resize(
            croppedRegion,
            (self.targetWidth, self.targetHeight),
            interpolation=cv2.INTER_AREA if (boxRight - boxLeft) > self.targetWidth else cv2.INTER_CUBIC,
        )
        return resizedRoi

    def FallbackCenterCrop(self, inputImage: np.ndarray) -> np.ndarray:
        """Yüz tespit edilemediğinde görüntünün merkez üst bölgesinden kare bir ROI çıkarır."""
        imageHeight = inputImage.shape[0]
        imageWidth = inputImage.shape[1]

        centerCoordinateX = imageWidth // 2
        centerCoordinateY = int(imageHeight * 0.48)
        squareSideLength = int(min(imageWidth, imageHeight) * 0.70)

        return self.CropSquareRegion(
            inputImage,
            centerCoordinateX,
            centerCoordinateY,
            squareSideLength,
        )

    def SegmentFaceWithStatus(
        self, inputImage: np.ndarray
    ) -> Tuple[np.ndarray, bool, Optional[str]]:
        """Kedi görüntüsünden yüz/kafa bölgesini tespit edip başarı durumunu ve $300 \times 300$ ROI döndürür.

        Args:
            inputImage: Ham veya ön işlenmiş kedi görüntüsü.

        Returns:
            Tuple[np.ndarray, bool, Optional[str]]: (roiMatrisi, basariliMi, hataNedeni).
        """
        if inputImage is None or inputImage.size == 0:
            raise ValueError("Girdi görüntüsü boş veya geçersiz.")

        try:
            if len(inputImage.shape) == 3:
                grayImage = cv2.cvtColor(inputImage, cv2.COLOR_BGR2GRAY)
            else:
                grayImage = inputImage

            imageHeight = grayImage.shape[0]
            imageWidth = grayImage.shape[1]

            # 1. Çift Haar Cascade + CLAHE + hafif baş eğimi (-12, 0, +12) ile yüz tespiti dene
            activeCascades = [
                cascadeObj
                for cascadeObj in (self.cascadeClassifier, self.extendedCascadeClassifier)
                if cascadeObj is not None
            ]
            if activeCascades:
                maxWorkingSide = 640
                scaleRatio = 1.0
                if max(imageWidth, imageHeight) > maxWorkingSide:
                    scaleRatio = float(maxWorkingSide) / float(max(imageWidth, imageHeight))
                    workGray = cv2.resize(
                        grayImage,
                        (int(imageWidth * scaleRatio), int(imageHeight * scaleRatio)),
                        interpolation=cv2.INTER_AREA,
                    )
                else:
                    workGray = grayImage

                workH, workW = workGray.shape[:2]
                claheGray = cv2.createCLAHE(clipLimit=2.0, tileGridSize=(8, 8)).apply(workGray)
                minSizeDim = max(40, int(min(workW, workH) * 0.14))

                bestCandidateBox: Optional[Tuple[int, int, int, int]] = None
                bestArea = 0
                for sourceVariant in (claheGray, workGray):
                    for angleDeg in DEFAULT_TILT_ANGLES_DEG:
                        if angleDeg == 0:
                            rotatedGray = sourceVariant
                        else:
                            rotMatrix = cv2.getRotationMatrix2D((workW / 2.0, workH / 2.0), float(angleDeg), 1.0)
                            rotatedGray = cv2.warpAffine(
                                sourceVariant,
                                rotMatrix,
                                (workW, workH),
                                borderMode=cv2.BORDER_REPLICATE,
                            )
                        for cascadeObj in activeCascades:
                            detectedFaces = cascadeObj.detectMultiScale(
                                rotatedGray,
                                scaleFactor=DEFAULT_CAT_FACE_SCALE_FACTOR,
                                minNeighbors=DEFAULT_CAT_FACE_MIN_NEIGHBORS,
                                minSize=(minSizeDim, minSizeDim),
                            )
                            if len(detectedFaces) > 0:
                                topFace = max(detectedFaces, key=lambda rect: rect[2] * rect[3])
                                faceArea = int(topFace[2] * topFace[3])
                                if faceArea > bestArea:
                                    bestArea = faceArea
                                    bestCandidateBox = (
                                        int(topFace[0] / scaleRatio),
                                        int(topFace[1] / scaleRatio),
                                        int(topFace[2] / scaleRatio),
                                        int(topFace[3] / scaleRatio),
                                    )
                    if bestCandidateBox is not None:
                        break

                if bestCandidateBox is not None:
                    faceX, faceY, faceWidth, faceHeight = bestCandidateBox
                    centerCoordinateX = faceX + faceWidth // 2
                    centerCoordinateY = faceY + faceHeight // 2
                    squareSideLength = int(
                        max(faceWidth, faceHeight) * DEFAULT_FACE_EXPANSION_RATIO
                    )
                    roi = self.CropSquareRegion(
                        grayImage,
                        centerCoordinateX,
                        centerCoordinateY,
                        squareSideLength,
                    )
                    return roi, True, None

            loggerInstance.debug("Kedi yüz cascade tespiti boş döndü; merkez kırpma uygulanıyor.")
            return self.FallbackCenterCrop(grayImage), False, "Kedi yüzü tespit edilemedi."

        except Exception as segmentationException:
            loggerInstance.error(f"Kedi yüz segmentasyon hatası: {segmentationException}")
            if len(inputImage.shape) == 3:
                grayFallback = cv2.cvtColor(inputImage, cv2.COLOR_BGR2GRAY)
            else:
                grayFallback = inputImage
            return self.FallbackCenterCrop(grayFallback), False, str(segmentationException)

    def SegmentFace(self, inputImage: np.ndarray) -> np.ndarray:
        """Kedi görüntüsünden yüz/kafa bölgesini tespit edip $300 \times 300$ ROI döndürür."""
        roi, _, _ = self.SegmentFaceWithStatus(inputImage)
        return roi
