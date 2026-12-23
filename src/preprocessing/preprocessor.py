"""ZooID (MABIS) - Görüntü Ön İşleme Modülü (Preprocessor).

Bu modül klasik bilgisayarlı görü teknikleri (Islak burun parlaması bastırma,
Gri dönüşüm, CLAHE kontrast iyileştirme, Medyan filtre gürültü giderme ve
hedef boyut normalizasyonu) uygular.
Parametreler 'configs/preprocess.yaml' dosyasından yüklenir ve deterministiktir.
"""

from pathlib import Path
from typing import Any, Dict, Final, Optional, Tuple
import cv2
import numpy as np
import yaml

from src.utils.logger import GetLogger

loggerInstance = GetLogger("Preprocessor")

# Varsayılan Parametre Sabitleri (configs/preprocess.yaml ile senkron)
DEFAULT_CONFIG_PATH: Final[Path] = Path("configs/preprocess.yaml")
DEFAULT_CLAHE_CLIP_LIMIT: Final[float] = 2.0
DEFAULT_CLAHE_TILE_GRID: Final[Tuple[int, int]] = (8, 8)
DEFAULT_MEDIAN_KERNEL_SIZE: Final[int] = 3
DEFAULT_TARGET_WIDTH: Final[int] = 300
DEFAULT_TARGET_HEIGHT: Final[int] = 300

# Islak Burun Parlaması Bastırma (Specular Glare Suppression) Sabitleri
DEFAULT_GLARE_SUPPRESSION_ENABLED: Final[bool] = True
DEFAULT_GLARE_VALUE_THRESHOLD: Final[int] = 242
DEFAULT_GLARE_SATURATION_THRESHOLD: Final[int] = 45
DEFAULT_GLARE_MAX_AREA_RATIO: Final[float] = 0.025
DEFAULT_GLARE_INPAINT_RADIUS: Final[int] = 2


