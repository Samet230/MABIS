"""ZooID (MABIS) - Biyometrik Kalite Kapısı Modülü (Quality Gate).

FR-01 ve AGENTS.md gereksinimlerine uygun olarak biyometrik görüntü kalitesini denetler.
Eşiklerin TEK kaynağı 'configs/quality.yaml' dosyasıdır.
Bulanıklık (Laplacian varyansı), parlaklık, çözünürlük ve kadraj kontrolleri yapılır.
"""

from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Dict, Final, List, Optional, Tuple, Union
import cv2
import numpy as np
import yaml

from src.preprocessing.species_validator import SpeciesValidator
from src.quality.animal_validator import AnimalBiometricValidator
from src.quality.muzzle_occlusion import CattleMuzzleOcclusionDetector
from src.utils.logger import GetLogger

loggerInstance = GetLogger("QualityGate")

DEFAULT_QUALITY_CONFIG_PATH: Final[Path] = Path("configs/quality.yaml")


@dataclass
class QualityAssessmentResult:
    """Kalite kontrol sonucunu ve ayrıntılı tanısal metrikleri tutan veri sınıfı."""

    isPassed: bool
    rejectionReasons: List[str] = field(default_factory=list)
    blurScore: float = 0.0
    meanBrightness: float = 0.0
    contrastStd: float = 0.0
    imageWidth: int = 0
    imageHeight: int = 0
    aspectRatio: float = 1.0
    occlusionMetrics: Optional[Dict[str, Any]] = None

    def ToDictionary(self) -> Dict[str, Any]:
        """Sonuçları sözlük biçimine dönüştürür."""
        payload: Dict[str, Any] = {
            "isPassed": self.isPassed,
            "rejectionReasons": self.rejectionReasons,
            "blurScore": round(self.blurScore, 2),
            "meanBrightness": round(self.meanBrightness, 2),
            "contrastStd": round(self.contrastStd, 2),
            "imageWidth": self.imageWidth,
            "imageHeight": self.imageHeight,
            "aspectRatio": round(self.aspectRatio, 2),
        }
        if self.occlusionMetrics is not None:
            payload["occlusionMetrics"] = self.occlusionMetrics
        return payload


