"""ZooID (MABIS) - Kayit Ici Ayni-Birey Biyometrik Tutarlilik Kalibrasyon Betigi.

Varyant A (Saf klasik goruntu isleme):
Her tur ('cattle', 'dog', 'cat') icin kimlik-ayrik validation ve test havuzlarindan
ayni birey (A1, A2, A3), karisik 2+1 (A1, A2, B1) ve tam farkli 1+1+1 (A1, B1, C1)
uclu setleri uretir. Esikler YALNIZCA validation bolmesinde secilir ve dokunulmamis
test bolmesinde dogrulanir.
"""

from dataclasses import dataclass
import json
from pathlib import Path
import random
import sys
import time
from typing import Any, Dict, Final, List, Optional, Sequence, Tuple

import cv2
import numpy as np
from sklearn.metrics import roc_auc_score, roc_curve

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from src.enrollment.consistency_checker import (
    ComputeAppearanceHistogram,
    ComputeChiSquareSimilarity as ComputeLbpSimilarity,
    ComputeHistogramBhattacharyyaSimilarity as ComputeHistogramSimilarity,
)
from src.features.feature_extractor import UnifiedFeatureExtractor
from src.features.hybrid_extractor import (
    HYBRID_KEY_ORB_ROI,
    HYBRID_KEY_SIFT_FULL,
    HYBRID_KEY_SIFT_ROI,
    ExtractHybridFeatureBundle,
)
from src.matching.matcher import MatchingEngine
from src.preprocessing.preprocessor import ImagePreprocessor
from src.quality.gate import QualityGate
from src.segmentation.router import SegmentationRouter
from src.utils.config import METHOD_LBP
from src.utils.image_io import ReadImage

RANDOM_SEED: Final[int] = 20261222
REQUIRED_SHOTS_PER_ANIMAL: Final[int] = 3
MAX_IMAGES_TO_TRY_PER_ANIMAL: Final[int] = 10
RAW_DATA_ROOT: Final[Path] = PROJECT_ROOT / "data" / "raw"
OUTPUT_REPORT_PATH: Final[Path] = PROJECT_ROOT / "results" / "enrollment_consistency_calibration.json"

TARGET_CATTLE_D1_VAL: Final[int] = 25
TARGET_CATTLE_D1_TEST: Final[int] = 25
TARGET_CATTLE_D2_VAL: Final[int] = 15
TARGET_CATTLE_D2_TEST: Final[int] = 15
TARGET_CAT_VAL: Final[int] = 35
TARGET_CAT_TEST: Final[int] = 35
TARGET_DOG_VAL: Final[int] = 45
TARGET_DOG_TEST: Final[int] = 45
MAX_PRODUCTION_UPLOAD_SIDE_PX: Final[int] = 1024

IMAGE_EXTENSIONS: Final[Tuple[str, ...]] = (".jpg", ".jpeg", ".png")
HIST_H_BINS: Final[int] = 16
HIST_SV_BINS: Final[int] = 8
HIST_AB_BINS: Final[int] = 16
HIST_EPSILON: Final[float] = 1e-10


@dataclass
class ExtractedShot:
    """Kalibrasyon icin tekil kare klasik oznitelik paketi."""

    animalId: str
    domainTag: str
    imagePath: str
    hybridBundle: Dict[str, np.ndarray]
    lbpVector: np.ndarray
    colorHistVector: np.ndarray