class ImagePreprocessor:
    """Görüntü kalitesini artırmak için klasik ön işleme tekniklerini uygulayan sınıf."""

    def __init__(
        self,
        claheClipLimit: float = DEFAULT_CLAHE_CLIP_LIMIT,
        claheTileGridSize: Tuple[int, int] = DEFAULT_CLAHE_TILE_GRID,
        medianKernelSize: int = DEFAULT_MEDIAN_KERNEL_SIZE,
        targetDimensions: Optional[Tuple[int, int]] = None,
        enableGlareSuppression: bool = DEFAULT_GLARE_SUPPRESSION_ENABLED,
        glareValueThreshold: int = DEFAULT_GLARE_VALUE_THRESHOLD,
        glareSaturationThreshold: int = DEFAULT_GLARE_SATURATION_THRESHOLD,
        glareMaxAreaRatio: float = DEFAULT_GLARE_MAX_AREA_RATIO,
        glareInpaintRadius: int = DEFAULT_GLARE_INPAINT_RADIUS,
    ) -> None:
        """Ön işleyiciyi başlatır.

        Args:
            claheClipLimit: Kontrast sınırlama eşiği.
            claheTileGridSize: Izgara hücre boyutu (genişlik, yükseklik).
            medianKernelSize: Medyan filtre çekirdek boyutu (tek sayı olmalıdır).
            targetDimensions: İsteğe bağlı hedef (genişlik, yükseklik) yeniden boyutlandırma.
            enableGlareSuppression: Islak burun specular parlama bastırma filtresi aktiflik durumu.
            glareValueThreshold: Parlaklık (V / Gray) doygunluk eşiği [0-255].
            glareSaturationThreshold: Düşük renk doygunluğu (HSV S) üst sınırı [0-255].
            glareMaxAreaRatio: Maskelenecek tekil parlama bileşeninin azami görüntü oranı.
            glareInpaintRadius: Telea inpainting yarıçapı (piksel).
        """
        self.claheClipLimit = claheClipLimit
        self.claheTileGridSize = claheTileGridSize
        self.medianKernelSize = (
            medianKernelSize if medianKernelSize % 2 != 0 else medianKernelSize + 1
        )
        self.targetDimensions = targetDimensions

        self.enableGlareSuppression = enableGlareSuppression
        self.glareValueThreshold = glareValueThreshold
        self.glareSaturationThreshold = glareSaturationThreshold
        self.glareMaxAreaRatio = glareMaxAreaRatio
        self.glareInpaintRadius = max(1, int(glareInpaintRadius))

        self.claheObject = cv2.createCLAHE(
            clipLimit=self.claheClipLimit,
            tileGridSize=self.claheTileGridSize,
        )

    @classmethod
    def FromConfigFile(
        cls, configFilePath: Path = DEFAULT_CONFIG_PATH
    ) -> "ImagePreprocessor":
        """Parametreleri YAML yapılandırma dosyasından okuyarak nesne oluşturur.

        Args:
            configFilePath: YAML yapılandırma dosyası yolu.

        Returns:
            ImagePreprocessor: Yapılandırılmış ön işleyici örneği.
        """
        resolvedPath = Path(configFilePath).resolve()
        if not resolvedPath.is_file():
            loggerInstance.warning(
                f"Yapılandırma dosyası bulunamadı ({resolvedPath}), varsayılanlar kullanılıyor."
            )
            return cls()

        try:
            with open(resolvedPath, "r", encoding="utf-8") as yamlFile:
                configData: Dict[str, Any] = yaml.safe_load(yamlFile) or {}

            claheConfig = configData.get("clahe", {})
            clipLimit = float(claheConfig.get("clip_limit", DEFAULT_CLAHE_CLIP_LIMIT))
            tileGridList = claheConfig.get("tile_grid_size", list(DEFAULT_CLAHE_TILE_GRID))
            tileGrid = (int(tileGridList[0]), int(tileGridList[1]))

            medianConfig = configData.get("median_filter", {})
            kernelSize = int(medianConfig.get("kernel_size", DEFAULT_MEDIAN_KERNEL_SIZE))

            targetWidth = int(configData.get("roi_target_width", DEFAULT_TARGET_WIDTH))
            targetHeight = int(configData.get("roi_target_height", DEFAULT_TARGET_HEIGHT))

            glareConfig = configData.get("specular_glare", {})
            glareEnabled = bool(glareConfig.get("enabled", DEFAULT_GLARE_SUPPRESSION_ENABLED))
            glareValueThreshold = int(glareConfig.get("value_threshold", DEFAULT_GLARE_VALUE_THRESHOLD))
            glareSaturationThreshold = int(
                glareConfig.get("saturation_threshold", DEFAULT_GLARE_SATURATION_THRESHOLD)
            )
            glareMaxAreaRatio = float(
                glareConfig.get("max_component_area_ratio", DEFAULT_GLARE_MAX_AREA_RATIO)
            )
            glareInpaintRadius = int(
                glareConfig.get("inpaint_radius", DEFAULT_GLARE_INPAINT_RADIUS)
            )

            return cls(
                claheClipLimit=clipLimit,
                claheTileGridSize=tileGrid,
                medianKernelSize=kernelSize,
                targetDimensions=(targetWidth, targetHeight),
                enableGlareSuppression=glareEnabled,
                glareValueThreshold=glareValueThreshold,
                glareSaturationThreshold=glareSaturationThreshold,
                glareMaxAreaRatio=glareMaxAreaRatio,
                glareInpaintRadius=glareInpaintRadius,
            )
        except Exception as loadException:
            loggerInstance.error(
                f"YAML yapılandırması yüklenirken hata ({loadException}), varsayılanlar kullanılıyor."
            )
            return cls()

    def ConvertToGrayscale(self, inputImage: np.ndarray) -> np.ndarray:
        """Görüntüyü gerekiyorsa tek kanallı gri seviyeye dönüştürür.

        Args:
            inputImage: BGR veya tek kanallı gri matris.

        Returns:
            np.ndarray: Tek kanallı gri seviye matrisi.
        """
        if len(inputImage.shape) == 2:
            return inputImage

        if len(inputImage.shape) == 3:
            channelCount = inputImage.shape[2]
            if channelCount == 3:
                return cv2.cvtColor(inputImage, cv2.COLOR_BGR2GRAY)
            elif channelCount == 4:
                return cv2.cvtColor(inputImage, cv2.COLOR_BGRA2GRAY)

        raise ValueError(f"Desteklenmeyen kanal sayısı: {inputImage.shape}")

    def DetectSpecularGlareMask(
        self, inputImage: np.ndarray
    ) -> Tuple[np.ndarray, Optional[np.ndarray]]:
        """Yerelleşmiş ıslak burun specular parlama maskesini üretir.

        Yalnızca düşük doygunluklu yüksek parlaklık tepeciklerini ve toplam alan
        oranı sınırının altında kalan bölgesel yansıma damlacıklarını maskeler;
        geniş beyaz kürk veya aydınlık arka plan alanlarını korur.

        Args:
            inputImage: BGR, BGRA veya tek kanallı gri görüntü matrisi.

        Returns:
            Tuple[np.ndarray, Optional[np.ndarray]]: (Gri görüntü, genişletilmiş parlama maskesi veya None).
        """
        if len(inputImage.shape) == 3:
            channelCount = inputImage.shape[2]
            if channelCount == 4:
                bgrImage = cv2.cvtColor(inputImage, cv2.COLOR_BGRA2BGR)
            elif channelCount == 3:
                bgrImage = inputImage
            else:
                raise ValueError(f"Desteklenmeyen kanal sayısı: {inputImage.shape}")

            hsvImage = cv2.cvtColor(bgrImage, cv2.COLOR_BGR2HSV)
            grayImage = cv2.cvtColor(bgrImage, cv2.COLOR_BGR2GRAY)
            candidateMask = (
                (hsvImage[:, :, 2] >= self.glareValueThreshold)
                & (hsvImage[:, :, 1] <= self.glareSaturationThreshold)
            ).astype(np.uint8) * 255
        elif len(inputImage.shape) == 2:
            grayImage = inputImage
            candidateMask = (grayImage >= self.glareValueThreshold).astype(np.uint8) * 255
        else:
            raise ValueError(f"Desteklenmeyen görüntü boyutu: {inputImage.shape}")

        if np.count_nonzero(candidateMask) == 0:
            return grayImage, None

        labelCount, labelMatrix, statsMatrix, _ = cv2.connectedComponentsWithStats(
            candidateMask, connectivity=8
        )
        maxComponentArea = int(grayImage.size * self.glareMaxAreaRatio)
        if maxComponentArea < 1:
            return grayImage, None

        filteredMask = np.zeros_like(grayImage, dtype=np.uint8)
        hasLocalizedGlare = False
        for componentIndex in range(1, labelCount):
            componentArea = int(statsMatrix[componentIndex, cv2.CC_STAT_AREA])
            if 1 <= componentArea <= maxComponentArea:
                filteredMask[labelMatrix == componentIndex] = 255
                hasLocalizedGlare = True

        if not hasLocalizedGlare:
            return grayImage, None

        dilationKernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (3, 3))
        dilatedMask = cv2.dilate(filteredMask, dilationKernel, iterations=1)
        return grayImage, dilatedMask

    def SuppressSpecularGlare(self, inputImage: np.ndarray) -> np.ndarray:
        """Islak burun yüzeyindeki yerel specular ışık yansımalarını bastırır.

        CLAHE öncesinde uygulanarak yüksek kontrastlı yapay flaş halkalarının
        oluşmasını önler ve oluk-tepe dokusunu yerel Telea inpainting ile korur.

        Args:
            inputImage: Ham girdi görüntüsü (BGR, BGRA veya Gri).

        Returns:
            np.ndarray: Parlama yansımaları bastırılmış gri seviye matrisi (uint8).
        """
        if not self.enableGlareSuppression:
            return self.ConvertToGrayscale(inputImage)

        grayImage, glareMask = self.DetectSpecularGlareMask(inputImage)
        if glareMask is None:
            return grayImage

        return cv2.inpaint(
            grayImage,
            glareMask,
            inpaintRadius=self.glareInpaintRadius,
            flags=cv2.INPAINT_TELEA,
        )

    def ApplyClahe(self, grayImage: np.ndarray) -> np.ndarray:
        """Gri seviye görüntüye CLAHE ile kontrast iyileştirmesi uygular.

        Args:
            grayImage: Tek kanallı gri seviye matrisi.

        Returns:
            np.ndarray: Kontrastı dengelenmiş gri görüntü.
        """
        return self.claheObject.apply(grayImage)

    def ApplyMedianFilter(self, grayImage: np.ndarray) -> np.ndarray:
        """Tuz-biber gürültüsünü gidermek için medyan filtresi uygular.

        Args:
            grayImage: Gri seviye matrisi.

        Returns:
            np.ndarray: Gürültüsü azaltılmış görüntü.
        """
        return cv2.medianBlur(grayImage, self.medianKernelSize)

    def ApplyResize(
        self, grayImage: np.ndarray, targetSize: Tuple[int, int]
    ) -> np.ndarray:
        """Görüntüyü hedef (genişlik, yükseklik) boyutuna yeniden boyutlandırır.

        Args:
            grayImage: Gri seviye matrisi.
            targetSize: (hedefGenişlik, hedefYükseklik).

        Returns:
            np.ndarray: Boyutlandırılmış matris.
        """
        targetWidth, targetHeight = targetSize
        currentHeight, currentWidth = grayImage.shape[:2]

        if currentWidth == targetWidth and currentHeight == targetHeight:
            return grayImage

        # Küçültme için INTER_AREA, büyütme için INTER_LINEAR daha uygundur
        interpolationMethod = (
            cv2.INTER_AREA
            if (targetWidth < currentWidth and targetHeight < currentHeight)
            else cv2.INTER_LINEAR
        )
        return cv2.resize(
            grayImage, (targetWidth, targetHeight), interpolation=interpolationMethod
        )

    def ProcessImage(
        self,
        inputImage: np.ndarray,
        targetDimensions: Optional[Tuple[int, int]] = None,
    ) -> np.ndarray:
        """Ön işleme adımlarını sırayla uygular (Parlama Bastırma -> CLAHE -> Medyan filtre -> Boyutlandırma).

        Args:
            inputImage: Ham girdi matrisi.
            targetDimensions: Belirtilirse (genişlik, yükseklik) boyutuna dönüştürür;
                None ise nesnenin targetDimensions değeri (o da None ise orijinal boyut korunur).

        Returns:
            np.ndarray: Ön işlenmiş, normalize edilmiş tek kanallı gri seviye matrisi (uint8).
        """
        if inputImage is None or inputImage.size == 0:
            raise ValueError("Girdi görüntüsü boş veya None.")

        try:
            glareSuppressedGray = self.SuppressSpecularGlare(inputImage)
            contrastEnhancedImage = self.ApplyClahe(glareSuppressedGray)
            filteredImage = self.ApplyMedianFilter(contrastEnhancedImage)

            chosenDimensions = (
                targetDimensions
                if targetDimensions is not None
                else self.targetDimensions
            )
            if chosenDimensions is not None:
                return self.ApplyResize(filteredImage, chosenDimensions)

            return filteredImage
        except Exception as processingException:
            loggerInstance.error(f"Ön işleme sırasında hata: {processingException}")
            raise


# Dokümanlarda tanımlanan standart sözleşme fonksiyonu (ARCHITECTURE.md ve AGENTS.md)
# Varsayılan örnek konfigürasyon dosyasından okunur; ancak mevcut boru hattı ve
# testlerin girdi boyutlarını koruması için ProcessImage hedef boyutu seçime bağlıdır.
_defaultPreprocessorInstance = ImagePreprocessor.FromConfigFile(DEFAULT_CONFIG_PATH)
# Global sözleşme için targetDimensions None bırakılarak esnek boyut korunur
_defaultPreprocessorInstance.targetDimensions = None


def preprocess(
    image: np.ndarray,
    targetDimensions: Optional[Tuple[int, int]] = None,
) -> np.ndarray:
    """ZooID standart modül sözleşmesine uygun deterministik ön işleme fonksiyonu.

    Args:
        image: Ham girdi görüntüsü (BGR veya Gri).
        targetDimensions: İsteğe bağlı hedef boyut (genişlik, yükseklik).

    Returns:
        np.ndarray: Ön işlenmiş gri seviye matrisi (uint8).
    """
    return _defaultPreprocessorInstance.ProcessImage(
        image, targetDimensions=targetDimensions
    )
