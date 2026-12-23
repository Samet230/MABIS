"""ZooID (MABIS) - Kayıt İçi Aynı-Birey Biyometrik Tutarlılık Denetleyicisi.

Varyant A (saf klasik görüntü işleme ve mevcut MatchingEngine):
Aynı kayıt oturumunda yüklenen N >= 2 kaliteli ve aynı türdeki karelerin gerçekten
aynı bireye ait olup olmadığını bağlı graf (connected component) yöntemiyle doğrular.
Böylece aynı türden farklı hayvan fotoğraflarının tek bir animal_id altında karma
şablon (template poisoning) oluşturması engellenir; aynı hayvanın farklı açılardan
(sol - ön - sağ) çekilmiş gerçek fotoğrafları ise güvenle kabul edilir.
"""

from collections import deque
from dataclasses import dataclass, field
from pathlib import Path
import threading
from typing import Any, Dict, Final, List, Optional, Tuple
import cv2
import joblib
import numpy as np
import yaml

from src.enrollment.pair_consistency_features import (
    PAIR_FEATURE_NAMES,
    BuildPairConsistencyFeatureVector,
    ComputePairwiseGeometryStats,
    ExtractUnaryConsistencySignature,
    UnaryConsistencySignature,
)
from src.features.feature_extractor import UnifiedFeatureExtractor
from src.features.hybrid_extractor import (
    HYBRID_KEY_ORB_ROI,
    HYBRID_KEY_SIFT_FULL,
    HYBRID_KEY_SIFT_ROI,
)
from src.matching.matcher import MatchingEngine
from src.utils.config import (
    METHOD_GLCM,
    METHOD_HYBRID,
    METHOD_LBP,
    METHOD_LBP_GLCM,
    METHOD_ORB,
    METHOD_SIFT,
)
from src.utils.logger import GetLogger

loggerInstance = GetLogger("EnrollmentConsistency")

DEFAULT_ENROLLMENT_CONFIG_PATH: Final[Path] = Path("configs/enrollment.yaml")
CONSISTENCY_HIST_SIZE_PX: Final[int] = 128
CONSISTENCY_HIST_H_BINS: Final[int] = 16
CONSISTENCY_HIST_SV_BINS: Final[int] = 8
CONSISTENCY_HIST_AB_BINS: Final[int] = 16
CONSISTENCY_EPSILON: Final[float] = 1e-10
DEFAULT_HYBRID_SCALE_FACTOR: Final[float] = 10.0
DEFAULT_V2_RULE_NAME: Final[str] = "connected_with_floor"
FG_LAB_BHATT_FEATURE_INDEX: Final[int] = PAIR_FEATURE_NAMES.index("fgLab3dBhatt")
LBP_2X2_FEATURE_INDEX: Final[int] = PAIR_FEATURE_NAMES.index("lbp2x2Chi2MaxFlip")

_MODEL_CACHE_LOCK: Final[threading.Lock] = threading.Lock()
_CACHED_V2_MODELS: Dict[str, Dict[str, Any]] = {}

CONSISTENCY_KEY_TAG: Final[str] = "farklı hayvana"
DEFAULT_HYBRID_PAIR_THRESHOLDS: Final[Dict[str, float]] = {
    "cattle": 0.05,
    "cat": 0.04,
    "dog": 0.025,
}
DEFAULT_ORB_PAIR_THRESHOLDS: Final[Dict[str, float]] = {
    "cattle": 0.05,
    "cat": 0.04,
    "dog": 0.025,
}
DEFAULT_TEXTURE_PAIR_THRESHOLD: Final[float] = 0.70

OUTLIER_SHOT_REJECTION_TEMPLATE: Final[str] = (
    "Kare #{shotIndex} diğer fotoğraflarla aynı hayvana ait görünmüyor. "
    "Lütfen aynı hayvanın farklı açıdan çekilmiş bir fotoğrafını ekleyin."
)
ALL_DIFFERENT_SUMMARY_TEMPLATE: Final[str] = (
    "Kayıt reddedildi: Yüklenen fotoğraflar farklı hayvanlara ait görünüyor. "
    "Tek bir kayıt için en az {minShotsRequired} fotoğraf aynı hayvana ait olmalıdır."
)
PARTIAL_OUTLIER_SUMMARY_TEMPLATE: Final[str] = (
    "Kayıt reddedildi: {outlierLabel} fotoğraf diğer karelerle aynı hayvana ait görünmüyor. "
    "Lütfen aynı hayvanın farklı açılardan en az {minShotsRequired} fotoğrafını yükleyin."
)


