"""ZooID (MABIS) - Harita ve Canlı Coğrafi Konum Uç Noktaları Birim Testleri."""

from fastapi.testclient import TestClient
import pytest

from api.main import app


@pytest.fixture
def apiClient() -> TestClient:
    """FastAPI test istemcisi sağlar."""
    return TestClient(app)


def test_get_map_focus_points_success(apiClient: TestClient):
    """Harita odak noktaları listesinin başarıyla döndüğünü doğrular."""
    response = apiClient.get("/map/focus-points")
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert isinstance(data["points"], list)
    assert data["totalCount"] >= 10


def test_get_map_focus_points_filtered(apiClient: TestClient):
    """Tür ve il filtreleme parametrelerinin çalıştığını doğrular."""
    response = apiClient.get("/map/focus-points?species=cattle&province=Bursa")
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    for pnt in data["points"]:
        assert pnt["species"] in ["cattle", "all"]
        assert pnt["province"].lower() == "bursa"


def test_reverse_geocode_kadikoy(apiClient: TestClient):
    """Kadıköy koordinatının doğru il ve ilçeye çözümlendiğini doğrular."""
    response = apiClient.get("/map/reverse-geocode?latitude=40.991&longitude=29.027")
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["province"] == "İstanbul"
    assert data["district"] == "Kadıköy"
    assert data["distanceKm"] < 2.0


def test_reverse_geocode_cankaya(apiClient: TestClient):
    """Ankara Çankaya koordinatının doğru il ve ilçeye çözümlendiğini doğrular."""
    response = apiClient.get("/map/reverse-geocode?latitude=39.919&longitude=32.854")
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["province"] == "Ankara"
    assert data["district"] == "Çankaya"


def test_add_map_point_success(apiClient: TestClient):
    """Yeni harita odak noktası ekleme akışını doğrular (Bearer token zorunlu)."""
    from src.utils.security import CreateAccessToken
    newPointPayload = {
        "title": "Göztepe Parkı Besleme Noktası",
        "pointType": "feeding_point",
        "latitude": 40.978,
        "longitude": 29.062,
        "animalCount": 14,
        "species": "cat",
        "province": "İstanbul",
        "district": "Kadıköy",
        "neighborhood": "Göztepe",
        "details": "Gönüllüler tarafından desteklenen mama ve su odağı.",
    }
    unauthResponse = apiClient.post("/map/focus-points", json=newPointPayload)
    assert unauthResponse.status_code == 401

    authHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='usr_map_01', email='map@zooid.local', role='user')}"
    }
    response = apiClient.post("/map/focus-points", json=newPointPayload, headers=authHeaders)
    assert response.status_code == 201
    data = response.json()
    assert data["success"] is True
    assert "pointId" in data
    assert data["pointId"].startswith("pnt_dyn_")


def test_nearby_institutions_municipality_priority(apiClient: TestClient, monkeypatch: pytest.MonkeyPatch):
    """Belediye ve bakımevlerinin daha uzak olsalar bile veteriner/çiftlikten önce önerildiğini doğrular."""
    from api.routers import map as mapRouter

    sampleInstitutions = [
        {
            "institutionId": "FAC-FARM-NEAR",
            "name": "Çok Yakın Süt Çiftliği",
            "institutionType": "farm",
            "province": "İstanbul",
            "district": "Kadıköy",
            "latitude": 40.9912,
            "longitude": 29.0272,
            "phone": "02160000001",
            "email": "farm@zooid.local",
        },
        {
            "institutionId": "FAC-VET-MID",
            "name": "Moda Veteriner Kliniği",
            "institutionType": "vet_clinic",
            "province": "İstanbul",
            "district": "Kadıköy",
            "latitude": 40.9850,
            "longitude": 29.0350,
            "phone": "02160000002",
            "email": "vet@zooid.local",
        },
        {
            "institutionId": "FAC-MUNI-FAR",
            "name": "Kadıköy Belediyesi Veteriner İşleri",
            "institutionType": "municipality",
            "province": "İstanbul",
            "district": "Kadıköy",
            "latitude": 41.0200,
            "longitude": 29.0800,
            "phone": "02160000003",
            "email": "muni@kadikoy.bel.tr",
        },
    ]
    monkeypatch.setattr(
        mapRouter.databaseManagerInstance,
        "GetRegisteredInstitutions",
        lambda onlyMapVisible=True: sampleInstitutions,
    )

    response = apiClient.get("/map/nearby-institutions?latitude=40.991&longitude=29.027")
    assert response.status_code == 200
    payload = response.json()
    assert payload["success"] is True
    assert payload["totalCount"] == 3
    rankedIds = [institutionItem["institutionId"] for institutionItem in payload["institutions"]]
    assert rankedIds == ["FAC-MUNI-FAR", "FAC-VET-MID", "FAC-FARM-NEAR"]
    assert payload["institutions"][0]["priorityRank"] == 1
    assert payload["institutions"][1]["priorityRank"] == 2
    assert payload["institutions"][2]["priorityRank"] == 3


