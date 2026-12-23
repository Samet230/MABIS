"""ZooID (MABIS) - 3 Sınıflı Birey-Ayrık Klasik Tür Sınıflandırıcı Eğitimi (Sığır / Köpek / Kedi).

AGENTS.md ve DATASET.md kurallarına uygun şekilde:
- Yalnızca Varyant A klasik öznitelikler (HOG + LBP + GLCM + HSV/Lab + Philtrum + v2 uzamsal/Haar) ve scikit-learn kullanır.
- Eğitim yalnızca train bireylerinde yapılır; birey bazında sıfır veri sızıntısı sağlanır.
- Öznitelik sürümü seçimi (v1 vs v2), model seçimi ve ret eşiği (τ_reject) kalibrasyonu yalnızca validation kümesinde yapılır.
- Final 3x3 karışıklık matrisi ve doğruluk raporu dokunulmamış test kümesinde hesaplanır.
"""

from concurrent.futures import ProcessPoolExecutor
import json
from pathlib import Path
import random
import sys
import time
from typing import Any, Dict, List, Optional, Tuple
import cv2
import joblib
import numpy as np
from sklearn.calibration import CalibratedClassifierCV
from sklearn.decomposition import PCA
from sklearn.ensemble import HistGradientBoostingClassifier
from sklearn.metrics import (
    accuracy_score,
    balanced_accuracy_score,
    classification_report,
    confusion_matrix,
    f1_score,
)
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler
from sklearn.svm import LinearSVC, SVC

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from src.features.species_features import ExtractSpeciesFeaturesByVersion

CLASS_NAMES: Tuple[str, ...] = ("cattle", "dog", "cat")
RANDOM_SEED = 42
TRAIN_RATIO = 0.70
VAL_RATIO = 0.15
CAT_MAX_IMAGES_TRAIN = 5
CAT_MAX_IMAGES_EVAL = 4
IMAGE_EXTENSIONS = (".jpg", ".jpeg", ".png", ".bmp")
TARGET_GENUINE_FALSE_REJECT_CAP = 0.03

OOD_PCA_COMPONENTS = 32
OOD_REC_THRESHOLD_MIN = 0.90
OOD_REC_THRESHOLD_MAX = 1.05
OOD_CLASS_DIST_DEFAULT = 1.95

SPLIT_FILE_PATH = PROJECT_ROOT / "data" / "splits" / "species_classifier_split_seed_42.json"
MODELS_DIR = PROJECT_ROOT / "models"
RESULTS_DIR = PROJECT_ROOT / "results"


def SafeReadBgrImage(imagePath: Path) -> np.ndarray:
    """Dosya yolundan BGR görüntüyü güvenli biçimde okur."""
    rawBytes = np.fromfile(str(imagePath), dtype=np.uint8)
    decodedMatrix = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
    if decodedMatrix is None or decodedMatrix.size == 0:
        raise ValueError(f"Görüntü okunamadı: {imagePath}")
    return decodedMatrix