def CollectQualifiedAnimals(
    candidateDirs: Sequence[Path],
    speciesName: str,
    domainTag: str,
    targetCount: int,
    qualityGate: QualityGate,
    segmenterRouter: SegmentationRouter,
    preprocessor: ImagePreprocessor,
    featureExtractor: UnifiedFeatureExtractor,
    rng: random.Random,
    allowCattleFallback: bool = False,
) -> Dict[str, List[ExtractedShot]]:
    """Kalite, tur ve segmentasyon kapilarindan gecen tam 3 kareye sahip bireyleri toplar."""
    collected: Dict[str, List[ExtractedShot]] = {}
    loggedErrorCount = 0

    for animalDir in candidateDirs:
        if len(collected) >= targetCount:
            break
        imageFiles = sorted(
            filePath
            for filePath in animalDir.iterdir()
            if filePath.is_file() and filePath.suffix.lower() in IMAGE_EXTENSIONS
        )
        if len(imageFiles) < REQUIRED_SHOTS_PER_ANIMAL:
            continue

        sampledFiles = list(imageFiles)
        rng.shuffle(sampledFiles)
        acceptedShots: List[ExtractedShot] = []

        for imagePath in sampledFiles[:MAX_IMAGES_TO_TRY_PER_ANIMAL]:
            if len(acceptedShots) >= REQUIRED_SHOTS_PER_ANIMAL:
                break
            imageMatrix = ReadImage(imagePath)
            if imageMatrix is None or imageMatrix.size == 0:
                continue

            # Mobil istemcinin FastAPI /register yuklemesinde kullandigi 1024px ust sinirini yansit
            imgHeight, imgWidth = imageMatrix.shape[:2]
            maxDim = max(imgHeight, imgWidth)
            if maxDim > MAX_PRODUCTION_UPLOAD_SIDE_PX:
                scaleRatio = float(MAX_PRODUCTION_UPLOAD_SIDE_PX) / float(maxDim)
                newWidth = max(1, int(round(imgWidth * scaleRatio)))
                newHeight = max(1, int(round(imgHeight * scaleRatio)))
                imageMatrix = cv2.resize(
                    imageMatrix,
                    (newWidth, newHeight),
                    interpolation=cv2.INTER_AREA,
                )

            assessment = qualityGate.AssessQuality(imageMatrix, speciesName=speciesName)
            if not assessment.isPassed:
                continue

            try:
                roiMatrix, segmentSuccess, _ = segmenterRouter.SegmentRoiWithStatus(
                    imageMatrix, speciesName
                )
            except Exception:
                continue

            if speciesName == "cattle" and not segmentSuccess and not allowCattleFallback:
                continue

            try:
                preprocessedRoi = preprocessor.ProcessImage(roiMatrix)
                hybridBundle = ExtractHybridFeatureBundle(
                    originalBgrImage=imageMatrix,
                    preprocessedRoi=preprocessedRoi,
                    preprocessor=preprocessor,
                    featureExtractor=featureExtractor,
                )
                lbpVector = featureExtractor.ExtractFeatures(preprocessedRoi, method=METHOD_LBP)
                colorHist = ComputeAppearanceHistogram(imageMatrix)
            except Exception as extractErr:
                if loggedErrorCount < 5:
                    print(f"    [WARN] extract failed for {imagePath}: {extractErr}", flush=True)
                    loggedErrorCount += 1
                continue

            acceptedShots.append(
                ExtractedShot(
                    animalId=animalDir.name,
                    domainTag=domainTag,
                    imagePath=str(imagePath),
                    hybridBundle=hybridBundle,
                    lbpVector=lbpVector,
                    colorHistVector=colorHist,
                )
            )

        if len(acceptedShots) == REQUIRED_SHOTS_PER_ANIMAL:
            collected[animalDir.name] = acceptedShots
            if len(collected) % 10 == 0 or len(collected) == targetCount:
                print(
                    f"    [{speciesName}/{domainTag}] collected {len(collected)}/{targetCount}",
                    flush=True,
                )

    return collected


