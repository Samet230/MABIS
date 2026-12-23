"""ZooID (MABIS) - FastAPI Entegrasyon Testleri (Test API FastApi).

Bu modul FastAPI uc noktalarini (/health, /quality) TestClient ile dogrular.
"""

import io
import cv2
from fastapi.testclient import TestClient
import numpy as np
import pytest

from api.main import app

testClientInstance = TestClient(app)


def CreateSharpTestImageBytes() -> bytes:
    """Yuksek varyansli net sentetik goruntu baytlari olusturur."""
    np.random.seed(42)
    sharpMatrix = np.random.randint(70, 180, (300, 300, 3), dtype=np.uint8)
    cv2.rectangle(sharpMatrix, (50, 50), (250, 250), (0, 0, 0), thickness=5)
    cv2.circle(sharpMatrix, (150, 150), 40, (255, 255, 255), thickness=-1)
    cv2.putText(
        sharpMatrix,
        "TEST_PASS",
        (40, 150),
        cv2.FONT_HERSHEY_SIMPLEX,
        1.0,
        (255, 255, 255),
        2,
    )
    encodeSuccess, bufferArray = cv2.imencode(".jpg", sharpMatrix)
    assert encodeSuccess
    return bufferArray.tobytes()


def CreateBlurryTestImageBytes() -> bytes:
    """Tamamen duz ve bulanik (varyansi sifir) goruntu baytlari olusturur."""
    blurryMatrix = np.full((300, 300, 3), 120, dtype=np.uint8)
    encodeSuccess, bufferArray = cv2.imencode(".jpg", blurryMatrix)
    assert encodeSuccess
    return bufferArray.tobytes()


def test_health_check_endpoint():
    """/health uc noktasinin 200 ve dogru JSON semasi dondugunu dogrular."""
    response = testClientInstance.get("/health")
    assert response.status_code == 200

    responseJson = response.json()
    assert responseJson["status"] == "healthy"
    assert responseJson["service"] == "ZooID API"
    assert "version" in responseJson


def test_quality_check_endpoint_stub_call():
    """/quality uc noktasina dosyasiz cagrildiginda basarili stub donduruldugunu dogrular."""
    response = testClientInstance.post("/quality")
    assert response.status_code == 200

    responseJson = response.json()
    assert responseJson["ok"] is True
    assert isinstance(responseJson["reasons"], list)
    assert len(responseJson["reasons"]) == 0


def test_quality_check_endpoint_with_sharp_image():
    """/quality uc noktasina net gorsel yuklendiginde kabul edildigini dogrular."""
    imageBytes = CreateSharpTestImageBytes()
    filesPayload = {
        "file": ("test_sharp.jpg", io.BytesIO(imageBytes), "image/jpeg")
    }

    response = testClientInstance.post("/quality", files=filesPayload)
    assert response.status_code == 200

    responseJson = response.json()
    assert responseJson["ok"] is True
    assert len(responseJson["reasons"]) == 0


def test_quality_check_endpoint_with_blurry_image():
    """/quality uc noktasina bulanik gorsel yuklendiginde reddedildigini dogrular."""
    blurryBytes = CreateBlurryTestImageBytes()
    filesPayload = {
        "file": ("test_blurry.jpg", io.BytesIO(blurryBytes), "image/jpeg")
    }

    response = testClientInstance.post("/quality", files=filesPayload)
    assert response.status_code == 200

    responseJson = response.json()
    assert responseJson["ok"] is False
    assert len(responseJson["reasons"]) > 0


def test_quality_check_endpoint_with_corrupted_file():
    """/quality uc noktasina bozuk dosya gonderildiginde uygun hata mesaji donduruldugunu dogrular."""
    corruptedBytes = b"BU_GECERLI_BIR_RESIM_DEGILDIR"
    filesPayload = {
        "file": ("corrupt.jpg", io.BytesIO(corruptedBytes), "image/jpeg")
    }

    response = testClientInstance.post("/quality", files=filesPayload)
    assert response.status_code == 200

    responseJson = response.json()
    assert responseJson["ok"] is False
    assert any("bozuk" in reason.lower() for reason in responseJson["reasons"])


def test_openapi_schema_generated():
    """OpenAPI JSON dokumantasyonunun basariyla olusturuldugunu dogrular."""
    response = testClientInstance.get("/openapi.json")
    assert response.status_code == 200
    schemaJson = response.json()
    assert "paths" in schemaJson
    assert "/health" in schemaJson["paths"]
    assert "/quality" in schemaJson["paths"]
    assert "/register" in schemaJson["paths"]
    assert "/verify" in schemaJson["paths"]
    assert "/identify" in schemaJson["paths"]


def test_quality_endpoint_rejects_cross_species_dog_in_cattle():
    """FastAPI /quality uc noktasinin buyukbas modunda kopek burnunu reddettigini dogrular."""
    import json
    from pathlib import Path

    splitFile = Path("data/splits/species_classifier_split_seed_42.json")
    if not splitFile.is_file():
        pytest.skip("Tür sınıflandırıcı split dosyası bulunamadı.")

    splitPayload = json.loads(splitFile.read_text(encoding="utf-8"))
    dogPath = Path(splitPayload["test"]["dog"][0]["imagePath"])
    if not dogPath.is_file():
        pytest.skip("Test köpek görüntüsü bulunamadı.")

    dogBytes = dogPath.read_bytes()
    response = testClientInstance.post(
        "/quality",
        data={"species": "cattle"},
        files={"image": ("dog_probe.jpg", io.BytesIO(dogBytes), "image/jpeg")},
    )
    assert response.status_code == 200
    payload = response.json()
    assert payload["ok"] is False
    assert any("köpek" in reason.lower() for reason in payload["reasons"])


def test_quality_endpoint_rejects_inanimate_object_in_stray_mode_neutrally():
    """FastAPI /quality uc noktasinin sokak hayvani modunda cansiz nesneyi buyukbas sanmadan reddettigini dogrular."""
    mugMatrix = np.full((360, 480, 3), 165, dtype=np.uint8)
    cv2.rectangle(mugMatrix, (160, 100), (320, 290), (40, 90, 190), -1)
    cv2.ellipse(mugMatrix, (240, 100), (80, 20), 0, 0, 360, (25, 55, 130), -1)
    rng = np.random.default_rng(31)
    noisyMug = np.clip(
        mugMatrix.astype(np.int16) + rng.integers(-6, 7, size=mugMatrix.shape),
        0,
        255,
    ).astype(np.uint8)
    encodeSuccess, bufferArray = cv2.imencode(".jpg", noisyMug)
    assert encodeSuccess

    for straySpecies in ("dog", "cat"):
        response = testClientInstance.post(
            "/quality",
            data={"species": straySpecies},
            files={"image": ("mug_inanimate.jpg", io.BytesIO(bufferArray.tobytes()), "image/jpeg")},
        )
        assert response.status_code == 200
        payload = response.json()
        assert payload["ok"] is False
        assert len(payload["reasons"]) >= 1
        joinedReasons = " ".join(payload["reasons"]).lower()
        assert "büyükbaş" not in joinedReasons
        assert "sığır" not in joinedReasons
