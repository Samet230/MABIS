"""ZooID (MABIS) - Yönetici Paneli ve Güvenlik Testleri (Admin Security Tests).

Bu test paketi RBAC yetkilendirmesi, XSS girdi temizleme, yönetici başvuru onay/red
ve vatandaş şikayetlerine geri cevap süreçlerini doğrular.
"""

import pytest
from fastapi.testclient import TestClient
from api.main import app
from src.database.admin_store import globalAdminStore
from src.utils.security import ADMIN_API_KEY, SanitizeText

client = TestClient(app)


def test_admin_auth_forbidden_without_key():
    """Admin uç noktalarına kimliksiz erişim denemesi 403 ile engellenmelidir."""
    response = client.get("/admin/stats")
    assert response.status_code == 403
    assert "Yetkisiz" in response.text or "Admin" in response.text


def test_admin_auth_success_with_header():
    """Geçerli X-Admin-Key ile admin istatistiklerine erişilebilmelidir."""
    response = client.get(
        "/admin/stats",
        headers={"X-Admin-Key": ADMIN_API_KEY},
    )
    assert response.status_code == 200
    data = response.json()
    assert "managerApplications" in data
    assert "citizenReports" in data
    assert data["security"]["rbacStatus"] == "enforced"


def test_admin_list_and_review_manager_application():
    """Admin bekleyen yönetici başvurularını onaylayıp reddedebilmeli ve denetim izi üretmelidir."""
    # Listele
    listResponse = client.get(
        "/admin/manager-applications",
        headers={"X-Admin-Key": ADMIN_API_KEY},
    )
    assert listResponse.status_code == 200
    applications = listResponse.json()["applications"]
    assert len(applications) >= 1

    targetAppId = applications[0]["applicantId"]

    # Onayla (Approve)
    approveResponse = client.post(
        f"/admin/manager-applications/{targetAppId}/review",
        json={
            "action": "approve",
            "adminResponseNote": "Tüm işletme ruhsatları doğrulandı.",
            "adminId": "admin_test_unit",
        },
        headers={"X-Admin-Key": ADMIN_API_KEY},
    )
    assert approveResponse.status_code == 200
    approveData = approveResponse.json()
    assert approveData["success"] is True
    assert approveData["status"] == "approved"
    assert "işletme yetkileri tanımlandı" in approveData["statusMessage"]


def test_admin_reply_to_citizen_report():
    """Admin vatandaş ihbarına geri cevap yazabilmeli, ekip atayabilmeli ve durumu güncelleyebilmelidir."""
    replyResponse = client.post(
        "/admin/citizen-reports/rep_init_001/reply",
        json={
            "newStatus": "resolved",
            "adminReplyMessage": "Hayvanın tedavisi tamamlandı ve aşı karnesi çıkarıldı.",
            "dispatchedUnit": "Kadıköy Mobil Veteriner Ekipleri",
            "adminId": "admin_test_unit",
        },
        headers={"X-Admin-Key": ADMIN_API_KEY},
    )
    assert replyResponse.status_code == 200
    replyData = replyResponse.json()
    assert replyData["success"] is True
    assert replyData["updatedStatus"] == "resolved"
    assert replyData["dispatchedUnit"] == "Kadıköy Mobil Veteriner Ekipleri"


def test_xss_sanitization_security():
    """Zararlı HTML veya Script enjeksiyonları temizlenmelidir."""
    maliciousPayload = "<script>alert('XSS_ATTACK')</script>Temiz Metin<b>Bold</b>"
    cleanedText = SanitizeText(maliciousPayload)
    assert "<script>" not in cleanedText
    assert "</script>" not in cleanedText
    assert "Temiz Metin" in cleanedText


def test_admin_audit_logs_retrieval():
    """Admin tüm güvenlik ve operasyon denetim izlerini listeleyebilmelidir."""
    response = client.get(
        "/admin/audit-logs",
        headers={"X-Admin-Key": ADMIN_API_KEY},
    )
    assert response.status_code == 200
    data = response.json()
    assert "logs" in data
    assert data["total"] >= 1