def ComputePairwiseMetrics(
    shotAlpha: ExtractedShot,
    shotBeta: ExtractedShot,
    speciesName: str,
    matcher: MatchingEngine,
) -> Dict[str, float]:
    """Iki kare arasinda simetrik hibrit, ORB, renk ve LBP skorlarini hesaplar."""
    recordBeta = [(shotBeta.animalId, shotBeta.hybridBundle[HYBRID_KEY_ORB_ROI], {}, {
        HYBRID_KEY_SIFT_ROI: shotBeta.hybridBundle[HYBRID_KEY_SIFT_ROI],
        HYBRID_KEY_SIFT_FULL: shotBeta.hybridBundle[HYBRID_KEY_SIFT_FULL],
    })]
    recordAlpha = [(shotAlpha.animalId, shotAlpha.hybridBundle[HYBRID_KEY_ORB_ROI], {}, {
        HYBRID_KEY_SIFT_ROI: shotAlpha.hybridBundle[HYBRID_KEY_SIFT_ROI],
        HYBRID_KEY_SIFT_FULL: shotAlpha.hybridBundle[HYBRID_KEY_SIFT_FULL],
    })]

    hybridFwd = matcher.MatchHybrid(shotAlpha.hybridBundle, recordBeta, speciesName=speciesName, topK=1)
    hybridBwd = matcher.MatchHybrid(shotBeta.hybridBundle, recordAlpha, speciesName=speciesName, topK=1)
    scoreHybridFwd = float(hybridFwd[0][1]) if hybridFwd else 0.0
    scoreHybridBwd = float(hybridBwd[0][1]) if hybridBwd else 0.0

    orbFwd = matcher.MatchDescriptors(
        shotAlpha.hybridBundle[HYBRID_KEY_ORB_ROI],
        [(shotBeta.animalId, shotBeta.hybridBundle[HYBRID_KEY_ORB_ROI], {})],
        topK=1,
    )
    orbBwd = matcher.MatchDescriptors(
        shotBeta.hybridBundle[HYBRID_KEY_ORB_ROI],
        [(shotAlpha.animalId, shotAlpha.hybridBundle[HYBRID_KEY_ORB_ROI], {})],
        topK=1,
    )
    scoreOrbFwd = float(orbFwd[0][1]) if orbFwd else 0.0
    scoreOrbBwd = float(orbBwd[0][1]) if orbBwd else 0.0

    colorSim = ComputeHistogramSimilarity(shotAlpha.colorHistVector, shotBeta.colorHistVector)
    lbpSim = ComputeLbpSimilarity(shotAlpha.lbpVector, shotBeta.lbpVector)

    return {
        "hybridMean": 0.5 * (scoreHybridFwd + scoreHybridBwd),
        "hybridMax": max(scoreHybridFwd, scoreHybridBwd),
        "orbMean": 0.5 * (scoreOrbFwd + scoreOrbBwd),
        "orbMax": max(scoreOrbFwd, scoreOrbBwd),
        "colorSim": colorSim,
        "lbpSim": lbpSim,
    }


def HasConnectedTriplet(pairScores: Tuple[float, float, float], threshold: float) -> bool:
    """3 dugumlu grafta en buyuk bagli bilesenin 3 olmasini (en az 2 kenar) denetler."""
    passingEdges = sum(1 for scoreVal in pairScores if scoreVal >= threshold)
    return passingEdges >= 2


