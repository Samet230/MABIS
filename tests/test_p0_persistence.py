"""ZooID (MABIS) - P0 Kalıcılık ve Gerçek Veri Doğrulama Testleri.

Bu test süiti, sunucu yeniden başlatılsa bile verilerin SQLite üzerinde
korunduğunu (AdminStore, Invitations, Support, Map, Profile/Facility) ve
sahte/statik verilerin kaldırıldığını doğrular.
"""

from pathlib import Path
import numpy as np
from fastapi.testclient import TestClient

from api.main import app
from api.routers.invitations import InvitationDataStore
from api.routers.map import MapDataStore
from api.routers.support import SupportDataStore
from api.schemas import MapFocusPoint
from src.database.admin_store import AdminDataStore
from src.database.db_manager import DatabaseManager


def test_admin_store_sqlite_persistence(tmp_path: Path) -> None:
    """AdminDataStore verileri sunucu yeniden başlatıldığında SQLite'tan geri yüklenmelidir."""
    dbPath = tmp_path / "persist_admin.db"

    firstDbManager = DatabaseManager(databasePath=dbPath)
    firstAdminStore = AdminDataStore(databaseManager=firstDbManager)

    createdApp = firstAdminStore.AddManagerApplication({
        "userId": "usr_persist_01",
        "email": "persist_mgr@ciftlik.com",
        "fullName": "Hasan Demir",
        "managerType": "barn_owner",
        "facilityName": "Demir Besi Çiftliği",
        "taxOrLicenseNumber": "VRG-555111",
        "applicationNotes": "Kalıcılık test başvurusu.",
    })
    firstAdminStore.ReviewManagerApplication(
        applicantId=createdApp["applicantId"],
        action="approve",
        adminResponseNote="Onaylandı.",
        adminId="admin_tester",
    )

    firstAdminStore.AddCitizenReport({
        "reportId": "rep_persist_01",
        "trackingNumber": "MUNI-2026-9901",
        "species": "dog",
        "province": "Bursa",
        "district": "Nilüfer",
        "neighborhood": "Görükle",
        "latitude": 40.228,
        "longitude": 28.836,
        "healthStatus": "injured",
        "notes": "Kalıcılık test ihbarı.",
        "reporterName": "Ali Veli",
        "reporterPhone": "0500 000 0000",
        "status": "pending_inspection",
        "adminReplies": [],
        "submittedAt": "25.11.2026 10:00",
    })
    firstAdminStore.ReplyToCitizenReport(
        reportIdOrTracking="rep_persist_01",
        newStatus="dispatched",
        replyMessage="Ekip yönlendirildi.",
        dispatchedUnit="Nilüfer Ekibi",
        adminId="admin_tester",
    )

    # Yeni örnekler ile yeniden başlatma simülasyonu
    restartedDbManager = DatabaseManager(databasePath=dbPath)
    restartedAdminStore = AdminDataStore(databaseManager=restartedDbManager)

    persistedApps = restartedAdminStore.GetManagerApplications()
    matchedApp = next(
        (item for item in persistedApps if item["applicantId"] == createdApp["applicantId"]),
        None,
    )
    assert matchedApp is not None
    assert matchedApp["status"] == "approved"
    assert matchedApp["adminResponseNote"] == "Onaylandı."

    persistedReports = restartedAdminStore.GetCitizenReports(provinceFilter="Bursa")
    matchedReport = next(
        (item for item in persistedReports if item["reportId"] == "rep_persist_01"),
        None,
    )
    assert matchedReport is not None
    assert matchedReport["status"] == "dispatched"
    assert len(matchedReport["adminReplies"]) == 1
    assert matchedReport["adminReplies"][0]["dispatchedUnit"] == "Nilüfer Ekibi"


def test_invitation_support_map_sqlite_persistence(tmp_path: Path) -> None:
    """Davetiye, destek talebi ve harita odak noktaları yeniden başlatmada korunmalıdır."""
    dbPath = tmp_path / "persist_modules.db"

    firstDb = DatabaseManager(databasePath=dbPath)
    firstInvStore = InvitationDataStore(databaseManager=firstDb)
    firstSupStore = SupportDataStore(databaseManager=firstDb)
    firstMapStore = MapDataStore(databaseManager=firstDb)

    firstInvStore.AddInvitation({
        "id": "inv_persist_01",
        "senderId": "farm_01",
        "senderName": "Örnek Çiftlik",
        "senderType": "farm_owner",
        "recipientUserId": "USR-104928",
        "recipientName": "Ahmet Yılmaz",
        "title": "Kalıcı Davet",
        "message": "Test mesajı",
        "role": "Veteriner",
        "status": "pending",
        "createdAt": "25.11.2026 10:05",
        "respondedAt": None,
    })
    firstInvStore.RespondInvitation("inv_persist_01", action="accept", responseNote="Kabul edildi")

    firstSupStore.CreateTicket({
        "ticketId": "TCK-PERSIST",
        "userId": "USR-999999",
        "userEmail": "test@zooid.com",
        "category": "technical",
        "subject": "Kalıcı Destek Talebi",
        "message": "Veri yeniden başlatmada kalmalı.",
        "status": "open",
        "createdAt": "25.11.2026 10:06",
    })

    firstMapStore.AddFocusPoint(
        MapFocusPoint(
            id="pnt_persist_01",
            title="Kalıcı Besleme Odağı",
            pointType="feeding_point",
            latitude=40.19,
            longitude=29.06,
            animalCount=11,
            species="dog",
            province="Bursa",
            district="Osmangazi",
            neighborhood="Çekirge",
            status="active",
            details="Test odağı",
        )
    )

    # Yeniden başlatma simülasyonu
    restartedDb = DatabaseManager(databasePath=dbPath)
    restartedInvStore = InvitationDataStore(databaseManager=restartedDb)
    restartedSupStore = SupportDataStore(databaseManager=restartedDb)
    restartedMapStore = MapDataStore(databaseManager=restartedDb)

    inboxItems = restartedInvStore.GetInboxInvitations("USR-104928")
    matchedInv = next((item for item in inboxItems if item["id"] == "inv_persist_01"), None)
    assert matchedInv is not None
    assert matchedInv["status"] == "accepted"

    tickets = restartedSupStore.GetTicketsByUser("USR-999999")
    assert len(tickets) == 1
    assert tickets[0]["ticketId"] == "TCK-PERSIST"

    mapPoints = restartedMapStore.GetFocusPoints(province="Bursa")
    assert any(pointItem.id == "pnt_persist_01" for pointItem in mapPoints)


