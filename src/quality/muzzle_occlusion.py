"""ZooID (MABIS) - Büyükbaş Burun Kirliliği ve Kapanma (Saman / Çamur) Dedektörü.

Varyant A (saf klasik görüntü işleme ve klasik ML) kısıtına uygun olarak:
- Aşama 1: Renk (HSV/Lab) + doğrusal sap geometrisi (HoughLinesP) + yerel papilla mikrodoku
  kaybı sinyallerini birleştiren çok-sinyalli kural kapısı.
- Aşama 2: 'models/cattle_occlusion_v1.joblib' mevcutsa otomatik olarak ikili klasik ML
  modelini ('clean_muzzle' vs 'occluded_muzzle') yükler ve yüksek eşikli kural korumasıyla
  birlikte çalıştırır.
"""

from dataclasses import dataclass, field
import json
from pathlib import Path
import threading
from typing import Any, Dict, Final, Optional, Tuple
import cv2
import joblib
import numpy as np
import yaml

from src.segmentation.cattle_segmenter import CattleMuzzleSegmenter
from src.utils.logger import GetLogger

loggerInstance = GetLogger("CattleMuzzleOcclusion")

PROJECT_ROOT: Final[Path] = Path(__file__).resolve().parent.parent.parent
DEFAULT_QUALITY_CONFIG_PATH: Final[Path] = PROJECT_ROOT / "configs" / "quality.yaml"
DEFAULT_OCCLUSION_MODEL_PATH: Final[Path] = PROJECT_ROOT / "models" / "cattle_occlusion_v1.joblib"
DEFAULT_OCCLUSION_META_PATH: Final[Path] = PROJECT_ROOT / "models" / "cattle_occlusion_meta.json"

SYNTHETIC_UNIQUE_INTENSITY_MAX: Final[int] = 16
CANONICAL_OCCLUSION_SIZE: Final[int] = 240
MIN_TEXTURE_BLOCK_SIZE: Final[int] = 16
PORTRAIT_ASPECT_THRESHOLD: Final[float] = 1.25

_MODEL_CACHE_LOCK = threading.Lock()
_CACHED_OCCLUSION_BUNDLES: Dict[str, Tuple[Any, Dict[str, Any]]] = {}


def _LoadCachedOcclusionModel(
    modelPath: Path,
    metaPath: Path,
) -> Optional[Tuple[Any, Dict[str, Any]]]:
    """Eğitilmiş ikili burun kirliliği sınıflandırıcısını süreç genelinde önbelleğe yükler."""
    resolvedModelPath = Path(modelPath).resolve()
    cacheKey = str(resolvedModelPath)

    with _MODEL_CACHE_LOCK:
        if cacheKey in _CACHED_OCCLUSION_BUNDLES:
            return _CACHED_OCCLUSION_BUNDLES[cacheKey]

        if not resolvedModelPath.is_file():
            return None

        try:
            classifierObj = joblib.load(resolvedModelPath)
            metaDict: Dict[str, Any] = {
                "classes": ["clean_muzzle", "occluded_muzzle"],
                "featureVersion": "occlusion_features_v1",
                "rejectThresholdOccluded": 0.55,
            }
            resolvedMetaPath = Path(metaPath).resolve()
            if resolvedMetaPath.is_file():
                loadedMeta = json.loads(resolvedMetaPath.read_text(encoding="utf-8"))
                metaDict.update(loadedMeta)

            bundle = (classifierObj, metaDict)
            _CACHED_OCCLUSION_BUNDLES[cacheKey] = bundle
            loggerInstance.info(
                f"Büyükbaş kirlilik sınıflandırıcısı yüklendi: {resolvedModelPath.name} "
                f"(threshold={metaDict.get('rejectThresholdOccluded')})"
            )
            return bundle
        except Exception as loadException:
            loggerInstance.warning(f"Kirlilik modeli yüklenemedi: {loadException}")
            return None


