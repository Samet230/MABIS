"""ZooID (MABIS) - Bireysel Raporlar, Hayvan Takip, Bildirimler ve Sayısal User ID Testleri."""

import numpy as np
from fastapi.testclient import TestClient
import pytest

from api.main import app
from api.routers import auth as authRouter
from api.routers import individual as individualRouter
from api.routers import records as recordsRouter
from src.database.db_manager import DatabaseManager
from src.utils.security import CreateAccessToken


@pytest.fixture
def isolatedClient(tmp_path, monkeypatch: pytest.MonkeyPatch):
    """İzole SQLite veritabanı üzerinde çalışan FastAPI TestClient sağlar."""
    testDb = DatabaseManager(databasePath=tmp_path / "isolated_mabis.db")
    monkeypatch.setattr(authRouter, "databaseManagerInstance", testDb)
    monkeypatch.setattr(individualRouter, "databaseManagerInstance", testDb)
    monkeypatch.setattr(recordsRouter, "dbManagerInstance", testDb)
    return TestClient(app), testDb


def test_registered_user_receives_numeric_only_id(isolatedClient):
    """Yeni kayıt olan kullanıcıların yalnızca sayılardan oluşan 8 haneli kimlik aldığını doğrular."""
    client, _ = isolatedClient
    registerPayload = {
        "email": "sayisal.kullanici@zooid.local",
        "password": "Password123!",
        "fullName": "Sayisal Test Kullanicisi",
        "role": "user",
        "barnName": "",
        "isManagerApplicant": False,
    }
    response = client.post("/auth/register", json=registerPayload)
    assert response.status_code == 200
    body = response.json()
    assert body["success"] is True
    generatedUserId = body["userId"]
    assert generatedUserId.isdigit()
    assert len(generatedUserId) == 8


def test_follow_animal_update_triggers_profile_notification(isolatedClient):
    """Takip edilen hayvandaki sağlık değişiminin profil bildirimi ürettiğini doğrular."""
    client, testDb = isolatedClient
    dummyVector = np.ones((128,), dtype=np.float32)

    testDb.RegisterAnimal(
        animalId="TR-34-8899",
        speciesName="cattle",
        featureVector=dummyVector,
        metadataDict={
            "name": "Sarıkız",
            "breed": "Holstein",
            "healthStatus": "healthy",
            "province": "İstanbul",
            "district": "Kadıköy",
            "latitude": 40.991,
            "longitude": 29.027,
        },
    )

    followerHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='55112233', email='takipci@zooid.local', role='user')}"
    }
    corpHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='66447788', email='vet@zooid.local', role='veterinarian')}"
    }

    followResp = client.post(
        "/animals/TR-34-8899/follow",
        json={"species": "cattle", "animalName": "Sarıkız"},
        headers=followerHeaders,
    )
    assert followResp.status_code == 200
    assert followResp.json()["isFollowing"] is True

    followedListResp = client.get("/users/me/followed-animals", headers=followerHeaders)
    assert followedListResp.status_code == 200
    assert followedListResp.json()["totalCount"] == 1

    # Veteriner hayvan durumunu günceller
    updateResp = client.put(
        "/animals/TR-34-8899",
        json={
            "species": "cattle",
            "metadataUpdates": {"healthStatus": "sick", "notes": "Ateş kontrolü altında"},
        },
        headers=corpHeaders,
    )
    assert updateResp.status_code == 200

    notifResp = client.get("/users/me/notifications", headers=followerHeaders)
    assert notifResp.status_code == 200
    notifData = notifResp.json()
    assert notifData["unreadCount"] == 1
    assert len(notifData["notifications"]) == 1
    assert notifData["notifications"][0]["relatedAnimalId"] == "TR-34-8899"
    assert "sick" in notifData["notifications"][0]["message"]

    notifId = notifData["notifications"][0]["notificationId"]
    readResp = client.post(f"/users/me/notifications/{notifId}/read", headers=followerHeaders)
    assert readResp.status_code == 200
    afterRead = client.get("/users/me/notifications", headers=followerHeaders).json()
    assert afterRead["unreadCount"] == 0

    unfollowResp = client.delete("/animals/TR-34-8899/follow", headers=followerHeaders)
    assert unfollowResp.status_code == 200
    assert client.get("/users/me/followed-animals", headers=followerHeaders).json()["totalCount"] == 0