def ComputeAppearanceHistogram(imageBgr: np.ndarray) -> np.ndarray:
    """Klasik HSV + CIELAB renk dağılımı histogramını hesaplar ve normalize eder."""
    if imageBgr is None or imageBgr.size == 0:
        totalBins = (
            CONSISTENCY_HIST_H_BINS
            + (2 * CONSISTENCY_HIST_SV_BINS)
            + (2 * CONSISTENCY_HIST_AB_BINS)
        )
        return np.zeros(totalBins, dtype=np.float32)

    if imageBgr.ndim == 2:
        bgrImage = cv2.cvtColor(imageBgr, cv2.COLOR_GRAY2BGR)
    else:
        bgrImage = imageBgr

    resizedImage = cv2.resize(
        bgrImage,
        (CONSISTENCY_HIST_SIZE_PX, CONSISTENCY_HIST_SIZE_PX),
        interpolation=cv2.INTER_AREA,
    )
    hsvImage = cv2.cvtColor(resizedImage, cv2.COLOR_BGR2HSV)
    labImage = cv2.cvtColor(resizedImage, cv2.COLOR_BGR2LAB)

    histHue = cv2.calcHist([hsvImage], [0], None, [CONSISTENCY_HIST_H_BINS], [0, 180]).ravel()
    histSat = cv2.calcHist([hsvImage], [1], None, [CONSISTENCY_HIST_SV_BINS], [0, 256]).ravel()
    histVal = cv2.calcHist([hsvImage], [2], None, [CONSISTENCY_HIST_SV_BINS], [0, 256]).ravel()
    histLabA = cv2.calcHist([labImage], [1], None, [CONSISTENCY_HIST_AB_BINS], [0, 256]).ravel()
    histLabB = cv2.calcHist([labImage], [2], None, [CONSISTENCY_HIST_AB_BINS], [0, 256]).ravel()

    normalizedParts: List[np.ndarray] = []
    for rawHistogram in (histHue, histSat, histVal, histLabA, histLabB):
        denom = float(np.sum(rawHistogram) + CONSISTENCY_EPSILON)
        normalizedParts.append(rawHistogram.astype(np.float32) / denom)
    return np.concatenate(normalizedParts).astype(np.float32)


def ComputeHistogramBhattacharyyaSimilarity(
    vectorAlpha: np.ndarray,
    vectorBeta: np.ndarray,
) -> float:
    """İki normalize HSV+Lab histogramı arasında ortalama Bhattacharyya benzerliği döndürür."""
    sliceLengths = (
        CONSISTENCY_HIST_H_BINS,
        CONSISTENCY_HIST_SV_BINS,
        CONSISTENCY_HIST_SV_BINS,
        CONSISTENCY_HIST_AB_BINS,
        CONSISTENCY_HIST_AB_BINS,
    )
    offset = 0
    channelScores: List[float] = []
    for segmentLength in sliceLengths:
        segmentAlpha = vectorAlpha[offset : offset + segmentLength]
        segmentBeta = vectorBeta[offset : offset + segmentLength]
        offset += segmentLength
        bhattacharyyaCoeff = float(
            np.sum(np.sqrt(np.maximum(segmentAlpha, 0.0) * np.maximum(segmentBeta, 0.0)))
        )
        channelScores.append(max(0.0, min(1.0, bhattacharyyaCoeff)))
    return float(np.mean(channelScores)) if channelScores else 0.0


def ComputeChiSquareSimilarity(vectorAlpha: np.ndarray, vectorBeta: np.ndarray) -> float:
    """İki 1D doku histogramı arasındaki Ki-Kare tabanlı benzerlik skorunu döndürür [0, 1]."""
    distanceValue = MatchingEngine.CalculateChiSquareDistance(vectorAlpha, vectorBeta)
    return float(1.0 / (1.0 + max(0.0, distanceValue)))


def FindLargestConnectedComponent(
    nodeIndices: List[int],
    weightedEdges: List[Tuple[int, int, float]],
) -> Tuple[List[int], List[int]]:
    """Yönsüz grafta en büyük bağlı bileşeni deterministik BFS ile bulur.

    Eşit boyutlu bileşenlerde toplam kenar ağırlığı daha yüksek olan (yine eşitse
    daha erken kare indeksini içeren) bileşen seçilir.
    """
    adjacencyMap: Dict[int, List[Tuple[int, float]]] = {nodeIdx: [] for nodeIdx in nodeIndices}
    for nodeAlpha, nodeBeta, edgeWeight in weightedEdges:
        if nodeAlpha in adjacencyMap and nodeBeta in adjacencyMap:
            adjacencyMap[nodeAlpha].append((nodeBeta, edgeWeight))
            adjacencyMap[nodeBeta].append((nodeAlpha, edgeWeight))

    visitedNodes = set()
    components: List[Tuple[List[int], float]] = []

    for startNode in sorted(nodeIndices):
        if startNode in visitedNodes:
            continue
        queue: deque[int] = deque([startNode])
        visitedNodes.add(startNode)
        componentNodes: List[int] = []
        edgeWeightSum = 0.0

        while queue:
            currentNode = queue.popleft()
            componentNodes.append(currentNode)
            for neighborNode, edgeWeight in adjacencyMap[currentNode]:
                edgeWeightSum += edgeWeight
                if neighborNode not in visitedNodes:
                    visitedNodes.add(neighborNode)
                    queue.append(neighborNode)

        componentNodes.sort()
        components.append((componentNodes, edgeWeightSum * 0.5))

    if not components:
        return [], []

    components.sort(
        key=lambda item: (len(item[0]), item[1], -item[0][0]),
        reverse=True,
    )
    primaryCluster = components[0][0]
    primarySet = set(primaryCluster)
    outlierIndices = sorted(nodeIdx for nodeIdx in nodeIndices if nodeIdx not in primarySet)
    return primaryCluster, outlierIndices


