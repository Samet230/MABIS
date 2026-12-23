"""ZooID (MABIS) - Köpek & Kedi Kayıt İçi Tutarlılık v2 Eğitim ve Kalibrasyon Betiği.

Varyant A (saf klasik görüntü işleme + klasik scikit-learn):
- Kimlik-ayrık train / validation / test bölmeleri ('species_classifier_split_seed_42.json')
- Mobil yükleme üst sınırı (1024 px) + QualityGate + SegmentationRouter + ExtractHybridFeatureBundle
- Train kümesinde benzer tüy/ışık rengine sahip zor negatif (hard negative) çift madenciliği
- Model kıyaslaması: LogisticRegression_L2, LinearSVC_Calibrated, RandomForest_Shallow,
  HistGradientBoosting_Reg
- Güvenlik-öncelikli eşik ve graf kuralı seçimi YALNIZCA validation üzerinde yapılır;
  nihai rapor dokunulmamış test kümesinde üretilir.
"""

from __future__ import annotations

from dataclasses import dataclass
from itertools import combinations
import json
from pathlib import Path
import random
import sys
import time
from typing import Any, Dict, Final, List, Optional, Sequence, Tuple

import cv2
import joblib
import numpy as np
from sklearn.calibration import CalibratedClassifierCV
from sklearn.ensemble import HistGradientBoostingClassifier, RandomForestClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import roc_auc_score, roc_curve
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler
from sklearn.svm import LinearSVC

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

# Dairesel importu önlemek için ImagePreprocessor, QualityGate'ten önce içe aktarılır
from src.preprocessing.preprocessor import ImagePreprocessor
from src.enrollment.consistency_checker import FindLargestConnectedComponent
from src.enrollment.pair_consistency_features import (
    PAIR_FEATURE_NAMES,
    UnaryConsistencySignature,
    BuildPairConsistencyFeatureVector,
    ComputePairwiseGeometryStats,
    ExtractUnaryConsistencySignature,
    _BhattacharyyaCoeff,
)
from src.features.feature_extractor import UnifiedFeatureExtractor
from src.features.hybrid_extractor import ExtractHybridFeatureBundle
from src.matching.matcher import MatchingEngine
from src.quality.gate import QualityGate
from src.segmentation.router import SegmentationRouter
from src.utils.image_io import ReadImage

RANDOM_SEED: Final[int] = 20261222
REQUIRED_SHOTS_PER_ANIMAL: Final[int] = 3
MAX_IMAGES_TO_TRY_PER_ANIMAL: Final[int] = 10
MAX_PRODUCTION_UPLOAD_SIDE_PX: Final[int] = 1024
IMAGE_EXTENSIONS: Final[Tuple[str, ...]] = (".jpg", ".jpeg", ".png")

SPECIES_SPLIT_JSON: Final[Path] = PROJECT_ROOT / "data" / "splits" / "species_classifier_split_seed_42.json"
RAW_DATA_ROOT: Final[Path] = PROJECT_ROOT / "data" / "raw"
MODELS_DIR: Final[Path] = PROJECT_ROOT / "models"
OUTPUT_META_JSON: Final[Path] = MODELS_DIR / "enrollment_consistency_v2_meta.json"
OUTPUT_EVAL_JSON: Final[Path] = PROJECT_ROOT / "results" / "enrollment_consistency_v2_eval.json"

TARGET_COUNTS: Final[Dict[str, Dict[str, int]]] = {
    "dog": {"train": 220, "val": 60, "test": 60},
    "cat": {"train": 180, "val": 55, "test": 55},
}
SAFETY_TARGETS: Final[Dict[str, Dict[str, float]]] = {
    "dog": {"minAllDiffRejectPct": 95.0, "minMixedRejectPct": 85.0},
    "cat": {"minAllDiffRejectPct": 95.0, "minMixedRejectPct": 92.0},
}
RANDOM_IMPOSTORS_PER_ANCHOR: Final[int] = 2
HARD_IMPOSTORS_PER_ANCHOR: Final[int] = 4
TRIPLET_EXPANSION_FACTOR: Final[int] = 3


@dataclass
class ShotRecord:
    """Eğitim/kalibrasyon için tekil kare öznitelik paketi."""

    animalId: str
    imagePath: str
    hybridBundle: Dict[str, np.ndarray]
    unarySig: UnaryConsistencySignature


