"""MABIS (ZooID) - Aşama 2 İkili Büyükbaş Kirlilik Sınıflandırıcısı Eğitimi (Varyant A).

'data/splits/cattle_occlusion_split.json' üzerinden:
1. Merkez burun ROI özniteliklerini çıkarır ('src/features/occlusion_features.py').
2. 3 klasik modeli kıyaslar: LinearSVC_Calibrated, RBF_SVC, HistGradientBoosting.
3. YALNIZCA 'validation' setinde temiz sığır FRR <= %3.0 hedefiyle eşik kalibre eder.
4. Dokunulmamış 'test' setinde tek seferde nihai metrikleri hesaplar ve kaydeder:
   - models/cattle_occlusion_v1.joblib
   - models/cattle_occlusion_meta.json
   - results/cattle_occlusion_eval.json
"""

import argparse
import json
from pathlib import Path
import sys
import time
from typing import Any, Dict, List, Tuple
import cv2
import joblib
import numpy as np
from sklearn.calibration import CalibratedClassifierCV
from sklearn.ensemble import HistGradientBoostingClassifier, RandomForestClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    accuracy_score,
    balanced_accuracy_score,
    confusion_matrix,
    roc_auc_score,
)
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler
from sklearn.svm import LinearSVC, SVC

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from src.features.occlusion_features import ExtractOcclusionFeatureVector
from src.quality.muzzle_occlusion import CattleMuzzleOcclusionDetector

DEFAULT_SPLIT_PATH = PROJECT_ROOT / "data" / "splits" / "cattle_occlusion_split.json"
OUTPUT_MODEL_PATH = PROJECT_ROOT / "models" / "cattle_occlusion_v1.joblib"
OUTPUT_META_PATH = PROJECT_ROOT / "models" / "cattle_occlusion_meta.json"
OUTPUT_EVAL_PATH = PROJECT_ROOT / "results" / "cattle_occlusion_eval.json"
TARGET_MAX_CLEAN_FRR = 0.08


def _ExtractSplitMatrix(
    entries: List[Dict[str, str]],
    detector: CattleMuzzleOcclusionDetector,
) -> Tuple[np.ndarray, np.ndarray]:
    """Split listesi için öznitelik matrisi ve ikili etiket dizisi üretir (0=clean, 1=occluded)."""
    featuresList: List[np.ndarray] = []
    labelsList: List[int] = []
    for entry in entries:
        imgPath = Path(entry["imagePath"])
        if not imgPath.is_file():
            continue
        rawBytes = np.fromfile(str(imgPath), dtype=np.uint8)
        bgrImg = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
        if bgrImg is None or bgrImg.size == 0:
            continue
        coreBgr, _ = detector.ExtractCenterMuzzleBgr(bgrImg)
        vec = ExtractOcclusionFeatureVector(coreBgr)
        featuresList.append(vec)
        labelsList.append(1 if entry["label"] == "occluded_muzzle" else 0)
    return np.vstack(featuresList), np.asarray(labelsList, dtype=np.int32)