def BuildOrExtendThreeClassSplit() -> Dict[str, Dict[str, List[Dict[str, str]]]]:
    """Mevcut cattle/dog bölünmesini koruyarak birey-ayrık gerçek D5 cat sınıfını ekler."""
    if not SPLIT_FILE_PATH.is_file():
        raise FileNotFoundError(f"Mevcut species split bulunamadı: {SPLIT_FILE_PATH}")

    existingPayload = json.loads(SPLIT_FILE_PATH.read_text(encoding="utf-8"))
    splitPayload: Dict[str, Dict[str, List[Dict[str, str]]]] = {
        "train": {
            "cattle": list(existingPayload["train"]["cattle"]),
            "dog": list(existingPayload["train"]["dog"]),
            "cat": [],
        },
        "val": {
            "cattle": list(existingPayload["val"]["cattle"]),
            "dog": list(existingPayload["val"]["dog"]),
            "cat": [],
        },
        "test": {
            "cattle": list(existingPayload["test"]["cattle"]),
            "dog": list(existingPayload["test"]["dog"]),
            "cat": [],
        },
    }

    catRoot = PROJECT_ROOT / "data" / "raw" / "cat"
    catSubjectDirs = sorted(
        [entry for entry in catRoot.iterdir() if entry.is_dir() and entry.name.startswith("d5_cat_")],
        key=lambda dirPath: dirPath.name,
    )
    if not catSubjectDirs:
        raise RuntimeError(f"Gerçek D5 kedi klasörü bulunamadı: {catRoot}")

    rngInstance = random.Random(RANDOM_SEED)
    rngInstance.shuffle(catSubjectDirs)

    totalCats = len(catSubjectDirs)
    trainCutoff = int(totalCats * TRAIN_RATIO)
    valCutoff = trainCutoff + int(totalCats * VAL_RATIO)

    partitions = {
        "train": catSubjectDirs[:trainCutoff],
        "val": catSubjectDirs[trainCutoff:valCutoff],
        "test": catSubjectDirs[valCutoff:],
    }

    for splitName, subjectList in partitions.items():
        maxPerSubject = CAT_MAX_IMAGES_TRAIN if splitName == "train" else CAT_MAX_IMAGES_EVAL
        for subjectDir in subjectList:
            imageFiles = sorted(
                [
                    item
                    for item in subjectDir.iterdir()
                    if item.is_file() and item.suffix.lower() in IMAGE_EXTENSIONS
                ],
                key=lambda item: item.name,
            )
            # Çeşitli açıları yakalamak için deterministik eşit aralıklı seçim
            if len(imageFiles) > maxPerSubject:
                step = len(imageFiles) / float(maxPerSubject)
                chosenFiles = [imageFiles[int(i * step)] for i in range(maxPerSubject)]
            else:
                chosenFiles = imageFiles
            for fileItem in chosenFiles:
                splitPayload[splitName]["cat"].append(
                    {
                        "subjectId": subjectDir.name,
                        "species": "cat",
                        "imagePath": str(fileItem.relative_to(PROJECT_ROOT)),
                    }
                )

    SPLIT_FILE_PATH.write_text(json.dumps(splitPayload, indent=2, ensure_ascii=False), encoding="utf-8")
    return splitPayload


def _ExtractSingleFeatureEntry(taskArgs: Tuple[int, str, str]) -> Tuple[int, Optional[np.ndarray]]:
    """Tek bir görüntü kaydından belirtilen sürümde klasik öznitelik vektörü çıkarır."""
    labelIndex, relativePath, featureVersion = taskArgs
    fullPath = PROJECT_ROOT / relativePath
    try:
        bgrImage = SafeReadBgrImage(fullPath)
        vector = ExtractSpeciesFeaturesByVersion(bgrImage, featureVersion=featureVersion)
        if np.all(np.isfinite(vector)):
            return labelIndex, vector
    except Exception:
        pass
    return labelIndex, None


def ExtractDatasetMatrices(
    splitItems: Dict[str, List[Dict[str, str]]],
    featureVersion: str,
) -> Tuple[np.ndarray, np.ndarray]:
    """Verilen bölünme için 3 sınıflı öznitelik matrisi (X) ve etiket vektörü (y) üretir."""
    taskList: List[Tuple[int, str, str]] = [
        (labelIndex, recordEntry["imagePath"], featureVersion)
        for labelIndex, speciesName in enumerate(CLASS_NAMES)
        for recordEntry in splitItems[speciesName]
    ]
    featuresList: List[np.ndarray] = []
    labelsList: List[int] = []

    with ProcessPoolExecutor(max_workers=4) as executorPool:
        for labelIndex, vector in executorPool.map(_ExtractSingleFeatureEntry, taskList, chunksize=32):
            if vector is not None:
                featuresList.append(vector)
                labelsList.append(labelIndex)

    return np.vstack(featuresList).astype(np.float32), np.asarray(labelsList, dtype=np.int32)