def LoadDisjointSubjectIds(speciesName: str) -> Dict[str, List[str]]:
    """species_classifier_split_seed_42.json dosyasından kimlik-ayrık birey listeleri çıkarır."""
    payload = json.loads(SPECIES_SPLIT_JSON.read_text(encoding="utf-8"))
    splitSets: Dict[str, List[str]] = {}
    seenSubjects: set[str] = set()

    for splitName in ("val", "test", "train"):
        items = payload.get(splitName, {}).get(speciesName, [])
        orderedUnique: List[str] = []
        localSeen: set[str] = set()
        for entry in items:
            sid = str(entry.get("subjectId", "")).strip()
            if sid and sid not in localSeen and sid not in seenSubjects:
                localSeen.add(sid)
                orderedUnique.append(sid)
        seenSubjects.update(localSeen)
        splitSets[splitName] = orderedUnique

    # Ek garanti: sıfır kimlik örtüşmesi
    assert not (set(splitSets["train"]) & set(splitSets["val"]))
    assert not (set(splitSets["train"]) & set(splitSets["test"]))
    assert not (set(splitSets["val"]) & set(splitSets["test"]))
    return splitSets


def CollectQualifiedSplit(
    subjectIds: Sequence[str],
    speciesName: str,
    splitLabel: str,
    targetCount: int,
    qualityGate: QualityGate,
    segmenterRouter: SegmentationRouter,
    preprocessor: ImagePreprocessor,
    featureExtractor: UnifiedFeatureExtractor,
    rng: random.Random,
) -> Dict[str, List[ShotRecord]]:
    """Kalite + tür + segmentasyon kapısını geçen tam 3 kareye sahip bireyleri toplar."""
    speciesDir = RAW_DATA_ROOT / speciesName
    collected: Dict[str, List[ShotRecord]] = {}
    shuffledIds = list(subjectIds)
    rng.shuffle(shuffledIds)
    errorCount = 0

    for subjectId in shuffledIds:
        if len(collected) >= targetCount:
            break
        animalDir = speciesDir / subjectId
        if not animalDir.is_dir():
            continue
        imageFiles = sorted(
            pathItem
            for pathItem in animalDir.iterdir()
            if pathItem.is_file() and pathItem.suffix.lower() in IMAGE_EXTENSIONS
        )
        if len(imageFiles) < REQUIRED_SHOTS_PER_ANIMAL:
            continue

        candidateFiles = list(imageFiles)
        rng.shuffle(candidateFiles)
        acceptedShots: List[ShotRecord] = []

        for imagePath in candidateFiles[:MAX_IMAGES_TO_TRY_PER_ANIMAL]:
            if len(acceptedShots) >= REQUIRED_SHOTS_PER_ANIMAL:
                break
            imageMatrix = ReadImage(imagePath)
            if imageMatrix is None or imageMatrix.size == 0:
                continue

            imgHeight, imgWidth = imageMatrix.shape[:2]
            maxDim = max(imgHeight, imgWidth)
            if maxDim > MAX_PRODUCTION_UPLOAD_SIDE_PX:
                scaleRatio = float(MAX_PRODUCTION_UPLOAD_SIDE_PX) / float(maxDim)
                newWidth = max(1, int(round(imgWidth * scaleRatio)))
                newHeight = max(1, int(round(imgHeight * scaleRatio)))
                imageMatrix = cv2.resize(
                    imageMatrix, (newWidth, newHeight), interpolation=cv2.INTER_AREA
                )

            assessment = qualityGate.AssessQuality(imageMatrix, speciesName=speciesName)
            if not assessment.isPassed:
                continue

            try:
                roiMatrix, _, _ = segmenterRouter.SegmentRoiWithStatus(imageMatrix, speciesName)
                preprocessedRoi = preprocessor.ProcessImage(roiMatrix)
                hybridBundle = ExtractHybridFeatureBundle(
                    originalBgrImage=imageMatrix,
                    preprocessedRoi=preprocessedRoi,
                    preprocessor=preprocessor,
                    featureExtractor=featureExtractor,
                )
                unarySig = ExtractUnaryConsistencySignature(imageMatrix)
            except Exception as extractErr:
                if errorCount < 5:
                    print(f"    [WARN] {speciesName}/{splitLabel} extract failed ({imagePath}): {extractErr}", flush=True)
                    errorCount += 1
                continue

            acceptedShots.append(
                ShotRecord(
                    animalId=subjectId,
                    imagePath=str(imagePath),
                    hybridBundle=hybridBundle,
                    unarySig=unarySig,
                )
            )

        if len(acceptedShots) == REQUIRED_SHOTS_PER_ANIMAL:
            collected[subjectId] = acceptedShots
            if len(collected) % 25 == 0 or len(collected) == targetCount:
                print(
                    f"  [{speciesName}/{splitLabel}] collected {len(collected)}/{targetCount}",
                    flush=True,
                )

    print(f"  [{speciesName}/{splitLabel}] final={len(collected)} animals", flush=True)
    return collected


