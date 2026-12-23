"""ZooID (MABIS) - Açık-Küme Ret ve EER Birim Testleri (Test Open Set).

FR-08 ve AGENTS.md gereksinimlerine göre:
- MatchingEngine açık-küme ret mantığı (Identify with minConfidenceThreshold)
- BiometricEvaluator ROC, DET ve OpenSet metrik hesaplamaları
- ResultVisualizer ROC, DET ve Skor Dağılımı grafik çizimleri
- FastAPI POST /identify uç noktası sözleşmesi ({"match": str|null, "score": float, "known": bool})
test edilir.
"""

from pathlib import Path
import tempfile
import cv2
from fastapi.testclient import TestClient
import numpy as np
import pytest

from api.main import app
from src.database.db_manager import DatabaseManager
from src.evaluation.evaluator import BiometricEvaluator, evaluate_open_set
from src.evaluation.visualizer import ResultVisualizer
from src.matching.matcher import UNKNOWN_ANIMAL_LABEL, MatchingEngine


@pytest.fixture
def mockOpenSetDatabase(tmp_path):
    """Geçici test veritabanı oluşturan fixture."""
    testDbFile = tmp_path / "test_open_set.db"
    dbManager = DatabaseManager(databasePath=testDbFile)

    # İki bilinen hayvan kaydet (1D histogram öznitelikleri)
    vectorCow1 = np.array([0.6, 0.2, 0.1, 0.1], dtype=np.float32)
    vectorCow2 = np.array([0.1, 0.7, 0.1, 0.1], dtype=np.float32)

    dbManager.RegisterAnimal("cow_known_01", "cattle", vectorCow1)
    dbManager.RegisterAnimal("cow_known_02", "cattle", vectorCow2)

    yield dbManager


def test_matching_engine_open_set_accept_known(mockOpenSetDatabase):
    """Bilinen ve eşik üstündeki hayvanın doğru ID ile kabul edildiği doğrulanır."""
    engine = MatchingEngine(databaseManager=mockOpenSetDatabase)
    queryFeature = np.array([0.59, 0.21, 0.10, 0.10], dtype=np.float32)

    matches = engine.Identify(
        featureVector=queryFeature,
        speciesName="cattle",
        topK=1,
        minConfidenceThreshold=0.50,
    )

    assert len(matches) == 1
    matchedId, confidenceScore = matches[0]
    assert matchedId == "cow_known_01"
    assert confidenceScore >= 0.50


def test_matching_engine_open_set_reject_unknown(mockOpenSetDatabase):
    """Eşik altında kalan yabancı hayvan sorgusunun 'unknown' olarak reddedildiği doğrulanır."""
    engine = MatchingEngine(databaseManager=mockOpenSetDatabase)
    # Galerideki hiçbir bireye benzemeyen yabancı öznitelik
    alienFeature = np.array([0.05, 0.05, 0.05, 0.85], dtype=np.float32)

    matches = engine.Identify(
        featureVector=alienFeature,
        speciesName="cattle",
        topK=1,
        minConfidenceThreshold=0.90,  # Yüksek güvenlik eşiği
    )

    assert len(matches) == 1
    matchedId, confidenceScore = matches[0]
    assert matchedId == UNKNOWN_ANIMAL_LABEL
    assert confidenceScore < 0.90


def test_matching_engine_open_set_empty_db(tmp_path):
    """Boş veritabanında minConfidenceThreshold verildiğinde unknown dönmesi doğrulanır."""
    emptyDb = DatabaseManager(databasePath=tmp_path / "empty.db")
    engine = MatchingEngine(databaseManager=emptyDb)
    queryFeature = np.array([0.1, 0.2, 0.3, 0.4], dtype=np.float32)

    matches = engine.Identify(
        featureVector=queryFeature,
        speciesName="cattle",
        topK=1,
        minConfidenceThreshold=0.40,
    )

    assert len(matches) == 1
    assert matches[0][0] == UNKNOWN_ANIMAL_LABEL
    assert matches[0][1] == 0.0


def test_evaluator_roc_and_det_curves():
    """BiometricEvaluator ROC ve DET eğri hesaplama fonksiyonları test edilir."""
    evaluator = BiometricEvaluator()
    genuineScores = [0.85, 0.90, 0.92, 0.95, 0.99]
    impostorScores = [0.05, 0.10, 0.15, 0.20, 0.25]

    rocResult = evaluator.CalculateROCCurve(genuineScores, impostorScores)
    assert "farList" in rocResult
    assert "tarList" in rocResult
    assert "thresholds" in rocResult
    assert "auroc" in rocResult
    assert rocResult["auroc"] == 1.0  # Mükemmel ayrışım

    detResult = evaluator.CalculateDETCurve(genuineScores, impostorScores)
    assert "farList" in detResult
    assert "frrList" in detResult
    assert "thresholds" in detResult