def CalibrateDirectionalThreshold(
    impostorClassProbabilities: np.ndarray,
    trueLabels: np.ndarray,
    genuineLabel: int,
    impostorLabel: int,
    maxGenuineRejectRate: float = TARGET_GENUINE_FALSE_REJECT_CAP,
) -> Dict[str, float]:
    """Validation setinde genuine sahte ret oranını aşmadan en iyi yönlü ret eşiğini seçer."""
    genuineProbs = impostorClassProbabilities[trueLabels == genuineLabel]
    impostorProbs = impostorClassProbabilities[trueLabels == impostorLabel]

    bestThreshold = 0.70
    bestRejectionRate = -1.0
    bestGenuineRejectRate = 1.0

    for candidateThresh in np.linspace(0.45, 0.96, 52):
        genuineFrr = float(np.mean(genuineProbs >= candidateThresh))
        crossRejection = float(np.mean(impostorProbs >= candidateThresh))
        if genuineFrr <= maxGenuineRejectRate and crossRejection > bestRejectionRate:
            bestThreshold = float(round(candidateThresh, 4))
            bestRejectionRate = float(round(crossRejection, 4))
            bestGenuineRejectRate = float(round(genuineFrr, 4))

    if bestRejectionRate < 0.0:
        bestThreshold = 0.75
        bestGenuineRejectRate = float(round(np.mean(genuineProbs >= bestThreshold), 4))
        bestRejectionRate = float(round(np.mean(impostorProbs >= bestThreshold), 4))

    return {
        "threshold": bestThreshold,
        "valCrossSpeciesRejectionRate": bestRejectionRate,
        "valGenuineFalseRejectRate": bestGenuineRejectRate,
    }


def ComputePcaOodScores(
    oodBundle: Dict[str, Any],
    featureMatrix: np.ndarray,
) -> Dict[str, np.ndarray]:
    """3 sınıf altuzayı (cattle, dog, cat) için PCA yeniden yapılandırma hatası ve uzaklıkları hesaplar."""
    scaledFeatures = oodBundle["scaler"].transform(featureMatrix)
    projCattle = oodBundle["pcaCattle"].transform(scaledFeatures)
    projDog = oodBundle["pcaDog"].transform(scaledFeatures)
    projCat = oodBundle["pcaCat"].transform(scaledFeatures)

    resCattle = scaledFeatures - oodBundle["pcaCattle"].inverse_transform(projCattle)
    resDog = scaledFeatures - oodBundle["pcaDog"].inverse_transform(projDog)
    resCat = scaledFeatures - oodBundle["pcaCat"].inverse_transform(projCat)

    recErrorCattle = np.sqrt(np.mean(resCattle ** 2, axis=1))
    recErrorDog = np.sqrt(np.mean(resDog ** 2, axis=1))
    recErrorCat = np.sqrt(np.mean(resCat ** 2, axis=1))
    distCattle = np.sqrt(np.mean(projCattle ** 2, axis=1) + np.mean(resCattle ** 2, axis=1))
    distDog = np.sqrt(np.mean(projDog ** 2, axis=1) + np.mean(resDog ** 2, axis=1))
    distCat = np.sqrt(np.mean(projCat ** 2, axis=1) + np.mean(resCat ** 2, axis=1))

    return {
        "recErrorCattle": recErrorCattle,
        "recErrorDog": recErrorDog,
        "recErrorCat": recErrorCat,
        "minRecError": np.minimum(np.minimum(recErrorCattle, recErrorDog), recErrorCat),
        "distCattle": distCattle,
        "distDog": distDog,
        "distCat": distCat,
        "minClassDist": np.minimum(np.minimum(distCattle, distDog), distCat),
    }


def CreateInanimateProbeImages() -> List[np.ndarray]:
    """OOD doğrulaması için sentetik cansız nesne sahneleri (kupa, klavye, fatura)."""
    mugImage = np.full((360, 480, 3), 165, dtype=np.uint8)
    cv2.rectangle(mugImage, (160, 100), (320, 290), (40, 90, 190), -1)
    cv2.ellipse(mugImage, (240, 100), (80, 20), 0, 0, 360, (25, 55, 130), -1)
    rng = np.random.default_rng(17)
    noisyMug = np.clip(mugImage.astype(np.int16) + rng.integers(-6, 7, size=mugImage.shape), 0, 255).astype(np.uint8)

    keyboardImage = np.full((360, 480, 3), 45, dtype=np.uint8)
    for rowPos in range(40, 320, 55):
        for colPos in range(40, 440, 55):
            cv2.rectangle(keyboardImage, (colPos, rowPos), (colPos + 40, rowPos + 40), (90, 90, 95), -1)
            cv2.putText(keyboardImage, "A", (colPos + 12, rowPos + 28), cv2.FONT_HERSHEY_SIMPLEX, 0.65, (220, 220, 220), 1)

    paperImage = np.full((360, 480, 3), 210, dtype=np.uint8)
    for rowPos in range(50, 330, 36):
        cv2.putText(paperImage, "MABIS Fatura 2026 - Tutar 125 TL", (30, rowPos), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (30, 30, 30), 2)

    return [noisyMug, keyboardImage, paperImage]


