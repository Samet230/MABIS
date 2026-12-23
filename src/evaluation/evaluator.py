from typing import Any, Dict, List, Optional, Sequence, Tuple, Union
import numpy as np
from sklearn.metrics import (
    classification_report,
    confusion_matrix,
    det_curve,
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
    roc_curve,
)

from src.utils.logger import GetLogger

loggerInstance = GetLogger("BiometricEvaluator")


class BiometricEvaluator:
    """Biyometrik tanıma ve sınıflandırma başarı metriklerini (Rank-1, F1, Precision, Recall) hesaplar."""

    def __init__(self) -> None:
        """Değerlendiriciyi başlatır."""
        pass

    @staticmethod
    def NormalizePredictions(
        rawPredictions: Sequence[Union[str, List[Tuple[str, float]], List[str]]],
    ) -> List[str]:
        """Farklı biçimlerdeki tahmin listesini Rank-1 tahmin kimliklerine dönüştürür."""
        normalizedList: List[str] = []
        for predictionItem in rawPredictions:
            if isinstance(predictionItem, str):
                normalizedList.append(predictionItem)
            elif isinstance(predictionItem, (list, tuple)) and len(predictionItem) > 0:
                firstItem = predictionItem[0]
                if isinstance(firstItem, (list, tuple)) and len(firstItem) >= 1:
                    # [(animalId, confidence), ...] biçimi
                    normalizedList.append(str(firstItem[0]))
                else:
                    normalizedList.append(str(firstItem))
            else:
                normalizedList.append("")
        return normalizedList

    def Evaluate(
        self,
        predictionsList: Sequence[Any],
        groundTruthList: Sequence[str],
    ) -> Dict[str, Any]:
        """Tahminler ile gerçek etiketleri kıyaslayarak kapsamlı değerlendirme raporu üretir.

        Args:
            predictionsList: Rank-1 tahmin kimlikleri listesi.
            groundTruthList: Gerçek hayvan kimlikleri listesi.

        Returns:
            Dict[str, Any]: Rank-1 doğruluk, Precision, Recall, F1 ve Confusion Matrix.
        """
        if len(predictionsList) != len(groundTruthList):
            raise ValueError(
                f"Tahmin boyutu ({len(predictionsList)}) ile "
                f"gerçek etiket boyutu ({len(groundTruthList)}) eşit olmalıdır."
            )

        totalSamplesCount = len(groundTruthList)
        if totalSamplesCount == 0:
            return {
                "totalSamples": 0,
                "correctSamples": 0,
                "rank1Accuracy": 0.0,
            }

        cleanedPredictions = self.NormalizePredictions(predictionsList)
        cleanedGroundTruth = [str(labelItem) for labelItem in groundTruthList]

        uniqueClasses = sorted(list(set(cleanedGroundTruth)))

        # Rank-1 Doğruluk hesabı
        correctMatchesCount = sum(
            1
            for predictedId, trueId in zip(cleanedPredictions, cleanedGroundTruth)
            if predictedId == trueId
        )
        rank1Accuracy = float(correctMatchesCount / totalSamplesCount)

        try:
            precisionMacro = float(
                precision_score(
                    cleanedGroundTruth,
                    cleanedPredictions,
                    labels=uniqueClasses,
                    average="macro",
                    zero_division=0,
                )
            )
            recallMacro = float(
                recall_score(
                    cleanedGroundTruth,
                    cleanedPredictions,
                    labels=uniqueClasses,
                    average="macro",
                    zero_division=0,
                )
            )
            f1Macro = float(
                f1_score(
                    cleanedGroundTruth,
                    cleanedPredictions,
                    labels=uniqueClasses,
                    average="macro",
                    zero_division=0,
                )
            )

            precisionWeighted = float(
                precision_score(
                    cleanedGroundTruth,
                    cleanedPredictions,
                    labels=uniqueClasses,
                    average="weighted",
                    zero_division=0,
                )
            )
            recallWeighted = float(
                recall_score(
                    cleanedGroundTruth,
                    cleanedPredictions,
                    labels=uniqueClasses,
                    average="weighted",
                    zero_division=0,
                )
            )
            f1Weighted = float(
                f1_score(
                    cleanedGroundTruth,
                    cleanedPredictions,
                    labels=uniqueClasses,
                    average="weighted",
                    zero_division=0,
                )
            )

            confusionMatrixArray = confusion_matrix(
                cleanedGroundTruth,
                cleanedPredictions,
                labels=uniqueClasses,
            )

            detailedReportDictionary = classification_report(
                cleanedGroundTruth,
                cleanedPredictions,
                labels=uniqueClasses,
                output_dict=True,
                zero_division=0,
            )

            evaluationResults = {
                "totalSamples": totalSamplesCount,
                "correctSamples": correctMatchesCount,
                "rank1Accuracy": rank1Accuracy,
                "precisionMacro": precisionMacro,
                "recallMacro": recallMacro,
                "f1Macro": f1Macro,
                "precisionWeighted": precisionWeighted,
                "recallWeighted": recallWeighted,
                "f1Weighted": f1Weighted,
                "classes": uniqueClasses,
                "confusionMatrix": confusionMatrixArray.tolist(),
                "detailedReport": detailedReportDictionary,
            }
            return evaluationResults

        except Exception as evalException:
            loggerInstance.error(f"Metrik hesaplama hatası: {evalException}")
            return {
                "totalSamples": totalSamplesCount,
                "correctSamples": correctMatchesCount,
                "rank1Accuracy": rank1Accuracy,
                "error": str(evalException),
            }

    @staticmethod
    def CalculateDecidabilityIndex(
        genuineScores: Sequence[float],
        impostorScores: Sequence[float],
    ) -> float:
        """İki skor dağılımı arasındaki Ayırt Edilebilirlik İndeksini (Decidability Index - d') hesaplar."""
        if len(genuineScores) == 0 or len(impostorScores) == 0:
            return 0.0

        genuineArray = np.asarray(genuineScores, dtype=np.float64)
        impostorArray = np.asarray(impostorScores, dtype=np.float64)

        meanGenuine = float(np.mean(genuineArray))
        meanImpostor = float(np.mean(impostorArray))
        varGenuine = float(np.var(genuineArray))
        varImpostor = float(np.var(impostorArray))

        denominator = np.sqrt(0.5 * (varGenuine + varImpostor))
        if denominator == 0.0:
            return 0.0

        return float(abs(meanGenuine - meanImpostor) / denominator)

    @staticmethod
    def CalculateVerificationMetrics(
        genuineScores: Sequence[float],
        impostorScores: Sequence[float],
        decisionThreshold: float,
    ) -> Dict[str, float]:
        """Belirtilen eşik değeri için FAR, FRR ve Doğruluk (Accuracy) metriklerini hesaplar.

        Args:
            genuineScores: Aynı bireye ait çiftlerin güven skorları.
            impostorScores: Farklı bireylere ait çiftlerin güven skorları.
            decisionThreshold: Kabul/ret eşiği.

        Returns:
            Dict[str, float]: FAR, FRR, TAR, Doğruluk ve örnek sayıları.
        """
        totalGenuine = len(genuineScores)
        totalImpostor = len(impostorScores)

        if totalGenuine == 0 or totalImpostor == 0:
            raise ValueError("Genuine veya Impostor skor listesi boş olamaz.")

        falseAcceptancesCount = sum(
            1 for scoreItem in impostorScores if scoreItem >= decisionThreshold
        )
        falseRejectionsCount = sum(
            1 for scoreItem in genuineScores if scoreItem < decisionThreshold
        )

        falseAcceptanceRate = float(falseAcceptancesCount / totalImpostor)
        falseRejectionRate = float(falseRejectionsCount / totalGenuine)
        trueAcceptanceRate = 1.0 - falseRejectionRate

        totalPairs = totalGenuine + totalImpostor
        correctDecisions = (totalGenuine - falseRejectionsCount) + (
            totalImpostor - falseAcceptancesCount
        )
        overallAccuracy = float(correctDecisions / totalPairs)

        return {
            "threshold": decisionThreshold,
            "falseAcceptanceRate": falseAcceptanceRate,
            "falseRejectionRate": falseRejectionRate,
            "trueAcceptanceRate": trueAcceptanceRate,
            "accuracy": overallAccuracy,
            "totalGenuine": float(totalGenuine),
            "totalImpostor": float(totalImpostor),
        }

    def CalculateEER(
        self,
        genuineScores: Sequence[float],
        impostorScores: Sequence[float],
        numThresholds: int = 1000,
    ) -> Tuple[float, float]:
        """FAR ve FRR'nin eşitlendiği Eşit Hata Oranını (EER) ve optimal eşik değerini bulur.

        Returns:
            Tuple[float, float]: (eer_degeri, optimal_esik)
        """
        if len(genuineScores) == 0 or len(impostorScores) == 0:
            return 0.0, 0.5

        allScores = np.concatenate([genuineScores, impostorScores])
        minScore = float(np.min(allScores))
        maxScore = float(np.max(allScores))

        thresholdValues = np.linspace(minScore, maxScore, numThresholds)
        bestDifference = float("inf")
        optimalThreshold = 0.5
        calculatedEER = 0.0

        for candidateThreshold in thresholdValues:
            metricsDict = self.CalculateVerificationMetrics(
                genuineScores=genuineScores,
                impostorScores=impostorScores,
                decisionThreshold=float(candidateThreshold),
            )
            currentFar = metricsDict["falseAcceptanceRate"]
            currentFrr = metricsDict["falseRejectionRate"]
            difference = abs(currentFar - currentFrr)

            if difference < bestDifference:
                bestDifference = difference
                optimalThreshold = float(candidateThreshold)
                calculatedEER = float(0.5 * (currentFar + currentFrr))

        return calculatedEER, optimalThreshold

    @staticmethod
    def CalculateROCCurve(
        genuineScores: Sequence[float],
        impostorScores: Sequence[float],
    ) -> Dict[str, Any]:
        """Doğrulama ve açık-küme için ROC (Receiver Operating Characteristic) eğrisini ve AUROC değerini hesaplar.

        Args:
            genuineScores: Pozitif/Gerçek eşleşme skorları.
            impostorScores: Negatif/Sahte eşleşme skorları.

        Returns:
            Dict[str, Any]: farList (FPR), tarList (TPR), thresholds, auroc.
        """
        if len(genuineScores) == 0 or len(impostorScores) == 0:
            return {
                "farList": [],
                "tarList": [],
                "thresholds": [],
                "auroc": 0.0,
            }

        binaryLabels = np.concatenate(
            [np.ones(len(genuineScores), dtype=int), np.zeros(len(impostorScores), dtype=int)]
        )
        combinedScores = np.concatenate([genuineScores, impostorScores])

        falsePositiveRates, truePositiveRates, thresholdsArray = roc_curve(
            binaryLabels, combinedScores
        )
        aurocValue = float(roc_auc_score(binaryLabels, combinedScores))

        return {
            "farList": [float(val) for val in falsePositiveRates],
            "tarList": [float(val) for val in truePositiveRates],
            "thresholds": [float(val) for val in thresholdsArray],
            "auroc": aurocValue,
        }

    @staticmethod
    def CalculateDETCurve(
        genuineScores: Sequence[float],
        impostorScores: Sequence[float],
    ) -> Dict[str, Any]:
        """DET (Detection Error Tradeoff) eğrisi için FAR ve FRR listelerini hesaplar.

        Args:
            genuineScores: Gerçek eşleşme skorları.
            impostorScores: Sahte eşleşme skorları.

        Returns:
            Dict[str, Any]: farList (FAR), frrList (FRR), thresholds.
        """
        if len(genuineScores) == 0 or len(impostorScores) == 0:
            return {
                "farList": [],
                "frrList": [],
                "thresholds": [],
            }

        binaryLabels = np.concatenate(
            [np.ones(len(genuineScores), dtype=int), np.zeros(len(impostorScores), dtype=int)]
        )
        combinedScores = np.concatenate([genuineScores, impostorScores])

        falsePositiveRates, falseNegativeRates, thresholdsArray = det_curve(
            binaryLabels, combinedScores
        )

        return {
            "farList": [float(val) for val in falsePositiveRates],
            "frrList": [float(val) for val in falseNegativeRates],
            "thresholds": [float(val) for val in thresholdsArray],
        }

    def EvaluateOpenSet(
        self,
        knownQueryResults: Sequence[Tuple[str, str, float]],
        unknownQueryResults: Sequence[Tuple[str, str, float]],
        decisionThreshold: Optional[float] = None,
        targetFAR: float = 0.01,
    ) -> Dict[str, Any]:
        """Açık-küme (Open-Set - E3 / FR-08) tanıma ve ret performansını değerlendirir.

        Args:
            knownQueryResults: Galeride kayıtlı hayvanların sorgu sonuçları [(trueAnimalId, predictedAnimalId, topScore), ...].
            unknownQueryResults: Galeride kaydı olmayan yabancı hayvanların sorgu sonuçları [(trueAnimalId, predictedAnimalId, topScore), ...].
            decisionThreshold: Belirlenmiş ret eşiği (None ise hedef FAR sağlayan eşik seçilir).
            targetFAR: Hedef False Alarm / False Acceptance Rate (varsayılan: 0.01, yani %1).

        Returns:
            Dict[str, Any]: Open-set metrikleri (DIR, FAR, CRR, FRR, AUROC, targetFarThreshold, dirAtTargetFar).
        """
        totalKnown = len(knownQueryResults)
        totalUnknown = len(unknownQueryResults)

        if totalKnown == 0 or totalUnknown == 0:
            raise ValueError("Hem bilinen hem bilinmeyen sorgu sonuçları sağlanmalıdır.")

        knownScores = [resultItem[2] for resultItem in knownQueryResults]
        unknownScores = [resultItem[2] for resultItem in unknownQueryResults]

        # 1. Bilinen vs Bilinmeyen AUROC hesabı
        binaryLabels = np.concatenate(
            [np.ones(totalKnown, dtype=int), np.zeros(totalUnknown, dtype=int)]
        )
        combinedScores = np.concatenate([knownScores, unknownScores])
        try:
            openSetAuroc = float(roc_auc_score(binaryLabels, combinedScores))
        except Exception:
            openSetAuroc = 0.0

        # 2. Hedef FAR eşiğini bul (unknown skorların dağılımı üzerinden)
        # FAR_open(theta) <= targetFAR olması için theta >= (1 - targetFAR) persentil
        sortedUnknownScores = sorted(unknownScores)
        percentileIndex = int(np.ceil((1.0 - targetFAR) * totalUnknown)) - 1
        percentileIndex = max(0, min(totalUnknown - 1, percentileIndex))
        targetFarThreshold = float(sortedUnknownScores[percentileIndex])

        # Hedef FAR eşiğindeki DIR
        correctIdentificationsAtTargetFar = sum(
            1
            for trueId, predId, score in knownQueryResults
            if score >= targetFarThreshold and predId == trueId
        )
        dirAtTargetFar = float(correctIdentificationsAtTargetFar / totalKnown)

        # 3. Uygulanacak eşik (verilmediyse targetFarThreshold kullanılır)
        activeThreshold = (
            float(decisionThreshold) if decisionThreshold is not None else targetFarThreshold
        )

        # Karar metrikleri
        correctIdentifications = sum(
            1
            for trueId, predId, score in knownQueryResults
            if score >= activeThreshold and predId == trueId
        )
        falseRejections = sum(
            1 for _, _, score in knownQueryResults if score < activeThreshold
        )
        falseAcceptances = sum(
            1 for _, _, score in unknownQueryResults if score >= activeThreshold
        )
        correctRejections = totalUnknown - falseAcceptances

        correctIdentificationRate = float(correctIdentifications / totalKnown)
        falseAcceptanceRate = float(falseAcceptances / totalUnknown)
        correctRejectionRate = float(correctRejections / totalUnknown)
        falseRejectionRate = float(falseRejections / totalKnown)

        return {
            "totalKnownQueries": totalKnown,
            "totalUnknownQueries": totalUnknown,
            "appliedThreshold": activeThreshold,
            "correctIdentificationRate": correctIdentificationRate,
            "falseAcceptanceRate": falseAcceptanceRate,
            "correctRejectionRate": correctRejectionRate,
            "falseRejectionRate": falseRejectionRate,
            "targetFarThreshold": targetFarThreshold,
            "dirAtTargetFar": dirAtTargetFar,
            "targetFar": targetFAR,
            "openSetAuroc": openSetAuroc,
        }