def test_private_institution_point_visibility_and_multi_filter(
    apiClient: TestClient,
    monkeypatch: pytest.MonkeyPatch,
):
    """Özel kurumsal bildirilerin yalnızca gönderici, hedef kurum ve admine göründüğünü doğrular."""
    from api.routers import map as mapRouter
    from src.utils.security import CreateAccessToken

    monkeypatch.setattr(
        mapRouter.databaseManagerInstance,
        "GetRegisteredInstitutions",
        lambda onlyMapVisible=True: [
            {
                "institutionId": "FAC-MUNI-KDK",
                "name": "Kadıköy Belediyesi Bakımevi",
                "institutionType": "municipality",
                "province": "İstanbul",
                "district": "Kadıköy",
                "email": "target@kadikoy.bel.tr",
            }
        ],
    )

    senderHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='usr_sender_01', email='sender@zooid.local', role='user')}"
    }
    otherHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='usr_other_02', email='other@zooid.local', role='user')}"
    }
    targetCorpHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='usr_muni_03', email='target@kadikoy.bel.tr', role='municipality')}"
    }
    adminHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='usr_admin_01', email='admin@zooid.local', role='admin')}"
    }

    missingTargetPayload = {
        "title": "Özel Yaralı Köpek İhbarı",
        "pointType": "report",
        "latitude": 40.991,
        "longitude": 29.027,
        "animalCount": 1,
        "species": "dog",
        "province": "İstanbul",
        "district": "Kadıköy",
        "neighborhood": "Moda",
        "details": "Hedef kurum olmadan gönderilememeli.",
        "visibility": "private_institution",
    }
    badResponse = apiClient.post("/map/focus-points", json=missingTargetPayload, headers=senderHeaders)
    assert badResponse.status_code == 400

    privatePayload = {
        **missingTargetPayload,
        "targetFacilityId": "FAC-MUNI-KDK",
        "targetInstitutionName": "Kadıköy Belediyesi Bakımevi",
        "details": "Sadece belediye ve gönderici tarafından görülmeli.",
    }
    createResponse = apiClient.post("/map/focus-points", json=privatePayload, headers=senderHeaders)
    assert createResponse.status_code == 201
    createdPointId = createResponse.json()["pointId"]

    guestPoints = apiClient.get("/map/focus-points").json()["points"]
    assert all(pointItem["id"] != createdPointId for pointItem in guestPoints)

    otherUserPoints = apiClient.get("/map/focus-points", headers=otherHeaders).json()["points"]
    assert all(pointItem["id"] != createdPointId for pointItem in otherUserPoints)

    senderPoints = apiClient.get("/map/focus-points", headers=senderHeaders).json()["points"]
    assert any(pointItem["id"] == createdPointId for pointItem in senderPoints)

    targetPoints = apiClient.get(
        "/map/focus-points?visibilityFilter=private_institution",
        headers=targetCorpHeaders,
    ).json()["points"]
    matchedPrivate = next((pointItem for pointItem in targetPoints if pointItem["id"] == createdPointId), None)
    assert matchedPrivate is not None
    assert matchedPrivate["visibility"] == "private_institution"
    assert matchedPrivate["targetFacilityId"] == "FAC-MUNI-KDK"

    adminPoints = apiClient.get("/map/focus-points", headers=adminHeaders).json()["points"]
    assert any(pointItem["id"] == createdPointId for pointItem in adminPoints)

    multiTypePoints = apiClient.get("/map/focus-points?pointType=vet_clinic,municipality").json()["points"]
    assert len(multiTypePoints) >= 2
    assert all(pointItem["pointType"] in ("vet_clinic", "municipality") for pointItem in multiTypePoints)


