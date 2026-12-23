import tempfile
from pathlib import Path
import cv2
import numpy as np
import pytest

from src.database.db_manager import DatabaseManager
from src.evaluation.evaluator import evaluate
from src.features.feature_extractor import extract_features
from src.matching.matcher import MatchingEngine
from src.preprocessing.preprocessor import preprocess
from src.segmentation.router import segment_roi


REAL_MULTI_SPECIES_PAIRS = [
    (
        "cattle",
        [
            (
                "cow_1",
                Path("results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_1.jpg"),
                Path("results/phone_test_animals/01_Sigir_Kayitli_TR_TEST_SIGIR_01/sigir_01_sorgu_2.jpg"),
            ),
            (
                "cow_2",
                Path("results/phone_test_animals/02_Sigir_YeniKayit_Aday/sigir_yeni_1.jpg"),
                Path("results/phone_test_animals/02_Sigir_YeniKayit_Aday/sigir_yeni_2.jpg"),
            ),
        ],
    ),
    (
        "dog",
        [
            (
                "dog_1",
                Path("results/phone_test_animals/03_Kopek_Kayitli_DOG_TEST_01/kopek_01_sorgu_1.jpg"),
                Path("results/phone_test_animals/03_Kopek_Kayitli_DOG_TEST_01/kopek_01_sorgu_2.jpg"),
            ),
            (
                "dog_2",
                Path("results/phone_test_animals/04_Kopek_YeniKayit_Aday/kopek_yeni_1.jpg"),
                Path("results/phone_test_animals/04_Kopek_YeniKayit_Aday/kopek_yeni_2.jpg"),
            ),
        ],
    ),
    (
        "cat",
        [
            (
                "cat_1",
                Path("results/phone_test_animals/05_Kedi_Kayitli_CAT_TEST_01/kedi_larry_sorgu_1.jpg"),
                Path("results/phone_test_animals/05_Kedi_Kayitli_CAT_TEST_01/kedi_larry_sorgu_2.jpg"),
            ),
            (
                "cat_2",
                Path("results/phone_test_animals/06_Kedi_YeniKayit_Aday/kedi_palmerston_1.jpg"),
                Path("results/phone_test_animals/06_Kedi_YeniKayit_Aday/kedi_palmerston_2.jpg"),
            ),
        ],
    ),
]


def LoadTestImage(imagePath: Path) -> np.ndarray:
    """Test görüntüsünü Türkçe karakter güvenli şekilde BGR matris olarak yükler."""
    assert imagePath.is_file(), f"Test görüntüsü bulunamadı: {imagePath}"
    decodedImage = cv2.imdecode(np.fromfile(str(imagePath), dtype=np.uint8), cv2.IMREAD_COLOR)
    assert decodedImage is not None, f"Test görüntüsü çözülemedi: {imagePath}"
    return decodedImage


def test_multi_species_pipeline_integration():
    """3 türün (cattle, dog, cat) tek veritabanı ve eşleştirme hattında entegre çalıştığını test eder."""
    with tempfile.TemporaryDirectory() as tempDir:
        testDbPath = Path(tempDir) / "multi_species.db"
        dbManager = DatabaseManager(databasePath=testDbPath)
        matcher = MatchingEngine(databaseManager=dbManager, metric="chi_square")

        # 1. Tüm türlerin gerçek galeri kayıtlarını veritabanına ekle
        for speciesName, animalEntries in REAL_MULTI_SPECIES_PAIRS:
            for animalId, galleryPath, _ in animalEntries:
                rawImage = LoadTestImage(galleryPath)
                preprocessed = preprocess(rawImage)
                roi = segment_roi(preprocessed, speciesName)
                features = extract_features(roi, method="lbp_glcm")

                dbManager.RegisterAnimal(
                    animalId=animalId,
                    speciesName=speciesName,
                    featureVector=features,
                )

        assert dbManager.CountRecords() == 6
        assert dbManager.CountRecords("cattle") == 2
        assert dbManager.CountRecords("dog") == 2
        assert dbManager.CountRecords("cat") == 2

        # 2. Her türü kendi gerçek sorgu görüntüleriyle doğrula
        allPredictions = []
        allGroundTruth = []

        for speciesName, animalEntries in REAL_MULTI_SPECIES_PAIRS:
            for expectedAnimalId, _, queryPath in animalEntries:
                rawQuery = LoadTestImage(queryPath)
                preprocessed = preprocess(rawQuery)
                roi = segment_roi(preprocessed, speciesName)
                queryFeatures = extract_features(roi, method="lbp_glcm")

                predictions = matcher.Identify(
                    featureVector=queryFeatures,
                    speciesName=speciesName,
                    topK=1,
                )

                assert len(predictions) > 0
                predictedId, confidence = predictions[0]

                allPredictions.append(predictedId)
                allGroundTruth.append(expectedAnimalId)
                assert confidence > 0.0

        # Değerlendirme modülünü çalıştır
        evalResults = evaluate(allPredictions, allGroundTruth)
        assert evalResults["totalSamples"] == 6
        assert evalResults["rank1Accuracy"] >= 0.83  # En az 5/6 veya 6/6
        assert "confusionMatrix" in evalResults