def test_evaluator_open_set_metrics():
    """BiometricEvaluator açık-küme (EvaluateOpenSet) metrik hesaplaması doğrulanır."""
    evaluator = BiometricEvaluator()

    # Bilinen sorgular: [(trueId, predId, score)]
    knownQueries = [
        ("animal_A", "animal_A", 0.95),  # Doğru ve yüksek
        ("animal_B", "animal_B", 0.88),  # Doğru ve yüksek
        ("animal_C", "animal_C", 0.92),  # Doğru ve yüksek
        ("animal_D", "animal_A", 0.40),  # Yanlış ve düşük
    ]

    # Bilinmeyen sorgular: [(trueId, predId, score)]
    unknownQueries = [
        ("alien_X", "animal_A", 0.15),  # Düşük skor (doğru ret olmalı)
        ("alien_Y", "animal_B", 0.20),  # Düşük skor (doğru ret olmalı)
        ("alien_Z", "animal_C", 0.10),  # Düşük skor (doğru ret olmalı)
    ]

    openSetReport = evaluator.EvaluateOpenSet(
        knownQueryResults=knownQueries,
        unknownQueryResults=unknownQueries,
        decisionThreshold=0.50,
        targetFAR=0.01,
    )

    assert openSetReport["totalKnownQueries"] == 4
    assert openSetReport["totalUnknownQueries"] == 3
    assert openSetReport["appliedThreshold"] == 0.50
    # 3 bilinen doğru tanındı (0.95, 0.88, 0.92 >= 0.50) -> DIR = 3/4 = 0.75
    assert openSetReport["correctIdentificationRate"] == 0.75
    # Tüm bilinmeyenlerin skoru < 0.50 -> FAR = 0, CRR = 1.0
    assert openSetReport["falseAcceptanceRate"] == 0.0
    assert openSetReport["correctRejectionRate"] == 1.0
    assert openSetReport["openSetAuroc"] == 1.0


def test_evaluate_open_set_contract_function():
    """evaluate_open_set modül sözleşme fonksiyonu test edilir."""
    knownQueries = [("cow_1", "cow_1", 0.80)]
    unknownQueries = [("alien_1", "cow_1", 0.10)]

    report = evaluate_open_set(
        known_queries=knownQueries,
        unknown_queries=unknownQueries,
        threshold=0.50,
    )

    assert "correctIdentificationRate" in report
    assert "falseAcceptanceRate" in report
    assert "correctRejectionRate" in report
    assert "openSetAuroc" in report


def test_visualizer_open_set_plots(tmp_path):
    """ResultVisualizer ROC, DET ve Skor Dağılım çizimlerinin geçerli dosya ürettiği test edilir."""
    visualizer = ResultVisualizer(figuresDirectory=tmp_path)
    genuineScores = [0.70, 0.80, 0.85, 0.90]
    impostorScores = [0.10, 0.20, 0.25, 0.30]

    evaluator = BiometricEvaluator()
    rocData = evaluator.CalculateROCCurve(genuineScores, impostorScores)
    detData = evaluator.CalculateDETCurve(genuineScores, impostorScores)

    rocPath = visualizer.PlotROCCurve(
        farList=rocData["farList"],
        tarList=rocData["tarList"],
        aurocValue=rocData["auroc"],
        eerPoint=(0.0, 1.0),
        outputFileName="test_roc.png",
    )
    assert rocPath.is_file()
    assert rocPath.stat().st_size > 0

    detPath = visualizer.PlotDETCurve(
        farList=detData["farList"],
        frrList=detData["frrList"],
        eerPoint=(0.05, 0.05),
        outputFileName="test_det.png",
    )
    assert detPath.is_file()
    assert detPath.stat().st_size > 0

    distPath = visualizer.PlotScoreDistributions(
        genuineScores=genuineScores,
        impostorScores=impostorScores,
        decisionThreshold=0.50,
        outputFileName="test_dist.png",
    )
    assert distPath.is_file()
    assert distPath.stat().st_size > 0


def test_fastapi_identify_endpoint_contract():
    """FastAPI POST /identify uç noktasının AGENTS.md sözleşmesine uygunluğu test edilir."""
    client = TestClient(app)

    # Sentetik net görsel
    syntheticImage = np.full((320, 320, 3), 130, dtype=np.uint8)
    for pointCoord in range(50, 270, 30):
        cv2.circle(syntheticImage, (pointCoord, pointCoord), 12, (255, 255, 255), -1)

    encodeSuccess, bufferArray = cv2.imencode(".jpg", syntheticImage)
    assert encodeSuccess is True
    imageBytes = bufferArray.tobytes()

    # 1. Bilinmeyen/kayıtsız hayvan sorgusu (yüksek eşik vererek ret sağla)
    response = client.post(
        "/identify",
        data={"species": "cattle", "threshold": 0.99},
        files={"image": ("query.jpg", imageBytes, "image/jpeg")},
    )

    assert response.status_code == 200
    responseData = response.json()

    # AGENTS.md sözleşme alanları
    assert "match" in responseData
    assert "score" in responseData
    assert "known" in responseData
    assert responseData["match"] is None
    assert responseData["known"] is False
    assert isinstance(responseData["score"], float)

    # 2. Geçersiz tür denetimi
    invalidResponse = client.post(
        "/identify",
        data={"species": "dinosaur"},
        files={"image": ("query.jpg", imageBytes, "image/jpeg")},
    )
    assert invalidResponse.status_code == 400
    assert "Geçersiz tür" in invalidResponse.json()["detail"]
