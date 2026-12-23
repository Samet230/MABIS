"""ZooID (MABIS) - Klasik Hibrit Eslestirici (ORB + SIFT + opsiyonel Texture) Kalibrasyon ve Degerlendirme.

Varyant A: Saf klasik goruntu isleme (derin ogrenme yok).
Tum agirlik ve acik-kume esikleri YALNIZCA 'validation' alt kumesinde secilir;
son rapor dokunulmamis 'test' alt kumesinde hesaplanir.
"""

from concurrent.futures import ThreadPoolExecutor
import json
from pathlib import Path
import sys
import threading
import time
from typing import Any, Dict, List, Tuple

import cv2
import numpy as np
from sklearn.metrics import roc_auc_score, roc_curve

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from src.features.feature_extractor import UnifiedFeatureExtractor
from src.matching.matcher import MatchingEngine
from src.preprocessing.preprocessor import ImagePreprocessor
from src.segmentation.router import SegmentationRouter
from src.utils.config import METHOD_ORB, METHOD_SIFT

VAL_KNOWN = 35
VAL_UNKNOWN = 20
TEST_KNOWN = 35
TEST_UNKNOWN = 20
GALLERY_SHOTS = 3
WORKERS = 8
OUT_JSON = PROJECT_ROOT / "results" / "hybrid_matcher_calibration.json"
OUT_MD = PROJECT_ROOT / "results" / "tables" / "hybrid_matcher_before_after_report.md"

_TL_MATCHER = threading.local()


def GetMatcher() -> MatchingEngine:
    engine = getattr(_TL_MATCHER, "engine", None)
    if engine is None:
        engine = MatchingEngine()
        _TL_MATCHER.engine = engine
    return engine


def ReadBgr(path: Path) -> np.ndarray:
    raw = np.fromfile(str(path), dtype=np.uint8)
    img = cv2.imdecode(raw, cv2.IMREAD_COLOR)
    if img is None or img.size == 0:
        raise ValueError(f"Gorsel okunamadi: {path}")
    return img


def ResizeMax(img: np.ndarray, maxSide: int = 640) -> np.ndarray:
    hPx, wPx = img.shape[:2]
    longest = max(hPx, wPx)
    if longest <= maxSide:
        return img
    scale = float(maxSide) / float(longest)
    return cv2.resize(img, (max(1, int(wPx * scale)), max(1, int(hPx * scale))), interpolation=cv2.INTER_AREA)


def CollectDisjointValAndTest(
    speciesName: str,
) -> Tuple[
    List[Tuple[str, List[Path]]],
    List[Tuple[str, Path]],
    List[Tuple[str, List[Path]]],
    List[Tuple[str, Path]],
]:
    """Ilk 80 klasoru atlar (telefon ve kurumsal test hayvanlariyla cakismamasi icin)
    ve ayrik validation + test acik-kume havuzlarini dondurur."""
    rawRoot = PROJECT_ROOT / "data" / "raw" / speciesName
    allDirs: List[Tuple[str, List[Path]]] = []
    for subDir in sorted(rawRoot.iterdir()):
        if not subDir.is_dir():
            continue
        imgs = sorted(
            f for f in subDir.iterdir()
            if f.is_file() and f.suffix.lower() in {".jpg", ".jpeg", ".png"}
        )
        if len(imgs) >= GALLERY_SHOTS + 1:
            allDirs.append((subDir.name, imgs))

    offset = 80
    needed = VAL_KNOWN + VAL_UNKNOWN + TEST_KNOWN + TEST_UNKNOWN
    pool = allDirs[offset : offset + needed]
    if len(pool) < needed:
        raise RuntimeError(f"Yetersiz {speciesName} klasoru: {len(pool)} < {needed}")

    idx = 0
    valKnown = [(aid, imgs[: GALLERY_SHOTS + 1]) for aid, imgs in pool[idx : idx + VAL_KNOWN]]
    idx += VAL_KNOWN
    valUnknown = [(aid, imgs[0]) for aid, imgs in pool[idx : idx + VAL_UNKNOWN]]
    idx += VAL_UNKNOWN
    testKnown = [(aid, imgs[: GALLERY_SHOTS + 1]) for aid, imgs in pool[idx : idx + TEST_KNOWN]]
    idx += TEST_KNOWN
    testUnknown = [(aid, imgs[0]) for aid, imgs in pool[idx : idx + TEST_UNKNOWN]]
    return valKnown, valUnknown, testKnown, testUnknown