def BuildTripletsAndScore(
    animalsMap: Dict[str, List[ExtractedShot]],
    speciesName: str,
    matcher: MatchingEngine,
    rng: random.Random,
) -> Dict[str, Any]:
    """Ayni, 2+1 karisik ve 1+1+1 tam farkli ucluler olusturup ikili skorlari hesaplar."""
    animalIds = sorted(animalsMap.keys())
    pairCache: Dict[Tuple[str, str], Dict[str, float]] = {}

    def GetPairMetrics(shotOne: ExtractedShot, shotTwo: ExtractedShot) -> Dict[str, float]:
        keyPair = tuple(sorted((shotOne.imagePath, shotTwo.imagePath)))
        if keyPair not in pairCache:
            pairCache[keyPair] = ComputePairwiseMetrics(shotOne, shotTwo, speciesName, matcher)
        return pairCache[keyPair]

    sameRecords: List[Dict[str, Any]] = []
    mixedRecords: List[Dict[str, Any]] = []
    allDiffRecords: List[Dict[str, Any]] = []

    for animalId in animalIds:
        shots = animalsMap[animalId]
        pair12 = GetPairMetrics(shots[0], shots[1])
        pair13 = GetPairMetrics(shots[0], shots[2])
        pair23 = GetPairMetrics(shots[1], shots[2])
        sameRecords.append({
            "domain": shots[0].domainTag,
            "pairs": (pair12, pair13, pair23),
        })

        # 2+1 karisik uclu: ayni hayvandan 2 kare + farkli hayvandan 1 kare
        otherPool = [candId for candId in animalIds if candId != animalId]
        sameDomainPool = [
            candId for candId in otherPool if animalsMap[candId][0].domainTag == shots[0].domainTag
        ]
        # Domain-ici zor negatifleri agirlikli sec
        intruderId = rng.choice(sameDomainPool if sameDomainPool else otherPool)
        intruderShot = rng.choice(animalsMap[intruderId])
        mPair12 = GetPairMetrics(shots[0], shots[1])
        mPair13 = GetPairMetrics(shots[0], intruderShot)
        mPair23 = GetPairMetrics(shots[1], intruderShot)
        mixedRecords.append({
            "domain": f"{shots[0].domainTag}+{intruderShot.domainTag}",
            "pairs": (mPair12, mPair13, mPair23),
        })

        # 1+1+1 tam farkli uclu
        if len(otherPool) >= 2:
            secondPool = [candId for candId in sameDomainPool if candId != intruderId]
            thirdPool = secondPool if secondPool else [candId for candId in otherPool if candId != intruderId]
            thirdId = rng.choice(thirdPool)
            thirdShot = rng.choice(animalsMap[thirdId])
            dPair12 = GetPairMetrics(shots[0], intruderShot)
            dPair13 = GetPairMetrics(shots[0], thirdShot)
            dPair23 = GetPairMetrics(intruderShot, thirdShot)
            allDiffRecords.append({
                "domain": f"{shots[0].domainTag}+{intruderShot.domainTag}+{thirdShot.domainTag}",
                "pairs": (dPair12, dPair13, dPair23),
            })

    return {
        "animalCount": len(animalIds),
        "sameTriplets": sameRecords,
        "mixedTriplets": mixedRecords,
        "allDiffTriplets": allDiffRecords,
    }


def ExtractPairwiseGenuineImpostor(
    tripletData: Dict[str, Any],
    metricKey: str,
    scoreTransform: Optional[Any] = None,
) -> Tuple[List[float], List[float]]:
    """Ikili AUROC/EER analizi icin genuine ve impostor skor listelerini cikarir."""
    genuineScores: List[float] = []
    impostorScores: List[float] = []

    for rec in tripletData["sameTriplets"]:
        for pairDict in rec["pairs"]:
            val = scoreTransform(pairDict) if scoreTransform else pairDict[metricKey]
            genuineScores.append(float(val))
    for rec in tripletData["mixedTriplets"]:
        # pairs[1] ve pairs[2] yabanci bireyle olan ciftlerdir
        for pairDict in (rec["pairs"][1], rec["pairs"][2]):
            val = scoreTransform(pairDict) if scoreTransform else pairDict[metricKey]
            impostorScores.append(float(val))
    return genuineScores, impostorScores


def ComputePairwiseRocStats(genuineScores: List[float], impostorScores: List[float]) -> Dict[str, float]:
    """AUROC, EER ve yuzdelik istatistiklerini hesaplar."""
    yTrue = np.array([1] * len(genuineScores) + [0] * len(impostorScores), dtype=np.int32)
    yScore = np.array(genuineScores + impostorScores, dtype=np.float64)
    auroc = float(roc_auc_score(yTrue, yScore))
    fprArr, tprArr, _ = roc_curve(yTrue, yScore)
    fnrArr = 1.0 - tprArr
    eerIdx = int(np.argmin(np.abs(fnrArr - fprArr)))
    eerPct = float(0.5 * (fnrArr[eerIdx] + fprArr[eerIdx]) * 100.0)
    return {
        "auroc": round(auroc, 4),
        "eerPct": round(eerPct, 2),
        "genP05": round(float(np.percentile(genuineScores, 5)), 4),
        "genP50": round(float(np.percentile(genuineScores, 50)), 4),
        "genP95": round(float(np.percentile(genuineScores, 95)), 4),
        "impP50": round(float(np.percentile(impostorScores, 50)), 4),
        "impP95": round(float(np.percentile(impostorScores, 95)), 4),
        "impMax": round(float(np.max(impostorScores)), 4),
    }


