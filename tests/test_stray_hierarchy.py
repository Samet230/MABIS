"""ZooID (MABIS) - Sokak Hayvanları Hiyerarşik Arama ve Belediye Bildirim Testleri."""

import pytest
from fastapi.testclient import TestClient

from api.main import app
from src.utils.geo_hierarchy import GEO_HIERARCHY_DATA, GeoHierarchyService

testClientInstance = TestClient(app)


def test_geo_hierarchy_data_completeness():
    """5 il ve her ilde tam 12 ilçe olduğunu doğrular."""
    provinces = GeoHierarchyService.GetProvinces()
    assert len(provinces) == 5
    assert set(provinces) == {"İstanbul", "Ankara", "İzmir", "Bursa", "Antalya"}

    for province in provinces:
        districts = GeoHierarchyService.GetDistricts(province)
        assert len(districts) == 12, f"{province} ilinde 12 ilçe olmalı, {len(districts)} bulundu"
        
        # Her ilçede en az bir mahalle tanımlı olmalı
        for district in districts:
            neighborhoods = GeoHierarchyService.GetNeighborhoods(province, district)
            assert len(neighborhoods) >= 5, f"{province} - {district} için örnek mahalleler eksik"


def test_geo_hierarchy_endpoint():
    """GET /stray/geo-hierarchy uç noktasının doğru yapıyı döndürdüğünü doğrular."""
    response = testClientInstance.get("/stray/geo-hierarchy")
    assert response.status_code == 200
    jsonBody = response.json()
    assert jsonBody["success"] is True
    assert jsonBody["provincesCount"] == 5
    assert "İstanbul" in jsonBody["data"]
    assert len(jsonBody["data"]["İstanbul"]) == 12


def test_hierarchical_search_endpoint_flow():
    """POST /stray/hierarchical-search uç noktasında 4 kademeli arama adımlarını doğrular."""
    formData = {
        "species": "dog",
        "province": "İstanbul",
        "district": "Kadıköy",
        "neighborhood": "Moda",
    }
    response = testClientInstance.post("/stray/hierarchical-search", data=formData)
    assert response.status_code == 200
    jsonBody = response.json()
    assert "steps" in jsonBody
    assert len(jsonBody["steps"]) >= 1
    # İlk adım Mahalle olmalı
    assert jsonBody["steps"][0]["level"] == "neighborhood"


def test_municipal_report_submission_and_listing():
    """Belediye kayıt ve ihbar bildiriminin başarıyla oluşturulup listelendiğini doğrular."""
    payload = {
        "species": "dog",
        "province": "İzmir",
        "district": "Karşıyaka",
        "neighborhood": "Bostanlı",
        "healthStatus": "needs_neutering",
        "notes": "Bostanlı sahilinde uysal köpek, kısırlaştırma kontrolü gerekli.",
        "reporterName": "Ece Yılmaz",
        "reporterPhone": "0533 111 2233",
    }
    response = testClientInstance.post("/stray/municipal-reports", json=payload)
    assert response.status_code == 201
    jsonBody = response.json()
    assert jsonBody["success"] is True
    assert "MUNI-2026-" in jsonBody["trackingNumber"]

    # Listeleme
    listResponse = testClientInstance.get("/stray/municipal-reports?province=İzmir")
    assert listResponse.status_code == 200
    listBody = listResponse.json()
    assert listBody["total"] >= 1


from unittest.mock import AsyncMock, patch


def test_manager_application_and_approval_flow():
    """Yönetici başvurusu ve admin onay akışını doğrular."""
    import uuid
    uniqueEmail = f"manager_candidate_{uuid.uuid4().hex[:8]}@ciftlik.com"
    regPayload = {
        "email": uniqueEmail,
        "password": "strongPassword123",
        "fullName": "Kemal Çiftçi",
        "isManagerApplicant": True,
        "managerType": "barn_owner",
        "facilityName": "Toros Damızlık Çiftliği",
        "taxOrLicenseNumber": "VRG-99881122",
        "applicationNotes": "200 baş büyükbaş kapasiteli damızlık işletme lisans belgesi ektedir.",
    }

    mockSignUpResponse = {
        "user": {"id": "usr_mgr_test", "email": uniqueEmail},
        "access_token": "mock_mgr_jwt_token",
    }

    with patch("api.routers.auth.supabaseClientInstance.SignUp", new=AsyncMock(return_value=mockSignUpResponse)):
        regResponse = testClientInstance.post("/auth/register", json=regPayload)
        assert regResponse.status_code == 200
        regBody = regResponse.json()
        assert regBody["requiresAdminApproval"] is True
        assert regBody["role"] == "pending_admin_approval"

    from src.utils.security import ADMIN_API_KEY

    # Yetkisiz erişim 403 engellenmeli
    unauthApps = testClientInstance.get("/auth/manager-applications")
    assert unauthApps.status_code == 403

    # Listeleme (Admin yetkisi ile)
    appsResponse = testClientInstance.get(
        "/auth/manager-applications",
        headers={"X-Admin-Key": ADMIN_API_KEY},
    )
    assert appsResponse.status_code == 200
    appsBody = appsResponse.json()
    assert appsBody["total"] >= 1

    # Yetkisiz onay 403 engellenmeli
    unauthApprove = testClientInstance.post(f"/auth/manager-applications/{uniqueEmail}/approve")
    assert unauthApprove.status_code == 403

    # Onaylama (Admin yetkisi ile)
    approveResponse = testClientInstance.post(
        f"/auth/manager-applications/{uniqueEmail}/approve",
        headers={"X-Admin-Key": ADMIN_API_KEY},
    )
    assert approveResponse.status_code == 200
    approveBody = approveResponse.json()
    assert approveBody["success"] is True