def FitAndSaveThreeClassOodDetector(
    xTrain: np.ndarray,
    yTrain: np.ndarray,
    xVal: np.ndarray,
    yVal: np.ndarray,
    xTest: np.ndarray,
    yTest: np.ndarray,
    featureVersion: str,
) -> Dict[str, Any]:
    """3 sınıflı (cattle, dog, cat) PCA altuzay OOD modelini eğitir ve kaydeder."""
    oodScaler = StandardScaler().fit(xTrain)
    scaledCattle = oodScaler.transform(xTrain[yTrain == 0])
    scaledDog = oodScaler.transform(xTrain[yTrain == 1])
    scaledCat = oodScaler.transform(xTrain[yTrain == 2])

    pcaCattle = PCA(n_components=OOD_PCA_COMPONENTS, whiten=True, random_state=RANDOM_SEED).fit(scaledCattle)
    pcaDog = PCA(n_components=OOD_PCA_COMPONENTS, whiten=True, random_state=RANDOM_SEED).fit(scaledDog)
    pcaCat = PCA(n_components=OOD_PCA_COMPONENTS, whiten=True, random_state=RANDOM_SEED).fit(scaledCat)

    baseBundle: Dict[str, Any] = {
        "scaler": oodScaler,
        "pcaCattle": pcaCattle,
        "pcaDog": pcaDog,
        "pcaCat": pcaCat,
        "featureVersion": featureVersion,
    }

    valScores = ComputePcaOodScores(baseBundle, xVal)
    valMinRecP99 = float(np.percentile(valScores["minRecError"], 99.0))
    valMinDistP995 = float(np.percentile(valScores["minClassDist"], 99.5))

    # Cansız nesne alt sınırı kontrolü: en düşük cansız hata ile val p99 arasında güvenli eşik seç
    inanimateFeats = np.vstack(
        [ExtractSpeciesFeaturesByVersion(img, featureVersion=featureVersion) for img in CreateInanimateProbeImages()]
    ).astype(np.float32)
    inanimateScores = ComputePcaOodScores(baseBundle, inanimateFeats)
    minInanimateRec = float(np.min(inanimateScores["minRecError"]))

    candidateMaxRec = min(OOD_REC_THRESHOLD_MAX, max(OOD_REC_THRESHOLD_MIN, valMinRecP99 + 0.08))
    if minInanimateRec > valMinRecP99 + 0.02 and candidateMaxRec >= minInanimateRec:
        candidateMaxRec = round(float((valMinRecP99 + minInanimateRec) / 2.0), 4)
    maxOodRecError = float(round(candidateMaxRec, 4))
    maxOodClassDist = float(round(max(OOD_CLASS_DIST_DEFAULT, valMinDistP995 + 0.12), 4))

    strictCattleRecMax = float(
        round(min(OOD_REC_THRESHOLD_MAX, float(np.percentile(valScores["recErrorCattle"][yVal == 0], 99.0)) + 0.07), 4)
    )
    strictDogRecMax = float(
        round(min(OOD_REC_THRESHOLD_MAX, float(np.percentile(valScores["recErrorDog"][yVal == 1], 99.0)) + 0.06), 4)
    )
    strictCatRecMax = float(
        round(min(OOD_REC_THRESHOLD_MAX, float(np.percentile(valScores["recErrorCat"][yVal == 2], 99.0)) + 0.06), 4)
    )

    fullBundle: Dict[str, Any] = {
        **baseBundle,
        "maxOodRecError": maxOodRecError,
        "maxOodClassDist": maxOodClassDist,
        "strictCattleRecMax": strictCattleRecMax,
        "strictDogRecMax": strictDogRecMax,
        "strictCatRecMax": strictCatRecMax,
    }

    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    joblib.dump(fullBundle, MODELS_DIR / "species_ood_v1.joblib", compress=3)

    testScores = ComputePcaOodScores(fullBundle, xTest)
    testOodFlags = (testScores["minRecError"] > maxOodRecError) | (testScores["minClassDist"] > maxOodClassDist)
    inanimateFlags = (inanimateScores["minRecError"] > maxOodRecError) | (inanimateScores["minClassDist"] > maxOodClassDist)

    oodReport = {
        "featureVersion": featureVersion,
        "classes": list(CLASS_NAMES),
        "pcaComponents": OOD_PCA_COMPONENTS,
        "maxOodRecError": maxOodRecError,
        "maxOodClassDist": maxOodClassDist,
        "strictCattleRecMax": strictCattleRecMax,
        "strictDogRecMax": strictDogRecMax,
        "strictCatRecMax": strictCatRecMax,
        "minInanimateRecError": round(minInanimateRec, 4),
        "inanimateOodRejected": f"{int(np.sum(inanimateFlags))}/{len(inanimateFlags)}",
        "valInDistributionPassRate": float(
            round(
                1.0
                - float(
                    np.mean(
                        (valScores["minRecError"] > maxOodRecError)
                        | (valScores["minClassDist"] > maxOodClassDist)
                    )
                ),
                4,
            )
        ),
        "testCattleInDistributionRate": float(round(1.0 - float(np.mean(testOodFlags[yTest == 0])), 4)),
        "testDogInDistributionRate": float(round(1.0 - float(np.mean(testOodFlags[yTest == 1])), 4)),
        "testCatInDistributionRate": float(round(1.0 - float(np.mean(testOodFlags[yTest == 2])), 4)),
    }

    RESULTS_DIR.mkdir(parents=True, exist_ok=True)
    (RESULTS_DIR / "species_ood_eval.json").write_text(
        json.dumps(oodReport, indent=2, ensure_ascii=False),
        encoding="utf-8",
    )
    return oodReport