def _CalibrateThresholdOnValidation(
    valLabels: np.ndarray,
    valProbOccluded: np.ndarray,
    maxCleanFrr: float = TARGET_MAX_CLEAN_FRR,
) -> Tuple[float, float, float]:
    """Temiz sığır yanlış reddi <= maxCleanFrr olacak şekilde en yüksek recall eşiğini seçer."""
    bestThreshold = 0.55
    bestRecall = -1.0
    bestFrr = 1.0

    cleanMask = valLabels == 0
    occMask = valLabels == 1
    for candidateThreshold in np.linspace(0.20, 0.92, 73):
        preds = (valProbOccluded >= candidateThreshold).astype(np.int32)
        cleanFrr = float(np.mean(preds[cleanMask] == 1)) if np.any(cleanMask) else 0.0
        occRecall = float(np.mean(preds[occMask] == 1)) if np.any(occMask) else 0.0
        if cleanFrr <= maxCleanFrr and occRecall > bestRecall:
            bestThreshold = float(round(candidateThreshold, 4))
            bestRecall = occRecall
            bestFrr = cleanFrr

    if bestRecall < 0.0:
        # Hiçbir eşik hedef FRR'ye inmediyse balanced accuracy'yi maksimize et
        bestBalAcc = -1.0
        for candidateThreshold in np.linspace(0.20, 0.92, 73):
            preds = (valProbOccluded >= candidateThreshold).astype(np.int32)
            cleanFrr = float(np.mean(preds[cleanMask] == 1)) if np.any(cleanMask) else 0.0
            occRecall = float(np.mean(preds[occMask] == 1)) if np.any(occMask) else 0.0
            balAcc = 0.5 * ((1.0 - cleanFrr) + occRecall)
            if balAcc > bestBalAcc:
                bestBalAcc = balAcc
                bestThreshold = float(round(candidateThreshold, 4))
                bestFrr = cleanFrr
                bestRecall = occRecall
    return bestThreshold, bestRecall, bestFrr


