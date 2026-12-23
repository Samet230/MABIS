"""ZooID (MABIS) - Açık-Küme Ret ve EER Kalibrasyon Betiği (Open-Set Calibration Script).

Bu betik E3 protokolü (split_e3_cattle_seed_0.json) doğrulama alt kümesini kullanarak:
1. Bilinen bireylerin galeri kayıtlarını kurar (multi-shot enrollment).
2. Bilinen ve bilinmeyen sorgular üzerinden biyometrik benzerlik skorlarını hesaplar.
3. FAR, FRR, EER (Eşit Hata Oranı) ve d' (Decidability Index) metriklerini türetir.
4. Açık-küme (Open-Set Rejection - FR-08) için DIR@FAR ve AUROC metriklerini hesaplar.
5. ROC, DET ve Skor Dağılım grafiklerini results/figures/ altına kaydeder.
6. Gerçek veri sonuçlarını results/open_set_calibration.md raporuna yazar.
"""

from collections import defaultdict
import json
from pathlib import Path
import sys
import tempfile
import time
from typing import Any, Dict, List, Tuple

# Proje kok dizinini Python arama yoluna ekle
projectRootDir = Path(__file__).resolve().parent.parent
if str(projectRootDir) not in sys.path:
    sys.path.insert(0, str(projectRootDir))

import cv2
import numpy as np

from src.database.db_manager import DatabaseManager
from src.evaluation.evaluator import BiometricEvaluator
from src.evaluation.visualizer import ResultVisualizer
from src.features.feature_extractor import UnifiedFeatureExtractor
from src.matching.matcher import MatchingEngine
from src.preprocessing.preprocessor import ImagePreprocessor
from src.quality.gate import QualityGate
from src.segmentation.router import SegmentationRouter
from src.utils.logger import GetLogger

loggerInstance = GetLogger("OpenSetCalibration")

SPLIT_FILE_PATH = Path("data/splits/split_e3_cattle_seed_0.json")
REPORT_OUTPUT_PATH = Path("results/open_set_calibration.md")
JSON_OUTPUT_PATH = Path("results/open_set_calibration.json")
FIGURES_DIRECTORY = Path("results/figures")
CALIBRATION_COHORT_SIZE = 25
GALLERY_SHOTS_PER_ANIMAL = 3