def EvaluateThresholdOnTriplets(
    tripletData: Dict[str, Any],
    metricKey: str,
    threshold: float,
    scoreTransform: Optional[Any] = None,
) -> Dict[str, Any]:
    """Verilen esik icin uclu kabul/ret metriklerini hesaplar."""
    def GetTripletScores(rec: Dict[str, Any]) -> Tuple[float, float, float]:
        if scoreTransform:
            return tuple(float(scoreTransform(pairDict)) for pairDict in rec["pairs"])  # type: ignore[return-value]
        return tuple(float(pairDict[metricKey]) for pairDict in rec["pairs"])  # type: ignore[return-value]

    sameTotal = len(tripletData["sameTriplets"])
    sameAccepted = sum(
        1 for rec in tripletData["sameTriplets"] if HasConnectedTriplet(GetTripletScores(rec), threshold)
    )
    mixedTotal = len(tripletData["mixedTriplets"])
    mixedRejected = sum(
        1 for rec in tripletData["mixedTriplets"] if not HasConnectedTriplet(GetTripletScores(rec), threshold)
    )
    allDiffTotal = len(tripletData["allDiffTriplets"])
    allDiffRejected = sum(
        1 for rec in tripletData["allDiffTriplets"] if not HasConnectedTriplet(GetTripletScores(rec), threshold)
    )

    sameTar = sameAccepted / max(1, sameTotal)
    mixedRej = mixedRejected / max(1, mixedTotal)
    allDiffRej = allDiffRejected / max(1, allDiffTotal)
    balAcc = 0.5 * (sameTar + mixedRej)

    return {
        "threshold": round(float(threshold), 4),
        "sameCount": sameTotal,
        "sameAccepted": sameAccepted,
        "sameTarPct": round(sameTar * 100.0, 2),
        "sameFrrPct": round((1.0 - sameTar) * 100.0, 2),
        "mixedCount": mixedTotal,
        "mixedRejected": mixedRejected,
        "mixedRejectPct": round(mixedRej * 100.0, 2),
        "allDiffCount": allDiffTotal,
        "allDiffRejected": allDiffRejected,
        "allDiffRejectPct": round(allDiffRej * 100.0, 2),
        "balancedAccPct": round(balAcc * 100.0, 2),
    }


def CalibrateBestThreshold(
    valTriplets: Dict[str, Any],
    metricKey: str,
    minTarTarget: float,
    scoreTransform: Optional[Any] = None,
) -> Dict[str, Any]:
    """Yalnizca validation setinde balanced accuracy maksimize eden esigi secer."""
    genuineScores, impostorScores = ExtractPairwiseGenuineImpostor(
        valTriplets, metricKey, scoreTransform=scoreTransform
    )
    rocStats = ComputePairwiseRocStats(genuineScores, impostorScores)

    allCandidates = sorted(set(round(val, 4) for val in (genuineScores + impostorScores)))
    if not allCandidates:
        return {"threshold": 0.05, "validationMetrics": {}, "pairwiseRoc": rocStats}

    lowBound = max(0.0, float(min(allCandidates)))
    highBound = float(max(allCandidates))
    gridValues = np.linspace(lowBound, highBound, 250)

    bestMetrics: Optional[Dict[str, Any]] = None
    bestConstrainedMetrics: Optional[Dict[str, Any]] = None
    for candThresh in gridValues:
        metrics = EvaluateThresholdOnTriplets(
            valTriplets, metricKey, float(candThresh), scoreTransform=scoreTransform
        )
        if bestMetrics is None or (
            metrics["balancedAccPct"] > bestMetrics["balancedAccPct"]
            or (
                metrics["balancedAccPct"] == bestMetrics["balancedAccPct"]
                and metrics["sameTarPct"] > bestMetrics["sameTarPct"]
            )
        ):
            bestMetrics = metrics
        if metrics["sameTarPct"] >= (minTarTarget * 100.0):
            if bestConstrainedMetrics is None or (
                metrics["balancedAccPct"] > bestConstrainedMetrics["balancedAccPct"]
                or (
                    metrics["balancedAccPct"] == bestConstrainedMetrics["balancedAccPct"]
                    and metrics["mixedRejectPct"] > bestConstrainedMetrics["mixedRejectPct"]
                )
            ):
                bestConstrainedMetrics = metrics

    chosen = bestConstrainedMetrics if bestConstrainedMetrics is not None else bestMetrics
    assert chosen is not None
    return {
        "threshold": chosen["threshold"],
        "minTarTarget": minTarTarget,
        "validationMetrics": chosen,
        "pairwiseRoc": rocStats,
    }