class QualityGate:
    """FR-01 standardına uygun biyometrik görüntü kalite denetleyicisi."""

    def __init__(
        self,
        configFilePath: Path = DEFAULT_QUALITY_CONFIG_PATH,
        blurThreshold: Optional[float] = None,
        minBrightness: Optional[float] = None,
        maxBrightness: Optional[float] = None,
        minContrastStd: Optional[float] = 20.0,
        minDimensions: Optional[Tuple[int, int]] = None,
        maxAspectRatio: Optional[float] = 3.0,
        enableSpeciesValidation: bool = True,
        enableOcclusionCheck: bool = True,
    ) -> None:
        """Kalite kapısını başlatır ve eşikleri 'configs/quality.yaml' dosyasından yükler."""
        self.configFilePath = Path(configFilePath).resolve()

        # Varsayılan değerler
        loadedBlurMin: float = 45.0
        loadedBrightnessMin: float = 40.0
        loadedBrightnessMax: float = 220.0
        loadedWidthMin: int = 160
        loadedHeightMin: int = 160
        self.messages: Dict[str, str] = {
            "blur_rejected": "Görüntü bulanık. Lütfen kamerayı sabit tutun ve odağı bekleyin.",
            "dark_rejected": "Işık yetersiz. Lütfen daha aydınlık bir ortamda çekim yapın.",
            "overexposed_rejected": "Aşırı parlak pozlama. Işık yansımasını önleyin.",
            "low_res_rejected": "Çözünürlük yetersiz. Hayvana biraz daha yaklaşın.",
            "framing_rejected": "Burun deseni kılavuz çizgilerinin dışına taşıyor.",
        }

        # Yapılandırma dosyasından oku
        if self.configFilePath.is_file():
            try:
                with open(self.configFilePath, "r", encoding="utf-8") as yamlFile:
                    configDict = yaml.safe_load(yamlFile) or {}

                blurSection = configDict.get("blur", {})
                loadedBlurMin = float(blurSection.get("laplacian_var_min", loadedBlurMin))

                brightnessSection = configDict.get("brightness", {})
                loadedBrightnessMin = float(brightnessSection.get("min_mean_intensity", loadedBrightnessMin))
                loadedBrightnessMax = float(brightnessSection.get("max_mean_intensity", loadedBrightnessMax))

                resSection = configDict.get("resolution", {})
                loadedWidthMin = int(resSection.get("min_width", loadedWidthMin))
                loadedHeightMin = int(resSection.get("min_height", loadedHeightMin))

                messagesSection = configDict.get("messages", {})
                if messagesSection:
                    self.messages.update(messagesSection)
            except Exception as loadError:
                loggerInstance.warning(f"quality.yaml yüklenirken hata: {loadError}, dahili eşikler geçerli.")

        # Parametreler verilmişse üzerine yaz
        self.blurThreshold = blurThreshold if blurThreshold is not None else loadedBlurMin
        self.minBrightness = minBrightness if minBrightness is not None else loadedBrightnessMin
        self.maxBrightness = maxBrightness if maxBrightness is not None else loadedBrightnessMax
        self.minContrastStd = minContrastStd if minContrastStd is not None else 20.0
        self.minDimensions = (
            minDimensions if minDimensions is not None else (loadedWidthMin, loadedHeightMin)
        )
        self.maxAspectRatio = maxAspectRatio if maxAspectRatio is not None else 3.0
        self.animalValidator = AnimalBiometricValidator()
        self.speciesValidator: Optional[SpeciesValidator] = (
            SpeciesValidator() if enableSpeciesValidation else None
        )
        self.occlusionDetector: Optional[CattleMuzzleOcclusionDetector] = (
            CattleMuzzleOcclusionDetector(configFilePath=self.configFilePath)
            if enableOcclusionCheck
            else None
        )

    @staticmethod
    def CalculateLaplacianBlurScore(grayImage: np.ndarray) -> float:
        """Görüntünün Laplacian operatörü varyansını (netlik skorunu) hesaplar."""
        laplacianMatrix = cv2.Laplacian(grayImage, cv2.CV_64F)
        return float(laplacianMatrix.var())

    @staticmethod
    def ConvertToGrayscale(imageMatrix: np.ndarray) -> np.ndarray:
        """Girdi matrisini güvenli şekilde tek kanallı gri seviyeye dönüştürür."""
        if imageMatrix.ndim == 2:
            return imageMatrix
        elif imageMatrix.ndim == 3 and imageMatrix.shape[2] == 3:
            return cv2.cvtColor(imageMatrix, cv2.COLOR_BGR2GRAY)
        elif imageMatrix.ndim == 3 and imageMatrix.shape[2] == 4:
            return cv2.cvtColor(imageMatrix, cv2.COLOR_BGRA2GRAY)
        else:
            raise ValueError(f"Desteklenmeyen kanal formatı: {imageMatrix.shape}")

    def AssessQuality(
        self,
        inputImage: np.ndarray,
        speciesName: Optional[str] = None
    ) -> QualityAssessmentResult:
        """Görüntüyü tüm kalite kriterlerine ve hayvan biyometrik desen varlığına göre denetler.

        Args:
            inputImage: Renkli veya gri seviye görüntü matrisi.
            speciesName: İsteğe bağlı hedef hayvan türü ('cattle', 'dog', 'cat').

        Returns:
            QualityAssessmentResult: Denetim sonucu ve tespit edilen hatalar.
        """
        if inputImage is None or inputImage.size == 0:
            return QualityAssessmentResult(
                isPassed=False,
                rejectionReasons=["Geçersiz veya boş görüntü verisi."],
            )

        rejectionReasonsList: List[str] = []

        # 1. Çözünürlük ve En-Boy Oranı Kontrolü
        imageHeight, imageWidth = inputImage.shape[:2]
        minWidthAllowed, minHeightAllowed = self.minDimensions

        if imageWidth < minWidthAllowed or imageHeight < minHeightAllowed:
            rejectionReasonsList.append(
                f"{self.messages['low_res_rejected']} (Mevcut: {imageWidth}x{imageHeight}, Asgari: {minWidthAllowed}x{minHeightAllowed})"
            )

        calculatedAspectRatio = float(
            max(imageWidth, imageHeight) / max(1, min(imageWidth, imageHeight))
        )
        if calculatedAspectRatio > self.maxAspectRatio:
            rejectionReasonsList.append(
                f"{self.messages['framing_rejected']} (Aşırı basık/dar en/boy oranı: {calculatedAspectRatio:.2f} > {self.maxAspectRatio})"
            )

        # 2. Gri Seviye Dönüşümü
        grayImage = self.ConvertToGrayscale(inputImage)

        # 3. Parlaklık (Pozlama) ve Kontrast Kontrolü
        calculatedMeanBrightness = float(np.mean(grayImage))
        calculatedContrastStd = float(np.std(grayImage))

        if calculatedMeanBrightness < self.minBrightness:
            rejectionReasonsList.append(
                f"Görüntü aşırı karanlık / yetersiz aydınlatılmış (ortalama: {calculatedMeanBrightness:.1f} < {self.minBrightness})."
            )
        elif calculatedMeanBrightness > self.maxBrightness:
            rejectionReasonsList.append(
                f"Görüntü aşırı parlak / patlamış pozlama (ortalama: {calculatedMeanBrightness:.1f} > {self.maxBrightness})."
            )

        if calculatedContrastStd < self.minContrastStd:
            rejectionReasonsList.append(
                f"Kontrast yetersiz (standart sapma: {calculatedContrastStd:.1f} < {self.minContrastStd})."
            )

        # 4. Bulanıklık (Netlik / Blur) Kontrolü
        calculatedBlurScore = self.CalculateLaplacianBlurScore(grayImage)
        if calculatedBlurScore < self.blurThreshold:
            rejectionReasonsList.append(
                f"Görüntü bulanık / netlik yetersiz (Laplacian skoru: {calculatedBlurScore:.1f} < {self.blurThreshold})."
            )

        # 5. Hayvan Varlığı ve Biyometrik Doku Doğrulaması (Rastgele Nesne Engelleme)
        occlusionMetricsDict: Optional[Dict[str, Any]] = None
        if speciesName:
            isValidAnimal, animalRejectionReason = self.animalValidator.ValidateAnimalPresence(
                inputImage, speciesName=speciesName
            )
            if not isValidAnimal and animalRejectionReason:
                rejectionReasonsList.append(animalRejectionReason)

            # 6. Tür / Anatomik Kategori Ayrımı (Köpek Burnu vs Büyükbaş Burnu Çapraz Reddi)
            normalizedSpecies = speciesName.strip().lower()
            if (
                len(rejectionReasonsList) == 0
                and self.speciesValidator is not None
                and normalizedSpecies in ("cattle", "dog", "cat")
            ):
                selectedCategory = "cattle" if normalizedSpecies == "cattle" else "stray"
                selectedSubType = "dog" if normalizedSpecies == "cattle" else normalizedSpecies
                isSpeciesMatched, speciesMessage, _ = self.speciesValidator.ValidateCategory(
                    imageMatrix=inputImage,
                    selectedCategory=selectedCategory,
                    selectedSubType=selectedSubType,
                )
                if not isSpeciesMatched and speciesMessage:
                    rejectionReasonsList.append(speciesMessage)

            # 7. Büyükbaş Burun Kirliliği / Kapanma (Saman & Çamur) Denetimi
            # /quality, /register ve /identify uç noktaları aynı sıkılıkla bu adımı kullanır.
            if (
                len(rejectionReasonsList) == 0
                and normalizedSpecies == "cattle"
                and self.occlusionDetector is not None
            ):
                occlusionResult = self.occlusionDetector.AssessOcclusion(inputImage)
                occlusionMetricsDict = occlusionResult.ToDictionary()
                if not occlusionResult.isClean and occlusionResult.rejectionReason:
                    rejectionReasonsList.append(occlusionResult.rejectionReason)

        isPassedValidation = len(rejectionReasonsList) == 0

        return QualityAssessmentResult(
            isPassed=isPassedValidation,
            rejectionReasons=rejectionReasonsList,
            blurScore=calculatedBlurScore,
            meanBrightness=calculatedMeanBrightness,
            contrastStd=calculatedContrastStd,
            imageWidth=imageWidth,
            imageHeight=imageHeight,
            aspectRatio=calculatedAspectRatio,
            occlusionMetrics=occlusionMetricsDict,
        )


# Modül sözleşme fonksiyonu (AGENTS.md ve REQUIREMENTS.md)
_defaultQualityGateInstance = QualityGate()


def check_quality(image: np.ndarray, species: str = "cattle") -> Tuple[bool, str, Dict[str, Any]]:
    """Görüntünün kalite kapısından geçip geçmediğini denetler.

    Args:
        image: BGR veya gri seviye matris.
        species: Hedef hayvan türü.

    Returns:
        Tuple[bool, str, Dict[str, Any]]: (geçtiMi, gerekçeMetni, metriklerSözlüğü).
    """
    assessmentResult = _defaultQualityGateInstance.AssessQuality(image, speciesName=species)
    reasonText = (
        ", ".join(assessmentResult.rejectionReasons)
        if assessmentResult.rejectionReasons
        else ""
    )
    metricsDict = {
        "blur_score": assessmentResult.blurScore,
        "mean_brightness": assessmentResult.meanBrightness,
        "contrast_std": assessmentResult.contrastStd,
        "image_width": assessmentResult.imageWidth,
        "image_height": assessmentResult.imageHeight,
        "aspect_ratio": assessmentResult.aspectRatio,
    }
    return assessmentResult.isPassed, reasonText, metricsDict