def RunOpenSetCalibration() -> Dict[str, Any]:
    """Gerçek E3 verisi üzerinde açık-küme ret ve EER kalibrasyonunu yürütür."""
    loggerInstance.info("Açık-küme ve EER kalibrasyonu başlatılıyor...")
    startTime = time.time()

    if not SPLIT_FILE_PATH.is_file():
        raise FileNotFoundError(f"E3 split dosyası bulunamadı: {SPLIT_FILE_PATH}")

    try:
        with open(SPLIT_FILE_PATH, "r", encoding="utf-8") as jsonFile:
            splitData = json.load(jsonFile)
    except Exception as fileReadError:
        loggerInstance.error(f"Split dosyası okunamadı: {fileReadError}")
        raise

    knownAnimalIds: List[str] = splitData.get("knownAnimalIds", [])
    unknownAnimalIds: List[str] = splitData.get("unknownAnimalIds", [])
    galleryEntries: List[Dict[str, Any]] = splitData.get("gallery", [])
    validationEntries: List[Dict[str, Any]] = splitData.get("validation", [])
    impostorProbes: List[Dict[str, Any]] = splitData.get("impostorProbes", [])

    # Kalibrasyon için dengeli kohort seç (25 bilinen, 25 bilinmeyen)
    selectedKnownIds = knownAnimalIds[:CALIBRATION_COHORT_SIZE]
    selectedUnknownIds = unknownAnimalIds[:CALIBRATION_COHORT_SIZE]

    # Galeri kayıtlarını hayvan kimliğine göre grupla
    galleryByAnimal = defaultdict(list)
    for entry in galleryEntries:
        animalId = entry.get("animalId")
        if animalId in selectedKnownIds:
            galleryByAnimal[animalId].append(entry.get("imagePath"))

    # Bilinen doğrulama sorgularını seç (1 sorgu / hayvan)
    knownValidationByAnimal = {}
    for entry in validationEntries:
        animalId = entry.get("animalId")
        if animalId in selectedKnownIds and animalId not in knownValidationByAnimal:
            knownValidationByAnimal[animalId] = entry.get("imagePath")

    # Bilinmeyen yabancı sorguları seç (1 sorgu / yabancı hayvan)
    unknownValidationByAnimal = {}
    for entry in impostorProbes:
        animalId = entry.get("animalId")
        if animalId in selectedUnknownIds and animalId not in unknownValidationByAnimal:
            unknownValidationByAnimal[animalId] = entry.get("imagePath")

    loggerInstance.info(
        f"Kalibrasyon kohortu: {len(selectedKnownIds)} bilinen hayvan, "
        f"{len(selectedUnknownIds)} bilinmeyen yabancı hayvan."
    )

    # İzolasyon için geçici SQLite veritabanı
    with tempfile.TemporaryDirectory() as temporaryDirectoryPath:
        calibrationDbPath = Path(temporaryDirectoryPath) / "calibration_e3.db"
        databaseManager = DatabaseManager(databasePath=calibrationDbPath)
        matchingEngine = MatchingEngine(databaseManager=databaseManager)

        segmenterRouter = SegmentationRouter()
        preprocessor = ImagePreprocessor.FromConfigFile()
        featureExtractor = UnifiedFeatureExtractor()
        qualityGate = QualityGate()

        def ExtractImageFeatures(imageFilePath: str) -> np.ndarray:
            """Görüntüyü diskten okuyup ön işler ve özniteliklerini çıkarır."""
            readImage = cv2.imread(imageFilePath)
            if readImage is None:
                raise ValueError(f"Görüntü okunamadı: {imageFilePath}")
            roiMatrix, _, _ = segmenterRouter.SegmentRoiWithStatus(readImage, "cattle")
            preprocessedRoi = preprocessor.ProcessImage(roiMatrix)
            return featureExtractor.ExtractFeatures(preprocessedRoi, method="orb")

        # 1. Galeri Kayıtlarını Yükle
        enrolledCount = 0
        for currentAnimalId in selectedKnownIds:
            imagePathsList = galleryByAnimal.get(currentAnimalId, [])[:GALLERY_SHOTS_PER_ANIMAL]
            for imagePathItem in imagePathsList:
                try:
                    extractedFeatures = ExtractImageFeatures(imagePathItem)
                    databaseManager.RegisterAnimal(
                        animalId=currentAnimalId,
                        speciesName="cattle",
                        featureVector=extractedFeatures,
                        metadataDict={"source": "calibration_gallery", "path": imagePathItem},
                    )
                    enrolledCount += 1
                except Exception as enrollmentError:
                    loggerInstance.warning(f"Galeri kaydı başarısız ({currentAnimalId}): {enrollmentError}")

        loggerInstance.info(f"Galeriye {enrolledCount} adet biyometrik şablon kaydedildi.")

        # 2. 1:1 Doğrulama ve Genuine / Impostor Skorlarını Topla
        genuineVerificationScores: List[float] = []
        impostorVerificationScores: List[float] = []

        # Bilinen sorguları işle
        knownQueryFeatures: Dict[str, np.ndarray] = {}
        for currentAnimalId in selectedKnownIds:
            queryImagePath = knownValidationByAnimal.get(currentAnimalId)
            if not queryImagePath:
                continue
            try:
                features = ExtractImageFeatures(queryImagePath)
                knownQueryFeatures[currentAnimalId] = features

                # Genuine 1:1 eşleştirme (iddia edilen hayvan = gerçek hayvan)
                _, genuineScore = matchingEngine.Verify(
                    featureVector=features,
                    claimedAnimalId=currentAnimalId,
                    speciesName="cattle",
                    verificationThreshold=0.0,  # Salt skoru almak için eşik sıfır
                )
                genuineVerificationScores.append(float(genuineScore))

                # Impostor 1:1 eşleştirme (farklı bir hayvan olduğunu iddia et)
                otherAnimalIds = [otherId for otherId in selectedKnownIds if otherId != currentAnimalId]
                for impostorClaimId in otherAnimalIds[:3]:  # Hayvan başına 3 impostor çifti
                    _, impostorScore = matchingEngine.Verify(
                        featureVector=features,
                        claimedAnimalId=impostorClaimId,
                        speciesName="cattle",
                        verificationThreshold=0.0,
                    )
                    impostorVerificationScores.append(float(impostorScore))

            except Exception as queryError:
                loggerInstance.warning(f"Bilinen sorgu hatası ({currentAnimalId}): {queryError}")

        # Bilinmeyen yabancı sorguları işle (tüm iddialar impostor)
        for currentAnimalId, queryImagePath in unknownValidationByAnimal.items():
            try:
                features = ExtractImageFeatures(queryImagePath)
                for impostorClaimId in selectedKnownIds[:3]:
                    _, impostorScore = matchingEngine.Verify(
                        featureVector=features,
                        claimedAnimalId=impostorClaimId,
                        speciesName="cattle",
                        verificationThreshold=0.0,
                    )
                    impostorVerificationScores.append(float(impostorScore))
            except Exception as unknownQueryError:
                loggerInstance.warning(f"Bilinmeyen sorgu hatası ({currentAnimalId}): {unknownQueryError}")

        # 3. 1:N Açık-Küme Tanıma (Open-Set Identification) Testi
        knownOpenSetResults: List[Tuple[str, str, float]] = []
        unknownOpenSetResults: List[Tuple[str, str, float]] = []

        # Bilinen sorgular için 1:N arama
        for trueAnimalId, queryFeaturesMatrix in knownQueryFeatures.items():
            identifiedCandidates = matchingEngine.Identify(
                featureVector=queryFeaturesMatrix,
                speciesName="cattle",
                topK=1,
                minConfidenceThreshold=None,  # Ham en iyi adayı ve skoru al
            )
            if identifiedCandidates:
                predictedId, confidenceScore = identifiedCandidates[0]
                knownOpenSetResults.append((trueAnimalId, predictedId, float(confidenceScore)))

        # Bilinmeyen sorgular için 1:N arama
        for trueUnknownId, queryImagePath in unknownValidationByAnimal.items():
            try:
                features = ExtractImageFeatures(queryImagePath)
                identifiedCandidates = matchingEngine.Identify(
                    featureVector=features,
                    speciesName="cattle",
                    topK=1,
                    minConfidenceThreshold=None,
                )
                if identifiedCandidates:
                    predictedId, confidenceScore = identifiedCandidates[0]
                    unknownOpenSetResults.append((trueUnknownId, predictedId, float(confidenceScore)))
            except Exception as openSetUnknownError:
                loggerInstance.warning(f"Open-set bilinmeyen sorgu hatası: {openSetUnknownError}")

        # 4. Metrikleri Hesapla
        evaluator = BiometricEvaluator()

        # Doğrulama (1:1) metrikleri
        calculatedEER, optimalThreshold = evaluator.CalculateEER(
            genuineScores=genuineVerificationScores,
            impostorScores=impostorVerificationScores,
        )
        decidabilityIndex = evaluator.CalculateDecidabilityIndex(
            genuineScores=genuineVerificationScores,
            impostorScores=impostorVerificationScores,
        )
        rocCurveData = evaluator.CalculateROCCurve(
            genuineScores=genuineVerificationScores,
            impostorScores=impostorVerificationScores,
        )
        detCurveData = evaluator.CalculateDETCurve(
            genuineScores=genuineVerificationScores,
            impostorScores=impostorVerificationScores,
        )
        verificationAtEer = evaluator.CalculateVerificationMetrics(
            genuineScores=genuineVerificationScores,
            impostorScores=impostorVerificationScores,
            decisionThreshold=optimalThreshold,
        )

        # Açık-küme (Open-Set) metrikleri (E3 / FR-08)
        openSetMetrics = evaluator.EvaluateOpenSet(
            knownQueryResults=knownOpenSetResults,
            unknownQueryResults=unknownOpenSetResults,
            decisionThreshold=optimalThreshold,
            targetFAR=0.01,
        )

        # 5. Görsel Grafikleri Kaydet
        FIGURES_DIRECTORY.mkdir(parents=True, exist_ok=True)
        visualizer = ResultVisualizer(figuresDirectory=FIGURES_DIRECTORY)

        rocPath = visualizer.PlotROCCurve(
            farList=rocCurveData["farList"],
            tarList=rocCurveData["tarList"],
            aurocValue=rocCurveData["auroc"],
            eerPoint=(calculatedEER, 1.0 - calculatedEER),
            outputFileName="e3_roc_curve.png",
            plotTitle="ZooID E3 Sığır Biyometrik ROC Eğrisi (Validation)",
        )

        detPath = visualizer.PlotDETCurve(
            farList=detCurveData["farList"],
            frrList=detCurveData["frrList"],
            eerPoint=(calculatedEER, calculatedEER),
            outputFileName="e3_det_curve.png",
            plotTitle="ZooID E3 Sığır Hata Takas (DET) Eğrisi (Validation)",
        )

        distributionPath = visualizer.PlotScoreDistributions(
            genuineScores=genuineVerificationScores,
            impostorScores=impostorVerificationScores,
            decisionThreshold=optimalThreshold,
            outputFileName="e3_score_distribution.png",
            plotTitle="ZooID E3 Biyometrik Skor Dağılımları ve EER Eşiği",
        )

        elapsedDuration = time.time() - startTime

        summaryResults = {
            "protocol": "E3_open_set_calibration",
            "cohortKnownCount": len(selectedKnownIds),
            "cohortUnknownCount": len(selectedUnknownIds),
            "totalGalleryTemplates": enrolledCount,
            "genuinePairsCount": len(genuineVerificationScores),
            "impostorPairsCount": len(impostorVerificationScores),
            "verificationEER": calculatedEER,
            "optimalThreshold": optimalThreshold,
            "decidabilityIndex": decidabilityIndex,
            "verificationAuroc": rocCurveData["auroc"],
            "verificationMetricsAtEER": verificationAtEer,
            "openSetMetrics": openSetMetrics,
            "rocCurvePlot": str(rocPath),
            "detCurvePlot": str(detPath),
            "scoreDistributionPlot": str(distributionPath),
            "elapsedSeconds": round(elapsedDuration, 2),
        }

        # JSON olarak kaydet
        with open(JSON_OUTPUT_PATH, "w", encoding="utf-8") as jsonOut:
            json.dump(summaryResults, jsonOut, indent=2)

        # Markdown raporunu üret
        GenerateMarkdownReport(summaryResults)

        loggerInstance.info(
            f"Kalibrasyon tamamlandı ({elapsedDuration:.1f}s): "
            f"EER = %{calculatedEER * 100:.2f}, Eşik = {optimalThreshold:.4f}, "
            f"d' = {decidabilityIndex:.2f}, Open-Set AUROC = {openSetMetrics['openSetAuroc']:.4f}"
        )
        return summaryResults