def test_individual_cannot_add_institution_but_corporate_can_reply(
    apiClient: TestClient,
    monkeypatch: pytest.MonkeyPatch,
):
    """Bireysel kullanıcının kuruluş eklemesinin 403 ile engellendiğini ve kurumsal cevabı doğrular."""
    from api.routers import individual as individualRouter
    from api.routers import map as mapRouter
    from src.utils.security import CreateAccessToken

    monkeypatch.setattr(
        mapRouter.databaseManagerInstance,
        "GetRegisteredInstitutions",
        lambda onlyMapVisible=True: [
            {
                "institutionId": "FAC-MUNI-KDK",
                "name": "Kadıköy Belediyesi Veteriner İşleri",
                "institutionType": "municipality",
                "province": "İstanbul",
                "district": "Kadıköy",
                "email": "muni_reply@kadikoy.bel.tr",
            }
        ],
    )

    individualHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='48291037', email='bireysel@zooid.local', role='user')}"
    }
    corporateHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='90123456', email='muni_reply@kadikoy.bel.tr', role='municipality')}"
    }

    forbiddenPayload = {
        "title": "Yetkisiz Veteriner Kliniği",
        "pointType": "vet_clinic",
        "latitude": 40.991,
        "longitude": 29.027,
        "animalCount": 2,
        "species": "dog",
        "province": "İstanbul",
        "district": "Kadıköy",
        "neighborhood": "Moda",
        "details": "Bireysel hesap kuruluş ekleyememeli.",
    }
    forbiddenResp = apiClient.post("/map/focus-points", json=forbiddenPayload, headers=individualHeaders)
    assert forbiddenResp.status_code == 403

    reportPayload = {
        **forbiddenPayload,
        "title": "Moda Parkı Yardım İhbarı",
        "pointType": "report",
        "details": "Patisi yaralı sokak köpeği bulundu.",
    }
    createdResp = apiClient.post("/map/focus-points", json=reportPayload, headers=individualHeaders)
    assert createdResp.status_code == 201
    createdPointId = createdResp.json()["pointId"]

    # Bireysel kullanıcı cevap yazamaz (403)
    badReplyResp = apiClient.post(
        f"/map/focus-points/{createdPointId}/replies",
        json={"replyMessage": "Kendim yazıyorum", "statusUpdate": "inceleniyor"},
        headers=individualHeaders,
    )
    assert badReplyResp.status_code == 403

    # Kurumsal hesap cevap yazar (201)
    replyResp = apiClient.post(
        f"/map/focus-points/{createdPointId}/replies",
        json={"replyMessage": "Saha ekibimiz bölgeye yönlendirildi.", "statusUpdate": "ekip_yonlendirildi"},
        headers=corporateHeaders,
    )
    assert replyResp.status_code == 201
    replyData = replyResp.json()
    assert replyData["pointId"] == createdPointId
    assert "Kadıköy Belediyesi" in replyData["responderName"]

    # Bireysel kullanıcı geçmiş bildirimlerinde cevabı görür
    myPointsResp = apiClient.get("/map/my-points", headers=individualHeaders)
    assert myPointsResp.status_code == 200
    myItems = myPointsResp.json()["items"]
    matchedItem = next((entry for entry in myItems if entry["point"]["id"] == createdPointId), None)
    assert matchedItem is not None
    assert len(matchedItem["replies"]) == 1
    assert matchedItem["replies"][0]["replyMessage"] == "Saha ekibimiz bölgeye yönlendirildi."

    # Bildiri sahibinin profil bildirimlerine otomatik düşer
    assert individualRouter.databaseManagerInstance is not None
    notifResp = apiClient.get("/users/me/notifications", headers=individualHeaders)
    assert notifResp.status_code == 200
    notifData = notifResp.json()
    assert notifData["unreadCount"] >= 1
    assert any(ntf["relatedPointId"] == createdPointId for ntf in notifData["notifications"])


