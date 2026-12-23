"""ZooID (MABIS) - Supabase Auth ve Kullanıcı Uç Noktaları Birim Testleri.

Supabase Auth endpoint'lerinin (/auth/register, /auth/login, /auth/status)
sözleşmelerini ve hata yönetimini doğrular.
"""

from fastapi.testclient import TestClient
from api.main import app
from src.database.supabase_client import SupabaseClient

client = TestClient(app)


def test_auth_status_endpoint():
    """Auth durum kontrolü endpoint'ini test eder."""
    response = client.get("/auth/status")
    assert response.status_code == 200
    data = response.json()
    assert "supabaseConfigured" in data
    assert "authBackend" in data
    assert "supabaseUrl" in data


def test_supabase_client_initialization():
    """SupabaseClient başlatma ve yapılandırma durumunu test eder."""
    supabaseClient = SupabaseClient()
    assert hasattr(supabaseClient, "isConfigured")
    assert hasattr(supabaseClient, "baseUrl")
    assert hasattr(supabaseClient, "apiKey")


def test_auth_register_validation_error():
    """Kısa şifre veya geçersiz gövdede 422 doğrulama hatası döndüğünü test eder."""
    invalidPayload = {
        "email": "test@example.com",
        "password": "123",  # 6 karakterden kısa
    }
    response = client.post("/auth/register", json=invalidPayload)
    assert response.status_code == 422


def test_auth_login_validation_error():
    """Eksik alanlarda 422 hatası döndüğünü test eder."""
    response = client.post("/auth/login", json={})
    assert response.status_code == 422


def test_auth_preseeded_user_login():
    """Varsayılan tohum kullanıcısının başarıyla giriş yaptığını test eder."""
    response = client.post("/auth/login", json={
        "email": "ahmet.yilmaz@email.com",
        "password": "password123",
    })
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["email"] == "ahmet.yilmaz@email.com"
    assert data["role"] == "veterinarian"
    assert data["fullName"] == "Ahmet Yılmaz"
    assert data["accessToken"] is not None


def test_auth_user_registration_and_login_flow():
    """Yeni kullanıcı kaydı oluşturulup aynı bilgilerle başarıyla giriş yapıldığını test eder."""
    import uuid
    uniqueEmail = f"user_{uuid.uuid4().hex[:8]}@mabis.local"
    testPassword = "SecurePassword2026!"

    # 1. Kayıt
    registerResponse = client.post("/auth/register", json={
        "email": uniqueEmail,
        "password": testPassword,
        "fullName": "Test Hekim",
        "role": "veterinarian",
        "barnName": "Marmara Veteriner Kliniği",
    })
    assert registerResponse.status_code == 200
    regData = registerResponse.json()
    assert regData["success"] is True
    assert regData["email"] == uniqueEmail
    assert regData["fullName"] == "Test Hekim"
    assert regData["userId"] is not None

    # 2. Giriş (Doğru şifre)
    loginResponse = client.post("/auth/login", json={
        "email": uniqueEmail,
        "password": testPassword,
    })
    assert loginResponse.status_code == 200
    loginData = loginResponse.json()
    assert loginData["success"] is True
    assert loginData["email"] == uniqueEmail
    assert loginData["fullName"] == "Test Hekim"
    assert loginData["role"] == "veterinarian"

    # 3. Giriş (Yanlış şifre)
    wrongLoginResponse = client.post("/auth/login", json={
        "email": uniqueEmail,
        "password": "WrongPassword999",
    })
    assert wrongLoginResponse.status_code == 401