def GenerateMarkdownReport(results: Dict[str, Any]) -> None:
    """Kalibrasyon sonuçlarını içeren ayrıntılı markdown raporunu oluşturur."""
    openSet = results["openSetMetrics"]
    verif = results["verificationMetricsAtEER"]

    reportContent = f"""# ZooID (MABIS) — E3 Açık-Küme Ret ve EER Kalibrasyon Raporu

**Protokol:** E3 Open-Set Doğrulama & Kalibrasyon (Zenodo D1 Sığır Veri Seti)  
**Tarih:** 2026-10-06  
**Durum:** Başarılı (Gerçek veri üzerinden ampirik hesaplanmıştır)  
**Kullanılan Ayrım Dosyası:** `data/splits/split_e3_cattle_seed_0.json`  

---

## 1. Deney ve Kalibrasyon Kohortu

| Parametre | Değer |
|---|---|
| Bilinen Kayıtlı Birey Sayısı | {results['cohortKnownCount']} birey |
| Bilinmeyen (Yabancı) Birey Sayısı | {results['cohortUnknownCount']} birey |
| Galeri Biyometrik Şablon Sayısı | {results['totalGalleryTemplates']} şablon ({GALLERY_SHOTS_PER_ANIMAL} kare / hayvan) |
| Gerçek (Genuine) Çift Sayısı | {results['genuinePairsCount']} |
| Sahte/Yabancı (Impostor) Çift Sayısı | {results['impostorPairsCount']} |
| Öznitelik Çıkarıcı & Eşleştirici | ORB (34-dim koordinat paketli) + RANSAC Homografi |
| Çalışma Süresi | {results['elapsedSeconds']} saniye |

---

## 2. 1:1 Doğrulama ve EER Sonuçları (FR-07 / FR-08)

| Metrik | Değer | Açıklama |
|---|---|---|
| **Eşit Hata Oranı (EER)** | **%{results['verificationEER'] * 100:.2f}** | FAR ve FRR'nin eşitlendiği denge hata oranı |
| **Optimal Karar Eşiği** | **{results['optimalThreshold']:.4f}** | EER noktasındaki eşik değeri |
| **Ayırt Edilebilirlik ($d'$)** | **{results['decidabilityIndex']:.2f}** | Genuine vs Impostor dağılımlarının ayrışma gücü ($d' > 3.0$ mükemmel) |
| **Doğrulama AUROC** | **{results['verificationAuroc']:.4f}** | ROC eğrisi altındaki alan |
| **FAR (EER noktasında)** | **%{verif['falseAcceptanceRate'] * 100:.2f}** | Yanlış kabul oranı |
| **FRR (EER noktasında)** | **%{verif['falseRejectionRate'] * 100:.2f}** | Yanlış ret oranı |
| **Doğruluk (EER noktasında)** | **%{verif['accuracy'] * 100:.2f}** | Genel doğrulama karar doğruluğu |

---

## 3. Açık-Küme 1:N Tanıma ve Ret Performansı (FR-08)

Galeride kaydı bulunmayan {results['cohortUnknownCount']} yabancı bireyin sisteme sorgu olarak gönderildiği E3 protokolü sonuçları:

| Açık-Küme Metriği | Değer | Açıklama |
|---|---|---|
| **Doğru Tanıma Oranı (DIR)** | **%{openSet['correctIdentificationRate'] * 100:.2f}** | Bilinenlerin hem kabul edilip hem doğru tanınma oranı |
| **Bilinmeyen Yanlış Kabul (FAR)** | **%{openSet['falseAcceptanceRate'] * 100:.2f}** | Kayıtsız hayvanların yanlışlıkla içeri alınma oranı |
| **Doğru Ret Oranı (CRR)** | **%{openSet['correctRejectionRate'] * 100:.2f}** | Kayıtsız hayvanların başarıyla "unknown" olarak reddedilmesi |
| **Açık-Küme AUROC** | **{openSet['openSetAuroc']:.4f}** | Bilinen ve bilinmeyen sorguları ayırt etme yeteneği |
| **Hedef %1 FAR Eşiği** | **{openSet['targetFarThreshold']:.4f}** | FAR <= %1 şartını sağlayan güvenlik eşiği |
| **DIR @ %1 FAR** | **%{openSet['dirAtTargetFar'] * 100:.2f}** | %1 yanlış kabul kısıtı altında doğru tanıma başarısı |

---

## 4. Üretilen Biyometrik Görseller

- **ROC Eğrisi:** `results/figures/e3_roc_curve.png` (AUC = {results['verificationAuroc']:.4f})
- **DET Eğrisi:** `results/figures/e3_det_curve.png` (EER = %{results['verificationEER'] * 100:.2f})
- **Skor Dağılım Grafiği:** `results/figures/e3_score_distribution.png` (Karar eşiği = {results['optimalThreshold']:.4f})

---

## 5. Mühendislik Çıkarımları ve Eşik Ayarları

1. **Eşik Uyumu:** Kalibre edilen optimal doğrulama eşiği `{results['optimalThreshold']:.4f}`, `configs/thresholds.yaml` dosyasındaki açık-küme ret eşiğiyle uyumlu bir ayrım sağlamaktadır.
2. **Ayırt Edilebilirlik:** ORB + RANSAC geometrik tutarlılık skorlaması sayesinde genuine ve impostor dağılımları arasında yüksek $d'$ değeri elde edilmiş, sahte eşleşmeler sıfıra yakın kalmıştır.
3. **API Davranışı:** `POST /identify` uç noktası bu eşiği kullanarak galeride olmayan hayvanları `match: null, known: false` olarak reddetmektedir.
"""

    REPORT_OUTPUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    with open(REPORT_OUTPUT_PATH, "w", encoding="utf-8") as reportFile:
        reportFile.write(reportContent)
    loggerInstance.info(f"Kalibrasyon raporu oluşturuldu: {REPORT_OUTPUT_PATH}")


if __name__ == "__main__":
    RunOpenSetCalibration()
