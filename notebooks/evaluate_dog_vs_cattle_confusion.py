"""ZooID (MABIS) - Köpek Burnu vs Büyükbaş (Sığır) Burnu Nesnel Karıştırma Testi.

Gerçek data/raw/cattle ve data/raw/dog görselleri üzerinde üç katmanda
nesnel ölçüm yapar:
1. SpeciesValidator (Klasik anatomik tür ayrımı - Confusion Matrix)
2. QualityGate / AnimalBiometricValidator (FastAPI kalite/varlık kapısı)
3. MatchingEngine (ORB & LBP 1:N çapraz-tür sahte eşleşme / CS-FMR analizi)
"""

import json
from pathlib import Path
import random
import statistics
import sys
from typing import Any, Dict, List, Tuple
import cv2
import numpy as np

PROJECT_ROOT = Path(__file__).resolve().parent.parent
if str(PROJECT_ROOT) not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT))

from src.features.feature_extractor import UnifiedFeatureExtractor
from src.matching.matcher import MatchingEngine, UNKNOWN_ANIMAL_LABEL
from src.preprocessing.preprocessor import ImagePreprocessor
from src.preprocessing.species_validator import SpeciesValidator
from src.quality.gate import QualityGate
from src.segmentation.router import SegmentationRouter
from src.utils.config import METHOD_LBP, METHOD_ORB

RANDOM_SEED = 42
IMAGE_EXTENSIONS = (".jpg", ".jpeg", ".png", ".bmp")
SPECIES_EVAL_SUBJECT_COUNT = 150
BIOMETRIC_GALLERY_SUBJECTS = 40
ENROLL_SHOTS_PER_SUBJECT = 3
PROBE_SHOTS_PER_SUBJECT = 1


def CollectSubjectImages(
    speciesDir: Path,
    maxSubjects: int,
    imagesPerSubject: int,
) -> List[Tuple[str, Path]]:
    """Belirtilen tür klasöründen deterministik biçimde birey-görsel çiftleri toplar."""
    if not speciesDir.is_dir():
        return []

    subjectDirs = sorted(
        [entry for entry in speciesDir.iterdir() if entry.is_dir()],
        key=lambda dirPath: dirPath.name,
    )
    rngInstance = random.Random(RANDOM_SEED)
    rngInstance.shuffle(subjectDirs)

    collectedSamples: List[Tuple[str, Path]] = []
    for subjectDir in subjectDirs:
        imageFiles = sorted(
            [
                filePath
                for filePath in subjectDir.iterdir()
                if filePath.is_file() and filePath.suffix.lower() in IMAGE_EXTENSIONS
            ],
            key=lambda filePath: filePath.name,
        )
        if len(imageFiles) < imagesPerSubject:
            continue
        for selectedPath in imageFiles[:imagesPerSubject]:
            collectedSamples.append((subjectDir.name, selectedPath))
        if len({subjectId for subjectId, _ in collectedSamples}) >= maxSubjects:
            break

    return collectedSamples


def SafeReadBgrImage(imagePath: Path) -> np.ndarray:
    """Türkçe veya boşluk içeren dosya yollarından BGR görüntüyü güvenle okur."""
    rawBytes = np.fromfile(str(imagePath), dtype=np.uint8)
    decodedImage = cv2.imdecode(rawBytes, cv2.IMREAD_COLOR)
    if decodedImage is None or decodedImage.size == 0:
        raise ValueError(f"Görüntü okunamadı: {imagePath}")
    return decodedImage