def ComputePairFeature(
    shotAlpha: ShotRecord,
    shotBeta: ShotRecord,
    hybridWeights: Dict[str, float],
) -> np.ndarray:
    """İki ShotRecord arasında tam simetrik 51-D klasik tutarlılık öznitelik vektörü üretir."""
    orbStats, siftRoiStats, siftFullStats, hybridMean, hybridMax, hybridMin = (
        ComputePairwiseGeometryStats(shotAlpha.hybridBundle, shotBeta.hybridBundle, hybridWeights)
    )
    return BuildPairConsistencyFeatureVector(
        sigAlpha=shotAlpha.unarySig,
        sigBeta=shotBeta.unarySig,
        orbStats=orbStats,
        siftRoiStats=siftRoiStats,
        siftFullStats=siftFullStats,
        hybridMean=hybridMean,
        hybridMax=hybridMax,
        hybridMin=hybridMin,
    )


def BuildTrainPairMatrix(
    trainAnimals: Dict[str, List[ShotRecord]],
    hybridWeights: Dict[str, float],
    rng: random.Random,
) -> Tuple[np.ndarray, np.ndarray, Dict[str, int]]:
    """Train bireylerinde pozitif + rastgele negatif + benzer renkli zor negatif çiftleri üretir."""
    animalIds = sorted(trainAnimals.keys())
    allShotsFlat: List[Tuple[str, ShotRecord]] = [
        (animalId, shot)
        for animalId in animalIds
        for shot in trainAnimals[animalId]
    ]

    featureRows: List[np.ndarray] = []
    labelsList: List[int] = []
    genuineCount = 0
    randomNegCount = 0
    hardNegCount = 0

    for animalId in animalIds:
        shots = trainAnimals[animalId]
        # 1. Tüm genuine çiftler (3 çift / birey)
        for idxAlpha, idxBeta in combinations(range(len(shots)), 2):
            featureRows.append(ComputePairFeature(shots[idxAlpha], shots[idxBeta], hybridWeights))
            labelsList.append(1)
            genuineCount += 1

        # 2. Anchor için rastgele + zor negatif (benzer 3B foreground CIELAB rengi)
        anchorShot = shots[0]
        otherShots = [(oid, oshot) for oid, oshot in allShotsFlat if oid != animalId]
        if not otherShots:
            continue

        # Rastgele negatifler
        chosenRandomKeys: set[Tuple[str, str]] = set()
        for _, candShot in rng.sample(otherShots, min(RANDOM_IMPOSTORS_PER_ANCHOR, len(otherShots))):
            chosenRandomKeys.add((candShot.animalId, candShot.imagePath))
            featureRows.append(ComputePairFeature(anchorShot, candShot, hybridWeights))
            labelsList.append(0)
            randomNegCount += 1

        # Zor negatifler: en yüksek fgLab3dBhatt (farklı hayvan ama aynı kürk rengi!)
        colorCandidates = [
            (_BhattacharyyaCoeff(anchorShot.unarySig.fgLab3dHist, oshot.unarySig.fgLab3dHist), oshot)
            for oid, oshot in otherShots
            if (oid, oshot.imagePath) not in chosenRandomKeys
        ]
        colorCandidates.sort(key=lambda item: item[0], reverse=True)
        pickedHardAnimals: set[str] = set()
        for _, candShot in colorCandidates:
            if len(pickedHardAnimals) >= HARD_IMPOSTORS_PER_ANCHOR:
                break
            if candShot.animalId in pickedHardAnimals:
                continue
            pickedHardAnimals.add(candShot.animalId)
            featureRows.append(ComputePairFeature(anchorShot, candShot, hybridWeights))
            labelsList.append(0)
            hardNegCount += 1

    counts = {
        "genuine": genuineCount,
        "randomImpostor": randomNegCount,
        "hardColorImpostor": hardNegCount,
        "total": len(labelsList),
    }
    return np.stack(featureRows, axis=0).astype(np.float32), np.array(labelsList, dtype=np.int32), counts


