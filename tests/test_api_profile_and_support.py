"""ZooID (MABIS) - Profil, Tesis, Güvenlik, Destek ve Rapor API Testleri.

Bu test süiti aşağıdaki yeni uç noktaları doğrular:
- GET /auth/profile ve PUT /auth/profile (Kullanıcı profili güncelleme)
- GET /auth/facility ve PUT /auth/facility (Kurum/Tesis bilgi güncelleme)
- PUT /auth/facility/contact (Adres ve iletişim güncelleme)
- GET /auth/facility/operations (Operasyon ve sağlık kontrolleri)
- PUT /auth/change-password (Şifre güncelleme)
- GET /auth/notification-preferences ve PUT /auth/notification-preferences (Bildirim tercihleri)
- GET /support/faqs (Sıkça sorulan sorular)
- POST /support/ticket ve GET /support/tickets (Destek talepleri)
- GET /records/export-report (Resmi rapor verisi dışa aktarma)
"""

import uuid
import pytest
from fastapi.testclient import TestClient

from api.main import app
from src.utils.security import ADMIN_API_KEY, CreateAccessToken

client = TestClient(app)


def _VetAuthHeaders() -> dict:
    """Varsayılan veteriner hesabı için imzalı Bearer başlığı üretir."""
    token = CreateAccessToken(
        userId="usr_default_vet",
        email="ahmet.yilmaz@email.com",
        role="veterinarian",
    )
    return {"Authorization": f"Bearer {token}"}


def test_get_and_update_user_profile():
    """Kullanıcı profilini getirme, güncelleme ve yetkisiz erişim engelini test eder."""
    # 0. Unauthenticated request must return 401
    unauthResponse = client.get("/auth/profile?userId=USR-104928")
    assert unauthResponse.status_code == 401

    headers = _VetAuthHeaders()

    # 1. Get initial profile
    getResponse = client.get("/auth/profile?userId=USR-104928", headers=headers)
    assert getResponse.status_code == 200
    getData = getResponse.json()
    assert getData["success"] is True
    assert "fullName" in getData

    # 2. Update profile
    updatePayload = {
        "userId": "USR-104928",
        "fullName": "Ahmet Yılmaz (Güncellendi)",
        "email": "ahmet.guncel@email.com",
        "phoneNumber": "+90 533 111 22 33",
        "location": "Osmangazi / Bursa",
        "bio": "Kıdemli Veteriner Sağlık Teknikeri",
    }
    putResponse = client.put("/auth/profile", json=updatePayload, headers=headers)
    assert putResponse.status_code == 200
    putData = putResponse.json()
    assert putData["success"] is True
    assert putData["fullName"] == "Ahmet Yılmaz (Güncellendi)"
    assert putData["location"] == "Osmangazi / Bursa"

    # 3. Cross-user access must return 403
    otherHeaders = {
        "Authorization": f"Bearer {CreateAccessToken(userId='usr_other_999', email='other@zooid.local', role='user')}"
    }
    forbiddenResponse = client.put("/auth/profile", json=updatePayload, headers=otherHeaders)
    assert forbiddenResponse.status_code == 403


def test_get_and_update_facility_info():
    """Kurum ve tesis bilgilerini güncelleme test edilir."""
    headers = _VetAuthHeaders()

    # 1. Get facility info
    getResponse = client.get("/auth/facility?facilityId=FAC-1042", headers=headers)
    assert getResponse.status_code == 200
    getData = getResponse.json()
    assert getData["success"] is True
    assert "facilityName" in getData

    # 2. Update facility info
    updatePayload = {
        "facilityId": "FAC-1042",
        "facilityName": "Yeşil Vadi Damızlık Çiftliği A.Ş.",
        "facilityType": "farm",
        "province": "Bursa",
        "district": "Nilüfer",
        "taxOrLicenseNumber": "VRG-99999-TR",
        "description": "Modern biyometrik damızlık tesisi.",
    }
    putResponse = client.put("/auth/facility", json=updatePayload, headers=headers)
    assert putResponse.status_code == 200
    putData = putResponse.json()
    assert putData["success"] is True
    assert putData["facilityName"] == "Yeşil Vadi Damızlık Çiftliği A.Ş."


def test_update_facility_contact():
    """Kurum adres ve iletişim güncelleme test edilir."""
    contactPayload = {
        "facilityId": "FAC-1042",
        "phone": "+90 224 444 99 88",
        "email": "info@yesilvadi.com.tr",
        "address": "Organize Sanayi Bölgesi 4. Cadde No: 5, Nilüfer / Bursa",
        "workingHours": "08:00 - 18:00",
    }
    response = client.put("/auth/facility/contact", json=contactPayload, headers=_VetAuthHeaders())
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["phone"] == "+90 224 444 99 88"
    assert data["address"] == "Organize Sanayi Bölgesi 4. Cadde No: 5, Nilüfer / Bursa"