def test_profile_facility_and_report_summary_sqlite(tmp_path: Path) -> None:
    """Profil, tesis ve gerçek hayvan rapor özetleri SQLite üzerinden doğru hesaplanmalıdır."""
    dbPath = tmp_path / "persist_reports.db"
    firstDb = DatabaseManager(databasePath=dbPath)

    firstDb.UpsertUserProfile({
        "userId": "USR-777",
        "fullName": "Dr. Elif Kaya",
        "email": "elif@zooid.com",
        "location": "İzmir / Türkiye",
    })
    firstDb.UpdateNotificationPreferences(
        userId="USR-777",
        smsEnabled=False,
        emailEnabled=True,
        pushEnabled=False,
        strayAlertsEnabled=True,
    )
    firstDb.UpsertFacility({
        "facilityId": "FAC-777",
        "facilityName": "Ege Damızlık",
        "facilityType": "farm",
        "province": "İzmir",
        "district": "Urla",
    })

    dummyVector = np.ones((4, 32), dtype=np.uint8)
    firstDb.RegisterAnimal("TR-35-001", "cattle", dummyVector, {"healthStatus": "healthy", "province": "İzmir", "district": "Urla"})
    firstDb.RegisterAnimal("TR-35-001", "cattle", dummyVector, {"healthStatus": "healthy", "province": "İzmir", "district": "Urla"})
    firstDb.RegisterAnimal("SK-35-002", "dog", dummyVector, {"healthStatus": "treatment", "province": "İzmir", "district": "Urla"})

    restartedDb = DatabaseManager(databasePath=dbPath)
    persistedProfile = restartedDb.GetUserProfile("USR-777")
    assert persistedProfile["fullName"] == "Dr. Elif Kaya"
    assert persistedProfile["smsEnabled"] is False
    assert persistedProfile["strayAlertsEnabled"] is True

    persistedFacility = restartedDb.GetFacility("FAC-777")
    assert persistedFacility["facilityName"] == "Ege Damızlık"

    summaries = restartedDb.GetAnimalReportSummaries(regionFilter="İzmir")
    assert len(summaries) == 2
    assert {item["animalId"] for item in summaries} == {"TR-35-001", "SK-35-002"}


def test_stray_hierarchical_search_no_fake_random_matches() -> None:
    """Görsel veya hedef ID olmadan kademeli arama sahte rastgele eşleşme üretmemelidir."""
    testClient = TestClient(app)
    response = testClient.post(
        "/stray/hierarchical-search",
        data={
            "species": "dog",
            "province": "İstanbul",
            "district": "Kadıköy",
            "neighborhood": "Moda",
        },
    )
    assert response.status_code == 200
    body = response.json()
    assert body["matched"] is False
    assert body["matchScore"] == 0.0
    assert body["promptMunicipalReport"] is True
    assert all(stepItem["bestScore"] == 0.0 for stepItem in body["steps"])


def test_export_report_uses_real_db_records(tmp_path: Path, monkeypatch) -> None:
    """GET /records/export-report sabit 142 yerine gerçek SQLite kayıtlarını raporlamalıdır."""
    import api.routers.records as recordsRouter

    isolatedDb = DatabaseManager(databasePath=tmp_path / "export_real.db")
    dummyVector = np.ones((2, 32), dtype=np.uint8)
    isolatedDb.RegisterAnimal(
        "TR-16-REAL-01",
        "cattle",
        dummyVector,
        {"healthStatus": "healthy", "vaccinations": "Tamamlandı", "province": "Bursa", "district": "Osmangazi"},
    )
    isolatedDb.RegisterAnimal(
        "SK-16-REAL-02",
        "dog",
        dummyVector,
        {"healthStatus": "treatment", "vaccinations": "Eksik", "province": "Bursa", "district": "Osmangazi"},
    )

    monkeypatch.setattr(recordsRouter, "dbManagerInstance", isolatedDb)

    from src.utils.security import CreateAccessToken
    testClient = TestClient(app)
    authHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='vet_report', email='vet@zooid.local', role='veterinarian')}"
    }
    response = testClient.get("/records/export-report?region=Osmangazi%20/%20Bursa", headers=authHeaders)
    assert response.status_code == 200
    data = response.json()
    assert data["totalRegistered"] == 2
    assert data["healthyCount"] == 1
    assert data["treatmentCount"] == 1
    assert data["vaccinatedCount"] == 1
    assert "TR-16-REAL-01" in data["csvContent"]
    assert "SK-16-REAL-02" in data["csvContent"]