def BuildEvaluationTriplets(
    splitAnimals: Dict[str, List[ShotRecord]],
    hybridWeights: Dict[str, float],
    rng: random.Random,
    expansionFactor: int = TRIPLET_EXPANSION_FACTOR,
) -> Dict[str, List[Tuple[np.ndarray, np.ndarray, np.ndarray]]]:
    """Aynı (A1,A2,A3), karışık 2+1 (A1,A2,B1) ve tam farklı 1+1+1 (A1,B1,C1) üçlü öznitelikleri."""
    animalIds = sorted(splitAnimals.keys())
    pairCache: Dict[Tuple[str, str], np.ndarray] = {}

    def GetCachedPair(shotAlpha: ShotRecord, shotBeta: ShotRecord) -> np.ndarray:
        keyAlpha = shotAlpha.imagePath
        keyBeta = shotBeta.imagePath
        cacheKey = (keyAlpha, keyBeta) if keyAlpha <= keyBeta else (keyBeta, keyAlpha)
        cached = pairCache.get(cacheKey)
        if cached is None:
            cached = ComputePairFeature(shotAlpha, shotBeta, hybridWeights)
            pairCache[cacheKey] = cached
        return cached

    def EncodeTriplet(
        shotOne: ShotRecord, shotTwo: ShotRecord, shotThree: ShotRecord
    ) -> Tuple[np.ndarray, np.ndarray, np.ndarray]:
        return (
            GetCachedPair(shotOne, shotTwo),
            GetCachedPair(shotOne, shotThree),
            GetCachedPair(shotTwo, shotThree),
        )

    sameTriplets: List[Tuple[np.ndarray, np.ndarray, np.ndarray]] = []
    mixedTriplets: List[Tuple[np.ndarray, np.ndarray, np.ndarray]] = []
    allDiffTriplets: List[Tuple[np.ndarray, np.ndarray, np.ndarray]] = []

    for animalId in animalIds:
        shots = splitAnimals[animalId]
        sameTriplets.append(EncodeTriplet(shots[0], shots[1], shots[2]))

    for _ in range(expansionFactor):
        for animalId in animalIds:
            otherIds = [oid for oid in animalIds if oid != animalId]
            if len(otherIds) < 2:
                continue
            shotsA = splitAnimals[animalId]
            idxOne, idxTwo = rng.sample([0, 1, 2], 2)
            idB = rng.choice(otherIds)
            shotB = rng.choice(splitAnimals[idB])
            mixedTriplets.append(EncodeTriplet(shotsA[idxOne], shotsA[idxTwo], shotB))

            idB2, idC2 = rng.sample(otherIds, 2)
            allDiffTriplets.append(
                EncodeTriplet(
                    rng.choice(shotsA),
                    rng.choice(splitAnimals[idB2]),
                    rng.choice(splitAnimals[idC2]),
                )
            )

    return {
        "same": sameTriplets,
        "mixed": mixedTriplets,
        "allDiff": allDiffTriplets,
    }


def BuildCandidateModels() -> Dict[str, Any]:
    """Varyant A kapsamında 4 düzenli klasik scikit-learn sınıflandırıcısı döndürür."""
    return {
        "LogisticRegression_L2": Pipeline([
            ("scaler", StandardScaler()),
            ("clf", LogisticRegression(C=0.4, max_iter=1000, class_weight="balanced", random_state=RANDOM_SEED)),
        ]),
        "LinearSVC_Calibrated": Pipeline([
            ("scaler", StandardScaler()),
            ("clf", CalibratedClassifierCV(
                LinearSVC(C=0.08, max_iter=4000, class_weight="balanced", random_state=RANDOM_SEED),
                cv=5,
                method="sigmoid",
            )),
        ]),
        "RandomForest_Shallow": RandomForestClassifier(
            n_estimators=220,
            max_depth=6,
            min_samples_leaf=5,
            max_features="sqrt",
            class_weight="balanced_subsample",
            random_state=RANDOM_SEED,
            n_jobs=-1,
        ),
        "HistGradientBoosting_Reg": HistGradientBoostingClassifier(
            max_depth=4,
            max_leaf_nodes=15,
            min_samples_leaf=18,
            l2_regularization=2.0,
            learning_rate=0.05,
            max_iter=160,
            random_state=RANDOM_SEED,
        ),
    }


def ScoreTripletMatrix(
    model: Any,
    triplets: Sequence[Tuple[np.ndarray, np.ndarray, np.ndarray]],
) -> np.ndarray:
    """(N, 3) boyutunda her üçlü için (p12, p13, p23) olasılık matrisi üretir."""
    if not triplets:
        return np.zeros((0, 3), dtype=np.float32)
    stacked = np.stack([vec for tri in triplets for vec in tri], axis=0)
    probs = model.predict_proba(stacked)[:, 1].astype(np.float32)
    return probs.reshape(len(triplets), 3)