def test_nearby_institutions_strict_10km_filter(apiClient: TestClient, monkeypatch: pytest.MonkeyPatch):
    """Yalnızca 10 km çevresindeki kayıtlı kurumların listelendiğini, 10 km dışındakilerin elendiğini doğrular."""
    from api.routers import map as mapRouter

    sampleInstitutions = [
        {
            "institutionId": "FAC-WITHIN-10KM",
            "name": "Kadıköy Belediyesi Bakımevi",
            "institutionType": "municipality",
            "province": "İstanbul",
            "district": "Kadıköy",
            "latitude": 41.0200,
            "longitude": 29.0800,
            "email": "within@kadikoy.bel.tr",
        },
        {
            "institutionId": "FAC-OUTSIDE-10KM",
            "name": "Sarıyer Uzak Veteriner",
            "institutionType": "vet_clinic",
            "province": "İstanbul",
            "district": "Sarıyer",
            "latitude": 41.1660,
            "longitude": 29.0500,
            "email": "outside@sariver.vet",
        },
    ]
    monkeypatch.setattr(
        mapRouter.databaseManagerInstance,
        "GetRegisteredInstitutions",
        lambda onlyMapVisible=True: sampleInstitutions,
    )

    resp = apiClient.get("/map/nearby-institutions?latitude=40.991&longitude=29.027")
    assert resp.status_code == 200
    payload = resp.json()
    returnedIds = [item["institutionId"] for item in payload["institutions"]]
    assert "FAC-WITHIN-10KM" in returnedIds
    assert "FAC-OUTSIDE-10KM" not in returnedIds


def test_multi_institution_private_report_and_anti_spoofing(
    apiClient: TestClient,
    monkeypatch: pytest.MonkeyPatch,
):
    """Çoklu seçilen 10 km içi kurumların bildirimi görüp yanıtlayabildiğini ve sahte/uzak kurumların reddedildiğini doğrular."""
    from api.routers import map as mapRouter
    from src.utils.security import CreateAccessToken

    sampleInstitutions = [
        {
            "institutionId": "FAC-KDK-MUNI",
            "name": "Kadıköy Belediyesi Veterinerlik",
            "institutionType": "municipality",
            "province": "İstanbul",
            "district": "Kadıköy",
            "latitude": 40.995,
            "longitude": 29.032,
            "email": "muni1@kadikoy.bel.tr",
        },
        {
            "institutionId": "FAC-KDK-VET",
            "name": "Moda Dost Veteriner Kliniği",
            "institutionType": "vet_clinic",
            "province": "İstanbul",
            "district": "Kadıköy",
            "latitude": 40.986,
            "longitude": 29.025,
            "email": "vet2@moda.vet",
        },
        {
            "institutionId": "FAC-BESIKTAS-OTHER",
            "name": "Beşiktaş Belediyesi",
            "institutionType": "municipality",
            "province": "İstanbul",
            "district": "Beşiktaş",
            "latitude": 41.042,
            "longitude": 29.006,
            "email": "other3@besiktas.bel.tr",
        },
        {
            "institutionId": "FAC-FAR-ANKARA",
            "name": "Çankaya Uzak Kurum",
            "institutionType": "municipality",
            "province": "Ankara",
            "district": "Çankaya",
            "latitude": 39.919,
            "longitude": 32.854,
            "email": "ankara@far.bel.tr",
        },
    ]
    monkeypatch.setattr(
        mapRouter.databaseManagerInstance,
        "GetRegisteredInstitutions",
        lambda onlyMapVisible=True: sampleInstitutions,
    )

    senderHeaders = {"Authorization": f"Bearer {CreateAccessToken('70001001', 'citizen@zooid.local', 'user')}"}
    corp1Headers = {"Authorization": f"Bearer {CreateAccessToken('70002001', 'muni1@kadikoy.bel.tr', 'municipality')}"}
    corp2Headers = {"Authorization": f"Bearer {CreateAccessToken('70002002', 'vet2@moda.vet', 'vet_clinic')}"}
    corp3Headers = {"Authorization": f"Bearer {CreateAccessToken('70002003', 'other3@besiktas.bel.tr', 'municipality')}"}

    basePayload = {
        "title": "Çoklu Kurumsal Acil İhbar",
        "pointType": "report",
        "latitude": 40.991,
        "longitude": 29.027,
        "animalCount": 2,
        "species": "dog",
        "province": "İstanbul",
        "district": "Kadıköy",
        "neighborhood": "Moda",
        "details": "İki yakındaki kuruma aynı anda iletildi.",
        "visibility": "private_institution",
    }

    # Sistemde olmayan serbest kurum ID reddedilmeli
    unregisteredResp = apiClient.post(
        "/map/focus-points",
        json={**basePayload, "targetFacilityIds": ["YAPAY-KURUM-123"], "targetInstitutionName": "Elle Yazılan Kurum"},
        headers=senderHeaders,
    )
    assert unregisteredResp.status_code == 400

    # 10 km dışındaki kurum reddedilmeli
    tooFarResp = apiClient.post(
        "/map/focus-points",
        json={**basePayload, "targetFacilityIds": ["FAC-FAR-ANKARA"]},
        headers=senderHeaders,
    )
    assert tooFarResp.status_code == 400

    # Çoklu seçim (FAC-KDK-MUNI + FAC-KDK-VET), sahte ad enjeksiyonu sunucu tarafından ezilmeli
    okResp = apiClient.post(
        "/map/focus-points",
        json={
            **basePayload,
            "targetFacilityIds": ["FAC-KDK-MUNI", "FAC-KDK-VET"],
            "targetInstitutionName": "SAHTE SERBEST METİN",
            "durationHours": 24,
        },
        headers=senderHeaders,
    )
    assert okResp.status_code == 201
    createdPointId = okResp.json()["pointId"]

    corp1Points = apiClient.get("/map/focus-points?visibilityFilter=private_institution", headers=corp1Headers).json()["points"]
    matched1 = next((p for p in corp1Points if p["id"] == createdPointId), None)
    assert matched1 is not None
    assert matched1["targetFacilityIds"] == ["FAC-KDK-MUNI", "FAC-KDK-VET"]
    assert "SAHTE SERBEST METİN" not in (matched1["targetInstitutionName"] or "")
    assert "Kadıköy Belediyesi" in (matched1["targetInstitutionName"] or "")
    assert "Moda Dost" in (matched1["targetInstitutionName"] or "")

    corp2Points = apiClient.get("/map/focus-points?visibilityFilter=private_institution", headers=corp2Headers).json()["points"]
    assert any(p["id"] == createdPointId for p in corp2Points)

    # Seçilmeyen 3. kurum göremez
    corp3Points = apiClient.get("/map/focus-points?visibilityFilter=private_institution", headers=corp3Headers).json()["points"]
    assert all(p["id"] != createdPointId for p in corp3Points)