def EnforcePairwiseFloorOnCluster(
    nodeIndices: List[int],
    primaryCluster: List[int],
    pairProbabilityMap: Dict[Tuple[int, int], float],
    minPairFloor: float,
    minShotsRequired: int,
    ruleName: str,
) -> Tuple[List[int], List[int]]:
    """Seçilen bağlı bileşende tüm çiftlerin asgari taban olasılığını (veya clique şartını) uygular.

    clique_all_pairs modunda tüm çiftler eşik/taban üstünde olmalıdır.
    connected_with_floor modunda küme içindeki en düşük olasılıklı çift minPairFloor
    altındaysa en zayıf ortalama bağlantıya sahip kare iteratif olarak elenir.
    """
    activeCluster = sorted(primaryCluster)

    def GetPairProb(nodeAlpha: int, nodeBeta: int) -> float:
        pairKey = (nodeAlpha, nodeBeta) if nodeAlpha <= nodeBeta else (nodeBeta, nodeAlpha)
        return float(pairProbabilityMap.get(pairKey, 0.0))

    def ClusterSatisfiesRule(clusterNodes: List[int]) -> bool:
        if len(clusterNodes) < 2:
            return True
        for idxAlpha in range(len(clusterNodes)):
            for idxBeta in range(idxAlpha + 1, len(clusterNodes)):
                if GetPairProb(clusterNodes[idxAlpha], clusterNodes[idxBeta]) < minPairFloor:
                    return False
        return True

    while len(activeCluster) >= 2 and not ClusterSatisfiesRule(activeCluster):
        # En düşük ortalama olasılığa sahip kareyi ele (eşitlikte daha yüksek indeks)
        weakestNode = min(
            activeCluster,
            key=lambda nodeIdx: (
                float(
                    np.mean(
                        [
                            GetPairProb(nodeIdx, otherIdx)
                            for otherIdx in activeCluster
                            if otherIdx != nodeIdx
                        ]
                    )
                ),
                -nodeIdx,
            ),
        )
        activeCluster.remove(weakestNode)

    # Kural sağlanamadığında 3'lü çekimde tüm farklılık mesajı veya en zayıf ayrım korunur
    if len(activeCluster) < minShotsRequired and ruleName in (
        "clique_all_pairs",
        "connected_with_floor",
    ):
        activeSet = set(activeCluster)
        outlierIndices = sorted(nodeIdx for nodeIdx in nodeIndices if nodeIdx not in activeSet)
        return activeCluster, outlierIndices

    activeSet = set(activeCluster)
    outlierIndices = sorted(nodeIdx for nodeIdx in nodeIndices if nodeIdx not in activeSet)
    return activeCluster, outlierIndices


def LoadCachedConsistencyModel(modelPath: Path) -> Optional[Dict[str, Any]]:
    """v2 tutarlılık joblib model paketini iş parçacığı güvenli önbellek üzerinden yükler."""
    resolvedKey = str(modelPath.resolve())
    with _MODEL_CACHE_LOCK:
        cachedBundle = _CACHED_V2_MODELS.get(resolvedKey)
        if cachedBundle is not None:
            return cachedBundle

    if not modelPath.is_file():
        loggerInstance.warning(
            f"v2 tutarlılık model dosyası bulunamadı ({modelPath}); klasik yedek kurala düşülüyor."
        )
        return None

    try:
        loadedBundle = joblib.load(modelPath)
        if not isinstance(loadedBundle, dict) or "model" not in loadedBundle:
            loggerInstance.error(
                f"v2 tutarlılık model paketi geçersiz biçimde ({modelPath})."
            )
            return None
        with _MODEL_CACHE_LOCK:
            _CACHED_V2_MODELS[resolvedKey] = loadedBundle
        loggerInstance.info(
            f"v2 tutarlılık modeli yüklendi: {modelPath.name} "
            f"(model={loadedBundle.get('modelName')}, rule={loadedBundle.get('ruleName')}, "
            f"thr={loadedBundle.get('edgeThreshold')}, floor={loadedBundle.get('minPairFloor')})"
        )
        return loadedBundle
    except Exception as loadError:
        loggerInstance.error(
            f"v2 tutarlılık modeli yüklenemedi ({modelPath}): {loadError}"
        )
        return None


@dataclass
class CandidateEnrollmentShot:
    """Tutarlılık denetimine giren tekil onaylanmış kayıt karesi."""

    shotIndex: int
    originalImage: np.ndarray
    preprocessedRoi: np.ndarray
    primaryFeature: np.ndarray
    auxFeaturesMap: Optional[Dict[str, np.ndarray]] = None


@dataclass
class PairwiseShotScore:
    """İki aday kare arasındaki simetrik biyometrik tutarlılık ölçümü."""

    shotIndexAlpha: int
    shotIndexBeta: int
    similarityScore: float
    hybridScore: float
    colorSimilarity: Optional[float] = None
    lbpSimilarity: Optional[float] = None
    isConnected: bool = False

    def ToDictionary(self) -> Dict[str, Any]:
        """Sözlük formatına dönüştürür."""
        return {
            "shotIndexAlpha": self.shotIndexAlpha,
            "shotIndexBeta": self.shotIndexBeta,
            "similarityScore": round(self.similarityScore, 4),
            "hybridScore": round(self.hybridScore, 4),
            "colorSimilarity": (
                round(self.colorSimilarity, 4) if self.colorSimilarity is not None else None
            ),
            "lbpSimilarity": (
                round(self.lbpSimilarity, 4) if self.lbpSimilarity is not None else None
            ),
            "isConnected": self.isConnected,
        }