def test_nearby_registered_animals_within_5km(isolatedClient):
    """5 km yarıçapındaki kayıtlı hayvanların doğru mesafe ile döndüğünü doğrular."""
    client, testDb = isolatedClient
    dummyVector = np.ones((128,), dtype=np.float32)

    testDb.RegisterAnimal(
        animalId="SK-KDK-01",
        speciesName="dog",
        featureVector=dummyVector,
        metadataDict={
            "name": "Karabaş",
            "breed": "Melez",
            "healthStatus": "healthy",
            "province": "İstanbul",
            "district": "Kadıköy",
            "latitude": 40.992,
            "longitude": 29.028,
        },
    )
    testDb.RegisterAnimal(
        animalId="TR-ANK-99",
        speciesName="cattle",
        featureVector=dummyVector,
        metadataDict={
            "name": "Uzak İnek",
            "healthStatus": "healthy",
            "province": "Ankara",
            "district": "Çankaya",
            "latitude": 39.919,
            "longitude": 32.854,
        },
    )

    resp = client.get("/animals/nearby?latitude=40.991&longitude=29.027&radiusKm=5.0")
    assert resp.status_code == 200
    data = resp.json()
    assert data["totalCount"] == 1
    assert data["animals"][0]["animalId"] == "SK-KDK-01"
    assert data["animals"][0]["distanceKm"] < 5.0


def test_bulk_follow_and_unfollow_animals(isolatedClient):
    """POST /animals/follow/bulk uç noktasının yetki, tekilleştirme, toplu takip ve bırakma akışını doğrular."""
    client, testDb = isolatedClient
    dummyVector = np.ones((128,), dtype=np.float32)

    for animalId, speciesName, nameText in (
        ("TR-BULK-01", "cattle", "Sarıkız"),
        ("TR-BULK-02", "cattle", "Karakaş"),
        ("DOG-BULK-03", "dog", "Dost"),
    ):
        testDb.RegisterAnimal(
            animalId=animalId,
            speciesName=speciesName,
            featureVector=dummyVector,
            metadataDict={"name": nameText, "healthStatus": "healthy"},
        )

    unauthResp = client.post(
        "/animals/follow/bulk",
        json={"items": [{"animalId": "TR-BULK-01", "species": "cattle"}], "action": "follow"},
    )
    assert unauthResp.status_code == 401

    userHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='99887766', email='bulk@zooid.local', role='user')}"
    }

    badActionResp = client.post(
        "/animals/follow/bulk",
        json={"items": [{"animalId": "TR-BULK-01", "species": "cattle"}], "action": "invalid"},
        headers=userHeaders,
    )
    assert badActionResp.status_code == 400

    emptyItemsResp = client.post(
        "/animals/follow/bulk",
        json={"items": [], "action": "follow"},
        headers=userHeaders,
    )
    assert emptyItemsResp.status_code == 400

    followResp = client.post(
        "/animals/follow/bulk",
        json={
            "action": "follow",
            "items": [
                {"animalId": "TR-BULK-01", "species": "cattle", "animalName": "Sarıkız"},
                {"animalId": "tr-bulk-01", "species": "cattle", "animalName": "Sarıkız"},
                {"animalId": "TR-BULK-02", "species": "cattle", "animalName": "Karakaş"},
                {"animalId": "DOG-BULK-03", "species": "dog", "animalName": "Dost"},
            ],
        },
        headers=userHeaders,
    )
    assert followResp.status_code == 200
    followBody = followResp.json()
    assert followBody["success"] is True
    assert followBody["processedCount"] == 3
    assert client.get("/users/me/followed-animals", headers=userHeaders).json()["totalCount"] == 3

    unfollowResp = client.post(
        "/animals/follow/bulk",
        json={
            "action": "unfollow",
            "items": [
                {"animalId": "TR-BULK-01", "species": "cattle"},
                {"animalId": "TR-BULK-02", "species": "cattle"},
            ],
        },
        headers=userHeaders,
    )
    assert unfollowResp.status_code == 200
    assert unfollowResp.json()["processedCount"] == 2
    remaining = client.get("/users/me/followed-animals", headers=userHeaders).json()
    assert remaining["totalCount"] == 1
    assert remaining["animals"][0]["animalId"] == "DOG-BULK-03"