def test_get_facility_operations():
    """Kurum aktif işlem ve sağlık kontrol listesi test edilir."""
    response = client.get("/auth/facility/operations", headers=_VetAuthHeaders())
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert len(data["activeOperations"]) >= 1
    assert len(data["healthChecks"]) >= 1
    assert data["activeOperations"][0]["status"] in ("in_progress", "scheduled", "completed")


def test_change_password_success_and_validation():
    """Şifre değiştirme mevcut parola doğrulamasını ve validasyonları test eder."""
    testEmail = f"pwdcheck_{uuid.uuid4().hex[:8]}@zooid.local"
    oldPassword = "InitialPassword123!"
    newPassword = "UpdatedSecurePassword2026!"

    registerResp = client.post(
        "/auth/register",
        json={
            "email": testEmail,
            "password": oldPassword,
            "fullName": "Şifre Test Kullanıcısı",
            "role": "user",
        },
    )
    assert registerResp.status_code == 200
    regData = registerResp.json()
    targetUserId = regData["userId"]
    userHeaders = {"Authorization": f"Bearer {regData['accessToken']}"}

    # 1. Yanlış mevcut şifre -> 401 dönmeli
    wrongCurrentResp = client.put(
        "/auth/change-password",
        headers=userHeaders,
        json={
            "userId": targetUserId,
            "currentPassword": "WrongCurrentPassword!",
            "newPassword": newPassword,
        },
    )
    assert wrongCurrentResp.status_code == 401

    # 2. Kısa yeni şifre -> 400 veya 422 dönmeli
    shortResp = client.put(
        "/auth/change-password",
        headers=userHeaders,
        json={
            "userId": targetUserId,
            "currentPassword": oldPassword,
            "newPassword": "123",
        },
    )
    assert shortResp.status_code in (400, 422)

    # 3. Doğru mevcut şifre -> 200 dönmeli ve yeni şifre ile giriş çalışmalı
    validResp = client.put(
        "/auth/change-password",
        headers=userHeaders,
        json={
            "userId": targetUserId,
            "currentPassword": oldPassword,
            "newPassword": newPassword,
        },
    )
    assert validResp.status_code == 200
    assert validResp.json()["success"] is True

    oldLoginResp = client.post("/auth/login", json={"email": testEmail, "password": oldPassword})
    assert oldLoginResp.status_code == 401

    newLoginResp = client.post("/auth/login", json={"email": testEmail, "password": newPassword})
    assert newLoginResp.status_code == 200
    assert newLoginResp.json()["success"] is True


def test_notification_preferences():
    """Bildirim tercihleri okuma ve güncelleme test edilir."""
    headers = _VetAuthHeaders()
    getResponse = client.get("/auth/notification-preferences?userId=USR-104928", headers=headers)
    assert getResponse.status_code == 200
    assert getResponse.json()["success"] is True

    updatePayload = {
        "userId": "USR-104928",
        "smsEnabled": False,
        "emailEnabled": True,
        "pushEnabled": True,
        "strayAlertsEnabled": False,
    }
    putResponse = client.put("/auth/notification-preferences", json=updatePayload, headers=headers)
    assert putResponse.status_code == 200
    putData = putResponse.json()
    assert putData["success"] is True
    assert putData["smsEnabled"] is False
    assert putData["strayAlertsEnabled"] is False


def test_get_faqs():
    """SSS listeleme test edilir."""
    response = client.get("/support/faqs")
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert len(data["faqs"]) >= 3
    assert "question" in data["faqs"][0]
    assert "answer" in data["faqs"][0]


def test_create_and_get_support_ticket():
    """Destek talebi oluşturma ve sorgulama test edilir."""
    headers = _VetAuthHeaders()
    ticketPayload = {
        "userId": "USR-104928",
        "userEmail": "ahmet@test.com",
        "category": "technical",
        "subject": "Mobil Kamera Odaklama Sorunu",
        "message": "Arka kamera bazı burun desenlerinde odaklanmakta zorlanıyor.",
    }
    createResponse = client.post("/support/ticket", json=ticketPayload, headers=headers)
    assert createResponse.status_code == 201
    createData = createResponse.json()
    assert createData["success"] is True
    assert "ticket" in createData
    assert createData["ticket"]["subject"] == "Mobil Kamera Odaklama Sorunu"

    # List tickets
    listResponse = client.get("/support/tickets?userId=USR-104928", headers=headers)
    assert listResponse.status_code == 200
    listData = listResponse.json()
    assert listData["total"] >= 1


def test_export_report():
    """Rapor verisi üretme endpointi test edilir."""
    response = client.get(
        "/records/export-report?region=Osmangazi%20/%20Bursa",
        headers={"X-Admin-Key": ADMIN_API_KEY},
    )
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["totalRegistered"] >= 0
    assert data["healthyCount"] >= 0
    assert "csvContent" in data
    assert "summaryText" in data
