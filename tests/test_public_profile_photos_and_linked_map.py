"""ZooID (MABIS) - Sayısal ID, 3 Pasaport Fotoğrafı, Public Profile ve Bağlı Hayvan Harita Testleri."""

import io
from pathlib import Path
import sqlite3
import cv2
from fastapi.testclient import TestClient
import numpy as np
import pytest

from api.main import app
from src.database.db_manager import DatabaseManager
from src.utils import animal_media
from src.utils.security import CreateAccessToken

client = TestClient(app)


def _CreateSyntheticJpegBytes(seedValue: int = 42, width: int = 320, height: int = 240) -> bytes:
    """Küçük sentetik JPEG görüntü baytları üretir."""
    rng = np.random.default_rng(seedValue)
    imageArray = rng.integers(0, 255, size=(height, width, 3), dtype=np.uint8)
    ok, encodedBuffer = cv2.imencode(".jpg", imageArray, [cv2.IMWRITE_JPEG_QUALITY, 90])
    assert ok
    return encodedBuffer.tobytes()


def test_ensure_numeric_user_ids_migration(tmp_path: Path):
    """Sayısal olmayan eski user ID'leri tüm ilişkili tablolarda 8 haneli sayısal ID'lere dönüştürür."""
    dbPath = tmp_path / "migration_test.db"
    db = DatabaseManager(databasePath=dbPath)
    conn = db.GetConnection()
    try:
        conn.execute(
            "INSERT INTO users (id, email, password_hash, full_name, role, barn_name, is_manager_applicant) VALUES (?, ?, ?, ?, ?, ?, ?);",
            ("usr_legacy_abc", "legacy@test.local", "hash", "Legacy User", "user", "", 0),
        )
        conn.execute(
            "INSERT INTO user_profiles (user_id, full_name, email, phone_number, location, bio) VALUES (?, ?, ?, ?, ?, ?);",
            ("usr_legacy_abc", "Legacy User", "legacy@test.local", "05001112233", "Elazığ", ""),
        )
        conn.execute(
            "INSERT INTO animal_records (animal_id, species, feature_bytes, feature_shape, feature_dtype, metadata_json) VALUES (?, ?, ?, ?, ?, ?);",
            ("TEST-MIG-1", "dog", b"\x01\x02", "2", "uint8", '{"ownerUserId": "usr_legacy_abc", "facilityId": "FAC-usr_legacy_abc"}'),
        )
        conn.execute(
            "INSERT INTO map_focus_points (id, title, point_type, latitude, longitude, animal_count, species, province, district, neighborhood, status, details, created_by_user_id, target_facility_id, target_facility_ids_json) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);",
            ("pnt_mig_1", "Kayıp", "report", 38.68, 39.19, 1, "dog", "Elazığ", "Merkez", "Çaydaçıra", "active", "test", "usr_legacy_abc", "FAC-usr_legacy_abc", '["FAC-usr_legacy_abc"]'),
        )
        conn.commit()
    finally:
        conn.close()

    mapping = db.EnsureNumericUserIds()
    assert "usr_legacy_abc" in mapping
    newId = mapping["usr_legacy_abc"]
    assert newId.isdigit() and len(newId) == 8

    # İkinci çağrı idempotent olmalı
    assert db.EnsureNumericUserIds() == {}

    conn = sqlite3.connect(str(dbPath))
    try:
        assert conn.execute("SELECT id FROM users WHERE email = 'legacy@test.local';").fetchone()[0] == newId
        assert conn.execute("SELECT user_id FROM user_profiles WHERE email = 'legacy@test.local';").fetchone()[0] == newId
        assert conn.execute("SELECT created_by_user_id FROM map_focus_points WHERE id = 'pnt_mig_1';").fetchone()[0] == newId
        assert conn.execute("SELECT target_facility_id FROM map_focus_points WHERE id = 'pnt_mig_1';").fetchone()[0] == f"FAC-{newId}"
        assert f"FAC-{newId}" in conn.execute("SELECT target_facility_ids_json FROM map_focus_points WHERE id = 'pnt_mig_1';").fetchone()[0]
        metaJson = conn.execute("SELECT metadata_json FROM animal_records WHERE animal_id = 'TEST-MIG-1';").fetchone()[0]
        assert newId in metaJson
        assert f"FAC-{newId}" in metaJson
    finally:
        conn.close()