def ScoreDescriptorsParallel(
    probes: List[Tuple[str, np.ndarray]],
    gallery: List[Tuple[str, np.ndarray, Dict[str, Any]]],
) -> List[Dict[str, float]]:
    def ScoreOne(item: Tuple[str, np.ndarray]) -> Dict[str, float]:
        _, desc = item
        ranked = GetMatcher().MatchDescriptors(desc, gallery, topK=len(gallery))
        return {aid: float(score) for aid, score in ranked}

    with ThreadPoolExecutor(max_workers=WORKERS) as executor:
        return list(executor.map(ScoreOne, probes))


def ComputeEer(genMax: List[float], impMax: List[float]) -> float:
    labels = np.array([1] * len(genMax) + [0] * len(impMax))
    scores = np.array(genMax + impMax, dtype=np.float64)
    if len(set(labels.tolist())) < 2:
        return 0.0
    fpr, tpr, _ = roc_curve(labels, scores)
    fnr = 1.0 - tpr
    eerIdx = int(np.nanargmin(np.abs(fnr - fpr)))
    return round(float(((fpr[eerIdx] + fnr[eerIdx]) / 2.0) * 100.0), 2)


def FuseScoreMaps(
    mapsByMethod: Dict[str, List[Dict[str, float]]],
    weights: Dict[str, float],
) -> List[Dict[str, float]]:
    firstList = next(iter(mapsByMethod.values()))
    fusedList: List[Dict[str, float]] = []
    for idx in range(len(firstList)):
        allIds = set()
        for key in weights:
            allIds.update(mapsByMethod[key][idx].keys())
        fusedMap = {
            aid: sum(weight * mapsByMethod[key][idx].get(aid, 0.0) for key, weight in weights.items())
            for aid in allIds
        }
        fusedList.append(fusedMap)
    return fusedList


def EvaluateAtThreshold(
    knownIds: List[str],
    genMaps: List[Dict[str, float]],
    impMaps: List[Dict[str, float]],
    threshold: float,
) -> Dict[str, Any]:
    rank1Hits = 0
    dirHits = 0
    genMax: List[float] = []
    for trueId, sMap in zip(knownIds, genMaps):
        if not sMap:
            genMax.append(0.0)
            continue
        topId, topScore = max(sMap.items(), key=lambda pair: pair[1])
        genMax.append(topScore)
        if topId == trueId:
            rank1Hits += 1
            if topScore >= threshold:
                dirHits += 1
    impMax = [max(sMap.values()) if sMap else 0.0 for sMap in impMaps]
    labels = np.array([1] * len(genMax) + [0] * len(impMax))
    scores = np.array(genMax + impMax, dtype=np.float64)
    auroc = round(float(roc_auc_score(labels, scores)), 4) if len(set(labels.tolist())) == 2 else 0.0
    farPct = round(float(np.mean(np.array(impMax) >= threshold)) * 100.0, 2) if impMax else 0.0
    crrPct = round(100.0 - farPct, 2)
    return {
        "rank1Pct": round(rank1Hits / max(1, len(knownIds)) * 100.0, 2),
        "auroc": auroc,
        "eerPct": ComputeEer(genMax, impMax),
        "dirPct": round(dirHits / max(1, len(knownIds)) * 100.0, 2),
        "farPct": farPct,
        "crrPct": crrPct,
        "genMean": round(float(np.mean(genMax)), 4),
        "impMax": round(float(max(impMax)), 4) if impMax else 0.0,
        "threshold": round(threshold, 4),
    }


def CalibrateThresholdOnVal(
    impMaps: List[Dict[str, float]],
    targetFar: float = 0.02,
) -> float:
    """Validation impostor dagilimindan hedef FAR esigini hesaplar (test kullanilmaz!)."""
    impMax = sorted([max(sMap.values()) if sMap else 0.0 for sMap in impMaps], reverse=True)
    if not impMax:
        return 0.10
    # Hedef FAR <= targetFar -> en yuksek (k + 1) impostor'in hemen ustu
    allowedCount = max(0, int(len(impMax) * targetFar))
    rawThr = float(impMax[min(len(impMax) - 1, allowedCount)]) + 0.002
    return round(max(0.02, rawThr), 4)


