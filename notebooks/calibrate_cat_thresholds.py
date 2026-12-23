"""ZooID (MABIS) - D5 Gerçek Kedi ORB Eşik Kalibrasyonu ve E1/E3 Biyometrik Değerlendirme.

AGENTS.md ve DATASET.md kurallarına uygun olarak:
- Tüm karar eşikleri (unknown/uncertain/match) YALNIZCA 'validation' bireyleri üzerinde kalibre edilir.
- E1 kapalı-küme ve E3 açık-küme metrikleri dokunulmamış 'test' / 'impostor' bireylerinde hesaplanır.
- Varyant A: Saf klasik CV (LBP, GLCM, LBP+GLCM, ORB+RANSAC).
"""

from concurrent.futures import ThreadPoolExecutor
import json
from pathlib import Path
import statistics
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
from src.utils.config import METHOD_GLCM, METHOD_LBP, METHOD_LBP_GLCM, METHOD_ORB

E1_SPLIT_PATH = PROJECT_ROOT / "data" / "splits" / "split_cat_d5_e1_seed_0.json"
E3_SPLIT_PATH = PROJECT_ROOT / "data" / "splits" / "split_cat_d5_e3_seed_0.json"
SPECIES_SPLIT_PATH = PROJECT_ROOT / "data" / "splits" / "species_classifier_split_seed_42.json"
RESULTS_TABLES_DIR = PROJECT_ROOT / "results" / "tables"
CALIBRATION_JSON_PATH = PROJECT_ROOT / "results" / "cat_d5_threshold_calibration.json"

MAX_VAL_CATS_ORB = 60
MAX_TEST_CATS_E1_TEXTURE = 120
MAX_E3_KNOWN_ORB = 60
MAX_E3_UNKNOWN_ORB = 30
TARGET_FAR = 0.01
ORB_MATCH_WORKERS = 8

_THREAD_LOCAL_MATCHER = threading.local()


def GetThreadMatcher() -> MatchingEngine:
    """Her iş parçacığı için ayrı, güvenli bir MatchingEngine örneği döndürür."""
    engine = getattr(_THREAD_LOCAL_MATCHER, "engine", None)
    if engine is None:
        engine = MatchingEngine()
        _THREAD_LOCAL_MATCHER.engine = engine
    return engine


def ScoreOrbPairParallel(
    items: List[Tuple[str, np.ndarray]],
    gallery: List[Tuple[str, np.ndarray, Dict[str, Any]]],
    excludeSelf: bool = False,
    onlySelf: bool = False,
) -> List[Tuple[str, str, float]]:
    """ORB+RANSAC eşleştirme skorlarını paralel hesaplar; (trueId, topId, score) döndürür."""

    def ScoreOne(itemTuple: Tuple[str, np.ndarray]) -> Tuple[str, str, float]:
        trueId, probeDesc = itemTuple
        localMatcher = GetThreadMatcher()
        if onlySelf:
            candidates = [entry for entry in gallery if entry[0] == trueId]
        elif excludeSelf:
            candidates = [entry for entry in gallery if entry[0] != trueId]
        else:
            candidates = gallery
        ranked = localMatcher.MatchDescriptors(probeDesc, candidates, topK=1)
        if not ranked:
            return (trueId, "", 0.0)
        return (trueId, ranked[0][0], float(ranked[0][1]))

    with ThreadPoolExecutor(max_workers=ORB_MATCH_WORKERS) as executor:
        return list(executor.map(ScoreOne, items))


def SafeReadBgr(relPath: str) -> np.ndarray:
    """Göreli dosya yolundan BGR görüntüyü güvenli okur."""
    rawBytes = np.fromfile(str(PROJECT_ROOT / relPath), dtype=np.uint8)
    decoded = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
    if decoded is None or decoded.size == 0:
        raise ValueError(f"Görüntü okunamadı: {relPath}")
    return decoded


