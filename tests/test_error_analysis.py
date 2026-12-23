"""ZooID (MABIS) - Biyometrik Hata Analizi Modülü Testleri (FR-09)."""

import numpy as np
import pytest

from src.evaluation.error_analyzer import (
    CATEGORY_BLUR,
    CATEGORY_INTER_CLASS_SIMILARITY,
    CATEGORY_SPECULAR,
    ErrorAnalyzer,
)


def test_diagnose_failure_reason_blur(tmp_path):
    """Tamamen homojen / bulanık bir görüntüde BLUR kategorisinin tespit edildiğini doğrular."""
    import cv2
    analyzer = ErrorAnalyzer()

    # Varyansı 0 olan bulanık gri görüntü
    blurryImage = np.full((150, 150, 3), 120, dtype=np.uint8)
    imagePath = tmp_path / "blurry_test.jpg"
    cv2.imwrite(str(imagePath), blurryImage)

    category, metrics = analyzer.DiagnoseFailureReason(str(imagePath), species="cattle")
    assert category == CATEGORY_BLUR
    assert metrics["laplacianVariance"] < 10.0


def test_diagnose_failure_reason_specular_highlight(tmp_path):
    """Yüksek oranda bembeyaz parıltı içeren keskin görüntüde SPECULAR kategorisini tespit eder."""
    import cv2
    analyzer = ErrorAnalyzer()

    # Keskin dama tahtası ancak merkezinde büyük beyaz parlama
    sharpWithGlare = np.zeros((200, 200, 3), dtype=np.uint8)
    sharpWithGlare[::2, ::2] = (150, 150, 150)
    sharpWithGlare[50:150, 50:150] = (255, 255, 255)  # %25 oranında aşırı parıltı

    imagePath = tmp_path / "specular_test.jpg"
    cv2.imwrite(str(imagePath), sharpWithGlare)

    category, metrics = analyzer.DiagnoseFailureReason(str(imagePath), species="cattle")
    assert category == CATEGORY_SPECULAR
    assert metrics["highlightRatio"] > 0.05


def test_identify_misclassifications_synthetic():
    """IdentifyMisclassifications fonksiyonunun yanlış eşleşen sorguları doğru tespit ettiğini test eder."""
    analyzer = ErrorAnalyzer()

    featureStore = {
        "g_a.jpg": {"lbp": np.array([1.0, 0.0])},
        "g_b.jpg": {"lbp": np.array([0.0, 1.0])},
        "q_a_wrong.jpg": {"lbp": np.array([0.1, 0.9])},  # animal_A ancak g_b'ye çok yakın (hata!)
        "q_b_correct.jpg": {"lbp": np.array([0.05, 0.95])},  # animal_B ve g_b'ye yakın (doğru)
    }

    galleryItems = [
        {"animalId": "animal_A", "imagePath": "g_a.jpg"},
        {"animalId": "animal_B", "imagePath": "g_b.jpg"},
    ]
    testItems = [
        {"animalId": "animal_A", "imagePath": "q_a_wrong.jpg"},
        {"animalId": "animal_B", "imagePath": "q_b_correct.jpg"},
    ]

    misclassified = analyzer.IdentifyMisclassifications(
        galleryItems=galleryItems,
        testItems=testItems,
        featureStore=featureStore,
        methodName="lbp",
    )

    assert len(misclassified) == 1
    assert misclassified[0]["trueAnimalId"] == "animal_A"
    assert misclassified[0]["predictedAnimalId"] == "animal_B"
    assert misclassified[0]["queryImagePath"] == "q_a_wrong.jpg"
