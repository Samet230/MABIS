"""Kurumsal harita konumu seçimi, Root onay kilidi ve bildiri kurum önizleme testleri."""

import uuid
from fastapi.testclient import TestClient

from api.main import app
from src.utils.security import CreateAccessToken


def _AdminHeaders() -> dict[str, str]:
    return {
        "Authorization": f"Bearer {CreateAccessToken('usr_root_test', 'root@zooid.local', 'admin')}"
    }


def test_corporate_initial_registration_location_seeds_facility_on_root_approval():
    """Kurumsal ilk kayıtta seçilen konum ve açık adres Root onayı sonrası facilities tablosuna yazılır."""
    client = TestClient(app)
    uniqueTag = uuid.uuid4().hex[:8]
    corpEmail = f"corp_loc_{uniqueTag}@kadikoy.vet"

    regResp = client.post(
        "/auth/register",
        json={
            "email": corpEmail,
            "password": "StrongPassword123!",
            "fullName": "Dr. Deniz Yılmaz",
            "role": "manager_applicant",
            "isManagerApplicant": True,
            "managerType": "veterinary_clinic",
            "facilityName": f"Moda Test Veteriner {uniqueTag}",
            "taxOrLicenseNumber": f"VRG-{uniqueTag}",
            "province": "İstanbul",
            "district": "Kadıköy",
            "address": "Caferağa Mah. Moda Cad. No: 12 Kadıköy / İstanbul",
            "latitude": 40.9862,
            "longitude": 29.0285,
        },
    )
    assert regResp.status_code == 200
    regData = regResp.json()
    corpUserId = regData["userId"]
    corpFacilityId = f"FAC-{corpUserId}"
    assert regData["requiresAdminApproval"] is True

    # Root başvuru listesinde konum alanları görünmeli
    appsResp = client.get("/admin/manager-applications", headers=_AdminHeaders())
    assert appsResp.status_code == 200
    matchedApp = next(
        (item for item in appsResp.json()["applications"] if item.get("email") == corpEmail),
        None,
    )
    assert matchedApp is not None
    assert matchedApp["province"] == "İstanbul"
    assert matchedApp["district"] == "Kadıköy"
    assert matchedApp["latitude"] == 40.9862
    assert matchedApp["longitude"] == 29.0285

    # Root başvuruyu onaylar -> facilities kaydı koordinat ve adresle oluşur
    reviewResp = client.post(
        f"/admin/manager-applications/{matchedApp['applicantId']}/review",
        json={
            "action": "approve",
            "adminResponseNote": "Konum ve ruhsat doğrulandı.",
            "adminId": "root_test",
        },
        headers=_AdminHeaders(),
    )
    assert reviewResp.status_code == 200

    corpHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(corpUserId, corpEmail, 'vet_clinic')}"
    }
    facResp = client.get(f"/auth/facility?facilityId={corpFacilityId}", headers=corpHeaders)
    assert facResp.status_code == 200
    facData = facResp.json()
    assert facData["latitude"] == 40.9862
    assert facData["longitude"] == 29.0285
    assert "Moda Cad." in (facData["address"] or "")

    # Onaylanan görünür kurum GET /map/nearby-institutions içinde açık adresiyle görünmeli
    nearbyResp = client.get("/map/nearby-institutions?latitude=40.987&longitude=29.028")
    assert nearbyResp.status_code == 200
    nearbyMatch = next(
        (inst for inst in nearbyResp.json()["institutions"] if inst["institutionId"] == corpFacilityId),
        None,
    )
    assert nearbyMatch is not None
    assert "Moda Cad." in (nearbyMatch.get("address") or "")

    # Onaylanan kurum GET /map/focus-points içinde otomatik pin olarak görünmeli
    pointsResp = client.get("/map/focus-points")
    assert pointsResp.status_code == 200
    assert any(point["id"] == f"fac_pin_{corpFacilityId}" for point in pointsResp.json()["points"])