def Main() -> None:
    """3 tur icin kimlik-ayrik validation kalibrasyonu ve dokunulmamis test dogrulamasini yurutur."""
    startTime = time.time()
    rng = random.Random(RANDOM_SEED)

    qualityGate = QualityGate()
    segmenterRouter = SegmentationRouter()
    preprocessor = ImagePreprocessor.FromConfigFile()
    featureExtractor = UnifiedFeatureExtractor()
    matcher = MatchingEngine()

    report: Dict[str, Any] = {
        "variant": "Variant A (Classical CV Only)",
        "randomSeed": RANDOM_SEED,
        "graphRule": "connected_component_size >= min_shots_required (for 3 shots: >= 2 passing edges)",
        "species": {},
    }

    # --- 1. SIĞIR (D1 + D2 ayri kimlikler) ---
    print("[1/3] Collecting cattle D1+D2 identity-disjoint validation & test sets...")
    allCattleDirs = sorted(d for d in (RAW_DATA_ROOT / "cattle").iterdir() if d.is_dir())
    d1Dirs = [d for d in allCattleDirs if d.name.startswith("animal_")]
    d2Dirs = [d for d in allCattleDirs if d.name.startswith("d2_animal_")]
    rng.shuffle(d1Dirs)
    rng.shuffle(d2Dirs)

    d1Mid = len(d1Dirs) // 2
    d2Mid = len(d2Dirs) // 2

    cattleValMap = CollectQualifiedAnimals(
        d1Dirs[:d1Mid], "cattle", "d1", TARGET_CATTLE_D1_VAL,
        qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
    )
    cattleValMap.update(CollectQualifiedAnimals(
        d2Dirs[:d2Mid], "cattle", "d2", TARGET_CATTLE_D2_VAL,
        qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
    ))
    cattleTestMap = CollectQualifiedAnimals(
        d1Dirs[d1Mid:], "cattle", "d1", TARGET_CATTLE_D1_TEST,
        qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
    )
    cattleTestMap.update(CollectQualifiedAnimals(
        d2Dirs[d2Mid:], "cattle", "d2", TARGET_CATTLE_D2_TEST,
        qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
    ))
    assert set(cattleValMap.keys()).isdisjoint(cattleTestMap.keys()), "Cattle leakage!"
    print(f"  Cattle collected: val={len(cattleValMap)}, test={len(cattleTestMap)}")

    # --- 2. KEDI (D5) ---
    print("[2/3] Collecting D5 cat identity-disjoint validation & test sets...")
    catDirs = sorted(d for d in (RAW_DATA_ROOT / "cat").iterdir() if d.is_dir() and d.name.startswith("d5_cat_"))
    rng.shuffle(catDirs)
    catMid = len(catDirs) // 2
    catValMap = CollectQualifiedAnimals(
        catDirs[:catMid], "cat", "d5", TARGET_CAT_VAL,
        qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
    )
    catTestMap = CollectQualifiedAnimals(
        catDirs[catMid:], "cat", "d5", TARGET_CAT_TEST,
        qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
    )
    assert set(catValMap.keys()).isdisjoint(catTestMap.keys()), "Cat leakage!"
    print(f"  Cat collected: val={len(catValMap)}, test={len(catTestMap)}")

    # --- 3. KÖPEK (D4) ---
    print("[3/3] Collecting D4 dog identity-disjoint validation & test sets...")
    dogDirs = sorted(d for d in (RAW_DATA_ROOT / "dog").iterdir() if d.is_dir())
    rng.shuffle(dogDirs)
    dogMid = len(dogDirs) // 2
    dogValMap = CollectQualifiedAnimals(
        dogDirs[:dogMid], "dog", "d4", TARGET_DOG_VAL,
        qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
    )
    dogTestMap = CollectQualifiedAnimals(
        dogDirs[dogMid:], "dog", "d4", TARGET_DOG_TEST,
        qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
    )
    assert set(dogValMap.keys()).isdisjoint(dogTestMap.keys()), "Dog leakage!"
    print(f"  Dog collected: val={len(dogValMap)}, test={len(dogTestMap)}")

    speciesConfigs = [
        ("cattle", cattleValMap, cattleTestMap, 0.92),
        ("cat", catValMap, catTestMap, 0.90),
        ("dog", dogValMap, dogTestMap, 0.85),
    ]

    for speciesName, valMap, testMap, minTarTarget in speciesConfigs:
        print(f"\nScoring {speciesName} triplets (val={len(valMap)}, test={len(testMap)})...")
        valTriplets = BuildTripletsAndScore(valMap, speciesName, matcher, rng)
        testTriplets = BuildTripletsAndScore(testMap, speciesName, matcher, rng)

        metricCandidates: List[Tuple[str, str, Optional[Any]]] = [
            ("hybridMean", "hybridMean", None),
            ("hybridMax", "hybridMax", None),
            ("orbMean", "orbMean", None),
            ("orbMax", "orbMax", None),
        ]
        if speciesName == "dog":
            metricCandidates.extend([
                ("colorOnly", "colorSim", None),
                ("lbpOnly", "lbpSim", None),
                (
                    "hybridPlusColor_070_030",
                    "custom",
                    lambda pairDict: 0.70 * min(1.0, pairDict["hybridMean"] * 10.0) + 0.30 * pairDict["colorSim"],
                ),
                (
                    "hybridPlusColor_050_050",
                    "custom",
                    lambda pairDict: 0.50 * min(1.0, pairDict["hybridMean"] * 10.0) + 0.50 * pairDict["colorSim"],
                ),
                (
                    "hybridColorLbp_050_030_020",
                    "custom",
                    lambda pairDict: (
                        0.50 * min(1.0, pairDict["hybridMean"] * 10.0)
                        + 0.30 * pairDict["colorSim"]
                        + 0.20 * pairDict["lbpSim"]
                    ),
                ),
                (
                    "hybridColorLbp_040_040_020",
                    "custom",
                    lambda pairDict: (
                        0.40 * min(1.0, pairDict["hybridMean"] * 10.0)
                        + 0.40 * pairDict["colorSim"]
                        + 0.20 * pairDict["lbpSim"]
                    ),
                ),
            ])

        valEvaluations: Dict[str, Any] = {}
        testEvaluations: Dict[str, Any] = {}
        bestHybridName = "hybridMean"
        bestHybridScore = -1.0

        for candName, metricKey, transformFn in metricCandidates:
            calResult = CalibrateBestThreshold(
                valTriplets, metricKey, minTarTarget=minTarTarget, scoreTransform=transformFn
            )
            valEvaluations[candName] = calResult
            testMetrics = EvaluateThresholdOnTriplets(
                testTriplets, metricKey, calResult["threshold"], scoreTransform=transformFn
            )
            testGen, testImp = ExtractPairwiseGenuineImpostor(
                testTriplets, metricKey, scoreTransform=transformFn
            )
            testRoc = ComputePairwiseRocStats(testGen, testImp)
            testEvaluations[candName] = {
                "metrics": testMetrics,
                "pairwiseRoc": testRoc,
            }

            if candName not in ("orbMean", "orbMax", "colorOnly", "lbpOnly"):
                balAcc = calResult["validationMetrics"]["balancedAccPct"]
                if balAcc > bestHybridScore:
                    bestHybridScore = balAcc
                    bestHybridName = candName

            print(
                f"  [{speciesName}:{candName}] thr={calResult['threshold']:.4f} | "
                f"VAL tar={calResult['validationMetrics']['sameTarPct']:.1f}% "
                f"2+1rej={calResult['validationMetrics']['mixedRejectPct']:.1f}% "
                f"1+1+1rej={calResult['validationMetrics']['allDiffRejectPct']:.1f}% "
                f"AUC={calResult['pairwiseRoc']['auroc']:.4f} | "
                f"TEST tar={testMetrics['sameTarPct']:.1f}% "
                f"2+1rej={testMetrics['mixedRejectPct']:.1f}% "
                f"1+1+1rej={testMetrics['allDiffRejectPct']:.1f}% "
                f"AUC={testRoc['auroc']:.4f}"
            )

        bestOrbName = (
            "orbMean"
            if valEvaluations["orbMean"]["validationMetrics"]["balancedAccPct"]
            >= valEvaluations["orbMax"]["validationMetrics"]["balancedAccPct"]
            else "orbMax"
        )

        # Sigir ozelinde D1/D2 ayri domain dagilimi
        domainBreakdown: Dict[str, Any] = {}
        if speciesName == "cattle":
            chosenThr = valEvaluations[bestHybridName]["threshold"]
            for domTag in ("d1", "d2"):
                domSame = [r for r in testTriplets["sameTriplets"] if r["domain"] == domTag]
                domTotal = len(domSame)
                domAcc = sum(
                    1
                    for rec in domSame
                    if HasConnectedTriplet(
                        tuple(float(p[bestHybridName]) for p in rec["pairs"]),  # type: ignore[arg-type]
                        chosenThr,
                    )
                )
                domainBreakdown[f"test_same_{domTag}"] = {
                    "count": domTotal,
                    "accepted": domAcc,
                    "tarPct": round(domAcc / max(1, domTotal) * 100.0, 2),
                }

        report["species"][speciesName] = {
            "selectedHybridMetric": bestHybridName,
            "selectedHybridThreshold": valEvaluations[bestHybridName]["threshold"],
            "selectedOrbMetric": bestOrbName,
            "selectedOrbThreshold": valEvaluations[bestOrbName]["threshold"],
            "validationCounts": {
                "animals": valTriplets["animalCount"],
                "sameTriplets": len(valTriplets["sameTriplets"]),
                "mixedTriplets": len(valTriplets["mixedTriplets"]),
                "allDiffTriplets": len(valTriplets["allDiffTriplets"]),
            },
            "testCounts": {
                "animals": testTriplets["animalCount"],
                "sameTriplets": len(testTriplets["sameTriplets"]),
                "mixedTriplets": len(testTriplets["mixedTriplets"]),
                "allDiffTriplets": len(testTriplets["allDiffTriplets"]),
            },
            "validationResults": valEvaluations,
            "testResults": testEvaluations,
            "domainBreakdown": domainBreakdown,
        }

    report["elapsedSeconds"] = round(time.time() - startTime, 2)
    OUTPUT_REPORT_PATH.parent.mkdir(parents=True, exist_ok=True)
    with open(OUTPUT_REPORT_PATH, "w", encoding="utf-8") as reportFile:
        json.dump(report, reportFile, indent=2, ensure_ascii=False)

    print(f"\nSaved calibration report to: {OUTPUT_REPORT_PATH} ({report['elapsedSeconds']}s)")


if __name__ == "__main__":
    Main()
