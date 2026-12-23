"""ZooID (MABIS) - E3 Açık-Küme (Open-Set) Değerlendirme Modülü Testleri."""

import numpy as np
import pytest

from src.experiments.run_e3_evaluation import EvaluateOpenSetOnSplit, FindFeatureVector


def test_find_feature_vector_variants():
    """FindFeatureVector fonksiyonunun önbellekteki vektörleri doğru çektiğini doğrular."""
    store = {
        "img_1.jpg": {"lbp": np.array([1.0, 2.0])},
    }
    assert FindFeatureVector("img_1.jpg", store, "lbp") is not None
    assert FindFeatureVector("missing.jpg", store, "lbp") is None


def test_evaluate_open_set_on_synthetic_split():
    """EvaluateOpenSetOnSplit fonksiyonunun sentetik ayrım üzerinde doğru metrikler ürettiğini test eder."""
    featureStore = {
        "gal_1.jpg": {"lbp": np.array([1.0, 0.0, 0.0])},
        "gal_2.jpg": {"lbp": np.array([0.0, 1.0, 0.0])},
        "val_1.jpg": {"lbp": np.array([0.98, 0.02, 0.0])},
        "val_2.jpg": {"lbp": np.array([0.02, 0.98, 0.0])},
        "probe_known_1.jpg": {"lbp": np.array([0.95, 0.05, 0.0])},  # animal_1 ile eşleşmeli
        "probe_known_2.jpg": {"lbp": np.array([0.05, 0.95, 0.0])},  # animal_2 ile eşleşmeli
        "probe_alien_1.jpg": {"lbp": np.array([0.0, 0.0, 1.0])},    # alien_3 (tamamen dik/yabancı)
        "probe_alien_2.jpg": {"lbp": np.array([0.0, 0.0, 0.9])},    # alien_4 (tamamen dik/yabancı)
    }

    syntheticSplit = {
        "gallery": [
            {"animalId": "cow_1", "imagePath": "gal_1.jpg"},
            {"animalId": "cow_2", "imagePath": "gal_2.jpg"},
        ],
        "validation": [
            {"animalId": "cow_1", "imagePath": "val_1.jpg"},
            {"animalId": "cow_2", "imagePath": "val_2.jpg"},
        ],
        "genuineProbes": [
            {"animalId": "cow_1", "imagePath": "probe_known_1.jpg"},
            {"animalId": "cow_2", "imagePath": "probe_known_2.jpg"},
        ],
        "impostorProbes": [
            {"animalId": "alien_3", "imagePath": "probe_alien_1.jpg"},
            {"animalId": "alien_4", "imagePath": "probe_alien_2.jpg"},
        ],
    }

    results = EvaluateOpenSetOnSplit(
        methodName="lbp",
        splitData=syntheticSplit,
        featureStore=featureStore,
        targetFarFirst=0.01,
        targetFarSecond=0.001,
    )

    assert results["openSetAuroc"] == 1.0
    assert results["closedSetRank1"] == 1.0
    assert results["calibratedDIR"] == 1.0
    assert results["calibratedCRR"] == 1.0
    assert "knownScores" in results
    assert "unknownScores" in results