def test_post_registration_location_change_requires_root_approval():
    """İlk kayıt sonrası konum/adres değişikliklerinin Root onayı olmadan canlıya alınmadığını doğrular."""
    client = TestClient(app)
    uniqueTag = uuid.uuid4().hex[:8]
    corpUserId = f"88{int(uniqueTag[:6], 16) % 1000000:06d}"
    corpFacilityId = f"FAC-{corpUserId}"
    corpEmail = f"move_{uniqueTag}@zooid.local"
    corpHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(corpUserId, corpEmail, 'municipality')}"
    }

    from api.routers import auth as authRouter

    # Başlangıç onaylı konum: Kadıköy
    authRouter.databaseManagerInstance.UpdateFacilityApprovedLocation(
        facilityId=corpFacilityId,
        province="İstanbul",
        district="Kadıköy",
        address="Bahariye Cad. No: 1, Kadıköy / İstanbul",
        latitude=40.9901,
        longitude=29.0292,
        facilityName=f"Taşınma Test Belediyesi {uniqueTag}",
        facilityType="municipality",
        email=corpEmail,
    )

    # 1. Non-admin kurum PUT /auth/facility ile il/ilçe atlatamamalı
    bypassResp = client.put(
        "/auth/facility",
        json={
            "facilityId": corpFacilityId,
            "facilityName": f"Taşınma Test Belediyesi {uniqueTag}",
            "facilityType": "municipality",
            "province": "Ankara",
            "district": "Çankaya",
        },
        headers=corpHeaders,
    )
    assert bypassResp.status_code == 200
    assert bypassResp.json()["province"] == "İstanbul"
    assert bypassResp.json()["district"] == "Kadıköy"

    # 2. Non-admin kurum PUT /auth/facility/contact ile doğrudan adresi ezememeli; talep Root'a yönlenmeli
    contactBypass = client.put(
        "/auth/facility/contact",
        json={
            "facilityId": corpFacilityId,
            "phone": "0216 555 01 01",
            "email": corpEmail,
            "address": "Yeni Yetkisiz Adres Sok. No: 99, Beşiktaş",
            "workingHours": "09:00 - 18:00",
        },
        headers=corpHeaders,
    )
    assert contactBypass.status_code == 200
    assert contactBypass.json()["phone"] == "0216 555 01 01"
    assert contactBypass.json()["address"] == "Bahariye Cad. No: 1, Kadıköy / İstanbul"
    assert contactBypass.json()["hasPendingLocationChange"] is True

    # 3. Haritadan yeni konum değişiklik talebi gönder (Beşiktaş)
    reqResp = client.post(
        "/auth/facility/location-change-request",
        json={
            "facilityId": corpFacilityId,
            "province": "İstanbul",
            "district": "Beşiktaş",
            "address": "Ihlamurdere Cad. No: 45, Beşiktaş / İstanbul",
            "latitude": 41.0442,
            "longitude": 29.0056,
            "changeReason": "Yeni hizmet binasına taşındık.",
        },
        headers=corpHeaders,
    )
    assert reqResp.status_code == 201
    locRequestId = reqResp.json()["request"]["requestId"]

    # Onay öncesi canlı konum hala Kadıköy
    beforeFac = client.get(f"/auth/facility?facilityId={corpFacilityId}", headers=corpHeaders).json()
    assert beforeFac["district"] == "Kadıköy"
    assert beforeFac["latitude"] == 40.9901

    # 4. Root önce reddederse konum yine değişmemeli
    rejectResp = client.post(
        f"/admin/location-change-requests/{locRequestId}/review",
        json={
            "action": "reject",
            "adminResponseNote": "Tapu/kira belgesi eksik.",
            "adminId": "root_test",
        },
        headers=_AdminHeaders(),
    )
    assert rejectResp.status_code == 200
    assert rejectResp.json()["status"] == "rejected"
    afterRejectFac = client.get(f"/auth/facility?facilityId={corpFacilityId}", headers=corpHeaders).json()
    assert afterRejectFac["district"] == "Kadıköy"

    # 5. Kurum yeniden talep açar -> Root onaylar -> canlı konum + adres + harita pini güncellenir
    reqResp2 = client.post(
        "/auth/facility/location-change-request",
        json={
            "facilityId": corpFacilityId,
            "province": "İstanbul",
            "district": "Beşiktaş",
            "address": "Ihlamurdere Cad. No: 45, Beşiktaş / İstanbul",
            "latitude": 41.0442,
            "longitude": 29.0056,
            "changeReason": "Belediye onay belgesi eklendi.",
        },
        headers=corpHeaders,
    )
    assert reqResp2.status_code == 201
    locRequestId2 = reqResp2.json()["request"]["requestId"]

    statsResp = client.get("/admin/stats", headers=_AdminHeaders())
    assert statsResp.status_code == 200
    assert statsResp.json()["locationChangeRequests"]["pending"] >= 1

    approveResp = client.post(
        f"/admin/location-change-requests/{locRequestId2}/review",
        json={
            "action": "approve",
            "adminResponseNote": "Belge ve harita konumu doğrulandı.",
            "adminId": "root_test",
        },
        headers=_AdminHeaders(),
    )
    assert approveResp.status_code == 200
    assert approveResp.json()["status"] == "approved"

    afterApproveFac = client.get(f"/auth/facility?facilityId={corpFacilityId}", headers=corpHeaders).json()
    assert afterApproveFac["district"] == "Beşiktaş"
    assert afterApproveFac["latitude"] == 41.0442
    assert afterApproveFac["longitude"] == 29.0056
    assert "Ihlamurdere Cad." in (afterApproveFac["address"] or "")

    # Kullanıcıya bildirim düşmeli
    notifResp = client.get("/users/me/notifications", headers=corpHeaders)
    assert notifResp.status_code == 200
    assert any(
        item.get("category") == "facility_location"
        for item in notifResp.json().get("notifications", [])
    )

    # Harita pini yeni Beşiktaş koordinatına taşınmış olmalı
    pointsResp = client.get("/map/focus-points")
    matchedPin = next(
        (point for point in pointsResp.json()["points"] if point["id"] == f"fac_pin_{corpFacilityId}"),
        None,
    )
    assert matchedPin is not None
    assert matchedPin["latitude"] == 41.0442
    assert matchedPin["longitude"] == 29.0056