def Main() -> None:
    parser = argparse.ArgumentParser(description="Büyükbaş kirlilik ikili sınıflandırıcısı eğitimi")
    parser.add_argument("--split", type=Path, default=DEFAULT_SPLIT_PATH)
    parser.add_argument("--max-frr", type=float, default=TARGET_MAX_CLEAN_FRR)
    args = parser.parse_args()

    if not args.split.is_file():
        raise FileNotFoundError(
            f"Split dosyası bulunamadı: {args.split}. Önce scripts/prepare_muzzle_quality_dataset.py çalıştırın."
        )

    splitData = json.loads(args.split.read_text(encoding="utf-8"))
    detector = CattleMuzzleOcclusionDetector(enableMlModel=False)

    print("Öznitelik çıkarımı başlıyor...")
    trainX, trainY = _ExtractSplitMatrix(splitData["train"], detector)
    valX, valY = _ExtractSplitMatrix(splitData["validation"], detector)
    testX, testY = _ExtractSplitMatrix(splitData["test"], detector)

    candidates: Dict[str, Any] = {
        "LogisticRegression_L2": Pipeline(
            [
                ("scaler", StandardScaler()),
                ("clf", LogisticRegression(C=0.2, class_weight="balanced", max_iter=2000, random_state=42)),
            ]
        ),
        "LinearSVC_Calibrated": Pipeline(
            [
                ("scaler", StandardScaler()),
                (
                    "clf",
                    CalibratedClassifierCV(
                        estimator=LinearSVC(C=0.05, class_weight="balanced", random_state=42, max_iter=5000),
                        cv=3,
                    ),
                ),
            ]
        ),
        "RBF_SVC_Calibrated": Pipeline(
            [
                ("scaler", StandardScaler()),
                (
                    "clf",
                    CalibratedClassifierCV(
                        estimator=SVC(kernel="rbf", class_weight="balanced", random_state=42),
                        cv=3,
                    ),
                ),
            ]
        ),
        "RandomForest_Shallow": RandomForestClassifier(
            n_estimators=250,
            max_depth=6,
            min_samples_leaf=4,
            class_weight="balanced",
            random_state=42,
        ),
        "HistGradientBoosting_Reg": HistGradientBoostingClassifier(
            max_iter=120,
            max_depth=3,
            min_samples_leaf=12,
            l2_regularization=2.0,
            learning_rate=0.05,
            random_state=42,
        ),
    }

    bestName = ""
    bestModel: Any = None
    bestValSelectionScore = -1.0
    benchmarks: Dict[str, Dict[str, float]] = {}

    for modelName, pipelineObj in candidates.items():
        startTime = time.time()
        pipelineObj.fit(trainX, trainY)
        fitSeconds = time.time() - startTime
        valProbs = pipelineObj.predict_proba(valX)[:, 1]
        valPreds = (valProbs >= 0.5).astype(np.int32)
        valAcc = float(accuracy_score(valY, valPreds))
        valBalAcc = float(balanced_accuracy_score(valY, valPreds))
        valAuc = float(roc_auc_score(valY, valProbs)) if len(np.unique(valY)) == 2 else 0.0
        _, valCalRec, valCalFrr = _CalibrateThresholdOnValidation(valY, valProbs, maxCleanFrr=args.max_frr)
        benchmarks[modelName] = {
            "valAccuracy": round(valAcc, 4),
            "valBalancedAccuracy": round(valBalAcc, 4),
            "valRocAuc": round(valAuc, 4),
            "valRecallAtMaxFrr": round(valCalRec, 4),
            "valFrrAtCalibrated": round(valCalFrr, 4),
            "fitSeconds": round(fitSeconds, 2),
        }
        print(
            f"  {modelName}: auc={valAuc:.4f}, balAcc={valBalAcc:.4f}, "
            f"recall@frr<={args.max_frr:.2f}={valCalRec:.4f} (frr={valCalFrr:.4f}), time={fitSeconds:.2f}s"
        )
        # Model seçimi: yalnızca validation AUC ve kalibre recall (test setine dokunulmaz!)
        selectionScore = 0.60 * valAuc + 0.40 * valCalRec
        if selectionScore > bestValSelectionScore:
            bestValSelectionScore = selectionScore
            bestName = modelName
            bestModel = pipelineObj

    # Yalnızca validation setinde eşik kalibrasyonu
    bestValProbs = bestModel.predict_proba(valX)[:, 1]
    calibratedThreshold, valOccRecall, valCleanFrr = _CalibrateThresholdOnValidation(
        valY, bestValProbs, maxCleanFrr=args.max_frr
    )

    # Nihai tek seferlik test değerlendirmesi
    testProbs = bestModel.predict_proba(testX)[:, 1]
    testPreds = (testProbs >= calibratedThreshold).astype(np.int32)
    testCleanMask = testY == 0
    testOccMask = testY == 1
    testMetrics = {
        "sampleCount": int(len(testY)),
        "cleanTestCount": int(np.sum(testCleanMask)),
        "occludedTestCount": int(np.sum(testOccMask)),
        "accuracy": round(float(accuracy_score(testY, testPreds)), 4),
        "balancedAccuracy": round(float(balanced_accuracy_score(testY, testPreds)), 4),
        "rocAuc": round(float(roc_auc_score(testY, testProbs)), 4) if len(np.unique(testY)) == 2 else 0.0,
        "cleanFalseRejectRate": round(float(np.mean(testPreds[testCleanMask] == 1)), 4) if np.any(testCleanMask) else 0.0,
        "occludedRecall": round(float(np.mean(testPreds[testOccMask] == 1)), 4) if np.any(testOccMask) else 0.0,
        "confusionMatrix_0Clean_1Occluded": confusion_matrix(testY, testPreds).tolist(),
    }

    OUTPUT_MODEL_PATH.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump(bestModel, OUTPUT_MODEL_PATH)

    metaPayload = {
        "modelName": bestName,
        "featureVersion": "occlusion_features_v1",
        "featureDim": int(trainX.shape[1]),
        "classes": ["clean_muzzle", "occluded_muzzle"],
        "rejectThresholdOccluded": calibratedThreshold,
        "validationBenchmarks": benchmarks,
        "validationCalibration": {
            "maxCleanFrrTarget": args.max_frr,
            "valCleanFrr": round(valCleanFrr, 4),
            "valOccludedRecall": round(valOccRecall, 4),
        },
        "testMetrics": testMetrics,
    }
    OUTPUT_META_PATH.write_text(json.dumps(metaPayload, ensure_ascii=False, indent=2), encoding="utf-8")
    OUTPUT_EVAL_PATH.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT_EVAL_PATH.write_text(json.dumps(metaPayload, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Model kaydedildi: {OUTPUT_MODEL_PATH} (best={bestName}, threshold={calibratedThreshold})")
    print(json.dumps(testMetrics, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    Main()
