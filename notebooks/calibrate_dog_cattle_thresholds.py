"""ZooID (MABIS) - Validation Kümesi Üzerinde Köpek ve Sığır ORB Eşik Kalibrasyonu.

AGENTS.md ve DATASET.md kurallarına uygun olarak eşik kalibrasyonu YALNIZCA
'validation' alt kümesindeki bireyler üzerinde yapılır; test kümesine dokunulmaz.
"""

import json
from pathlib import Path
import statistics
import sys
from typing import Any, Dict, List, Tuple
import cv2
import numpy as np

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from src.features.feature_extractor import UnifiedFeatureExtractor
from src.matching.matcher import MatchingEngine
from src.preprocessing.preprocessor import ImagePreprocessor
from src.segmentation.router import SegmentationRouter
from src.utils.config import METHOD_ORB

SPLIT_FILE_PATH = PROJECT_ROOT / "data" / "splits" / "species_classifier_split_seed_42.json"
IMAGE_EXTENSIONS = (".jpg", ".jpeg", ".png", ".bmp")
MAX_VAL_SUBJECTS = 50
ENROLL_COUNT = 2
TARGET_FAR = 0.01


def SafeReadBgrImage(imagePath: Path) -> np.ndarray:
    """Dosya yolundan BGR görüntüyü okur."""
    rawBytes = np.fromfile(str(imagePath), dtype=np.uint8)
    decoded = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
    if decoded is None or decoded.size == 0:
        raise ValueError(f"Görüntü okunamadı: {imagePath}")
    return decoded


def CalibrateSpeciesThresholds(
    speciesName: str,
    valSubjectIds: List[str],
    segmenterRouter: SegmentationRouter,
    preprocessor: ImagePreprocessor,
    featureExtractor: UnifiedFeatureExtractor,
    matchingEngine: MatchingEngine,
) -> Dict[str, Any]:
    """Belirtilen türün validation bireyleri için genuine/impostor ORB skorlarını hesaplar."""
    speciesDir = PROJECT_ROOT / "data" / "raw" / speciesName
    gallery: List[Tuple[str, np.ndarray, Dict[str, Any]]] = []
    probes: List[Tuple[str, np.ndarray]] = []

    for subjectId in valSubjectIds:
        subjectPath = speciesDir / subjectId
        if not subjectPath.is_dir():
            continue
        imageFiles = sorted(
            [item for item in subjectPath.iterdir() if item.is_file() and item.suffix.lower() in IMAGE_EXTENSIONS],
            key=lambda item: item.name,
        )
        if len(imageFiles) < ENROLL_COUNT + 1:
            continue

        for enrollPath in imageFiles[:ENROLL_COUNT]:
            try:
                bgrImg = SafeReadBgrImage(enrollPath)
                roi, _, _ = segmenterRouter.SegmentRoiWithStatus(bgrImg, speciesName)
                proc = preprocessor.ProcessImage(roi)
                desc = featureExtractor.ExtractFeatures(proc, method=METHOD_ORB)
                if desc is not None and desc.size > 0:
                    gallery.append((subjectId, desc, {"species": speciesName}))
            except Exception:
                continue

        probePath = imageFiles[ENROLL_COUNT]
        try:
            bgrImg = SafeReadBgrImage(probePath)
            roi, _, _ = segmenterRouter.SegmentRoiWithStatus(bgrImg, speciesName)
            proc = preprocessor.ProcessImage(roi)
            desc = featureExtractor.ExtractFeatures(proc, method=METHOD_ORB)
            if desc is not None and desc.size > 0:
                probes.append((subjectId, desc))
        except Exception:
            continue

        if len(probes) >= MAX_VAL_SUBJECTS:
            break

    genuineScores: List[float] = []
    impostorBestScores: List[float] = []
    rank1Hits = 0

    for trueSubjectId, probeDesc in probes:
        # Kendi dışındaki adaylara karşı en yüksek impostor skoru
        impostorGallery = [entry for entry in gallery if entry[0] != trueSubjectId]
        genuineGallery = [entry for entry in gallery if entry[0] == trueSubjectId]

        genRanked = matchingEngine.MatchDescriptors(probeDesc, genuineGallery, topK=1)
        genScore = float(genRanked[0][1]) if genRanked else 0.0
        genuineScores.append(genScore)

        impRanked = matchingEngine.MatchDescriptors(probeDesc, impostorGallery, topK=1)
        impScore = float(impRanked[0][1]) if impRanked else 0.0
        impostorBestScores.append(impScore)

        if genScore > impScore:
            rank1Hits += 1

    impostorSorted = sorted(impostorBestScores, reverse=True)
    far1Index = max(0, int(len(impostorSorted) * TARGET_FAR))
    calibratedUnknown = round(float(impostorSorted[far1Index]) + 0.005, 4) if impostorSorted else 0.15
    calibratedMatch = round(min(0.65, calibratedUnknown + 0.10), 4)

    return {
        "species": speciesName,
        "subjectsEvaluated": len(probes),
        "rank1Accuracy": round(rank1Hits / max(1, len(probes)), 4),
        "genuine": {
            "mean": round(statistics.mean(genuineScores or [0.0]), 4),
            "median": round(statistics.median(genuineScores or [0.0]), 4),
            "max": round(max(genuineScores or [0.0]), 4),
            "min": round(min(genuineScores or [0.0]), 4),
        },
        "impostorMaxPerProbe": {
            "mean": round(statistics.mean(impostorBestScores or [0.0]), 4),
            "median": round(statistics.median(impostorBestScores or [0.0]), 4),
            "max": round(max(impostorBestScores or [0.0]), 4),
        },
        "tarAtCurrentThreshold": round(
            sum(1 for scoreVal in genuineScores if scoreVal >= matchingEngine.GetUnknownThreshold(speciesName))
            / max(1, len(genuineScores)),
            4,
        ),
        "recommendedUnknownThreshold_FAR1pct": calibratedUnknown,
        "recommendedMatchThreshold": calibratedMatch,
        "tarAtRecommendedUnknown": round(
            sum(1 for scoreVal in genuineScores if scoreVal >= calibratedUnknown) / max(1, len(genuineScores)),
            4,
        ),
    }


def Main() -> None:
    """Validation alt kümesi üzerinde ORB eşik analizini çalıştırır."""
    splitData = json.loads(SPLIT_FILE_PATH.read_text(encoding="utf-8"))
    cattleValSubjects = sorted({item["subjectId"] for item in splitData["val"]["cattle"]})
    dogValSubjects = sorted({item["subjectId"] for item in splitData["val"]["dog"]})

    segmenterRouter = SegmentationRouter()
    preprocessor = ImagePreprocessor()
    featureExtractor = UnifiedFeatureExtractor()
    matchingEngine = MatchingEngine()

    cattleStats = CalibrateSpeciesThresholds(
        "cattle", cattleValSubjects, segmenterRouter, preprocessor, featureExtractor, matchingEngine
    )
    dogStats = CalibrateSpeciesThresholds(
        "dog", dogValSubjects, segmenterRouter, preprocessor, featureExtractor, matchingEngine
    )

    reportPayload = {"cattle": cattleStats, "dog": dogStats}
    outputPath = PROJECT_ROOT / "results" / "orb_threshold_validation_calibration.json"
    outputPath.write_text(json.dumps(reportPayload, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps(reportPayload, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    Main()