def EvaluateSpeciesAndQualityGates(
    cattleSamples: List[Tuple[str, Path]],
    dogSamples: List[Tuple[str, Path]],
) -> Dict[str, Any]:
    """SpeciesValidator ve QualityGate katmanlarının gerçek veri performansını ölçer."""
    speciesValidator = SpeciesValidator()
    qualityGate = QualityGate()

    confusionCounts = {
        "cattle_as_cattle": 0,
        "cattle_as_dog": 0,
        "cattle_as_cat": 0,
        "dog_as_dog": 0,
        "dog_as_cattle": 0,
        "dog_as_cat": 0,
    }
    qualityMetrics = {
        "cattle_pass_in_cattle_gate": 0,
        "dog_pass_in_cattle_gate": 0,
        "dog_pass_in_dog_gate": 0,
        "cattle_pass_in_dog_gate": 0,
    }
    anatomyStats: Dict[str, Dict[str, float]] = {
        "cattle": {"dualNostrilRate": 0.0, "dogPadRate": 0.0, "contrastValues": []},
        "dog": {"dualNostrilRate": 0.0, "dogPadRate": 0.0, "contrastValues": []},
    }

    cattleDualNostrilHits = 0
    cattleDogPadHits = 0
    cattleValidCount = 0

    for _, imagePath in cattleSamples:
        try:
            imageMatrix = SafeReadBgrImage(imagePath)
        except Exception:
            continue
        cattleValidCount += 1

        isValidInCattle, _, detectedInCattle = speciesValidator.ValidateCategory(
            imageMatrix, selectedCategory="cattle"
        )
        detectedLabel = (detectedInCattle or "cattle").lower()
        if detectedLabel == "cattle":
            confusionCounts["cattle_as_cattle"] += 1
        elif detectedLabel == "dog":
            confusionCounts["cattle_as_dog"] += 1
        elif detectedLabel == "cat":
            confusionCounts["cattle_as_cat"] += 1

        anatomyInfo = speciesValidator.AnalyzeMuzzleAnatomy(imageMatrix)
        if anatomyInfo.get("hasDualHorizontalNostrils"):
            cattleDualNostrilHits += 1
        if anatomyInfo.get("isDogNosePadCandidate"):
            cattleDogPadHits += 1
        anatomyStats["cattle"]["contrastValues"].append(float(anatomyInfo.get("contrastDifference", 0.0)))

        if qualityGate.AssessQuality(imageMatrix, speciesName="cattle").isPassed:
            qualityMetrics["cattle_pass_in_cattle_gate"] += 1
        if qualityGate.AssessQuality(imageMatrix, speciesName="dog").isPassed:
            qualityMetrics["cattle_pass_in_dog_gate"] += 1

    dogDualNostrilHits = 0
    dogPadHits = 0
    dogValidCount = 0

    for _, imagePath in dogSamples:
        try:
            imageMatrix = SafeReadBgrImage(imagePath)
        except Exception:
            continue
        dogValidCount += 1

        _, _, detectedInDog = speciesValidator.ValidateCategory(
            imageMatrix, selectedCategory="stray", selectedSubType="dog"
        )
        detectedLabel = (detectedInDog or "dog").lower()
        if detectedLabel == "dog":
            confusionCounts["dog_as_dog"] += 1
        elif detectedLabel == "cattle":
            confusionCounts["dog_as_cattle"] += 1
        elif detectedLabel == "cat":
            confusionCounts["dog_as_cat"] += 1

        anatomyInfo = speciesValidator.AnalyzeMuzzleAnatomy(imageMatrix)
        if anatomyInfo.get("hasDualHorizontalNostrils"):
            dogDualNostrilHits += 1
        if anatomyInfo.get("isDogNosePadCandidate"):
            dogPadHits += 1
        anatomyStats["dog"]["contrastValues"].append(float(anatomyInfo.get("contrastDifference", 0.0)))

        if qualityGate.AssessQuality(imageMatrix, speciesName="dog").isPassed:
            qualityMetrics["dog_pass_in_dog_gate"] += 1
        if qualityGate.AssessQuality(imageMatrix, speciesName="cattle").isPassed:
            qualityMetrics["dog_pass_in_cattle_gate"] += 1

    # Birebir kategori doğrulama (büyükbaşa köpek gönderilirse / köpeğe büyükbaş gönderilirse ret oranı)
    cattleRejectedInDogCategory = 0
    for _, imagePath in cattleSamples[:100]:
        try:
            imageMatrix = SafeReadBgrImage(imagePath)
        except Exception:
            continue
        isAllowed, _, _ = speciesValidator.ValidateCategory(
            imageMatrix, selectedCategory="stray", selectedSubType="dog"
        )
        if not isAllowed:
            cattleRejectedInDogCategory += 1

    dogRejectedInCattleCategory = 0
    for _, imagePath in dogSamples[:100]:
        try:
            imageMatrix = SafeReadBgrImage(imagePath)
        except Exception:
            continue
        isAllowed, _, _ = speciesValidator.ValidateCategory(
            imageMatrix, selectedCategory="cattle"
        )
        if not isAllowed:
            dogRejectedInCattleCategory += 1

    return {
        "cattleSampleCount": cattleValidCount,
        "dogSampleCount": dogValidCount,
        "confusionCounts": confusionCounts,
        "cattleAccuracy": round(confusionCounts["cattle_as_cattle"] / max(1, cattleValidCount), 4),
        "dogAccuracy": round(confusionCounts["dog_as_dog"] / max(1, dogValidCount), 4),
        "overallTwoClassAccuracy": round(
            (confusionCounts["cattle_as_cattle"] + confusionCounts["dog_as_dog"])
            / max(1, cattleValidCount + dogValidCount),
            4,
        ),
        "cattleRejectedInDogCategoryRate": round(cattleRejectedInDogCategory / max(1, min(100, cattleValidCount)), 4),
        "dogRejectedInCattleCategoryRate": round(dogRejectedInCattleCategory / max(1, min(100, dogValidCount)), 4),
        "anatomy": {
            "cattleDualHorizontalNostrilsRate": round(cattleDualNostrilHits / max(1, cattleValidCount), 4),
            "cattleDogPadCandidateRate": round(cattleDogPadHits / max(1, cattleValidCount), 4),
            "cattleMeanContrastDiff": round(statistics.mean(anatomyStats["cattle"]["contrastValues"] or [0.0]), 2),
            "dogDualHorizontalNostrilsRate": round(dogDualNostrilHits / max(1, dogValidCount), 4),
            "dogPadCandidateRate": round(dogPadHits / max(1, dogValidCount), 4),
            "dogMeanContrastDiff": round(statistics.mean(anatomyStats["dog"]["contrastValues"] or [0.0]), 2),
        },
        "qualityGateCrossPass": {
            "cattlePassInCattle": f"{qualityMetrics['cattle_pass_in_cattle_gate']}/{cattleValidCount}",
            "dogPassInCattleGate": f"{qualityMetrics['dog_pass_in_cattle_gate']}/{dogValidCount}",
            "dogPassInDog": f"{qualityMetrics['dog_pass_in_dog_gate']}/{dogValidCount}",
            "cattlePassInDogGate": f"{qualityMetrics['cattle_pass_in_dog_gate']}/{cattleValidCount}",
        },
    }