def ExtractAllFeaturesForSplit(
    knownDirs: List[Tuple[str, List[Path]]],
    unknownDirs: List[Tuple[str, Path]],
    speciesName: str,
    segmenter: SegmentationRouter,
    preprocessor: ImagePreprocessor,
    featureExtractor: UnifiedFeatureExtractor,
) -> Tuple[
    List[str],
    Dict[str, List[Tuple[str, np.ndarray, Dict[str, Any]]]],
    Dict[str, List[Tuple[str, np.ndarray]]],
    Dict[str, List[Tuple[str, np.ndarray]]],
]:
    methods = ("orb_roi", "sift_roi", "sift_full")
    gal: Dict[str, List[Tuple[str, np.ndarray, Dict[str, Any]]]] = {m: [] for m in methods}
    genP: Dict[str, List[Tuple[str, np.ndarray]]] = {m: [] for m in methods}
    impP: Dict[str, List[Tuple[str, np.ndarray]]] = {m: [] for m in methods}
    knownIds: List[str] = []

    def ExtractOne(imgPath: Path) -> Dict[str, np.ndarray]:
        bgr = ResizeMax(ReadBgr(imgPath), 640)
        roi, _, _ = segmenter.SegmentRoiWithStatus(bgr, speciesName)
        procRoi = preprocessor.ProcessImage(roi)
        full300 = cv2.resize(bgr, (300, 300), interpolation=cv2.INTER_AREA)
        procFull = preprocessor.ProcessImage(full300)
        return {
            "orb_roi": featureExtractor.ExtractFeatures(procRoi, METHOD_ORB),
            "sift_roi": featureExtractor.ExtractFeatures(procRoi, METHOD_SIFT),
            "sift_full": featureExtractor.ExtractFeatures(procFull, METHOD_SIFT),
        }

    for aid, imgList in knownDirs:
        knownIds.append(aid)
        for gPath in imgList[:GALLERY_SHOTS]:
            feats = ExtractOne(gPath)
            for m in methods:
                gal[m].append((aid, feats[m], {}))
        qFeats = ExtractOne(imgList[GALLERY_SHOTS])
        for m in methods:
            genP[m].append((aid, qFeats[m]))

    for uid, uPath in unknownDirs:
        uFeats = ExtractOne(uPath)
        for m in methods:
            impP[m].append((uid, uFeats[m]))

    return knownIds, gal, genP, impP