def test_map_point_duration_bounds_and_expiration(apiClient: TestClient):
    """Bildirim süresinin 12 saat - 1 ay (720 saat) sınırında doğrulandığını ve süresi dolanın haritadan düştüğünü test eder."""
    from datetime import datetime, timedelta, timezone
    from api.routers import map as mapRouter
    from src.utils.security import CreateAccessToken

    userHeaders = {"Authorization": f"Bearer {CreateAccessToken('70003001', 'ttl@zooid.local', 'user')}"}
    payloadBase = {
        "title": "Süre Test İhbarı",
        "pointType": "report",
        "latitude": 40.991,
        "longitude": 29.027,
        "animalCount": 1,
        "species": "cat",
        "province": "İstanbul",
        "district": "Kadıköy",
        "neighborhood": "Moda",
        "details": "Süre sınır testi",
    }

    assert apiClient.post("/map/focus-points", json={**payloadBase, "durationHours": 11}, headers=userHeaders).status_code == 422
    assert apiClient.post("/map/focus-points", json={**payloadBase, "durationHours": 721}, headers=userHeaders).status_code == 422

    minResp = apiClient.post("/map/focus-points", json={**payloadBase, "durationHours": 12}, headers=userHeaders)
    maxResp = apiClient.post("/map/focus-points", json={**payloadBase, "durationHours": 720}, headers=userHeaders)
    assert minResp.status_code == 201
    assert maxResp.status_code == 201
    expiringPointId = minResp.json()["pointId"]

    # Veritabanında bitiş zamanını geçmişe çekerek süre dolumunu doğrula
    pastIso = (datetime.now(timezone.utc) - timedelta(hours=1)).isoformat()
    conn = mapRouter.globalMapStore.databaseManager.GetConnection()
    try:
        conn.execute("UPDATE map_focus_points SET expires_at = ? WHERE id = ?;", (pastIso, expiringPointId))
        conn.commit()
    finally:
        conn.close()

    activePoints = apiClient.get("/map/focus-points").json()["points"]
    assert all(p["id"] != expiringPointId for p in activePoints)

    myItems = apiClient.get("/map/my-points", headers=userHeaders).json()["items"]
    matchedMyItem = next((entry for entry in myItems if entry["point"]["id"] == expiringPointId), None)
    assert matchedMyItem is not None
    assert matchedMyItem["point"]["isExpired"] is True
    assert matchedMyItem["point"]["durationHours"] == 12