def ExtractPipelineFeature(
    imageMatrix: np.ndarray,
    speciesName: str,
    methodName: str,
    segmenterRouter: SegmentationRouter,
    preprocessor: ImagePreprocessor,
    featureExtractor: UnifiedFeatureExtractor,
) -> Tuple[np.ndarray, bool]:
    """Segmentasyon + Ön İşleme + Öznitelik Çıkarım boru hattını çalıştırır."""
    roiMatrix, isSegOk, _ = segmenterRouter.SegmentRoiWithStatus(imageMatrix, speciesName)
    processedRoi = preprocessor.ProcessImage(roiMatrix)
    extracted = featureExtractor.ExtractFeatures(processedRoi, method=methodName)
    return extracted, isSegOk


def EvaluateBiometricCrossSpeciesMatching(
    cattleMultiSamples: List[Tuple[str, Path]],
    dogMultiSamples: List[Tuple[str, Path]],
    methodName: str,
) -> Dict[str, Any]:
    """Gerçek galeri üzerinde aynı-tür ve çapraz-tür biyometrik eşleştirme skorlarını ölçer."""
    segmenterRouter = SegmentationRouter()
    preprocessor = ImagePreprocessor()
    featureExtractor = UnifiedFeatureExtractor()
    matchingEngine = MatchingEngine()

    def GroupBySubject(samples: List[Tuple[str, Path]]) -> Dict[str, List[Path]]:
        grouped: Dict[str, List[Path]] = {}
        for subjectId, pathItem in samples:
            grouped.setdefault(subjectId, []).append(pathItem)
        return grouped

    cattleBySubject = GroupBySubject(cattleMultiSamples)
    dogBySubject = GroupBySubject(dogMultiSamples)

    cattleGallery: List[Tuple[str, np.ndarray, Dict[str, Any]]] = []
    cattleProbes: List[Tuple[str, np.ndarray]] = []

    for subjectId, imagePaths in cattleBySubject.items():
        if len(imagePaths) < ENROLL_SHOTS_PER_SUBJECT + PROBE_SHOTS_PER_SUBJECT:
            continue
        for enrollPath in imagePaths[:ENROLL_SHOTS_PER_SUBJECT]:
            try:
                matrix = SafeReadBgrImage(enrollPath)
                feat, _ = ExtractPipelineFeature(matrix, "cattle", methodName, segmenterRouter, preprocessor, featureExtractor)
                if feat is not None and feat.size > 0:
                    cattleGallery.append((subjectId, feat, {"species": "cattle"}))
            except Exception:
                continue
        probePath = imagePaths[ENROLL_SHOTS_PER_SUBJECT]
        try:
            matrix = SafeReadBgrImage(probePath)
            feat, _ = ExtractPipelineFeature(matrix, "cattle", methodName, segmenterRouter, preprocessor, featureExtractor)
            if feat is not None and feat.size > 0:
                cattleProbes.append((subjectId, feat))
        except Exception:
            continue

    dogGallery: List[Tuple[str, np.ndarray, Dict[str, Any]]] = []
    dogProbes: List[Tuple[str, np.ndarray]] = []
    dogProbesInCattlePipeline: List[Tuple[str, np.ndarray]] = []
    cattleProbesInDogPipeline: List[Tuple[str, np.ndarray]] = []

    for subjectId, imagePaths in dogBySubject.items():
        if len(imagePaths) < ENROLL_SHOTS_PER_SUBJECT + PROBE_SHOTS_PER_SUBJECT:
            continue
        for enrollPath in imagePaths[:ENROLL_SHOTS_PER_SUBJECT]:
            try:
                matrix = SafeReadBgrImage(enrollPath)
                feat, _ = ExtractPipelineFeature(matrix, "dog", methodName, segmenterRouter, preprocessor, featureExtractor)
                if feat is not None and feat.size > 0:
                    dogGallery.append((subjectId, feat, {"species": "dog"}))
            except Exception:
                continue
        probePath = imagePaths[ENROLL_SHOTS_PER_SUBJECT]
        try:
            matrix = SafeReadBgrImage(probePath)
            dogFeat, _ = ExtractPipelineFeature(matrix, "dog", methodName, segmenterRouter, preprocessor, featureExtractor)
            if dogFeat is not None and dogFeat.size > 0:
                dogProbes.append((subjectId, dogFeat))
            # Köpek burnu yanlışlıkla sığır boru hattına verilirse:
            crossFeat, _ = ExtractPipelineFeature(matrix, "cattle", methodName, segmenterRouter, preprocessor, featureExtractor)
            if crossFeat is not None and crossFeat.size > 0:
                dogProbesInCattlePipeline.append((subjectId, crossFeat))
        except Exception:
            continue

    for subjectId, imagePaths in cattleBySubject.items():
        if len(imagePaths) < ENROLL_SHOTS_PER_SUBJECT + PROBE_SHOTS_PER_SUBJECT:
            continue
        probePath = imagePaths[ENROLL_SHOTS_PER_SUBJECT]
        try:
            matrix = SafeReadBgrImage(probePath)
            crossFeat, _ = ExtractPipelineFeature(matrix, "dog", methodName, segmenterRouter, preprocessor, featureExtractor)
            if crossFeat is not None and crossFeat.size > 0:
                cattleProbesInDogPipeline.append((subjectId, crossFeat))
        except Exception:
            continue

    def ScoreProbeList(
        probes: List[Tuple[str, np.ndarray]],
        gallery: List[Tuple[str, np.ndarray, Dict[str, Any]]],
    ) -> Tuple[List[float], List[str]]:
        scoresList: List[float] = []
        matchedIds: List[str] = []
        for _, feat in probes:
            if feat.ndim == 1:
                ranked = matchingEngine.MatchHistogramVector(feat, gallery, topK=1)
            else:
                ranked = matchingEngine.MatchDescriptors(feat, gallery, topK=1)
            if ranked:
                matchedIds.append(ranked[0][0])
                scoresList.append(float(ranked[0][1]))
            else:
                matchedIds.append(UNKNOWN_ANIMAL_LABEL)
                scoresList.append(0.0)
        return scoresList, matchedIds

    cattleUnknownThresh = matchingEngine.GetUnknownThreshold("cattle")
    cattleMatchThresh = matchingEngine.GetDefaultThreshold("cattle")
    dogUnknownThresh = matchingEngine.GetUnknownThreshold("dog")
    dogMatchThresh = matchingEngine.GetDefaultThreshold("dog")

    cattleGenScores, cattleGenPreds = ScoreProbeList(cattleProbes, cattleGallery)
    dogGenScores, dogGenPreds = ScoreProbeList(dogProbes, dogGallery)
    dogVsCattleScores, _ = ScoreProbeList(dogProbesInCattlePipeline, cattleGallery)
    cattleVsDogScores, _ = ScoreProbeList(cattleProbesInDogPipeline, dogGallery)

    def SummarizeScores(scoreList: List[float]) -> Dict[str, float]:
        if not scoreList:
            return {"count": 0, "mean": 0.0, "median": 0.0, "max": 0.0, "min": 0.0}
        return {
            "count": len(scoreList),
            "mean": round(statistics.mean(scoreList), 4),
            "median": round(statistics.median(scoreList), 4),
            "max": round(max(scoreList), 4),
            "min": round(min(scoreList), 4),
        }

    cattleTop1Correct = sum(
        1 for (trueId, _), predId in zip(cattleProbes, cattleGenPreds) if predId == trueId
    )
    dogTop1Correct = sum(
        1 for (trueId, _), predId in zip(dogProbes, dogGenPreds) if predId == trueId
    )

    dogCrossAboveUnknown = sum(1 for scoreVal in dogVsCattleScores if scoreVal >= cattleUnknownThresh)
    dogCrossAboveMatch = sum(1 for scoreVal in dogVsCattleScores if scoreVal >= cattleMatchThresh)
    cattleCrossAboveUnknown = sum(1 for scoreVal in cattleVsDogScores if scoreVal >= dogUnknownThresh)
    cattleCrossAboveMatch = sum(1 for scoreVal in cattleVsDogScores if scoreVal >= dogMatchThresh)

    return {
        "method": methodName,
        "cattleGallerySubjects": len({item[0] for item in cattleGallery}),
        "dogGallerySubjects": len({item[0] for item in dogGallery}),
        "thresholds": {
            "cattleUnknown": cattleUnknownThresh,
            "cattleMatch": cattleMatchThresh,
            "dogUnknown": dogUnknownThresh,
            "dogMatch": dogMatchThresh,
        },
        "genuineCattle": {
            **SummarizeScores(cattleGenScores),
            "rank1Accuracy": round(cattleTop1Correct / max(1, len(cattleProbes)), 4),
        },
        "genuineDog": {
            **SummarizeScores(dogGenScores),
            "rank1Accuracy": round(dogTop1Correct / max(1, len(dogProbes)), 4),
        },
        "crossSpecies_DogQueriedAsCattle": {
            **SummarizeScores(dogVsCattleScores),
            "falseAcceptAboveUnknownCount": dogCrossAboveUnknown,
            "falseAcceptAboveUnknownRate": round(dogCrossAboveUnknown / max(1, len(dogVsCattleScores)), 4),
            "falseAcceptAboveMatchCount": dogCrossAboveMatch,
            "falseAcceptAboveMatchRate": round(dogCrossAboveMatch / max(1, len(dogVsCattleScores)), 4),
        },
        "crossSpecies_CattleQueriedAsDog": {
            **SummarizeScores(cattleVsDogScores),
            "falseAcceptAboveUnknownCount": cattleCrossAboveUnknown,
            "falseAcceptAboveUnknownRate": round(cattleCrossAboveUnknown / max(1, len(cattleVsDogScores)), 4),
            "falseAcceptAboveMatchCount": cattleCrossAboveMatch,
            "falseAcceptAboveMatchRate": round(cattleCrossAboveMatch / max(1, len(cattleVsDogScores)), 4),
        },
    }