# Dokümanlarda tanımlanan standart sözleşme fonksiyonu (ARCHITECTURE.md ve AGENTS.md)
_defaultEvaluator = BiometricEvaluator()


def evaluate(predictions: list, ground_truth: list) -> dict:
    """ZooID standart modül sözleşmesine uygun değerlendirme fonksiyonu.

    Args:
        predictions: Model tahminleri listesi.
        ground_truth: Gerçek hayvan ID etiketleri listesi.

    Returns:
        dict: Değerlendirme metrikleri ve başarı oranları.
    """
    return _defaultEvaluator.Evaluate(
        predictionsList=predictions,
        groundTruthList=ground_truth,
    )


def evaluate_verification(
    genuine_scores: Sequence[float],
    impostor_scores: Sequence[float],
    threshold: Optional[float] = None,
) -> Dict[str, float]:
    """ZooID standart 1:1 doğrulama ve EER değerlendirme fonksiyonu.

    Args:
        genuine_scores: Gerçek eşleşme skorları.
        impostor_scores: Sahte eşleşme skorları.
        threshold: İsteğe bağlı sabit eşik. Verilmezse optimal EER eşiği hesaplanır.

    Returns:
        Dict[str, float]: FAR, FRR, EER, d_prime ve eşik sonuçları.
    """
    eerValue, optimalThreshold = _defaultEvaluator.CalculateEER(
        genuineScores=genuine_scores,
        impostorScores=impostor_scores,
    )
    selectedThreshold = optimalThreshold if threshold is None else threshold
    metricsReport = _defaultEvaluator.CalculateVerificationMetrics(
        genuineScores=genuine_scores,
        impostorScores=impostor_scores,
        decisionThreshold=selectedThreshold,
    )
    decidabilityIndex = _defaultEvaluator.CalculateDecidabilityIndex(
        genuineScores=genuine_scores,
        impostorScores=impostor_scores,
    )
    metricsReport["eer"] = eerValue
    metricsReport["optimalThreshold"] = optimalThreshold
    metricsReport["decidabilityIndex"] = decidabilityIndex
    return metricsReport


def evaluate_open_set(
    known_queries: Sequence[Tuple[str, str, float]],
    unknown_queries: Sequence[Tuple[str, str, float]],
    threshold: Optional[float] = None,
    target_far: float = 0.01,
) -> Dict[str, Any]:
    """ZooID standart açık-küme (open-set / FR-08) değerlendirme modül fonksiyonu.

    Args:
        known_queries: Bilinen hayvanlara ait sorgu sonuçları [(trueId, predId, score), ...].
        unknown_queries: Bilinmeyen hayvanlara ait sorgu sonuçları [(trueId, predId, score), ...].
        threshold: İsteğe bağlı karar eşiği.
        target_far: Hedef FAR oranı (varsayılan: 0.01).

    Returns:
        Dict[str, Any]: Açık-küme tanıma ve ret performans metrikleri.
    """
    return _defaultEvaluator.EvaluateOpenSet(
        knownQueryResults=known_queries,
        unknownQueryResults=unknown_queries,
        decisionThreshold=threshold,
        targetFAR=target_far,
    )