def CheckTripletAccepted(
    p12: float,
    p13: float,
    p23: float,
    edgeThreshold: float,
    minPairFloor: float,
    ruleName: str,
) -> bool:
    """Verilen graf/clique kuralına göre 3 karelik kaydın kabul edilip edilmediğini döndürür."""
    if ruleName == "clique_all_pairs":
        return (p12 >= edgeThreshold) and (p13 >= edgeThreshold) and (p23 >= edgeThreshold)

    edges: List[Tuple[int, int, float]] = []
    if p12 >= edgeThreshold:
        edges.append((1, 2, p12))
    if p13 >= edgeThreshold:
        edges.append((1, 3, p13))
    if p23 >= edgeThreshold:
        edges.append((2, 3, p23))
    cluster, _ = FindLargestConnectedComponent([1, 2, 3], edges)
    if len(cluster) < 3:
        return False
    return min(p12, p13, p23) >= minPairFloor


def EvaluateRuleOnProbs(
    sameProbs: np.ndarray,
    mixedProbs: np.ndarray,
    allDiffProbs: np.ndarray,
    edgeThreshold: float,
    minPairFloor: float,
    ruleName: str,
) -> Dict[str, Any]:
    """Olasılık matrisleri üzerinde aynı birey TAR, 2+1 ret ve 1+1+1 ret oranlarını hesaplar."""
    sameAcc = sum(
        1
        for row in sameProbs
        if CheckTripletAccepted(float(row[0]), float(row[1]), float(row[2]), edgeThreshold, minPairFloor, ruleName)
    )
    mixedRej = sum(
        1
        for row in mixedProbs
        if not CheckTripletAccepted(float(row[0]), float(row[1]), float(row[2]), edgeThreshold, minPairFloor, ruleName)
    )
    allDiffRej = sum(
        1
        for row in allDiffProbs
        if not CheckTripletAccepted(float(row[0]), float(row[1]), float(row[2]), edgeThreshold, minPairFloor, ruleName)
    )
    sameTarPct = 100.0 * sameAcc / max(1, len(sameProbs))
    mixedRejPct = 100.0 * mixedRej / max(1, len(mixedProbs))
    allDiffRejPct = 100.0 * allDiffRej / max(1, len(allDiffProbs))
    balAccPct = 0.5 * (sameTarPct + 0.5 * (mixedRejPct + allDiffRejPct))
    return {
        "ruleName": ruleName,
        "edgeThreshold": round(float(edgeThreshold), 4),
        "minPairFloor": round(float(minPairFloor), 4),
        "sameCount": int(len(sameProbs)),
        "sameAccepted": int(sameAcc),
        "sameTarPct": round(sameTarPct, 2),
        "mixedCount": int(len(mixedProbs)),
        "mixedRejected": int(mixedRej),
        "mixedRejectPct": round(mixedRejPct, 2),
        "allDiffCount": int(len(allDiffProbs)),
        "allDiffRejected": int(allDiffRej),
        "allDiffRejectPct": round(allDiffRejPct, 2),
        "balancedAccPct": round(balAccPct, 2),
    }


def ComputePairwiseRocSummary(sameProbs: np.ndarray, allDiffProbs: np.ndarray) -> Dict[str, float]:
    """Same vs All-Different çift olasılıklarında AUROC, EER ve yüzdelikleri hesaplar."""
    genuineFlat = sameProbs.ravel()
    impostorFlat = allDiffProbs.ravel()
    labels = np.concatenate([np.ones(len(genuineFlat)), np.zeros(len(impostorFlat))])
    scores = np.concatenate([genuineFlat, impostorFlat])
    auroc = float(roc_auc_score(labels, scores))
    fpr, tpr, _ = roc_curve(labels, scores)
    fnr = 1.0 - tpr
    eerIdx = int(np.argmin(np.abs(fpr - fnr)))
    eerPct = 100.0 * 0.5 * (float(fpr[eerIdx]) + float(fnr[eerIdx]))
    return {
        "auroc": round(auroc, 4),
        "eerPct": round(eerPct, 2),
        "genP10": round(float(np.percentile(genuineFlat, 10)), 4),
        "genP50": round(float(np.percentile(genuineFlat, 50)), 4),
        "genP90": round(float(np.percentile(genuineFlat, 90)), 4),
        "impP50": round(float(np.percentile(impostorFlat, 50)), 4),
        "impP90": round(float(np.percentile(impostorFlat, 90)), 4),
        "impP95": round(float(np.percentile(impostorFlat, 95)), 4),
        "impMax": round(float(np.max(impostorFlat)), 4),
    }