def test_municipal_report_multi_institution_validation(
    apiClient: TestClient,
    monkeypatch: pytest.MonkeyPatch,
):
    """Belediye ihbar formunun da 10 km içi kayıtlı kurum çoklu seçimini doğruladığını test eder."""
    from api.routers import stray as strayRouter

    monkeypatch.setattr(
        strayRouter.databaseManagerInstance,
        "GetRegisteredInstitutions",
        lambda onlyMapVisible=True: [
            {
                "institutionId": "FAC-MUNI-1",
                "name": "Kadıköy Belediyesi",
                "institutionType": "municipality",
                "province": "İstanbul",
                "district": "Kadıköy",
                "latitude": 40.992,
                "longitude": 29.030,
            },
            {
                "institutionId": "FAC-VET-2",
                "name": "Moda Kliniği",
                "institutionType": "vet_clinic",
                "province": "İstanbul",
                "district": "Kadıköy",
                "latitude": 40.985,
                "longitude": 29.025,
            },
        ],
    )

    badReport = {
        "species": "dog",
        "province": "İstanbul",
        "district": "Kadıköy",
        "neighborhood": "Moda",
        "latitude": 40.991,
        "longitude": 29.027,
        "healthStatus": "injured",
        "notes": "Kayıtsız kurum testi",
        "targetFacilityIds": ["KAYITSIZ-KURUM"],
    }
    assert apiClient.post("/stray/municipal-reports", json=badReport).status_code == 400

    okReport = {**badReport, "targetFacilityIds": ["FAC-MUNI-1", "FAC-VET-2"]}
    okResp = apiClient.post("/stray/municipal-reports", json=okReport)
    assert okResp.status_code == 201
    msg = okResp.json()["statusMessage"]
    assert "Kadıköy Belediyesi" in msg and "Moda Kliniği" in msg