def PrepareCatRoi(
    relPath: str,
    segmenter: SegmentationRouter,
    preprocessor: ImagePreprocessor,
) -> np.ndarray:
    """Görüntüyü küçültüp (hız için) kedi ROI segmentasyonu ve CLAHE ön işlemesinden geçirir."""
    bgrImg = SafeReadBgr(relPath)
    hPx, wPx = bgrImg.shape[:2]
    maxSide = 640
    if max(hPx, wPx) > maxSide:
        scale = float(maxSide) / float(max(hPx, wPx))
        bgrImg = cv2.resize(bgrImg, (int(wPx * scale), int(hPx * scale)), interpolation=cv2.INTER_AREA)
    roi, _, _ = segmenter.SegmentRoiWithStatus(bgrImg, "cat")
    return preprocessor.ProcessImage(roi)


def CosineSimilarityNormalized(vecA: np.ndarray, vecB: np.ndarray) -> float:
    """İki L2-normalize edilmemiş vektör arasında kosinüs benzerliği hesaplar."""
    normA = float(np.linalg.norm(vecA))
    normB = float(np.linalg.norm(vecB))
    if normA < 1e-8 or normB < 1e-8:
        return 0.0
    return float(np.dot(vecA, vecB) / (normA * normB))


def ComputeEerAndDecidability(genuineScores: List[float], impostorScores: List[float]) -> Tuple[float, float]:
    """Genuine ve impostor skorlarından EER (%) ve decidability index (d') hesaplar."""
    if not genuineScores or not impostorScores:
        return 0.0, 0.0
    labels = np.array([1] * len(genuineScores) + [0] * len(impostorScores))
    scores = np.array(genuineScores + impostorScores, dtype=np.float64)
    fpr, tpr, _ = roc_curve(labels, scores)
    fnr = 1.0 - tpr
    eerIdx = int(np.nanargmin(np.abs(fnr - fpr)))
    eerPct = float(((fpr[eerIdx] + fnr[eerIdx]) / 2.0) * 100.0)

    meanGen = float(np.mean(genuineScores))
    meanImp = float(np.mean(impostorScores))
    varGen = float(np.var(genuineScores))
    varImp = float(np.var(impostorScores))
    denom = float(np.sqrt(0.5 * (varGen + varImp)))
    dPrime = abs(meanGen - meanImp) / denom if denom > 1e-8 else 0.0
    return round(eerPct, 2), round(dPrime, 2)


def EvaluateTextureMethodOnE1(
    methodName: str,
    galleryRois: Dict[str, List[np.ndarray]],
    testRois: Dict[str, List[np.ndarray]],
    featureExtractor: UnifiedFeatureExtractor,
) -> Dict[str, Any]:
    """LBP, GLCM veya LBP+GLCM yöntemlerini E1 kedi alt kümesinde değerlendirir."""
    galleryVecs: List[Tuple[str, np.ndarray]] = []
    for animalId, roiList in galleryRois.items():
        for roiMat in roiList:
            vec = featureExtractor.ExtractFeatures(roiMat, method=methodName).astype(np.float32).ravel()
            normVal = float(np.linalg.norm(vec))
            if normVal > 1e-8:
                vec = vec / normVal
            galleryVecs.append((animalId, vec))

    galleryIds = [entry[0] for entry in galleryVecs]
    galleryMat = np.vstack([entry[1] for entry in galleryVecs])

    rank1Hits = 0
    totalProbes = 0
    genuineScores: List[float] = []
    impostorScores: List[float] = []

    for trueId, probeList in testRois.items():
        for roiMat in probeList:
            vec = featureExtractor.ExtractFeatures(roiMat, method=methodName).astype(np.float32).ravel()
            normVal = float(np.linalg.norm(vec))
            if normVal > 1e-8:
                vec = vec / normVal
            sims = galleryMat @ vec
            bestIdx = int(np.argmax(sims))
            if galleryIds[bestIdx] == trueId:
                rank1Hits += 1
            totalProbes += 1

            genMax = max(float(sims[i]) for i, gid in enumerate(galleryIds) if gid == trueId)
            impMax = max(float(sims[i]) for i, gid in enumerate(galleryIds) if gid != trueId)
            genuineScores.append(genMax)
            impostorScores.append(impMax)

    eerPct, dPrime = ComputeEerAndDecidability(genuineScores, impostorScores)
    return {
        "method": methodName.upper(),
        "subjects": len(testRois),
        "probes": totalProbes,
        "rank1Pct": round((rank1Hits / max(1, totalProbes)) * 100.0, 2),
        "dPrime": dPrime,
        "eerPct": eerPct,
    }


