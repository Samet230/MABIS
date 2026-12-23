"""ZooID (MABIS) - E2 Çapraz Veri Seti Değerlendirme Modülü Testleri."""

from pathlib import Path
import numpy as np
import pytest

from src.data.split_data import DatasetSplitter
from src.experiments.run_e2_evaluation import (
    EvaluateThresholdTransfer,
    EvaluateVectorMethodOnSplit,
    FindFeatureInStore,
    FormatDataFrameToMarkdown,
)
import pandas as pd


def test_evaluate_threshold_transfer_metrics():
    """Çapraz eşik aktarımı fonksiyonunun FAR, FRR ve BAC hesaplamalarını doğrular."""
    genuineScores = [0.85, 0.90, 0.95, 0.70, 0.60]  # 5 genuine, 2 tanesi 0.80 altında
    impostorScores = [0.20, 0.30, 0.40, 0.82, 0.10]  # 5 impostor, 1 tanesi 0.80 üstünde

    appliedThreshold = 0.80
    metrics = EvaluateThresholdTransfer(
        sourceOptimalThreshold=appliedThreshold,
        targetGenuineScores=genuineScores,
        targetImpostorScores=impostorScores,
    )

    # 1/5 impostor kabul edildi -> FAR = 0.20
    # 2/5 genuine reddedildi -> FRR = 0.40
    # BAC = 1 - 0.5*(0.20 + 0.40) = 0.70
    assert pytest.approx(metrics["far"], 0.01) == 0.20
    assert pytest.approx(metrics["frr"], 0.01) == 0.40
    assert pytest.approx(metrics["balancedAccuracy"], 0.01) == 0.70
    assert metrics["appliedThreshold"] == 0.80


def test_find_feature_in_store():
    """FindFeatureInStore fonksiyonunun mutlak ve göreceli yollarda doğru vektörü bulduğunu test eder."""
    featureStore = {
        "data/raw/cattle/animal_0001/img_001.jpg": {
            "lbp": np.array([0.1, 0.2, 0.3]),
            "glcm": np.array([0.4, 0.5]),
        }
    }

    # Doğrudan anahtar
    result = FindFeatureInStore(
        "data/raw/cattle/animal_0001/img_001.jpg", featureStore, "lbp"
    )
    assert result is not None
    assert np.array_equal(result, np.array([0.1, 0.2, 0.3]))

    # Var olmayan öznitelik
    assert FindFeatureInStore("non_existent.jpg", featureStore, "lbp") is None


def test_format_dataframe_to_markdown():
    """FormatDataFrameToMarkdown yardımcı fonksiyonunun geçerli Markdown çıktısı ürettiğini doğrular."""
    df = pd.DataFrame([
        {"Method": "LBP", "Accuracy": 94.4},
        {"Method": "GLCM", "Accuracy": 63.8},
    ])
    mdOutput = FormatDataFrameToMarkdown(df)
    assert "| Method | Accuracy |" in mdOutput
    assert "| LBP | 94.4 |" in mdOutput
    assert "| GLCM | 63.8 |" in mdOutput


def test_evaluate_vector_method_on_synthetic_split():
    """EvaluateVectorMethodOnSplit fonksiyonunun sentetik galeri ve test üzerinde çalıştığını test eder."""
    featureStore = {
        "img_g1.jpg": {"lbp": np.array([1.0, 0.0, 0.0])},
        "img_g2.jpg": {"lbp": np.array([0.0, 1.0, 0.0])},
        "img_t1.jpg": {"lbp": np.array([0.95, 0.05, 0.0])},  # animal_A ile eşleşmeli
        "img_t2.jpg": {"lbp": np.array([0.05, 0.95, 0.0])},  # animal_B ile eşleşmeli
    }

    galleryItems = [
        {"animalId": "animal_A", "imagePath": "img_g1.jpg"},
        {"animalId": "animal_B", "imagePath": "img_g2.jpg"},
    ]
    testItems = [
        {"animalId": "animal_A", "imagePath": "img_t1.jpg"},
        {"animalId": "animal_B", "imagePath": "img_t2.jpg"},
    ]

    metrics = EvaluateVectorMethodOnSplit(
        methodName="lbp",
        galleryItems=galleryItems,
        testItems=testItems,
        featureStore=featureStore,
    )

    assert metrics["rank1Accuracy"] == 1.0
    assert metrics["correctSamples"] == 2
    assert metrics["totalSamples"] == 2
    assert "decidabilityIndex" in metrics
    assert "optimalThreshold" in metrics