def CalibrateSafetyFirstRule(
    sameProbs: np.ndarray,
    mixedProbs: np.ndarray,
    allDiffProbs: np.ndarray,
    minAllDiffRejectPct: float,
    minMixedRejectPct: float,
) -> Dict[str, Any]:
    """YALNIZCA validation üzerinde güvenlik-öncelikli eşik ve graf kuralı seçer."""
    thrGrid = np.linspace(0.15, 0.96, 163)
    bestFeasible: Optional[Dict[str, Any]] = None
    bestFallback: Optional[Dict[str, Any]] = None

    for edgeThr in thrGrid:
        candidates = [
            ("clique_all_pairs", float(edgeThr)),
            ("connected_with_floor", float(edgeThr) * 0.85),
            ("connected_with_floor", float(edgeThr) * 0.70),
            ("connected_with_floor", float(edgeThr) * 0.55),
        ]
        for ruleName, floorVal in candidates:
            metrics = EvaluateRuleOnProbs(
                sameProbs, mixedProbs, allDiffProbs, float(edgeThr), floorVal, ruleName
            )
            rejAvg = 0.5 * (metrics["mixedRejectPct"] + metrics["allDiffRejectPct"])
            keyObj = (metrics["sameTarPct"], rejAvg, metrics["mixedRejectPct"], metrics["edgeThreshold"])
            if (
                metrics["allDiffRejectPct"] >= minAllDiffRejectPct
                and metrics["mixedRejectPct"] >= minMixedRejectPct
            ):
                if bestFeasible is None or keyObj > bestFeasible["_key"]:
                    metrics["_key"] = keyObj
                    bestFeasible = metrics

            fallbackKey = (
                1 if metrics["allDiffRejectPct"] >= minAllDiffRejectPct else 0,
                metrics["balancedAccPct"],
                metrics["allDiffRejectPct"],
                metrics["mixedRejectPct"],
            )
            if bestFallback is None or fallbackKey > bestFallback["_key"]:
                copyMetrics = dict(metrics)
                copyMetrics["_key"] = fallbackKey
                bestFallback = copyMetrics

    chosen = bestFeasible if bestFeasible is not None else bestFallback
    assert chosen is not None
    chosen = {k: v for k, v in chosen.items() if k != "_key"}
    chosen["metSafetyTarget"] = bestFeasible is not None
    return chosen


def EvaluateLiveDogRegressionFixtures(
    model: Any,
    edgeThreshold: float,
    minPairFloor: float,
    ruleName: str,
    hybridWeights: Dict[str, float],
    preprocessor: ImagePreprocessor,
    segmenterRouter: SegmentationRouter,
    featureExtractor: UnifiedFeatureExtractor,
) -> Dict[str, Any]:
    """TR_22924 ve TR_88645 canlı hata fikstürlerini yalnızca tanı amaçlı (test dışı) denetler."""
    fixtureRoot = PROJECT_ROOT / "tests" / "fixtures" / "consistency_regressions"
    report: Dict[str, Any] = {}
    for folderName in ("dog_TR_22924", "dog_TR_88645"):
        folder = fixtureRoot / folderName
        if not folder.is_dir():
            continue
        photos = sorted(folder.glob("photo_*.jpg"))
        shots: List[ShotRecord] = []
        for idx, p in enumerate(photos, start=1):
            img = ReadImage(p)
            roi, _, _ = segmenterRouter.SegmentRoiWithStatus(img, "dog")
            roiPrep = preprocessor.ProcessImage(roi)
            bundle = ExtractHybridFeatureBundle(img, roiPrep, preprocessor, featureExtractor)
            sig = ExtractUnaryConsistencySignature(img)
            shots.append(ShotRecord(animalId=f"fix_{idx}", imagePath=str(p), hybridBundle=bundle, unarySig=sig))
        if len(shots) == 3:
            f12 = ComputePairFeature(shots[0], shots[1], hybridWeights)
            f13 = ComputePairFeature(shots[0], shots[2], hybridWeights)
            f23 = ComputePairFeature(shots[1], shots[2], hybridWeights)
            probs = model.predict_proba(np.stack([f12, f13, f23], axis=0))[:, 1]
            accepted = CheckTripletAccepted(
                float(probs[0]), float(probs[1]), float(probs[2]), edgeThreshold, minPairFloor, ruleName
            )
            report[folderName] = {
                "accepted": accepted,
                "pairProbs": [round(float(x), 4) for x in probs],
                "edgeThreshold": edgeThreshold,
                "minPairFloor": minPairFloor,
                "ruleName": ruleName,
            }
    return report