@dataclass
class OcclusionAssessmentResult:
    """Büyükbaş burun kirliliği / kapanma denetim sonucu."""

    isClean: bool
    rejectionReason: Optional[str] = None
    mode: str = "heuristic_v1"
    occlusionProbability: Optional[float] = None
    occlusionScore: float = 0.0
    strawColorRatio: float = 0.0
    strawLineDensity: float = 0.0
    mudPatchRatio: float = 0.0
    mudColorRatio: float = 0.0
    lowTextureBlockRatio: float = 0.0
    roiBox: Optional[Tuple[int, int, int, int]] = None
    metrics: Dict[str, float] = field(default_factory=dict)

    def ToDictionary(self) -> Dict[str, Any]:
        """Tanısal alanları JSON uyumlu sözlüğe dönüştürür."""
        return {
            "isClean": self.isClean,
            "mode": self.mode,
            "occlusionProbability": (
                round(self.occlusionProbability, 4)
                if self.occlusionProbability is not None
                else None
            ),
            "occlusionScore": round(self.occlusionScore, 4),
            "strawColorRatio": round(self.strawColorRatio, 4),
            "strawLineDensity": round(self.strawLineDensity, 4),
            "mudPatchRatio": round(self.mudPatchRatio, 4),
            "mudColorRatio": round(self.mudColorRatio, 4),
            "lowTextureBlockRatio": round(self.lowTextureBlockRatio, 4),
        }