def EvaluateCandidateModels(
    xTrain: np.ndarray,
    yTrain: np.ndarray,
    xVal: np.ndarray,
    yVal: np.ndarray,
) -> Tuple[str, Any, Dict[str, Dict[str, float]], float]:
    """3 klasik ML adayını train üzerinde eğitir ve yalnızca validation kümesinde kıyaslar."""
    candidateModels: Dict[str, Any] = {
        "LinearSVC_Calibrated": Pipeline(
            [
                ("scaler", StandardScaler()),
                (
                    "clf",
                    CalibratedClassifierCV(
                        estimator=LinearSVC(C=0.25, class_weight="balanced", max_iter=8000, random_state=RANDOM_SEED),
                        cv=3,
                    ),
                ),
            ]
        ),
        "RBF_SVC": Pipeline(
            [
                ("scaler", StandardScaler()),
                (
                    "clf",
                    SVC(
                        kernel="rbf",
                        C=3.0,
                        gamma="scale",
                        probability=True,
                        class_weight="balanced",
                        random_state=RANDOM_SEED,
                    ),
                ),
            ]
        ),
        "HistGradientBoosting": HistGradientBoostingClassifier(
            max_iter=120,
            max_depth=5,
            learning_rate=0.09,
            class_weight="balanced",
            random_state=RANDOM_SEED,
        ),
    }

    benchmarks: Dict[str, Dict[str, float]] = {}
    bestName = ""
    bestModel = None
    bestScore = -1.0

    for modelName, modelObj in candidateModels.items():
        t0 = time.perf_counter()
        modelObj.fit(xTrain, yTrain)
        fitSec = time.perf_counter() - t0

        valPreds = modelObj.predict(xVal)
        valAcc = float(accuracy_score(yVal, valPreds))
        valBalAcc = float(balanced_accuracy_score(yVal, valPreds))
        valMacroF1 = float(f1_score(yVal, valPreds, average="macro"))

        benchmarks[modelName] = {
            "valAccuracy": round(valAcc, 4),
            "valBalancedAccuracy": round(valBalAcc, 4),
            "valMacroF1": round(valMacroF1, 4),
            "fitSeconds": round(fitSec, 2),
        }
        print(f"  [{modelName}] Val BalAcc={valBalAcc:.4f}, MacroF1={valMacroF1:.4f}, Acc={valAcc:.4f} ({fitSec:.2f}s)")

        # Eşitlik durumunda Balanced Accuracy + Macro F1 birleşik skorunu kullan
        compositeScore = valBalAcc + 0.25 * valMacroF1
        if compositeScore > bestScore:
            bestScore = compositeScore
            bestName = modelName
            bestModel = modelObj

    return bestName, bestModel, benchmarks, bestScore