def Main() -> None:
    """Kedi D5 ORB eşik kalibrasyonu ve E1/E3 gerçek değerlendirmesini yürütür."""
    tStart = time.perf_counter()
    if not E1_SPLIT_PATH.is_file() or not E3_SPLIT_PATH.is_file():
        raise FileNotFoundError("Önce scripts/make_cat_d5_splits.py çalıştırılmalıdır.")

    e1Split = json.loads(E1_SPLIT_PATH.read_text(encoding="utf-8"))
    e3Split = json.loads(E3_SPLIT_PATH.read_text(encoding="utf-8"))
    speciesSplit = json.loads(SPECIES_SPLIT_PATH.read_text(encoding="utf-8"))

    segmenter = SegmentationRouter()
    preprocessor = ImagePreprocessor.FromConfigFile()
    featureExtractor = UnifiedFeatureExtractor()

    # 1. E1 Doku Yöntemleri (LBP / GLCM / LBP_GLCM) — ilk MAX_TEST_CATS_E1_TEXTURE birey (deterministik)
    selectedE1Ids = set(e1Split["animalIds"][:MAX_TEST_CATS_E1_TEXTURE])
    galleryRoisByCat: Dict[str, List[np.ndarray]] = {}
    testRoisByCat: Dict[str, List[np.ndarray]] = {}
    valRoisByCat: Dict[str, np.ndarray] = {}

    print(f"[E1] {len(selectedE1Ids)} gerçek D5 kedi için ROI çıkarılıyor...", flush=True)
    for item in e1Split["gallery"]:
        aid = item["animal_id"]
        if aid not in selectedE1Ids:
            continue
        try:
            galleryRoisByCat.setdefault(aid, []).append(PrepareCatRoi(item["image_path"], segmenter, preprocessor))
        except Exception:
            continue

    for item in e1Split["test"]:
        aid = item["animal_id"]
        if aid not in selectedE1Ids or aid not in galleryRoisByCat:
            continue
        try:
            testRoisByCat.setdefault(aid, []).append(PrepareCatRoi(item["image_path"], segmenter, preprocessor))
        except Exception:
            continue

    for item in e1Split["validation"]:
        aid = item["animal_id"]
        if aid not in selectedE1Ids or aid not in galleryRoisByCat:
            continue
        try:
            valRoisByCat[aid] = PrepareCatRoi(item["image_path"], segmenter, preprocessor)
        except Exception:
            continue

    e1TextureResults: List[Dict[str, Any]] = []
    for methodName in (METHOD_LBP, METHOD_GLCM, METHOD_LBP_GLCM):
        res = EvaluateTextureMethodOnE1(methodName, galleryRoisByCat, testRoisByCat, featureExtractor)
        e1TextureResults.append(res)
        print(f"  [E1 {res['method']}] Rank-1={res['rank1Pct']}%, d'={res['dPrime']}, EER={res['eerPct']}%", flush=True)

    # 2. ORB + RANSAC Validation Kalibrasyonu (YALNIZCA validation kareleri!)
    orbCalibIds = [aid for aid in sorted(valRoisByCat.keys())][:MAX_VAL_CATS_ORB]
    orbGallery: List[Tuple[str, np.ndarray, Dict[str, Any]]] = []
    orbValProbes: List[Tuple[str, np.ndarray]] = []
    orbTestProbes: List[Tuple[str, np.ndarray]] = []

    print(f"[ORB CAL] {len(orbCalibIds)} kedi bireyi ile validation kalibrasyonu başlatılıyor ({ORB_MATCH_WORKERS} iş parçacığı)...", flush=True)
    for aid in orbCalibIds:
        for roiMat in galleryRoisByCat[aid][:3]:
            desc = featureExtractor.ExtractFeatures(roiMat, method=METHOD_ORB)
            if desc is not None and desc.size > 0:
                orbGallery.append((aid, desc, {"species": "cat"}))
        valDesc = featureExtractor.ExtractFeatures(valRoisByCat[aid], method=METHOD_ORB)
        if valDesc is not None and valDesc.size > 0:
            orbValProbes.append((aid, valDesc))
        if aid in testRoisByCat and testRoisByCat[aid]:
            testDesc = featureExtractor.ExtractFeatures(testRoisByCat[aid][0], method=METHOD_ORB)
            if testDesc is not None and testDesc.size > 0:
                orbTestProbes.append((aid, testDesc))

    valGenTuples = ScoreOrbPairParallel(orbValProbes, orbGallery, onlySelf=True)
    valImpTuples = ScoreOrbPairParallel(orbValProbes, orbGallery, excludeSelf=True)
    valGenScores = [item[2] for item in valGenTuples]
    valImpScores = [item[2] for item in valImpTuples]
    print(f"  [ORB CAL] Val tamamlandı: gen_mean={statistics.mean(valGenScores or [0.0]):.4f}, imp_max={max(valImpScores or [0.0]):.4f}", flush=True)

    # Çapraz tür impostor skorları (validation dog + cattle -> cat ORB galerisi)
    crossProbes: List[Tuple[str, np.ndarray]] = []
    for crossSpecies in ("dog", "cattle"):
        for crossItem in speciesSplit["val"][crossSpecies][:10]:
            try:
                bgrCross = SafeReadBgr(crossItem["imagePath"])
                roiCross, _, _ = segmenter.SegmentRoiWithStatus(bgrCross, "cat")
                procCross = preprocessor.ProcessImage(roiCross)
                descCross = featureExtractor.ExtractFeatures(procCross, method=METHOD_ORB)
                if descCross is not None and descCross.size > 0:
                    crossProbes.append((crossSpecies, descCross))
            except Exception:
                continue
    crossTuples = ScoreOrbPairParallel(crossProbes, orbGallery)
    crossScores = [item[2] for item in crossTuples]
    print(f"  [ORB CAL] Çapraz-tür tamamlandı: count={len(crossScores)}, max={max(crossScores or [0.0]):.4f}", flush=True)

    combinedValImpostors = valImpScores + crossScores
    impSorted = sorted(combinedValImpostors, reverse=True)
    farIdx = max(0, int(len(impSorted) * TARGET_FAR))
    calibratedUnknown = round(max(0.05, float(impSorted[farIdx]) + 0.005), 4) if impSorted else 0.15
    calibratedMatch = round(min(0.65, calibratedUnknown + 0.10), 4)

    # E1 ORB test değerlendirmesi
    e1GenTuples = ScoreOrbPairParallel(orbTestProbes, orbGallery, onlySelf=True)
    e1ImpTuples = ScoreOrbPairParallel(orbTestProbes, orbGallery, excludeSelf=True)
    e1OrbGen = [item[2] for item in e1GenTuples]
    e1OrbImp = [item[2] for item in e1ImpTuples]
    e1OrbRank1 = sum(1 for gScore, iScore in zip(e1OrbGen, e1OrbImp) if gScore > iScore)
    orbEerPct, orbDPrime = ComputeEerAndDecidability(e1OrbGen, e1OrbImp)
    e1OrbRow = {
        "method": "ORB+RANSAC",
        "subjects": len(orbTestProbes),
        "probes": len(orbTestProbes),
        "rank1Pct": round((e1OrbRank1 / max(1, len(orbTestProbes))) * 100.0, 2),
        "dPrime": orbDPrime,
        "eerPct": orbEerPct,
    }
    e1TextureResults.append(e1OrbRow)
    print(f"  [E1 ORB+RANSAC] Rank-1={e1OrbRow['rank1Pct']}%, d'={orbDPrime}, EER={orbEerPct}%", flush=True)

    # 3. E3 Açık-Küme (bilinen vs bilinmeyen gerçek D5 kedileri) — ORB+RANSAC
    e3KnownIds = set(e3Split["knownAnimalIds"][:MAX_E3_KNOWN_ORB])
    e3UnknownIds = set(e3Split["unknownAnimalIds"][:MAX_E3_UNKNOWN_ORB])
    e3Gallery: List[Tuple[str, np.ndarray, Dict[str, Any]]] = []
    e3GenProbes: List[Tuple[str, np.ndarray]] = []
    e3ImpProbes: List[Tuple[str, np.ndarray]] = []

    print(f"[E3] Açık-küme değerlendirme ({len(e3KnownIds)} bilinen / {len(e3UnknownIds)} bilinmeyen kedi)...", flush=True)
    for item in e3Split["gallery"]:
        if item["animal_id"] not in e3KnownIds:
            continue
        try:
            roiMat = PrepareCatRoi(item["image_path"], segmenter, preprocessor)
            desc = featureExtractor.ExtractFeatures(roiMat, method=METHOD_ORB)
            if desc is not None and desc.size > 0:
                e3Gallery.append((item["animal_id"], desc, {"species": "cat"}))
        except Exception:
            continue

    seenKnownProbe = set()
    for item in e3Split["genuineProbes"]:
        aid = item["animal_id"]
        if aid not in e3KnownIds or aid in seenKnownProbe:
            continue
        try:
            roiMat = PrepareCatRoi(item["image_path"], segmenter, preprocessor)
            desc = featureExtractor.ExtractFeatures(roiMat, method=METHOD_ORB)
            if desc is not None and desc.size > 0:
                e3GenProbes.append((aid, desc))
                seenKnownProbe.add(aid)
        except Exception:
            continue

    seenUnknownProbe = set()
    for item in e3Split["impostorProbes"]:
        aid = item["animal_id"]
        if aid not in e3UnknownIds or aid in seenUnknownProbe:
            continue
        try:
            roiMat = PrepareCatRoi(item["image_path"], segmenter, preprocessor)
            desc = featureExtractor.ExtractFeatures(roiMat, method=METHOD_ORB)
            if desc is not None and desc.size > 0:
                e3ImpProbes.append((aid, desc))
                seenUnknownProbe.add(aid)
        except Exception:
            continue

    e3GenTuples = ScoreOrbPairParallel(e3GenProbes, e3Gallery)
    e3ImpTuples = ScoreOrbPairParallel(e3ImpProbes, e3Gallery)
    e3GenScores = [item[2] for item in e3GenTuples]
    e3GenRank1AtCal = sum(
        1 for trueId, topId, topScore in e3GenTuples if topId == trueId and topScore >= calibratedUnknown
    )
    e3ImpScores = [item[2] for item in e3ImpTuples]

    e3Labels = np.array([1] * len(e3GenScores) + [0] * len(e3ImpScores))
    e3AllScores = np.array(e3GenScores + e3ImpScores, dtype=np.float64)
    e3Auroc = round(float(roc_auc_score(e3Labels, e3AllScores)), 4) if len(set(e3Labels.tolist())) == 2 else 0.0
    calFarPct = round(float(np.mean(np.array(e3ImpScores) >= calibratedUnknown)) * 100.0, 2) if e3ImpScores else 0.0
    calCrrPct = round(100.0 - calFarPct, 2)
    calDirPct = round((e3GenRank1AtCal / max(1, len(e3GenProbes))) * 100.0, 2)

    calibrationPayload = {
        "species": "cat",
        "dataset": "D5 Cat Individual Images",
        "calibratedOn": "validation_only",
        "valSubjectsEvaluated": len(orbValProbes),
        "valGenuine": {
            "mean": round(statistics.mean(valGenScores or [0.0]), 4),
            "median": round(statistics.median(valGenScores or [0.0]), 4),
            "max": round(max(valGenScores or [0.0]), 4),
        },
        "valImpostor": {
            "mean": round(statistics.mean(valImpScores or [0.0]), 4),
            "max": round(max(valImpScores or [0.0]), 4),
        },
        "valCrossSpeciesImpostor": {
            "count": len(crossScores),
            "mean": round(statistics.mean(crossScores or [0.0]), 4),
            "max": round(max(crossScores or [0.0]), 4),
        },
        "recommendedThresholds": {
            "match_threshold": calibratedMatch,
            "uncertain_threshold": calibratedUnknown,
            "unknown_threshold": calibratedUnknown,
        },
        "e1Results": e1TextureResults,
        "e3Results": {
            "knownProbes": len(e3GenProbes),
            "unknownProbes": len(e3ImpProbes),
            "auroc": e3Auroc,
            "calibratedThreshold": calibratedUnknown,
            "calibratedDirPct": calDirPct,
            "calibratedFarPct": calFarPct,
            "calibratedCrrPct": calCrrPct,
        },
        "elapsedSeconds": round(time.perf_counter() - tStart, 2),
    }

    CALIBRATION_JSON_PATH.parent.mkdir(parents=True, exist_ok=True)
    CALIBRATION_JSON_PATH.write_text(json.dumps(calibrationPayload, indent=2, ensure_ascii=False), encoding="utf-8")

    RESULTS_TABLES_DIR.mkdir(parents=True, exist_ok=True)
    e1MdLines = [
        "# E1 Değerlendirme Protokolü — D5 Cat Individual Images Gerçek Kedi Raporu",
        "",
        f"**Veri Seti:** D5 Cat Individual Images (`{len(e1Split['animalIds'])}` toplam gerçek birey, E1 alt küme değerlendirmesi: `{len(selectedE1Ids)}` doku / `{len(orbTestProbes)}` ORB birey)",
        "**Kural:** Varyant A (Klasik Sayısal Görüntü İşleme, Derin Öğrenme Yok)",
        "",
        "| Yöntem | Birey | Sorgu | Rank-1 (%) | Decidability (d') | EER (%) |",
        "| --- | ---: | ---: | ---: | ---: | ---: |",
    ]
    for row in e1TextureResults:
        e1MdLines.append(
            f"| {row['method']} | {row['subjects']} | {row['probes']} | {row['rank1Pct']} | {row['dPrime']} | {row['eerPct']} |"
        )
    (RESULTS_TABLES_DIR / "e1_benchmark_cat_report.md").write_text("\n".join(e1MdLines) + "\n", encoding="utf-8")

    e3MdLines = [
        "# E3 Protokolü — D5 Gerçek Kedi Açık-Küme (Open-Set) Değerlendirme Raporu",
        "",
        f"**Veri Seti:** D5 Cat Individual Images (`{len(e3GenProbes)}` bilinen sorgu, `{len(e3ImpProbes)}` bilinmeyen yabancı kedi sorgusu)",
        "**Eşik Kalibrasyonu:** Yalnızca `validation` kümesinde (`FAR ≤ %1` hedefi)",
        "",
        "| Yöntem | Açık-Küme AUROC | Kalibre Eşik (τ) | Kalibre DIR (%) | Kalibre FAR (%) | Kalibre CRR (%) |",
        "| --- | ---: | ---: | ---: | ---: | ---: |",
        f"| ORB+RANSAC | {e3Auroc} | {calibratedUnknown} | {calDirPct} | {calFarPct} | {calCrrPct} |",
    ]
    (RESULTS_TABLES_DIR / "e3_open_set_cat_report.md").write_text("\n".join(e3MdLines) + "\n", encoding="utf-8")

    print(json.dumps(calibrationPayload, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    Main()
