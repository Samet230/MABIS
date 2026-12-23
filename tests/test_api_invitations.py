"""ZooID (MABIS) - Davetiye ve Ekip Yönetimi API Testleri (Test Api Invitations).

Belediyelerin ve çiftlik sahiplerinin bireysel hesapları ID ile arayıp davet etmesi
ve bireysel kullanıcıların gelen kutusunu yönetmesi işlevlerini doğrular.
"""

import pytest
from fastapi.testclient import TestClient
from api.main import app
from src.utils.security import CreateAccessToken


def _AuthHeaders(userId: str, email: str, role: str = "municipality") -> dict:
    """Test çağrıları için imzalı Bearer başlığı üretir."""
    return {
        "Authorization": f"Bearer {CreateAccessToken(userId=userId, email=email, role=role)}"
    }


@pytest.fixture
def apiClient() -> TestClient:
    """Test istemcisi oluşturur."""
    return TestClient(app)


def test_search_users_all(apiClient: TestClient) -> None:
    """Arama sorgusu boşken veya '*' iken tüm kayıtlı kullanıcıların döndüğünü test eder."""
    unauthResp = apiClient.get("/invitations/search-users?query=*")
    assert unauthResp.status_code == 401

    headers = _AuthHeaders("muni_osmangazi", "osmangazi@bel.tr", "municipality")
    response = apiClient.get("/invitations/search-users?query=*", headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["totalCount"] >= 5
    assert any(u["userId"] == "USR-104928" for u in data["users"])


def test_search_users_by_id(apiClient: TestClient) -> None:
    """Kullanıcı kimliği (#USR-104928) ile tam arama test edilir."""
    headers = _AuthHeaders("muni_osmangazi", "osmangazi@bel.tr", "municipality")
    response = apiClient.get("/invitations/search-users?query=%23USR-104928", headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["totalCount"] >= 1
    assert data["users"][0]["userId"] == "USR-104928"
    assert "Ahmet" in data["users"][0]["fullName"]


def test_search_users_by_name(apiClient: TestClient) -> None:
    """İsim üzerinden arama testi."""
    headers = _AuthHeaders("muni_osmangazi", "osmangazi@bel.tr", "municipality")
    response = apiClient.get("/invitations/search-users?query=Mehmet", headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert any("Mehmet" in u["fullName"] for u in data["users"])


def test_send_invitation_success(apiClient: TestClient) -> None:
    """Kurumsal hesaptan kullanıcıya davetiye gönderme testi."""
    headers = _AuthHeaders("muni_osmangazi", "osmangazi@bel.tr", "municipality")
    payload = {
        "senderId": "muni_osmangazi",
        "senderName": "Osmangazi Belediyesi",
        "senderType": "municipality",
        "recipientUserId": "#USR-305812",
        "title": "Saha Aşılama ve Mikroçip Ekibi",
        "message": "İlçe genelinde yürüttüğümüz tescil projemize davetlisiniz.",
        "role": "Saha Personeli",
    }
    response = apiClient.post("/invitations/send", json=payload, headers=headers)
    assert response.status_code == 201
    data = response.json()
    assert data["success"] is True
    invitation = data["invitation"]
    assert invitation["senderId"] == "muni_osmangazi"
    assert invitation["recipientUserId"] == "USR-305812"
    assert invitation["status"] == "pending"
    assert "Ayşe" in invitation["recipientName"]


def test_get_sent_invitations(apiClient: TestClient) -> None:
    """Kurumun gönderdiği davetiyeleri listeleme testi."""
    headers = _AuthHeaders("muni_osmangazi", "osmangazi@bel.tr", "municipality")
    response = apiClient.get("/invitations/sent?senderId=muni_osmangazi", headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["totalCount"] >= 1
    assert all(inv["senderId"] == "muni_osmangazi" for inv in data["invitations"])


def test_get_inbox_invitations(apiClient: TestClient) -> None:
    """Bireysel kullanıcının gelen kutusunu çekme testi."""
    headers = _AuthHeaders("USR-104928", "ahmet.yilmaz@email.com", "veterinarian")
    response = apiClient.get("/invitations/inbox?userId=%23USR-104928", headers=headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["totalCount"] >= 1
    assert any(inv["recipientUserId"] == "USR-104928" for inv in data["invitations"])


def test_respond_invitation_accept(apiClient: TestClient) -> None:
    """Davetiyeyi kabul etme ve yetkisiz kullanıcının reddedilmesi testi."""
    senderHeaders = _AuthHeaders("farm_yesil_vadi", "farm@yesilvadi.tr", "barn_owner")
    recipientHeaders = _AuthHeaders("USR-401925", "caner.ozturk@ciftlik.com", "worker")
    intruderHeaders = _AuthHeaders("USR-999999", "intruder@zooid.local", "user")

    createPayload = {
        "senderId": "farm_yesil_vadi",
        "senderName": "Yeşil Vadi Çiftliği",
        "senderType": "farm_owner",
        "recipientUserId": "USR-401925",
        "title": "Sürü Bakım Sorumlusu",
        "message": "Damızlık ahırımız için bakım ekibine davetlisiniz.",
        "role": "Bakım Personeli",
    }
    createResp = apiClient.post("/invitations/send", json=createPayload, headers=senderHeaders)
    invitationId = createResp.json()["invitation"]["id"]

    # Başkası yanıtlamaya çalışırsa 403 dönmeli
    forbiddenResp = apiClient.post(
        f"/invitations/{invitationId}/respond",
        json={"action": "accept"},
        headers=intruderHeaders,
    )
    assert forbiddenResp.status_code == 403

    # Alıcı kabul eder
    respondResp = apiClient.post(
        f"/invitations/{invitationId}/respond",
        json={"action": "accept", "responseNote": "Memnuniyetle katılıyorum."},
        headers=recipientHeaders,
    )
    assert respondResp.status_code == 200
    data = respondResp.json()
    assert data["success"] is True
    assert data["invitation"]["status"] == "accepted"
    assert data["invitation"]["respondedAt"] is not None


def test_respond_invitation_reject(apiClient: TestClient) -> None:
    """Davetiyeyi reddetme testi."""
    senderHeaders = _AuthHeaders("muni_kadikoy", "kadikoy@bel.tr", "municipality")
    recipientHeaders = _AuthHeaders("USR-512039", "zeynep.arslan@animalcare.org", "volunteer")

    createPayload = {
        "senderId": "muni_kadikoy",
        "senderName": "Kadıköy Belediyesi",
        "senderType": "municipality",
        "recipientUserId": "USR-512039",
        "title": "Gönüllü Besleme Sorumlusu",
        "message": "Moda sahil odağımız için davetlisiniz.",
        "role": "Gönüllü",
    }
    createResp = apiClient.post("/invitations/send", json=createPayload, headers=senderHeaders)
    invitationId = createResp.json()["invitation"]["id"]

    respondResp = apiClient.post(
        f"/invitations/{invitationId}/respond",
        json={"action": "reject", "responseNote": "Şu an yoğunum."},
        headers=recipientHeaders,
    )
    assert respondResp.status_code == 200
    data = respondResp.json()
    assert data["success"] is True
    assert data["invitation"]["status"] == "rejected"


def test_cancel_invitation(apiClient: TestClient) -> None:
    """Kurumun gönderdiği davetiyeyi iptal etme testi."""
    senderHeaders = _AuthHeaders("muni_osmangazi", "osmangazi@bel.tr", "municipality")
    createPayload = {
        "senderId": "muni_osmangazi",
        "senderName": "Osmangazi Belediyesi",
        "senderType": "municipality",
        "recipientUserId": "USR-104928",
        "title": "Geçici Görevlendirme",
        "message": "Kısa süreli denetim görevi.",
        "role": "Denetçi",
    }
    createResp = apiClient.post("/invitations/send", json=createPayload, headers=senderHeaders)
    invitationId = createResp.json()["invitation"]["id"]

    cancelResp = apiClient.post(f"/invitations/{invitationId}/cancel", headers=senderHeaders)
    assert cancelResp.status_code == 200
    data = cancelResp.json()
    assert data["success"] is True
    assert data["invitation"]["status"] == "cancelled"