def Main() -> None:
    tStart = time.perf_counter()
    segmenter = SegmentationRouter()
    preprocessor = ImagePreprocessor.FromConfigFile()
    featureExtractor = UnifiedFeatureExtractor()

    candidateConfigs: List[Tuple[str, Dict[str, float]]] = [
        ("orb_roi_only", {"orb_roi": 1.0}),
        ("sift_roi_only", {"sift_roi": 1.0}),
        ("sift_full_only", {"sift_full": 1.0}),
        ("hyb_roi_45_55", {"orb_roi": 0.45, "sift_roi": 0.55}),
        ("hyb_roi_35_65", {"orb_roi": 0.35, "sift_roi": 0.65}),
        ("hyb_orb_siftfull_40_60", {"orb_roi": 0.40, "sift_full": 0.60}),
        ("hyb_triple_30_30_40", {"orb_roi": 0.30, "sift_roi": 0.30, "sift_full": 0.40}),
    ]

    fullReport: Dict[str, Any] = {"variant": "Variant A (Classical CV Only)", "species": {}}

    for speciesName in ("cattle", "dog", "cat"):
        spStart = time.perf_counter()
        valKnown, valUnknown, testKnown, testUnknown = CollectDisjointValAndTest(speciesName)

        print(f"\n=== {speciesName.upper()} VALIDATION ({VAL_KNOWN}k/{VAL_UNKNOWN}u) ===", flush=True)
        valIds, valGal, valGenP, valImpP = ExtractAllFeaturesForSplit(
            valKnown, valUnknown, speciesName, segmenter, preprocessor, featureExtractor
        )
        valGenMaps = {m: ScoreDescriptorsParallel(valGenP[m], valGal[m]) for m in ("orb_roi", "sift_roi", "sift_full")}
        valImpMaps = {m: ScoreDescriptorsParallel(valImpP[m], valGal[m]) for m in ("orb_roi", "sift_roi", "sift_full")}

        # Select best hybrid configuration strictly on VALIDATION (AUROC + DIR@FAR<=0.02 + Rank-1)
        bestName = ""
        bestWeights: Dict[str, float] = {}
        bestThr = 0.0
        bestKeyTuple = (-1.0, -1.0, -1.0)
        valTable: Dict[str, Any] = {}

        for cfgName, weights in candidateConfigs:
            gFused = FuseScoreMaps(valGenMaps, weights)
            iFused = FuseScoreMaps(valImpMaps, weights)
            thr = CalibrateThresholdOnVal(iFused, targetFar=0.02)
            metrics = EvaluateAtThreshold(valIds, gFused, iFused, thr)
            valTable[cfgName] = metrics
            print(
                f"  VAL {cfgName:24s}: R1={metrics['rank1Pct']:6.2f}% AUROC={metrics['auroc']:.4f} "
                f"EER={metrics['eerPct']:5.2f}% DIR={metrics['dirPct']:5.2f}% thr={thr:.4f} impMax={metrics['impMax']:.4f}",
                flush=True,
            )
            # Only consider hybrid configs for winner (keep baseline logged for comparison!)
            if cfgName.startswith("hyb_"):
                scoreTuple = (metrics["auroc"], metrics["dirPct"], metrics["rank1Pct"])
                if scoreTuple > bestKeyTuple:
                    bestKeyTuple = scoreTuple
                    bestName = cfgName
                    bestWeights = weights
                    bestThr = thr

        print(f"  -> SELECTED ON VAL: {bestName} weights={bestWeights} thr={bestThr:.4f}", flush=True)

        # Evaluate baseline (ORB only) and selected Hybrid champion on UNTOUCHED TEST split!
        testIds, testGal, testGenP, testImpP = ExtractAllFeaturesForSplit(
            testKnown, testUnknown, speciesName, segmenter, preprocessor, featureExtractor
        )
        testGenMaps = {m: ScoreDescriptorsParallel(testGenP[m], testGal[m]) for m in ("orb_roi", "sift_roi", "sift_full")}
        testImpMaps = {m: ScoreDescriptorsParallel(testImpP[m], testGal[m]) for m in ("orb_roi", "sift_roi", "sift_full")}

        orbValThr = CalibrateThresholdOnVal(valImpMaps["orb_roi"], targetFar=0.02)
        testBaselineOrb = EvaluateAtThreshold(testIds, testGenMaps["orb_roi"], testImpMaps["orb_roi"], orbValThr)
        testHybrid = EvaluateAtThreshold(
            testIds,
            FuseScoreMaps(testGenMaps, bestWeights),
            FuseScoreMaps(testImpMaps, bestWeights),
            bestThr,
        )
        print(f"  TEST BASELINE ORB : {testBaselineOrb}", flush=True)
        print(f"  TEST HYBRID ({bestName}): {testHybrid}", flush=True)

        fullReport["species"][speciesName] = {
            "selectedConfig": bestName,
            "weights": bestWeights,
            "recommendedThresholds": {
                "match_threshold": round(min(0.65, bestThr + 0.06), 4),
                "uncertain_threshold": bestThr,
                "unknown_threshold": bestThr,
            },
            "validationResults": valTable,
            "testBaselineOrb": testBaselineOrb,
            "testHybrid": testHybrid,
            "elapsedSeconds": round(time.perf_counter() - spStart, 2),
        }

    fullReport["totalElapsedSeconds"] = round(time.perf_counter() - tStart, 2)
    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUT_JSON.write_text(json.dumps(fullReport, indent=2, ensure_ascii=False), encoding="utf-8")

    mdLines = [
        "# Klasik Hibrit Eşleştirici (ORB + SIFT + RANSAC) — Önce vs Sonra Raporu",
        "",
        "**Kural:** Varyant A (Saf Klasik Bilgisayarlı Görü — derin öğrenme yok)  ",
        f"**Protokol:** Validation (`{VAL_KNOWN}` bilinen / `{VAL_UNKNOWN}` yabancı) üzerinde ağırlık & eşik seçimi → Dokunulmamış Test (`{TEST_KNOWN}` bilinen / `{TEST_UNKNOWN}` yabancı)",
        "",
        "| Tür | Seçilen Füzyon | ORB Rank-1 → Hibrit | ORB AUROC → Hibrit | ORB EER → Hibrit | ORB DIR → Hibrit | Test FAR (%) | Kalibre Eşik |",
        "| --- | --- | :---: | :---: | :---: | :---: | ---: | ---: |",
    ]
    for sp in ("cattle", "dog", "cat"):
        spData = fullReport["species"][sp]
        b = spData["testBaselineOrb"]
        h = spData["testHybrid"]
        mdLines.append(
            f"| **{sp}** | `{spData['selectedConfig']}` | "
            f"{b['rank1Pct']}% → **{h['rank1Pct']}%** | "
            f"{b['auroc']} → **{h['auroc']}** | "
            f"{b['eerPct']}% → **{h['eerPct']}%** | "
            f"{b['dirPct']}% → **{h['dirPct']}%** | "
            f"{h['farPct']}% | `{spData['recommendedThresholds']['unknown_threshold']}` |"
        )
    OUT_MD.parent.mkdir(parents=True, exist_ok=True)
    OUT_MD.write_text("\n".join(mdLines) + "\n", encoding="utf-8")
    print(f"\nSAVED: {OUT_JSON}\nSAVED: {OUT_MD}", flush=True)


if __name__ == "__main__":
    Main()