@dataclass
class ConsistencyAssessmentResult:
    """Kayıt içi aynı-birey tutarlılık kontrolü toplu sonucu."""

    isConsistent: bool
    metricMode: str
    thresholdApplied: float
    largestClusterShotIndices: List[int] = field(default_factory=list)
    outlierShotIndices: List[int] = field(default_factory=list)
    summaryMessage: Optional[str] = None
    shotRejectionMessages: Dict[int, str] = field(default_factory=dict)
    pairwiseScores: List[PairwiseShotScore] = field(default_factory=list)

    def ToDictionary(self) -> Dict[str, Any]:
        """Sözlük formatına dönüştürür."""
        return {
            "isConsistent": self.isConsistent,
            "metricMode": self.metricMode,
            "thresholdApplied": round(self.thresholdApplied, 4),
            "largestClusterShotIndices": self.largestClusterShotIndices,
            "outlierShotIndices": self.outlierShotIndices,
            "summaryMessage": self.summaryMessage,
            "pairwiseScores": [item.ToDictionary() for item in self.pairwiseScores],
        }


class EnrollmentConsistencyChecker:
    """Çoklu kare kayıtta aynı hayvana ait olma tutarlılığını bağlı graf ile denetler."""

    def __init__(
        self,
        configFilePath: Path = DEFAULT_ENROLLMENT_CONFIG_PATH,
        matchingEngine: Optional[MatchingEngine] = None,
        featureExtractor: Optional[UnifiedFeatureExtractor] = None,
    ) -> None:
        """Tutarlılık denetleyicisini yapılandırır ve bağımlılıkları bağlar."""
        self.configFilePath = Path(configFilePath).resolve()
        self.matchingEngine = matchingEngine or MatchingEngine()
        self.featureExtractor = featureExtractor or UnifiedFeatureExtractor()

        self.enabled: bool = True
        self.requireConnectedComponent: bool = True
        self.speciesConfigs: Dict[str, Dict[str, Any]] = {}
        self.texturePairThreshold: float = DEFAULT_TEXTURE_PAIR_THRESHOLD
        self.LoadConfiguration()

    def LoadConfiguration(self) -> None:
        """YAML dosyasından tür bazlı kayıt tutarlılık ayarlarını yükler."""
        if not self.configFilePath.is_file():
            loggerInstance.warning(
                f"Tutarlılık konfigürasyonu bulunamadı ({self.configFilePath}), varsayılanlar devrede."
            )
            return

        try:
            with open(self.configFilePath, "r", encoding="utf-8") as yamlFile:
                yamlData: Dict[str, Any] = yaml.safe_load(yamlFile) or {}

            consistencyBlock = yamlData.get("consistency_check", {}) or {}
            self.enabled = bool(consistencyBlock.get("enabled", True))
            self.requireConnectedComponent = bool(
                consistencyBlock.get("require_connected_component", True)
            )
            self.texturePairThreshold = float(
                consistencyBlock.get("texture_min_pair_score", DEFAULT_TEXTURE_PAIR_THRESHOLD)
            )
            rawSpeciesConfigs = consistencyBlock.get("species", {}) or {}
            self.speciesConfigs = {
                str(speciesKey).strip().lower(): dict(cfgVal or {})
                for speciesKey, cfgVal in rawSpeciesConfigs.items()
            }
        except Exception as configError:
            loggerInstance.error(
                f"Tutarlılık konfigürasyonu okunamadı ({self.configFilePath}): {configError}"
            )

    def _GetSpeciesConfig(self, speciesName: str) -> Dict[str, Any]:
        """İlgili türün tutarlılık yapılandırmasını döndürür."""
        cleanSpecies = speciesName.strip().lower()
        return self.speciesConfigs.get(cleanSpecies, {})

    def _ResolveV2ModelPath(self, rawPathStr: str) -> Path:
        """YAML'daki göreli model yolunu proje köküne göre güvenli biçimde çözer."""
        candidatePath = Path(rawPathStr)
        if candidatePath.is_absolute():
            return candidatePath
        projectRoot = self.configFilePath.parent.parent
        rootedPath = projectRoot / candidatePath
        if rootedPath.is_file():
            return rootedPath
        return candidatePath

    def _TryLoadV2ModelBundle(
        self,
        speciesCfg: Dict[str, Any],
        featureMethod: str,
    ) -> Optional[Dict[str, Any]]:
        """Tür yapılandırmasında aktif bir v2 model varsa önbellekten döndürür."""
        if featureMethod != METHOD_HYBRID:
            return None
        if not bool(speciesCfg.get("v2_enabled", True)):
            return None
        rawModelPath = str(speciesCfg.get("v2_model_path", "")).strip()
        if not rawModelPath:
            return None
        resolvedPath = self._ResolveV2ModelPath(rawModelPath)
        return LoadCachedConsistencyModel(resolvedPath)

    def _EvaluateV2HybridSet(
        self,
        candidateShots: List[CandidateEnrollmentShot],
        speciesName: str,
        speciesCfg: Dict[str, Any],
        modelBundle: Dict[str, Any],
        minShotsRequired: int,
    ) -> ConsistencyAssessmentResult:
        """51 boyutlu klasik ikili öznitelik ve v2 sınıflandırıcı ile tutarlılık denetimi yapar."""
        nodeIndices = [shotItem.shotIndex for shotItem in candidateShots]
        modelObject = modelBundle["model"]
        expectedFeatures = list(modelBundle.get("featureNames", PAIR_FEATURE_NAMES))
        ruleName = str(
            speciesCfg.get("v2_rule", modelBundle.get("ruleName", DEFAULT_V2_RULE_NAME))
        ).strip().lower()
        edgeThreshold = float(
            speciesCfg.get("v2_edge_threshold", modelBundle.get("edgeThreshold", 0.50))
        )
        rawFloor = speciesCfg.get("v2_min_pair_floor", modelBundle.get("minPairFloor"))
        if ruleName == "clique_all_pairs":
            minPairFloor = edgeThreshold
        elif rawFloor is not None:
            minPairFloor = float(rawFloor)
        else:
            minPairFloor = edgeThreshold

        bundleWeights = modelBundle.get("hybridWeights")
        if isinstance(bundleWeights, dict) and bundleWeights:
            hybridWeights = {str(k): float(v) for k, v in bundleWeights.items()}
        else:
            hybridWeights = self.matchingEngine.GetHybridWeights(speciesName)

        unarySigCache: Dict[int, UnaryConsistencySignature] = {}
        hybridBundleCache: Dict[int, Dict[str, np.ndarray]] = {}
        for shotItem in candidateShots:
            unarySigCache[shotItem.shotIndex] = ExtractUnaryConsistencySignature(
                shotItem.originalImage
            )
            hybridBundleCache[shotItem.shotIndex] = self._BuildHybridBundleDict(shotItem)

        pairKeysOrder: List[Tuple[int, int]] = []
        featureRows: List[np.ndarray] = []
        hybridMeans: List[float] = []

        for idxAlpha in range(len(candidateShots)):
            for idxBeta in range(idxAlpha + 1, len(candidateShots)):
                shotAlpha = candidateShots[idxAlpha]
                shotBeta = candidateShots[idxBeta]
                orbStats, siftRoiStats, siftFullStats, hybridMean, hybridMax, hybridMin = (
                    ComputePairwiseGeometryStats(
                        hybridBundleCache[shotAlpha.shotIndex],
                        hybridBundleCache[shotBeta.shotIndex],
                        hybridWeights,
                    )
                )
                featureVec = BuildPairConsistencyFeatureVector(
                    sigAlpha=unarySigCache[shotAlpha.shotIndex],
                    sigBeta=unarySigCache[shotBeta.shotIndex],
                    orbStats=orbStats,
                    siftRoiStats=siftRoiStats,
                    siftFullStats=siftFullStats,
                    hybridMean=hybridMean,
                    hybridMax=hybridMax,
                    hybridMin=hybridMin,
                )
                if featureVec.shape[0] != len(expectedFeatures):
                    raise ValueError(
                        f"v2 tutarlılık öznitelik boyutu uyumsuz: "
                        f"beklenen={len(expectedFeatures)}, gelen={featureVec.shape[0]}"
                    )
                pairKeysOrder.append((shotAlpha.shotIndex, shotBeta.shotIndex))
                featureRows.append(featureVec)
                hybridMeans.append(hybridMean)

        featureMatrix = np.stack(featureRows, axis=0)
        probabilities = modelObject.predict_proba(featureMatrix)[:, 1]

        pairwiseScores: List[PairwiseShotScore] = []
        weightedEdges: List[Tuple[int, int, float]] = []
        pairProbabilityMap: Dict[Tuple[int, int], float] = {}

        for pairIdx, (shotIdxAlpha, shotIdxBeta) in enumerate(pairKeysOrder):
            pairProb = float(probabilities[pairIdx])
            vecItem = featureRows[pairIdx]
            orderedKey = (
                (shotIdxAlpha, shotIdxBeta)
                if shotIdxAlpha <= shotIdxBeta
                else (shotIdxBeta, shotIdxAlpha)
            )
            pairProbabilityMap[orderedKey] = pairProb
            isEdgeConnected = pairProb >= edgeThreshold
            if isEdgeConnected:
                weightedEdges.append((shotIdxAlpha, shotIdxBeta, pairProb))

            pairwiseScores.append(
                PairwiseShotScore(
                    shotIndexAlpha=shotIdxAlpha,
                    shotIndexBeta=shotIdxBeta,
                    similarityScore=pairProb,
                    hybridScore=float(hybridMeans[pairIdx]),
                    colorSimilarity=float(vecItem[FG_LAB_BHATT_FEATURE_INDEX]),
                    lbpSimilarity=float(vecItem[LBP_2X2_FEATURE_INDEX]),
                    isConnected=isEdgeConnected,
                )
            )

        if self.requireConnectedComponent:
            initialCluster, _ = FindLargestConnectedComponent(
                nodeIndices=nodeIndices,
                weightedEdges=weightedEdges,
            )
            primaryCluster, outlierIndices = EnforcePairwiseFloorOnCluster(
                nodeIndices=nodeIndices,
                primaryCluster=initialCluster,
                pairProbabilityMap=pairProbabilityMap,
                minPairFloor=minPairFloor,
                minShotsRequired=minShotsRequired,
                ruleName=ruleName,
            )
        else:
            primaryCluster = sorted(nodeIndices)
            outlierIndices = []

        activeMetricMode = f"hybrid_v2_{ruleName}"
        shotRejectionMessages: Dict[int, str] = {
            outlierIdx: OUTLIER_SHOT_REJECTION_TEMPLATE.format(shotIndex=outlierIdx)
            for outlierIdx in outlierIndices
        }
        isConsistent = len(primaryCluster) >= minShotsRequired
        summaryMessage: Optional[str] = None
        if not isConsistent:
            if len(primaryCluster) <= 1 or len(outlierIndices) >= (len(nodeIndices) - 1):
                summaryMessage = ALL_DIFFERENT_SUMMARY_TEMPLATE.format(
                    minShotsRequired=minShotsRequired
                )
            else:
                outlierLabel = ", ".join(f"{idx}." for idx in outlierIndices)
                summaryMessage = PARTIAL_OUTLIER_SUMMARY_TEMPLATE.format(
                    outlierLabel=outlierLabel,
                    minShotsRequired=minShotsRequired,
                )

        probLog = [round(float(p), 4) for p in probabilities]
        loggerInstance.info(
            f"Kayıt içi tutarlılık ({speciesName}, {activeMetricMode}, eşik={edgeThreshold:.4f}, "
            f"taban={minPairFloor:.4f}, olasılıklar={probLog}): "
            f"küme={primaryCluster}, elenen={outlierIndices} -> {'GEÇTİ' if isConsistent else 'RET'}"
        )

        return ConsistencyAssessmentResult(
            isConsistent=isConsistent,
            metricMode=activeMetricMode,
            thresholdApplied=edgeThreshold,
            largestClusterShotIndices=primaryCluster,
            outlierShotIndices=outlierIndices,
            summaryMessage=summaryMessage,
            shotRejectionMessages=shotRejectionMessages,
            pairwiseScores=pairwiseScores,
        )

    def _ComputeSymmetricHybridScore(
        self,
        shotAlpha: CandidateEnrollmentShot,
        shotBeta: CandidateEnrollmentShot,
        speciesName: str,
        aggregationMode: str,
    ) -> float:
        """İki kare arasında çift yönlü MatchHybrid skorunu birleştirir."""
        bundleAlpha = self._BuildHybridBundleDict(shotAlpha)
        bundleBeta = self._BuildHybridBundleDict(shotBeta)

        auxAlpha = {
            key: bundleAlpha[key]
            for key in (HYBRID_KEY_SIFT_ROI, HYBRID_KEY_SIFT_FULL)
            if key in bundleAlpha
        }
        auxBeta = {
            key: bundleBeta[key]
            for key in (HYBRID_KEY_SIFT_ROI, HYBRID_KEY_SIFT_FULL)
            if key in bundleBeta
        }

        recordBeta = [
            (
                f"shot_{shotBeta.shotIndex}",
                bundleBeta.get(HYBRID_KEY_ORB_ROI, shotBeta.primaryFeature),
                {},
                auxBeta,
            )
        ]
        recordAlpha = [
            (
                f"shot_{shotAlpha.shotIndex}",
                bundleAlpha.get(HYBRID_KEY_ORB_ROI, shotAlpha.primaryFeature),
                {},
                auxAlpha,
            )
        ]

        fwdMatches = self.matchingEngine.MatchHybrid(
            queryFeatures=bundleAlpha,
            candidateHybridRecords=recordBeta,
            speciesName=speciesName,
            topK=1,
        )
        bwdMatches = self.matchingEngine.MatchHybrid(
            queryFeatures=bundleBeta,
            candidateHybridRecords=recordAlpha,
            speciesName=speciesName,
            topK=1,
        )
        scoreFwd = float(fwdMatches[0][1]) if fwdMatches else 0.0
        scoreBwd = float(bwdMatches[0][1]) if bwdMatches else 0.0
        if aggregationMode == "max":
            return max(scoreFwd, scoreBwd)
        return 0.5 * (scoreFwd + scoreBwd)

    @staticmethod
    def _BuildHybridBundleDict(shotItem: CandidateEnrollmentShot) -> Dict[str, np.ndarray]:
        """Tekil kareden MatchHybrid uyumlu sözlük oluşturur."""
        bundleDict: Dict[str, np.ndarray] = {HYBRID_KEY_ORB_ROI: shotItem.primaryFeature}
        if shotItem.auxFeaturesMap:
            for auxKey in (HYBRID_KEY_SIFT_ROI, HYBRID_KEY_SIFT_FULL):
                auxMatrix = shotItem.auxFeaturesMap.get(auxKey)
                if auxMatrix is not None and auxMatrix.size > 0:
                    bundleDict[auxKey] = auxMatrix
        return bundleDict

    def _ComputeSymmetricDescriptorScore(
        self,
        shotAlpha: CandidateEnrollmentShot,
        shotBeta: CandidateEnrollmentShot,
        aggregationMode: str,
    ) -> float:
        """ORB veya SIFT gibi tekil tanımlayıcı matrislerinde çift yönlü skor hesaplar."""
        fwdMatches = self.matchingEngine.MatchDescriptors(
            queryDescriptors=shotAlpha.primaryFeature,
            candidateRecords=[(f"shot_{shotBeta.shotIndex}", shotBeta.primaryFeature, {})],
            topK=1,
        )
        bwdMatches = self.matchingEngine.MatchDescriptors(
            queryDescriptors=shotBeta.primaryFeature,
            candidateRecords=[(f"shot_{shotAlpha.shotIndex}", shotAlpha.primaryFeature, {})],
            topK=1,
        )
        scoreFwd = float(fwdMatches[0][1]) if fwdMatches else 0.0
        scoreBwd = float(bwdMatches[0][1]) if bwdMatches else 0.0
        if aggregationMode == "max":
            return max(scoreFwd, scoreBwd)
        return 0.5 * (scoreFwd + scoreBwd)

    def _EvaluatePair(
        self,
        shotAlpha: CandidateEnrollmentShot,
        shotBeta: CandidateEnrollmentShot,
        speciesName: str,
        featureMethod: str,
        colorHistCache: Dict[int, np.ndarray],
        lbpVectorCache: Dict[int, np.ndarray],
    ) -> Tuple[PairwiseShotScore, float, str]:
        """İki kare arasındaki skor, geçerli eşik ve metrik modunu döndürür."""
        cleanSpecies = speciesName.strip().lower()
        speciesCfg = self._GetSpeciesConfig(cleanSpecies)

        if featureMethod == METHOD_HYBRID:
            aggregationMode = str(speciesCfg.get("hybrid_aggregation", "mean")).lower()
            hybridScore = self._ComputeSymmetricHybridScore(
                shotAlpha, shotBeta, cleanSpecies, aggregationMode
            )
            hybridWeight = float(speciesCfg.get("composite_hybrid_weight", 1.0))
            colorWeight = float(speciesCfg.get("composite_color_weight", 0.0))
            lbpWeight = float(speciesCfg.get("composite_lbp_weight", 0.0))
            hybridScale = float(
                speciesCfg.get("composite_hybrid_scale", DEFAULT_HYBRID_SCALE_FACTOR)
            )
            thresholdValue = float(
                speciesCfg.get(
                    "hybrid_min_pair_score",
                    DEFAULT_HYBRID_PAIR_THRESHOLDS.get(cleanSpecies, 0.04),
                )
            )

            colorSim: Optional[float] = None
            lbpSim: Optional[float] = None
            usesComposite = (colorWeight > 0.0) or (lbpWeight > 0.0)

            if usesComposite:
                if colorWeight > 0.0:
                    colorSim = ComputeHistogramBhattacharyyaSimilarity(
                        colorHistCache[shotAlpha.shotIndex],
                        colorHistCache[shotBeta.shotIndex],
                    )
                if lbpWeight > 0.0:
                    lbpSim = ComputeChiSquareSimilarity(
                        lbpVectorCache[shotAlpha.shotIndex],
                        lbpVectorCache[shotBeta.shotIndex],
                    )
                scaledHybrid = max(0.0, min(1.0, hybridScore * hybridScale))
                totalScore = (
                    (hybridWeight * scaledHybrid)
                    + (colorWeight * (colorSim or 0.0))
                    + (lbpWeight * (lbpSim or 0.0))
                )
                metricMode = f"hybrid_composite_{aggregationMode}"
            else:
                totalScore = hybridScore
                metricMode = f"hybrid_{aggregationMode}"

            pairScore = PairwiseShotScore(
                shotIndexAlpha=shotAlpha.shotIndex,
                shotIndexBeta=shotBeta.shotIndex,
                similarityScore=totalScore,
                hybridScore=hybridScore,
                colorSimilarity=colorSim,
                lbpSimilarity=lbpSim,
                isConnected=(totalScore >= thresholdValue),
            )
            return pairScore, thresholdValue, metricMode

        if featureMethod in (METHOD_ORB, METHOD_SIFT):
            aggregationMode = str(speciesCfg.get("orb_aggregation", "mean")).lower()
            descScore = self._ComputeSymmetricDescriptorScore(
                shotAlpha, shotBeta, aggregationMode
            )
            thresholdValue = float(
                speciesCfg.get(
                    "orb_min_pair_score",
                    DEFAULT_ORB_PAIR_THRESHOLDS.get(cleanSpecies, 0.04),
                )
            )
            pairScore = PairwiseShotScore(
                shotIndexAlpha=shotAlpha.shotIndex,
                shotIndexBeta=shotBeta.shotIndex,
                similarityScore=descScore,
                hybridScore=descScore,
                isConnected=(descScore >= thresholdValue),
            )
            return pairScore, thresholdValue, f"{featureMethod}_{aggregationMode}"

        if featureMethod in (METHOD_LBP, METHOD_GLCM, METHOD_LBP_GLCM):
            textureSim = ComputeChiSquareSimilarity(
                shotAlpha.primaryFeature, shotBeta.primaryFeature
            )
            thresholdValue = float(
                speciesCfg.get("texture_min_pair_score", self.texturePairThreshold)
            )
            pairScore = PairwiseShotScore(
                shotIndexAlpha=shotAlpha.shotIndex,
                shotIndexBeta=shotBeta.shotIndex,
                similarityScore=textureSim,
                hybridScore=0.0,
                lbpSimilarity=textureSim,
                isConnected=(textureSim >= thresholdValue),
            )
            return pairScore, thresholdValue, f"texture_{featureMethod}"

        # Bilinmeyen bir öznitelik yöntemi için güvenli geçiş (engelleme yapma)
        return (
            PairwiseShotScore(
                shotIndexAlpha=shotAlpha.shotIndex,
                shotIndexBeta=shotBeta.shotIndex,
                similarityScore=1.0,
                hybridScore=0.0,
                isConnected=True,
            ),
            0.0,
            "passthrough",
        )

    def EvaluateShotConsistency(
        self,
        candidateShots: List[CandidateEnrollmentShot],
        speciesName: str,
        featureMethod: str,
        minShotsRequired: int,
    ) -> ConsistencyAssessmentResult:
        """Aday kayıt karelerinin aynı bireye ait olma tutarlılığını bağlı graf ile denetler."""
        nodeIndices = [shotItem.shotIndex for shotItem in candidateShots]
        if not self.enabled or len(candidateShots) < 2:
            return ConsistencyAssessmentResult(
                isConsistent=True,
                metricMode="skipped",
                thresholdApplied=0.0,
                largestClusterShotIndices=sorted(nodeIndices),
                outlierShotIndices=[],
            )

        cleanSpecies = speciesName.strip().lower()
        cleanMethod = featureMethod.strip().lower()
        speciesCfg = self._GetSpeciesConfig(cleanSpecies)

        if not bool(speciesCfg.get("enabled", True)):
            return ConsistencyAssessmentResult(
                isConsistent=True,
                metricMode="disabled_for_species",
                thresholdApplied=0.0,
                largestClusterShotIndices=sorted(nodeIndices),
                outlierShotIndices=[],
            )

        v2Bundle = self._TryLoadV2ModelBundle(speciesCfg=speciesCfg, featureMethod=cleanMethod)
        if v2Bundle is not None:
            try:
                return self._EvaluateV2HybridSet(
                    candidateShots=candidateShots,
                    speciesName=cleanSpecies,
                    speciesCfg=speciesCfg,
                    modelBundle=v2Bundle,
                    minShotsRequired=minShotsRequired,
                )
            except Exception as v2Error:
                loggerInstance.error(
                    f"v2 tutarlılık değerlendirmesi başarısız ({cleanSpecies}), "
                    f"klasik kompozit yedek kurala düşülüyor: {v2Error}"
                )

        colorHistCache: Dict[int, np.ndarray] = {}
        lbpVectorCache: Dict[int, np.ndarray] = {}
        if cleanMethod == METHOD_HYBRID:
            needsColor = float(speciesCfg.get("composite_color_weight", 0.0)) > 0.0
            needsLbp = float(speciesCfg.get("composite_lbp_weight", 0.0)) > 0.0
            for shotItem in candidateShots:
                if needsColor:
                    # Kalibrasyonla birebir uyum icin renkli orijinal goruntu kullanilir
                    colorHistCache[shotItem.shotIndex] = ComputeAppearanceHistogram(
                        shotItem.originalImage
                    )
                if needsLbp:
                    try:
                        lbpVectorCache[shotItem.shotIndex] = self.featureExtractor.ExtractFeatures(
                            shotItem.preprocessedRoi, method=METHOD_LBP
                        )
                    except Exception as lbpError:
                        loggerInstance.warning(
                            f"Tutarlılık LBP çıkarımı başarısız (kare #{shotItem.shotIndex}): {lbpError}"
                        )
                        lbpVectorCache[shotItem.shotIndex] = np.zeros(160, dtype=np.float32)

        pairwiseScores: List[PairwiseShotScore] = []
        weightedEdges: List[Tuple[int, int, float]] = []
        activeThreshold = 0.0
        activeMetricMode = cleanMethod

        for idxAlpha in range(len(candidateShots)):
            for idxBeta in range(idxAlpha + 1, len(candidateShots)):
                try:
                    pairResult, activeThreshold, activeMetricMode = self._EvaluatePair(
                        shotAlpha=candidateShots[idxAlpha],
                        shotBeta=candidateShots[idxBeta],
                        speciesName=cleanSpecies,
                        featureMethod=cleanMethod,
                        colorHistCache=colorHistCache,
                        lbpVectorCache=lbpVectorCache,
                    )
                    pairwiseScores.append(pairResult)
                    if pairResult.isConnected:
                        weightedEdges.append(
                            (
                                pairResult.shotIndexAlpha,
                                pairResult.shotIndexBeta,
                                pairResult.similarityScore,
                            )
                        )
                except Exception as pairError:
                    loggerInstance.warning(
                        f"İkili tutarlılık karşılaştırma hatası "
                        f"({candidateShots[idxAlpha].shotIndex} vs {candidateShots[idxBeta].shotIndex}): {pairError}"
                    )

        if self.requireConnectedComponent:
            primaryCluster, outlierIndices = FindLargestConnectedComponent(
                nodeIndices=nodeIndices,
                weightedEdges=weightedEdges,
            )
        else:
            primaryCluster = sorted(nodeIndices)
            outlierIndices = []

        shotRejectionMessages: Dict[int, str] = {
            outlierIdx: OUTLIER_SHOT_REJECTION_TEMPLATE.format(shotIndex=outlierIdx)
            for outlierIdx in outlierIndices
        }

        isConsistent = len(primaryCluster) >= minShotsRequired
        summaryMessage: Optional[str] = None
        if not isConsistent:
            if len(primaryCluster) <= 1 or len(outlierIndices) >= (len(nodeIndices) - 1):
                summaryMessage = ALL_DIFFERENT_SUMMARY_TEMPLATE.format(
                    minShotsRequired=minShotsRequired
                )
            else:
                outlierLabel = ", ".join(f"{idx}." for idx in outlierIndices)
                summaryMessage = PARTIAL_OUTLIER_SUMMARY_TEMPLATE.format(
                    outlierLabel=outlierLabel,
                    minShotsRequired=minShotsRequired,
                )

        loggerInstance.info(
            f"Kayıt içi tutarlılık ({cleanSpecies}, {activeMetricMode}, eşik={activeThreshold:.4f}): "
            f"küme={primaryCluster}, elenen={outlierIndices} -> {'GEÇTİ' if isConsistent else 'RET'}"
        )

        return ConsistencyAssessmentResult(
            isConsistent=isConsistent,
            metricMode=activeMetricMode,
            thresholdApplied=activeThreshold,
            largestClusterShotIndices=primaryCluster,
            outlierShotIndices=outlierIndices,
            summaryMessage=summaryMessage,
            shotRejectionMessages=shotRejectionMessages,
            pairwiseScores=pairwiseScores,
        )