def Main() -> None:
    """Tüm nesnel karıştırma testlerini çalıştırır ve raporu results/ altına kaydeder."""
    cattleDir = PROJECT_ROOT / "data" / "raw" / "cattle"
    dogDir = PROJECT_ROOT / "data" / "raw" / "dog"

    cattleSingleSamples = CollectSubjectImages(cattleDir, maxSubjects=SPECIES_EVAL_SUBJECT_COUNT, imagesPerSubject=1)
    dogSingleSamples = CollectSubjectImages(dogDir, maxSubjects=SPECIES_EVAL_SUBJECT_COUNT, imagesPerSubject=1)

    cattleMultiSamples = CollectSubjectImages(
        cattleDir,
        maxSubjects=BIOMETRIC_GALLERY_SUBJECTS,
        imagesPerSubject=ENROLL_SHOTS_PER_SUBJECT + PROBE_SHOTS_PER_SUBJECT,
    )
    dogMultiSamples = CollectSubjectImages(
        dogDir,
        maxSubjects=BIOMETRIC_GALLERY_SUBJECTS,
        imagesPerSubject=ENROLL_SHOTS_PER_SUBJECT + PROBE_SHOTS_PER_SUBJECT,
    )

    speciesResults = EvaluateSpeciesAndQualityGates(cattleSingleSamples, dogSingleSamples)
    orbBiometricResults = EvaluateBiometricCrossSpeciesMatching(cattleMultiSamples, dogMultiSamples, METHOD_ORB)
    lbpBiometricResults = EvaluateBiometricCrossSpeciesMatching(cattleMultiSamples, dogMultiSamples, METHOD_LBP)

    fullReport = {
        "speciesAndQualityValidation": speciesResults,
        "biometricMatching_ORB": orbBiometricResults,
        "biometricMatching_LBP": lbpBiometricResults,
    }

    outputDir = PROJECT_ROOT / "results"
    outputDir.mkdir(parents=True, exist_ok=True)
    outputPath = outputDir / "dog_vs_cattle_confusion_report.json"
    outputPath.write_text(json.dumps(fullReport, indent=2, ensure_ascii=False), encoding="utf-8")

    print(json.dumps(fullReport, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    Main()