def TrainAndSelectBestThreeClassClassifier(featureVersions: Tuple[str, ...] = ("species_features_v1",)) -> None:
    """Seçilen öznitelik sürümlerini ve 3 klasik modeli kıyaslar, en iyiyi kaydedip test eder."""
    splitPayload = json.loads(SPLIT_FILE_PATH.read_text(encoding="utf-8")) if ("cat" in json.loads(SPLIT_FILE_PATH.read_text(encoding="utf-8")).get("train", {})) else BuildOrExtendThreeClassSplit()
    print(
        "[SPLIT] Hazır -> "
        + ", ".join(
            f"{splitName}=({len(splitPayload[splitName]['cattle'])}c/{len(splitPayload[splitName]['dog'])}d/{len(splitPayload[splitName]['cat'])}k)"
            for splitName in ("train", "val", "test")
        ),
        flush=True,
    )

    featureComparison: Dict[str, Any] = {}
    bestOverallTuple: Optional[Tuple[str, str, Any, Dict[str, Dict[str, float]], np.ndarray, np.ndarray, np.ndarray, np.ndarray, np.ndarray, np.ndarray]] = None
    bestOverallScore = -1.0

    for featureVersion in featureVersions:
        print(f"\n=== Öznitelik Çıkarımı: {featureVersion} ===")
        t0 = time.perf_counter()
        xTrain, yTrain = ExtractDatasetMatrices(splitPayload["train"], featureVersion)
        xVal, yVal = ExtractDatasetMatrices(splitPayload["val"], featureVersion)
        xTest, yTest = ExtractDatasetMatrices(splitPayload["test"], featureVersion)
        extractSec = time.perf_counter() - t0
        print(f"  Tamamlandı ({extractSec:.1f}s): Train={xTrain.shape}, Val={xVal.shape}, Test={xTest.shape}")

        bestName, bestModel, benchmarks, compScore = EvaluateCandidateModels(xTrain, yTrain, xVal, yVal)
        featureComparison[featureVersion] = {
            "featureDim": int(xTrain.shape[1]),
            "extractSeconds": round(extractSec, 2),
            "bestModel": bestName,
            "benchmarks": benchmarks,
        }
        if compScore > bestOverallScore:
            bestOverallScore = compScore
            bestOverallTuple = (
                featureVersion,
                bestName,
                bestModel,
                benchmarks,
                xTrain,
                yTrain,
                xVal,
                yVal,
                xTest,
                yTest,
            )

    assert bestOverallTuple is not None
    (
        chosenFeatureVersion,
        bestModelName,
        bestModelInstance,
        bestBenchmarks,
        xTrain,
        yTrain,
        xVal,
        yVal,
        xTest,
        yTest,
    ) = bestOverallTuple
    print(f"\n[SEÇİLEN] {chosenFeatureVersion} + {bestModelName}")

    # 6 Yönlü eşik kalibrasyonu (yalnızca validation setinde!)
    valProbs = bestModelInstance.predict_proba(xVal)
    directionalCalibrations: Dict[str, Dict[str, float]] = {
        "dogInCattle": CalibrateDirectionalThreshold(valProbs[:, 1], yVal, genuineLabel=0, impostorLabel=1),
        "catInCattle": CalibrateDirectionalThreshold(valProbs[:, 2], yVal, genuineLabel=0, impostorLabel=2),
        "cattleInDog": CalibrateDirectionalThreshold(valProbs[:, 0], yVal, genuineLabel=1, impostorLabel=0),
        "catInDog": CalibrateDirectionalThreshold(valProbs[:, 2], yVal, genuineLabel=1, impostorLabel=2),
        "cattleInCat": CalibrateDirectionalThreshold(valProbs[:, 0], yVal, genuineLabel=2, impostorLabel=0),
        "dogInCat": CalibrateDirectionalThreshold(valProbs[:, 1], yVal, genuineLabel=2, impostorLabel=1),
    }

    # Dokunulmamış TEST kümesinde final değerlendirme
    tInf = time.perf_counter()
    testProbs = bestModelInstance.predict_proba(xTest)
    testPreds = np.argmax(testProbs, axis=1)
    inferMsPerSample = ((time.perf_counter() - tInf) / max(1, len(xTest))) * 1000.0

    testConfusion = confusion_matrix(yTest, testPreds, labels=[0, 1, 2]).tolist()
    testAcc = float(accuracy_score(yTest, testPreds))
    testBalAcc = float(balanced_accuracy_score(yTest, testPreds))
    testMacroF1 = float(f1_score(yTest, testPreds, average="macro"))
    classReportDict = classification_report(
        yTest,
        testPreds,
        target_names=list(CLASS_NAMES),
        output_dict=True,
        zero_division=0,
    )

    crossRejectMetrics: Dict[str, float] = {}
    for pairKey, (genIdx, impIdx) in (
        ("dogInCattle", (0, 1)),
        ("catInCattle", (0, 2)),
        ("cattleInDog", (1, 0)),
        ("catInDog", (1, 2)),
        ("cattleInCat", (2, 0)),
        ("dogInCat", (2, 1)),
    ):
        thresh = directionalCalibrations[pairKey]["threshold"]
        crossRejectMetrics[f"{pairKey}_CrossRejectRate"] = round(float(np.mean(testProbs[yTest == impIdx, impIdx] >= thresh)), 4)
        crossRejectMetrics[f"{pairKey}_GenuineFalseRejectRate"] = round(float(np.mean(testProbs[yTest == genIdx, impIdx] >= thresh)), 4)

    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    joblib.dump(bestModelInstance, MODELS_DIR / "species_classifier_v1.joblib", compress=3)

    metaPayload = {
        "modelName": bestModelName,
        "featureVersion": chosenFeatureVersion,
        "featureDim": int(xTrain.shape[1]),
        "classes": list(CLASS_NAMES),
        # Geriye dönük uyumluluk alanları
        "rejectThresholdDogInCattle": directionalCalibrations["dogInCattle"]["threshold"],
        "rejectThresholdCattleInDog": directionalCalibrations["cattleInDog"]["threshold"],
        "rejectThresholds": {k: v["threshold"] for k, v in directionalCalibrations.items()},
        "featureVersionComparison": featureComparison,
        "validationBenchmarks": bestBenchmarks,
        "calibration": directionalCalibrations,
        "testMetrics": {
            "sampleCount": int(len(yTest)),
            "cattleTestCount": int(np.sum(yTest == 0)),
            "dogTestCount": int(np.sum(yTest == 1)),
            "catTestCount": int(np.sum(yTest == 2)),
            "accuracy": round(testAcc, 4),
            "balancedAccuracy": round(testBalAcc, 4),
            "macroF1": round(testMacroF1, 4),
            "confusionMatrix_0Cattle_1Dog_2Cat": testConfusion,
            "perClassReport": {
                clsName: {
                    "precision": round(float(classReportDict[clsName]["precision"]), 4),
                    "recall": round(float(classReportDict[clsName]["recall"]), 4),
                    "f1": round(float(classReportDict[clsName]["f1-score"]), 4),
                }
                for clsName in CLASS_NAMES
            },
            **crossRejectMetrics,
            "classifierPredictMsPerSample": round(inferMsPerSample, 4),
        },
    }

    (MODELS_DIR / "species_classifier_meta.json").write_text(
        json.dumps(metaPayload, indent=2, ensure_ascii=False),
        encoding="utf-8",
    )
    RESULTS_DIR.mkdir(parents=True, exist_ok=True)
    (RESULTS_DIR / "species_classifier_eval.json").write_text(
        json.dumps(metaPayload, indent=2, ensure_ascii=False),
        encoding="utf-8",
    )

    oodReport = FitAndSaveThreeClassOodDetector(
        xTrain, yTrain, xVal, yVal, xTest, yTest, featureVersion=chosenFeatureVersion
    )
    print("\n=== FINAL 3-CLASS TEST REPORT ===", flush=True)
    print(json.dumps(metaPayload["testMetrics"], indent=2, ensure_ascii=False), flush=True)
    print("\n=== FINAL 3-CLASS OOD REPORT ===", flush=True)
    print(json.dumps(oodReport, indent=2, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    if "--compare-v2" in sys.argv:
        TrainAndSelectBestThreeClassClassifier(("species_features_v1", "species_features_v2"))
    elif "--v2-only" in sys.argv:
        TrainAndSelectBestThreeClassClassifier(("species_features_v2",))
    else:
        TrainAndSelectBestThreeClassClassifier(("species_features_v1",))