def test_corporate_map_visibility_toggle_and_isolation(apiClient: TestClient):
    """Kurum harita görünürlüğü kapatıldığında pin ve 10 km bildirim seçilebilirliğinin gizlendiğini doğrular."""
    from api.routers import auth as authRouter
    from src.utils.security import CreateAccessToken

    corpUserId = "90009911"
    corpFacilityId = f"FAC-{corpUserId}"
    corpEmail = "visibility_vet@kadikoy.vet"
    corpHeaders = {"Authorization": f"Bearer {CreateAccessToken(corpUserId, corpEmail, 'vet_clinic')}"}
    citizenHeaders = {"Authorization": f"Bearer {CreateAccessToken('90009922', 'citizen_vis@zooid.local', 'user')}"}
    adminHeaders = {"Authorization": f"Bearer {CreateAccessToken('90009900', 'admin_vis@zooid.local', 'admin')}"}

    # Gerçek veritabanında görünür kurumu ve koordinatlarını oluştur
    authRouter.databaseManagerInstance.UpsertFacility(
        {
            "facilityId": corpFacilityId,
            "facilityName": "Görünürlük Test Kliniği",
            "facilityType": "vet_clinic",
            "province": "İstanbul",
            "district": "Kadıköy",
            "email": corpEmail,
            "latitude": 40.992,
            "longitude": 29.029,
            "isMapVisible": True,
        }
    )

    # Kurumun kendisine ait sabit harita pini ekle
    pinResp = apiClient.post(
        "/map/focus-points",
        json={
            "title": "Görünürlük Test Kliniği Pini",
            "pointType": "vet_clinic",
            "latitude": 40.992,
            "longitude": 29.029,
            "animalCount": 5,
            "species": "dog",
            "province": "İstanbul",
            "district": "Kadıköy",
            "neighborhood": "Moda",
            "details": "Kurumsal görünürlük testi için pin.",
            "visibility": "public",
        },
        headers=corpHeaders,
    )
    assert pinResp.status_code == 201
    corpPinId = pinResp.json()["pointId"]

    # Başlangıçta görünür: 10 km listesinde ve diğer kullanıcıların haritasında var
    nearbyVisible = apiClient.get("/map/nearby-institutions?latitude=40.992&longitude=29.029&maxResults=50").json()["institutions"]
    assert any(inst["institutionId"] == corpFacilityId for inst in nearbyVisible)
    publicPointsBefore = apiClient.get("/map/focus-points", headers=citizenHeaders).json()["points"]
    assert any(pointItem["id"] == corpPinId for pointItem in publicPointsBefore)

    # PUT ile görünürlüğü kapat
    hideResp = apiClient.put(
        "/auth/facility/map-visibility",
        json={"facilityId": corpFacilityId, "isMapVisible": False},
        headers=corpHeaders,
    )
    assert hideResp.status_code == 200
    assert hideResp.json()["isMapVisible"] is False

    # Gizliyken 10 km listesinde yok
    nearbyHidden = apiClient.get("/map/nearby-institutions?latitude=40.992&longitude=29.029&maxResults=50").json()["institutions"]
    assert all(inst["institutionId"] != corpFacilityId for inst in nearbyHidden)

    # Gizliyken özel harita bildirimi ve belediye/kurum raporu hedef olarak reddedilmeli (400)
    blockedMapReport = apiClient.post(
        "/map/focus-points",
        json={
            "title": "Gizli Kuruma İhbar",
            "pointType": "report",
            "latitude": 40.991,
            "longitude": 29.027,
            "animalCount": 1,
            "species": "dog",
            "province": "İstanbul",
            "district": "Kadıköy",
            "neighborhood": "Moda",
            "details": "Gizlenen kuruma gönderilememeli.",
            "visibility": "private_institution",
            "targetFacilityIds": [corpFacilityId],
        },
        headers=citizenHeaders,
    )
    assert blockedMapReport.status_code == 400

    blockedMunicipalReport = apiClient.post(
        "/stray/municipal-reports",
        json={
            "species": "dog",
            "province": "İstanbul",
            "district": "Kadıköy",
            "neighborhood": "Moda",
            "latitude": 40.991,
            "longitude": 29.027,
            "healthStatus": "injured",
            "notes": "Gizli kuruma rapor testi",
            "targetFacilityIds": [corpFacilityId],
        },
    )
    assert blockedMunicipalReport.status_code == 400

    # Gizliyken vatandaş harita pinini göremez, sahibi ve admin görmeye devam eder
    citizenPointsHidden = apiClient.get("/map/focus-points", headers=citizenHeaders).json()["points"]
    assert all(pointItem["id"] != corpPinId for pointItem in citizenPointsHidden)
    ownerPointsHidden = apiClient.get("/map/focus-points", headers=corpHeaders).json()["points"]
    assert any(pointItem["id"] == corpPinId for pointItem in ownerPointsHidden)
    adminPointsHidden = apiClient.get("/map/focus-points", headers=adminHeaders).json()["points"]
    assert any(pointItem["id"] == corpPinId for pointItem in adminPointsHidden)

    # PATCH ile görünürlüğü tekrar aç
    showResp = apiClient.patch(
        "/auth/facility/map-visibility",
        json={"facilityId": corpFacilityId, "isMapVisible": True},
        headers=corpHeaders,
    )
    assert showResp.status_code == 200
    assert showResp.json()["isMapVisible"] is True

    nearbyRestored = apiClient.get("/map/nearby-institutions?latitude=40.992&longitude=29.029&maxResults=50").json()["institutions"]
    assert any(inst["institutionId"] == corpFacilityId for inst in nearbyRestored)
    citizenPointsRestored = apiClient.get("/map/focus-points", headers=citizenHeaders).json()["points"]
    assert any(pointItem["id"] == corpPinId for pointItem in citizenPointsRestored)