def Main() -> None:
    tStart = time.perf_counter()
    rng = random.Random(RANDOM_SEED)

    preprocessor = ImagePreprocessor.FromConfigFile()
    qualityGate = QualityGate()
    segmenterRouter = SegmentationRouter()
    featureExtractor = UnifiedFeatureExtractor()
    matchingEngine = MatchingEngine()

    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    evalSummary: Dict[str, Any] = {
        "variant": "Variant A (Classical CV + scikit-learn)",
        "featureCount": len(PAIR_FEATURE_NAMES),
        "featureNames": list(PAIR_FEATURE_NAMES),
        "randomSeed": RANDOM_SEED,
        "species": {},
    }
    metaSummary: Dict[str, Any] = {
        "version": "v2",
        "featureCount": len(PAIR_FEATURE_NAMES),
        "featureNames": list(PAIR_FEATURE_NAMES),
        "species": {},
    }

    for speciesName in ("dog", "cat"):
        print(f"\n==================== SPECIES: {speciesName.upper()} ====================", flush=True)
        hybridWeights = matchingEngine.GetHybridWeights(speciesName)
        subjectSplits = LoadDisjointSubjectIds(speciesName)
        targets = TARGET_COUNTS[speciesName]
        print(
            f"Available disjoint subjects -> train={len(subjectSplits['train'])}, "
            f"val={len(subjectSplits['val'])}, test={len(subjectSplits['test'])}",
            flush=True,
        )

        trainAnimals = CollectQualifiedSplit(
            subjectSplits["train"], speciesName, "train", targets["train"],
            qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
        )
        valAnimals = CollectQualifiedSplit(
            subjectSplits["val"], speciesName, "val", targets["val"],
            qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
        )
        testAnimals = CollectQualifiedSplit(
            subjectSplits["test"], speciesName, "test", targets["test"],
            qualityGate, segmenterRouter, preprocessor, featureExtractor, rng,
        )

        print(f"Building train pairs (with hard color negatives) for {speciesName}...", flush=True)
        trainX, trainY, trainCounts = BuildTrainPairMatrix(trainAnimals, hybridWeights, rng)
        print(f"  Train pair counts: {trainCounts}", flush=True)

        print(f"Building validation & test triplets for {speciesName}...", flush=True)
        valTriplets = BuildEvaluationTriplets(valAnimals, hybridWeights, rng)
        testTriplets = BuildEvaluationTriplets(testAnimals, hybridWeights, rng)

        safety = SAFETY_TARGETS[speciesName]
        modelBenchmarks: Dict[str, Any] = {}
        championName = ""
        championModel = None
        championValMetrics: Optional[Dict[str, Any]] = None
        championScoreTuple = (-1, -1.0, -1.0, -1.0)

        for modelName, modelObj in BuildCandidateModels().items():
            modelObj.fit(trainX, trainY)
            valSameProbs = ScoreTripletMatrix(modelObj, valTriplets["same"])
            valMixedProbs = ScoreTripletMatrix(modelObj, valTriplets["mixed"])
            valAllDiffProbs = ScoreTripletMatrix(modelObj, valTriplets["allDiff"])
            valRoc = ComputePairwiseRocSummary(valSameProbs, valAllDiffProbs)
            chosenValRule = CalibrateSafetyFirstRule(
                valSameProbs,
                valMixedProbs,
                valAllDiffProbs,
                minAllDiffRejectPct=safety["minAllDiffRejectPct"],
                minMixedRejectPct=safety["minMixedRejectPct"],
            )
            print(
                f"  [VAL] {modelName:26s} | AUC={valRoc['auroc']:.4f} EER={valRoc['eerPct']:5.2f}% "
                f"| rule={chosenValRule['ruleName']} thr={chosenValRule['edgeThreshold']:.4f} floor={chosenValRule['minPairFloor']:.4f} "
                f"| TAR={chosenValRule['sameTarPct']:5.1f}% 2+1rej={chosenValRule['mixedRejectPct']:5.1f}% "
                f"1+1+1rej={chosenValRule['allDiffRejectPct']:5.1f}% met={chosenValRule['metSafetyTarget']}",
                flush=True,
            )
            modelBenchmarks[modelName] = {
                "validationRoc": valRoc,
                "validationSelected": chosenValRule,
            }
            rankTuple = (
                1 if chosenValRule["metSafetyTarget"] else 0,
                chosenValRule["sameTarPct"] if chosenValRule["metSafetyTarget"] else chosenValRule["balancedAccPct"],
                valRoc["auroc"],
                0.5 * (chosenValRule["mixedRejectPct"] + chosenValRule["allDiffRejectPct"]),
            )
            if rankTuple > championScoreTuple:
                championScoreTuple = rankTuple
                championName = modelName
                championModel = modelObj
                championValMetrics = chosenValRule

        assert championModel is not None and championValMetrics is not None

        # YALNIZCA BİR KEZ dokunulmamış test kümesinde değerlendir!
        testSameProbs = ScoreTripletMatrix(championModel, testTriplets["same"])
        testMixedProbs = ScoreTripletMatrix(championModel, testTriplets["mixed"])
        testAllDiffProbs = ScoreTripletMatrix(championModel, testTriplets["allDiff"])
        testRoc = ComputePairwiseRocSummary(testSameProbs, testAllDiffProbs)
        testMetrics = EvaluateRuleOnProbs(
            testSameProbs,
            testMixedProbs,
            testAllDiffProbs,
            edgeThreshold=championValMetrics["edgeThreshold"],
            minPairFloor=championValMetrics["minPairFloor"],
            ruleName=championValMetrics["ruleName"],
        )

        print(
            f"\n  >>> CHAMPION [{speciesName.upper()}]: {championName} | "
            f"rule={championValMetrics['ruleName']} thr={championValMetrics['edgeThreshold']:.4f} floor={championValMetrics['minPairFloor']:.4f}",
            flush=True,
        )
        print(
            f"  >>> UNTOUCHED TEST [{speciesName.upper()}]: "
            f"AUROC={testRoc['auroc']:.4f} EER={testRoc['eerPct']:.2f}% | "
            f"TAR={testMetrics['sameTarPct']:.1f}% ({testMetrics['sameAccepted']}/{testMetrics['sameCount']}) | "
            f"2+1 rej={testMetrics['mixedRejectPct']:.1f}% ({testMetrics['mixedRejected']}/{testMetrics['mixedCount']}) | "
            f"1+1+1 rej={testMetrics['allDiffRejectPct']:.1f}% ({testMetrics['allDiffRejected']}/{testMetrics['allDiffCount']})",
            flush=True,
        )

        fixtureCheck: Dict[str, Any] = {}
        if speciesName == "dog":
            fixtureCheck = EvaluateLiveDogRegressionFixtures(
                championModel,
                championValMetrics["edgeThreshold"],
                championValMetrics["minPairFloor"],
                championValMetrics["ruleName"],
                hybridWeights,
                preprocessor,
                segmenterRouter,
                featureExtractor,
            )
            print(f"  >>> LIVE DOG REGRESSION FIXTURES (diag only): {fixtureCheck}", flush=True)

        modelPath = MODELS_DIR / f"{speciesName}_consistency_v2.joblib"
        joblib.dump(
            {
                "species": speciesName,
                "modelName": championName,
                "model": championModel,
                "featureNames": list(PAIR_FEATURE_NAMES),
                "ruleName": championValMetrics["ruleName"],
                "edgeThreshold": championValMetrics["edgeThreshold"],
                "minPairFloor": championValMetrics["minPairFloor"],
                "hybridWeights": hybridWeights,
                "version": "v2",
            },
            modelPath,
        )
        print(f"  Saved model -> {modelPath}", flush=True)

        evalSummary["species"][speciesName] = {
            "championModel": championName,
            "modelPath": str(modelPath.relative_to(PROJECT_ROOT)).replace("\\", "/"),
            "safetyTarget": safety,
            "splitAnimalCounts": {
                "train": len(trainAnimals),
                "val": len(valAnimals),
                "test": len(testAnimals),
            },
            "trainPairCounts": trainCounts,
            "validationBenchmarks": modelBenchmarks,
            "selectedRule": championValMetrics,
            "testRoc": testRoc,
            "testMetrics": testMetrics,
            "liveRegressionDiagnostics": fixtureCheck,
        }
        metaSummary["species"][speciesName] = {
            "modelFile": f"{speciesName}_consistency_v2.joblib",
            "championModel": championName,
            "ruleName": championValMetrics["ruleName"],
            "edgeThreshold": championValMetrics["edgeThreshold"],
            "minPairFloor": championValMetrics["minPairFloor"],
            "testAuc": testRoc["auroc"],
            "testSameTarPct": testMetrics["sameTarPct"],
            "testMixedRejectPct": testMetrics["mixedRejectPct"],
            "testAllDiffRejectPct": testMetrics["allDiffRejectPct"],
        }

    evalSummary["elapsedSeconds"] = round(time.perf_counter() - tStart, 2)
    OUTPUT_EVAL_JSON.write_text(json.dumps(evalSummary, ensure_ascii=False, indent=2), encoding="utf-8")
    OUTPUT_META_JSON.write_text(json.dumps(metaSummary, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"\nDONE in {evalSummary['elapsedSeconds']}s -> {OUTPUT_EVAL_JSON}", flush=True)


if __name__ == "__main__":
    Main()