def test_animal_photo_storage_and_path_traversal_guard(tmp_path: Path, monkeypatch: pytest.MonkeyPatch):
    """Hayvan pasaport fotoğraflarının 3 adet kaydedilip path-traversal saldırılarının engellendiğini doğrular."""
    monkeypatch.setattr(animal_media, "ANIMAL_PHOTOS_ROOT_DIR", tmp_path / "animals")
    decodedPhotos = [
        animal_media.DecodeAndResizeAnimalPhoto(_CreateSyntheticJpegBytes(seedValue=10 + idx))
        for idx in range(3)
    ]
    savedUrls = animal_media.SaveAnimalPassportPhotos("TR-TEST-001", decodedPhotos, overwriteExisting=True)
    assert len(savedUrls) == 3
    assert savedUrls[0].endswith("/animals/TR-TEST-001/photos/photo_0.jpg")

    okResponse = client.get(savedUrls[0])
    assert okResponse.status_code == 200
    assert okResponse.headers["content-type"].startswith("image/jpeg")

    traversalResponse = client.get("/animals/TR-TEST-001/photos/..%2F..%2Fsecret.jpg")
    assert traversalResponse.status_code in (400, 404)

    badNameResponse = client.get("/animals/TR-TEST-001/photos/photo_9.jpg")
    assert badNameResponse.status_code == 404


def test_public_profile_and_map_linked_animal_flow():
    """Gerçek kayıtlı hayvanın public-profile ucunun 3 fotoğraf + iletişim dönmesini ve harita bildirimine bağlanmasını doğrular."""
    profileResp = client.get("/animals/TR-23-HB-SGR-001/public-profile")
    assert profileResp.status_code == 200
    profileData = profileResp.json()
    assert profileData["success"] is True
    assert profileData["animalId"] == "TR-23-HB-SGR-001"
    assert len(profileData["photoUrls"]) == 3
    assert profileData["contactPhone"] != ""

    photoResp = client.get(profileData["photoUrls"][0])
    assert photoResp.status_code == 200

    # Harita bildirimi ile hayvan paylaşma testi (daha sonra DB'den temizlenir)
    token = CreateAccessToken(userId="77764226", email="ayse.demir@mabis.local", role="user")
    headers = {"Authorization": f"Bearer {token}"}
    addResp = client.post(
        "/map/focus-points",
        json={
            "title": "Kayıp Hayvan Test Bildirimi",
            "pointType": "report",
            "latitude": 38.681,
            "longitude": 39.198,
            "animalCount": 1,
            "species": "cattle",
            "province": "Elazığ",
            "district": "Elazığ Merkez",
            "neighborhood": "Üniversite",
            "details": "Test amaçlı bağlı hayvan bildirimi",
            "visibility": "public",
            "durationHours": 24,
            "tags": ["kayip"],
            "linkedAnimalId": "TR-23-HB-SGR-001",
        },
        headers=headers,
    )
    assert addResp.status_code == 201
    createdPointId = addResp.json()["pointId"]

    try:
        listResp = client.get("/map/focus-points?includeExpired=true")
        assert listResp.status_code == 200
        matchedPoint = next(
            (item for item in listResp.json()["points"] if item["id"] == createdPointId),
            None,
        )
        assert matchedPoint is not None
        assert matchedPoint["linkedAnimalId"] == "TR-23-HB-SGR-001"
        snapshot = matchedPoint["linkedAnimalSnapshot"]
        assert snapshot is not None
        assert len(snapshot["photoUrls"]) == 3
        assert snapshot["contactPhone"] != ""
    finally:
        db = DatabaseManager()
        conn = db.GetConnection()
        conn.execute("DELETE FROM map_focus_points WHERE id = ?;", (createdPointId,))
        conn.commit()
        conn.close()