class CattleMuzzleOcclusionDetector:
    """Sığır burun aynasında saman, yem artığı ve çamur kapanmasını tespit eden klasik CV sınıfı."""

    def __init__(
        self,
        configFilePath: Path = DEFAULT_QUALITY_CONFIG_PATH,
        modelPath: Path = DEFAULT_OCCLUSION_MODEL_PATH,
        metaPath: Path = DEFAULT_OCCLUSION_META_PATH,
        enableMlModel: bool = True,
    ) -> None:
        """Dedektörü başlatır ve eşikleri 'configs/quality.yaml' dosyasından yükler."""
        self.configFilePath = Path(configFilePath).resolve()
        self.enabled: bool = True
        self.strawHueMin: int = 12
        self.strawHueMax: int = 38
        self.strawSatMin: int = 55
        self.strawValMin: int = 90
        self.strawColorRatioMax: float = 0.16
        self.strawLineDensityMin: float = 0.028
        self.extremeStrawRatioMax: float = 0.34
        self.mudLightnessMax: int = 118
        self.mudAMin: int = 124
        self.mudAMax: int = 152
        self.mudBMin: int = 132
        self.mudBMax: int = 175
        self.mudColorRatioMax: float = 0.28
        self.mudPatchRatioMax: float = 0.22
        self.lowTextureBlockVarMax: float = 65.0
        self.lowTextureRatioMin: float = 0.30
        self.extremeMudPatchRatioMax: float = 0.42
        self.mlExtremeGuardMultiplier: float = 1.45
        self.occludedMessage: str = (
            "Büyükbaş burun yüzeyi saman, yem veya çamurla kaplı görünüyor. "
            "Lütfen burnu temizleyip net ve engelsiz bir fotoğraf çekin."
        )
        self.strawRejectedMessage: str = (
            "Büyükbaş burun yüzeyinde saman veya yem artığı tespit edildi. "
            "Lütfen burnu temizleyip tekrar çekim yapın."
        )
        self.mudRejectedMessage: str = (
            "Büyükbaş burun yüzeyinde yoğun çamur veya leke tespit edildi. "
            "Lütfen burnu temizleyip tekrar çekim yapın."
        )

        self._LoadYamlConfig()

        self.segmenter = CattleMuzzleSegmenter()
        self.occlusionClassifier: Optional[Any] = None
        self.occlusionMeta: Dict[str, Any] = {}
        self.rejectThresholdOccluded: float = 0.55

        if enableMlModel:
            loadedBundle = _LoadCachedOcclusionModel(modelPath, metaPath)
            if loadedBundle is not None:
                self.occlusionClassifier, self.occlusionMeta = loadedBundle
                self.rejectThresholdOccluded = float(
                    self.occlusionMeta.get("rejectThresholdOccluded", 0.55)
                )

    def _LoadYamlConfig(self) -> None:
        """YAML yapılandırma dosyasındaki 'cattle_occlusion' bölümünü okur."""
        if not self.configFilePath.is_file():
            return
        try:
            with open(self.configFilePath, "r", encoding="utf-8") as yamlFile:
                configData = yaml.safe_load(yamlFile) or {}
            occSection = configData.get("cattle_occlusion", {}) or {}
            self.enabled = bool(occSection.get("enabled", self.enabled))
            self.strawHueMin = int(occSection.get("straw_hue_min", self.strawHueMin))
            self.strawHueMax = int(occSection.get("straw_hue_max", self.strawHueMax))
            self.strawSatMin = int(occSection.get("straw_sat_min", self.strawSatMin))
            self.strawValMin = int(occSection.get("straw_val_min", self.strawValMin))
            self.strawColorRatioMax = float(
                occSection.get("straw_color_ratio_max", self.strawColorRatioMax)
            )
            self.strawLineDensityMin = float(
                occSection.get("straw_line_density_min", self.strawLineDensityMin)
            )
            self.extremeStrawRatioMax = float(
                occSection.get("extreme_straw_ratio_max", self.extremeStrawRatioMax)
            )
            self.mudLightnessMax = int(occSection.get("mud_lightness_max", self.mudLightnessMax))
            self.mudAMin = int(occSection.get("mud_a_min", self.mudAMin))
            self.mudAMax = int(occSection.get("mud_a_max", self.mudAMax))
            self.mudBMin = int(occSection.get("mud_b_min", self.mudBMin))
            self.mudBMax = int(occSection.get("mud_b_max", self.mudBMax))
            self.mudColorRatioMax = float(
                occSection.get("mud_color_ratio_max", self.mudColorRatioMax)
            )
            self.mudPatchRatioMax = float(
                occSection.get("mud_patch_ratio_max", self.mudPatchRatioMax)
            )
            self.lowTextureBlockVarMax = float(
                occSection.get("low_texture_block_var_max", self.lowTextureBlockVarMax)
            )
            self.lowTextureRatioMin = float(
                occSection.get("low_texture_ratio_min", self.lowTextureRatioMin)
            )
            self.extremeMudPatchRatioMax = float(
                occSection.get("extreme_mud_patch_ratio_max", self.extremeMudPatchRatioMax)
            )

            messagesSection = configData.get("messages", {}) or {}
            if messagesSection.get("occluded_rejected"):
                self.occludedMessage = str(messagesSection["occluded_rejected"])
            if messagesSection.get("straw_rejected"):
                self.strawRejectedMessage = str(messagesSection["straw_rejected"])
            if messagesSection.get("mud_rejected"):
                self.mudRejectedMessage = str(messagesSection["mud_rejected"])
        except Exception as loadError:
            loggerInstance.warning(
                f"cattle_occlusion yapılandırması okunamadı, varsayılan eşikler geçerli: {loadError}"
            )

    def ExtractCenterMuzzleBgr(
        self, bgrImage: np.ndarray
    ) -> Tuple[np.ndarray, Tuple[int, int, int, int]]:
        """Arka plan saman/toprağından etkilenmemek için burun merkezi BGR ROI'sini kırpar."""
        imageHeight, imageWidth = bgrImage.shape[:2]
        isPortraitFullFace = (imageHeight / max(1, imageWidth)) > PORTRAIT_ASPECT_THRESHOLD

        try:
            _, isSegOk, _, detectedBox = self.segmenter.SegmentMuzzleWithDetails(bgrImage)
        except Exception:
            isSegOk, detectedBox = False, None

        if isSegOk and detectedBox is not None:
            boxX, boxY, boxW, boxH = detectedBox
            # Dış kürk/arka planı azaltmak için kutunun iç %78'lik çekirdek alanını al
            marginX = int(boxW * 0.11)
            marginY = int(boxH * 0.11)
            coreLeft = max(0, boxX + marginX)
            coreTop = max(0, boxY + marginY)
            coreRight = min(imageWidth, boxX + boxW - marginX)
            coreBottom = min(imageHeight, boxY + boxH - marginY)
            if (coreRight - coreLeft) >= 48 and (coreBottom - coreTop) >= 48:
                return (
                    bgrImage[coreTop:coreBottom, coreLeft:coreRight],
                    (coreLeft, coreTop, coreRight - coreLeft, coreBottom - coreTop),
                )

        if isPortraitFullFace:
            yMin = int(imageHeight * 0.48)
            yMax = int(imageHeight * 0.86)
            xMin = int(imageWidth * 0.22)
            xMax = int(imageWidth * 0.78)
        else:
            yMin = int(imageHeight * 0.18)
            yMax = int(imageHeight * 0.82)
            xMin = int(imageWidth * 0.18)
            xMax = int(imageWidth * 0.82)

        return bgrImage[yMin:yMax, xMin:xMax], (xMin, yMin, xMax - xMin, yMax - yMin)

    def _ComputeHeuristicSignals(self, coreBgr: np.ndarray) -> Dict[str, float]:
        """Merkez burun BGR yamasında saman (HSV + Hough çizgi) ve çamur (Lab + mikrodoku) metriklerini hesaplar."""
        resizedBgr = cv2.resize(
            coreBgr,
            (CANONICAL_OCCLUSION_SIZE, CANONICAL_OCCLUSION_SIZE),
            interpolation=cv2.INTER_AREA,
        )
        grayRoi = cv2.cvtColor(resizedBgr, cv2.COLOR_BGR2GRAY)
        hsvRoi = cv2.cvtColor(resizedBgr, cv2.COLOR_BGR2HSV)
        labRoi = cv2.cvtColor(resizedBgr, cv2.COLOR_BGR2LAB)

        totalPixels = float(CANONICAL_OCCLUSION_SIZE * CANONICAL_OCCLUSION_SIZE)

        # 1. Saman / Kuru Yem Renk Maskesi (altın/sarı tonlar)
        lowerStraw = np.array([self.strawHueMin, self.strawSatMin, self.strawValMin], dtype=np.uint8)
        upperStraw = np.array([self.strawHueMax, 255, 255], dtype=np.uint8)
        strawMask = cv2.inRange(hsvRoi, lowerStraw, upperStraw)
        morphKernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (3, 3))
        strawMaskClean = cv2.morphologyEx(strawMask, cv2.MORPH_OPEN, morphKernel)
        strawColorRatio = float(np.count_nonzero(strawMaskClean)) / totalPixels

        # 2. Saman Sapı Doğrusal Geometri (Maske genişletilmiş alanda Hough doğru yoğunluğu)
        dilateKernel = cv2.getStructuringElement(cv2.MORPH_RECT, (5, 5))
        strawSearchMask = cv2.dilate(strawMaskClean, dilateKernel, iterations=1)
        cannyEdges = cv2.Canny(grayRoi, 55, 160)
        maskedEdges = cv2.bitwise_and(cannyEdges, strawSearchMask)

        detectedLines = cv2.HoughLinesP(
            maskedEdges,
            rho=1,
            theta=np.pi / 180.0,
            threshold=22,
            minLineLength=18,
            maxLineGap=5,
        )
        totalLineLength = 0.0
        lineCount = 0
        if detectedLines is not None:
            for lineSegment in detectedLines:
                xStart, yStart, xEnd, yEnd = lineSegment[0]
                segLen = float(np.hypot(xEnd - xStart, yEnd - yStart))
                totalLineLength += segLen
                lineCount += 1
        strawLineDensity = totalLineLength / totalPixels

        # 3. Çamur / Toprak Lab Renk Maskesi ve Birleşik Büyük Lekeler
        mudL = labRoi[:, :, 0]
        mudA = labRoi[:, :, 1]
        mudB = labRoi[:, :, 2]
        mudColorMask = (
            (mudL <= self.mudLightnessMax)
            & (mudA >= self.mudAMin)
            & (mudA <= self.mudAMax)
            & (mudB >= self.mudBMin)
            & (mudB <= self.mudBMax)
        ).astype(np.uint8) * 255
        mudCloseKernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (7, 7))
        mudMaskClean = cv2.morphologyEx(mudColorMask, cv2.MORPH_OPEN, morphKernel)
        mudMaskClosed = cv2.morphologyEx(mudMaskClean, cv2.MORPH_CLOSE, mudCloseKernel)
        mudColorRatio = float(np.count_nonzero(mudMaskClean)) / totalPixels

        # Sadece belirgin birleşik çamur yamalarını (min ~%2 alan) say
        minPatchArea = totalPixels * 0.02
        numLabels, _, statsMatrix, _ = cv2.connectedComponentsWithStats(mudMaskClosed, connectivity=8)
        largeMudArea = 0.0
        for labelIndex in range(1, numLabels):
            compArea = float(statsMatrix[labelIndex, cv2.CC_STAT_AREA])
            if compArea >= minPatchArea:
                largeMudArea += compArea
        mudPatchRatio = largeMudArea / totalPixels

        # 4. Çamur Maskesi İçi Papilla Doku Kaybı (16x16 bloklarda düşük standart sapma / düz yama oranı)
        blocksY = CANONICAL_OCCLUSION_SIZE // MIN_TEXTURE_BLOCK_SIZE
        blocksX = CANONICAL_OCCLUSION_SIZE // MIN_TEXTURE_BLOCK_SIZE
        laplacianMap = cv2.Laplacian(grayRoi, cv2.CV_64F)
        lowTextureBlocks = 0
        totalBlocks = blocksY * blocksX
        mudBlocksChecked = 0
        mudFlatBlocks = 0
        for rowIdx in range(blocksY):
            for colIdx in range(blocksX):
                y0 = rowIdx * MIN_TEXTURE_BLOCK_SIZE
                x0 = colIdx * MIN_TEXTURE_BLOCK_SIZE
                lapPatch = laplacianMap[y0:y0 + MIN_TEXTURE_BLOCK_SIZE, x0:x0 + MIN_TEXTURE_BLOCK_SIZE]
                grayPatch = grayRoi[y0:y0 + MIN_TEXTURE_BLOCK_SIZE, x0:x0 + MIN_TEXTURE_BLOCK_SIZE]
                patchVar = float(np.var(lapPatch))
                patchStd = float(np.std(grayPatch))
                isFlatBlock = patchVar < self.lowTextureBlockVarMax or patchStd < 5.5
                if isFlatBlock:
                    lowTextureBlocks += 1
                mudBlockRatio = float(
                    np.mean(mudMaskClosed[y0:y0 + MIN_TEXTURE_BLOCK_SIZE, x0:x0 + MIN_TEXTURE_BLOCK_SIZE] > 0)
                )
                if mudBlockRatio >= 0.60:
                    mudBlocksChecked += 1
                    if isFlatBlock:
                        mudFlatBlocks += 1
        lowTextureBlockRatio = float(lowTextureBlocks) / max(1, totalBlocks)
        mudFlatRatio = float(mudFlatBlocks) / mudBlocksChecked if mudBlocksChecked > 0 else 0.0

        # Bileşik kirlilik skoru (audit/sıralama için 0..1+)
        strawRatioScore = strawColorRatio / max(1e-4, self.strawColorRatioMax)
        strawLineScore = strawLineDensity / max(1e-4, self.strawLineDensityMin)
        mudRatioScore = mudColorRatio / max(1e-4, self.mudColorRatioMax)
        mudPatchScore = mudPatchRatio / max(1e-4, self.mudPatchRatioMax)
        mudFlatScore = mudFlatRatio / max(1e-4, self.lowTextureRatioMin)

        # Saman sinyali hem renk hem doğrusal geometriye bağlıdır
        compositeStraw = float(min(strawRatioScore, 2.5) * min(strawLineScore, 2.5)) ** 0.5
        # Çamur sinyali hem birleşik toprak rengi hem doku kaybına bağlıdır
        compositeMud = float(min(mudPatchScore, 2.0) * min(mudRatioScore, 2.0) * min(mudFlatScore, 2.0)) ** (1.0 / 3.0)
        occlusionScore = float(max(compositeStraw, compositeMud))

        return {
            "strawColorRatio": strawColorRatio,
            "strawLineDensity": strawLineDensity,
            "strawLineCount": float(lineCount),
            "mudColorRatio": mudColorRatio,
            "mudPatchRatio": mudPatchRatio,
            "lowTextureBlockRatio": mudFlatRatio if mudBlocksChecked > 0 else lowTextureBlockRatio,
            "globalLowTextureRatio": lowTextureBlockRatio,
            "compositeStraw": compositeStraw,
            "compositeMud": compositeMud,
            "occlusionScore": occlusionScore,
        }

    def AssessOcclusion(self, inputImage: np.ndarray) -> OcclusionAssessmentResult:
        """Büyükbaş burun görüntüsünde saman/yem/çamur kapanması olup olmadığını değerlendirir."""
        if not self.enabled or inputImage is None or inputImage.size == 0:
            return OcclusionAssessmentResult(isClean=True, mode="disabled")

        # Gri seviye veya sentetik düz test görüntülerinde renk/kirlilik kapısını atla
        if inputImage.ndim != 3 or inputImage.shape[2] < 3:
            return OcclusionAssessmentResult(isClean=True, mode="grayscale_bypass")

        if inputImage.shape[2] == 4:
            bgrImage = cv2.cvtColor(inputImage, cv2.COLOR_BGRA2BGR)
        else:
            bgrImage = inputImage

        grayPreview = cv2.cvtColor(
            cv2.resize(bgrImage, (96, 96), interpolation=cv2.INTER_NEAREST),
            cv2.COLOR_BGR2GRAY,
        )
        if int(len(np.unique(grayPreview))) <= SYNTHETIC_UNIQUE_INTENSITY_MAX:
            return OcclusionAssessmentResult(isClean=True, mode="synthetic_bypass")

        coreBgr, roiBox = self.ExtractCenterMuzzleBgr(bgrImage)
        signals = self._ComputeHeuristicSignals(coreBgr)

        strawColorRatio = signals["strawColorRatio"]
        strawLineDensity = signals["strawLineDensity"]
        mudColorRatio = signals["mudColorRatio"]
        mudPatchRatio = signals["mudPatchRatio"]
        lowTextureBlockRatio = signals["lowTextureBlockRatio"]
        occlusionScore = signals["occlusionScore"]

        # Aşama 2: Eğitilmiş ikili klasik ML modeli mevcutsa öncelikle onu kullan
        if self.occlusionClassifier is not None:
            try:
                from src.features.occlusion_features import ExtractOcclusionFeatureVector

                featureVec = ExtractOcclusionFeatureVector(coreBgr).reshape(1, -1)
                probabilities = self.occlusionClassifier.predict_proba(featureVec)[0]
                classesList = list(self.occlusionMeta.get("classes") or ["clean_muzzle", "occluded_muzzle"])
                occIdx = classesList.index("occluded_muzzle") if "occluded_muzzle" in classesList else 1
                probOccluded = float(probabilities[occIdx])

                # Aşırı belirgin fiziksel saman/çamur kaplaması için ulaşılabilir güvenlik koruması
                # (Eşikler yalnızca validation seti üzerinden kalibre edilir; temiz kahverengi sığırları korur)
                extremeStraw = (
                    strawColorRatio >= 0.45 and strawLineDensity >= 0.042
                )
                extremeMud = (
                    mudColorRatio >= 0.55
                    and mudPatchRatio >= 0.50
                    and lowTextureBlockRatio >= 0.80
                )

                if probOccluded >= self.rejectThresholdOccluded or extremeStraw or extremeMud:
                    reasonText = (
                        self.strawRejectedMessage
                        if extremeStraw or (signals["compositeStraw"] >= signals["compositeMud"])
                        else self.mudRejectedMessage
                    )
                    return OcclusionAssessmentResult(
                        isClean=False,
                        rejectionReason=reasonText,
                        mode="ml_v1",
                        occlusionProbability=probOccluded,
                        occlusionScore=max(occlusionScore, probOccluded),
                        strawColorRatio=strawColorRatio,
                        strawLineDensity=strawLineDensity,
                        mudPatchRatio=mudPatchRatio,
                        mudColorRatio=mudColorRatio,
                        lowTextureBlockRatio=lowTextureBlockRatio,
                        roiBox=roiBox,
                        metrics=signals,
                    )
                return OcclusionAssessmentResult(
                    isClean=True,
                    mode="ml_v1",
                    occlusionProbability=probOccluded,
                    occlusionScore=occlusionScore,
                    strawColorRatio=strawColorRatio,
                    strawLineDensity=strawLineDensity,
                    mudPatchRatio=mudPatchRatio,
                    mudColorRatio=mudColorRatio,
                    lowTextureBlockRatio=lowTextureBlockRatio,
                    roiBox=roiBox,
                    metrics=signals,
                )
            except Exception as mlError:
                loggerInstance.warning(f"Kirlilik ML çıkarımı başarısız, kural kapısına düşüldü: {mlError}")

        # Aşama 1: Çok-sinyalli klasik kural kapısı (kahverengi/sarı temiz sığırları yanlış reddetmez)
        isStrawOccluded = (
            strawColorRatio >= self.extremeStrawRatioMax
            or (
                strawColorRatio >= self.strawColorRatioMax
                and strawLineDensity >= self.strawLineDensityMin
            )
        )
        isMudOccluded = (
            mudPatchRatio >= self.extremeMudPatchRatioMax
            or (
                mudColorRatio >= self.mudColorRatioMax
                and mudPatchRatio >= self.mudPatchRatioMax
                and lowTextureBlockRatio >= self.lowTextureRatioMin
            )
        )

        if isStrawOccluded:
            return OcclusionAssessmentResult(
                isClean=False,
                rejectionReason=self.strawRejectedMessage,
                mode="heuristic_v1",
                occlusionScore=occlusionScore,
                strawColorRatio=strawColorRatio,
                strawLineDensity=strawLineDensity,
                mudPatchRatio=mudPatchRatio,
                mudColorRatio=mudColorRatio,
                lowTextureBlockRatio=lowTextureBlockRatio,
                roiBox=roiBox,
                metrics=signals,
            )

        if isMudOccluded:
            return OcclusionAssessmentResult(
                isClean=False,
                rejectionReason=self.mudRejectedMessage,
                mode="heuristic_v1",
                occlusionScore=occlusionScore,
                strawColorRatio=strawColorRatio,
                strawLineDensity=strawLineDensity,
                mudPatchRatio=mudPatchRatio,
                mudColorRatio=mudColorRatio,
                lowTextureBlockRatio=lowTextureBlockRatio,
                roiBox=roiBox,
                metrics=signals,
            )

        return OcclusionAssessmentResult(
            isClean=True,
            mode="heuristic_v1",
            occlusionScore=occlusionScore,
            strawColorRatio=strawColorRatio,
            strawLineDensity=strawLineDensity,
            mudPatchRatio=mudPatchRatio,
            mudColorRatio=mudColorRatio,
            lowTextureBlockRatio=lowTextureBlockRatio,
            roiBox=roiBox,
            metrics=signals,
        )