def test_map_report_multi_tags_and_image_upload(apiClient: TestClient):
    """Çoklu bildirim tagları, geçersiz tag reddi, birleşik filtre ve güvenli fotoğraf yüklemeyi doğrular."""
    from pathlib import Path
    import sqlite3
    import cv2
    import numpy as np
    from src.utils.security import CreateAccessToken

    userHeaders = {"Authorization": f"Bearer {CreateAccessToken('71234567', 'tagger@zooid.local', 'user')}"}
    createdPointId = None
    uploadedFilePath = None

    try:
        # 1. Bozuk dosya yükleme reddedilmeli (400)
        badUploadResp = apiClient.post(
            "/map/focus-points/upload-image",
            files={"image": ("fake.jpg", b"not-an-image", "image/jpeg")},
            headers=userHeaders,
        )
        assert badUploadResp.status_code == 400

        # 2. Gerçek küçük JPEG yükleme -> 201 ve GET ile servis edilmeli
        sampleImg = np.full((120, 160, 3), 120, dtype=np.uint8)
        okEncode, encodedBuffer = cv2.imencode(".jpg", sampleImg)
        assert okEncode is True
        uploadResp = apiClient.post(
            "/map/focus-points/upload-image",
            files={"image": ("report.jpg", encodedBuffer.tobytes(), "image/jpeg")},
            headers=userHeaders,
        )
        assert uploadResp.status_code == 201
        uploadedUrl = uploadResp.json()["imageUrl"]
        assert uploadedUrl.startswith("/map/uploads/mp_")
        uploadedFilePath = Path("data/uploads/map_points") / Path(uploadedUrl).name

        fetchImgResp = apiClient.get(uploadedUrl)
        assert fetchImgResp.status_code == 200
        assert fetchImgResp.headers["content-type"].startswith("image/jpeg")

        # 3. Path traversal engellenmeli (400 veya 404)
        traversalResp = apiClient.get("/map/uploads/..%2F..%2Fconfig.yaml")
        assert traversalResp.status_code in (400, 404)

        # 4. Geçersiz bildirim etiketi reddedilmeli (400)
        basePointPayload = {
            "title": "Elazığ Çoklu Etiketli İhbar",
            "pointType": "report",
            "latitude": 38.6912,
            "longitude": 39.1731,
            "animalCount": 2,
            "species": "dog",
            "province": "Elazığ",
            "district": "Elazığ Merkez",
            "neighborhood": "Çaydaçıra",
            "details": "Birden fazla etiket ve fotoğraflı test ihbarı.",
        }
        badTagResp = apiClient.post(
            "/map/focus-points",
            json={**basePointPayload, "tags": ["bilinmeyen_etiket"]},
            headers=userHeaders,
        )
        assert badTagResp.status_code == 400

        # 5. Çoklu etiket (Türkçe normalize destekli) + yüklenen fotoğraf ile kayıt
        createResp = apiClient.post(
            "/map/focus-points",
            json={
                **basePointPayload,
                "tags": ["Saldırgan", "Hasta", "Aç", "hasta"],
                "imageUrl": uploadedUrl,
            },
            headers=userHeaders,
        )
        assert createResp.status_code == 201
        createdPointId = createResp.json()["pointId"]

        # 6. Etiket filtresi + birleşik filtre (kurumsal tür + etiket)
        tagFiltered = apiClient.get("/map/focus-points?tags=saldirgan").json()["points"]
        matchedPoint = next((p for p in tagFiltered if p["id"] == createdPointId), None)
        assert matchedPoint is not None
        assert matchedPoint["tags"] == ["saldirgan", "hasta", "ac"]
        assert matchedPoint["imageUrl"] == uploadedUrl

        combinedFiltered = apiClient.get(
            "/map/focus-points?pointType=municipality&tags=kayip,ac&latitude=38.6923&longitude=39.1718&radiusKm=5"
        ).json()["points"]
        assert any(p["id"] == createdPointId for p in combinedFiltered)
        assert any(p["pointType"] == "municipality" for p in combinedFiltered)
    finally:
        if createdPointId:
            with sqlite3.connect("data/database/mabis_features.db") as cleanupConn:
                cleanupConn.execute("DELETE FROM map_focus_points WHERE id = ?", (createdPointId,))
                cleanupConn.commit()
        if uploadedFilePath and uploadedFilePath.exists():
            uploadedFilePath.unlink()
