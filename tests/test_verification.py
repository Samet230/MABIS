import numpy as np
import pytest

from src.database.db_manager import DatabaseManager
from src.matching.matcher import (
    DEFAULT_OPEN_SET_REJECTION_THRESHOLD,
    DEFAULT_VERIFICATION_THRESHOLD,
    UNKNOWN_ANIMAL_LABEL,
    MatchingEngine,
    identify,
    verify,
)


@pytest.fixture
def mockDatabaseManager(tmp_path):
    """Geçici test veritabanı oluşturan fixture."""
    testDbFile = tmp_path / "test_verification.db"
    dbManager = DatabaseManager(databasePath=testDbFile)

    # 1D özellik vektörleri ile iki hayvan kaydet
    vectorA1 = np.array([0.1, 0.2, 0.3, 0.4], dtype=np.float32)
    vectorA2 = np.array([0.11, 0.19, 0.31, 0.39], dtype=np.float32)
    vectorB = np.array([0.9, 0.8, 0.1, 0.2], dtype=np.float32)

    dbManager.RegisterAnimal("cattle_001", "cattle", vectorA1)
    dbManager.RegisterAnimal("cattle_001", "cattle", vectorA2)
    dbManager.RegisterAnimal("cattle_002", "cattle", vectorB)

    yield dbManager


def test_verification_genuine_match(mockDatabaseManager):
    """Aynı hayvana ait sorgunun 1:1 doğrulamada kabul edilmesi doğrulanır."""
    engine = MatchingEngine(databaseManager=mockDatabaseManager)
    queryFeature = np.array([0.105, 0.205, 0.295, 0.395], dtype=np.float32)

    isAccepted, score = engine.Verify(
        featureVector=queryFeature,
        claimedAnimalId="cattle_001",
        speciesName="cattle",
        verificationThreshold=0.80,
    )

    assert isAccepted is True
    assert score > 0.80


def test_verification_impostor_rejection(mockDatabaseManager):
    """Farklı bir hayvana ait sorgunun 1:1 doğrulamada reddedilmesi doğrulanır."""
    engine = MatchingEngine(databaseManager=mockDatabaseManager)
    queryFeature = np.array([0.9, 0.8, 0.1, 0.2], dtype=np.float32)  # cattle_002 özelliği

    isAccepted, score = engine.Verify(
        featureVector=queryFeature,
        claimedAnimalId="cattle_001",  # cattle_001 olduğunu iddia ediyor
        speciesName="cattle",
        verificationThreshold=0.80,
    )

    assert isAccepted is False
    assert score < 0.80


def test_verification_nonexistent_animal(mockDatabaseManager):
    """Veritabanında olmayan bir kimlik iddia edildiğinde False dönmesi doğrulanır."""
    engine = MatchingEngine(databaseManager=mockDatabaseManager)
    queryFeature = np.array([0.1, 0.2, 0.3, 0.4], dtype=np.float32)

    isAccepted, score = engine.Verify(
        featureVector=queryFeature,
        claimedAnimalId="cattle_999",
        speciesName="cattle",
    )

    assert isAccepted is False
    assert score == 0.0


def test_open_set_rejection(mockDatabaseManager):
    """Veritabanındaki hiçbir adaya benzemeyen bir sorgunun 'unknown' olarak reddedilmesi doğrulanır."""
    engine = MatchingEngine(databaseManager=mockDatabaseManager)
    # Tamamen alakasız ve aşırı uç bir vektör
    outlierFeature = np.array([100.0, 50.0, 20.0, 80.0], dtype=np.float32)

    results = engine.Identify(
        featureVector=outlierFeature,
        speciesName="cattle",
        topK=1,
        minConfidenceThreshold=0.50,
    )

    assert len(results) == 1
    assert results[0][0] == UNKNOWN_ANIMAL_LABEL
    assert results[0][1] < 0.50


def test_verification_multi_shot_template_matching(mockDatabaseManager):
    """Çoklu kareyle kaydedilmiş bir bireyin herhangi bir karesiyle eşleştiğinde doğrulamanın kabul edildiği test edilir."""
    engine = MatchingEngine(databaseManager=mockDatabaseManager)

    # 3 kareli yeni bir hayvan kaydet
    shot1 = np.array([0.2, 0.4, 0.6, 0.8], dtype=np.float32)
    shot2 = np.array([0.25, 0.45, 0.65, 0.85], dtype=np.float32)
    shot3 = np.array([0.3, 0.5, 0.7, 0.9], dtype=np.float32)

    mockDatabaseManager.RegisterAnimal("multi_cow_01", "cattle", shot1)
    mockDatabaseManager.RegisterAnimal("multi_cow_01", "cattle", shot2)
    mockDatabaseManager.RegisterAnimal("multi_cow_01", "cattle", shot3)

    # Özellikle shot3'e çok yakın bir sorgu
    queryLikeShot3 = np.array([0.302, 0.498, 0.701, 0.899], dtype=np.float32)

    isAccepted, score = engine.Verify(
        featureVector=queryLikeShot3,
        claimedAnimalId="multi_cow_01",
        speciesName="cattle",
        verificationThreshold=0.85,
    )

    assert isAccepted is True
    assert score > 0.85


def test_api_fastapi_verify_endpoint():
    """FastAPI POST /verify uç noktasının doğrulama yanıt sözleşmesini test eder."""
    import cv2
    from fastapi.testclient import TestClient
    from api.main import app

    client = TestClient(app)

    # Sentetik bir görsel hazırla
    syntheticImage = np.full((320, 320, 3), 120, dtype=np.uint8)
    for coord in range(40, 280, 20):
        cv2.circle(syntheticImage, (coord, coord), 15, (255, 255, 255), -1)

    encodeSuccess, bufferArray = cv2.imencode(".jpg", syntheticImage)
    assert encodeSuccess is True

    # Veritabanında olmayan bir ID ile doğrulama isteği gönder
    response = client.post(
        "/verify",
        data={"animal_id": "nonexistent_cow_9999", "species": "cattle"},
        files={"image": ("test_verify.jpg", bufferArray.tobytes(), "image/jpeg")},
    )

    assert response.status_code == 200
    responseData = response.json()
    assert "same" in responseData
    assert "score" in responseData
    assert responseData["same"] is False
    assert responseData["score"] == 0.0
    assert responseData["animalId"] == "nonexistent_cow_9999"
    assert responseData["species"] == "cattle"
