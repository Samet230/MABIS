"""ZooID (MABIS) - P0 Güvenlik, PBKDF2 ve Veri İzolasyonu Regresyon Testleri."""

import hashlib
from pathlib import Path
from fastapi.testclient import TestClient

from api.main import app
from src.database.db_manager import DatabaseManager
from src.utils.security import (
    CreateAccessToken,
    HashPassword,
    NeedsPasswordRehash,
    VerifyAccessToken,
    VerifyPassword,
)

client = TestClient(app)


def test_pbkdf2_random_salt_and_legacy_rehash(tmp_path: Path) -> None:
    """HashPassword rastgele tuz üretmeli ve eski SHA-256 özetleri girişte PBKDF2'ye yükseltilmelidir."""
    firstHash = HashPassword("SecretPass2026!")
    secondHash = HashPassword("SecretPass2026!")
    assert firstHash != secondHash
    assert firstHash.startswith("pbkdf2_sha256$")
    assert VerifyPassword("SecretPass2026!", firstHash)
    assert not VerifyPassword("WrongPass!", firstHash)
    assert not NeedsPasswordRehash(firstHash)

    # Eski SHA-256 özetinin geriye dönük doğrulanması ve DB'de otomatik yükseltilmesi
    legacyHash = hashlib.sha256("mabis_salt_secure_2026:LegacyPass99!".encode("utf-8")).hexdigest()
    assert VerifyPassword("LegacyPass99!", legacyHash)
    assert NeedsPasswordRehash(legacyHash)

    isolatedDb = DatabaseManager(databasePath=tmp_path / "pbkdf2_upgrade.db")
    conn = isolatedDb.GetConnection()
    try:
        conn.execute(
            """
            INSERT INTO users (id, email, password_hash, full_name, role, barn_name, is_manager_applicant)
            VALUES (?, ?, ?, ?, ?, ?, 0);
            """,
            ("usr_legacy_01", "legacy@mabis.local", legacyHash, "Eski Kullanıcı", "user", ""),
        )
        conn.commit()
    finally:
        conn.close()

    authenticated = isolatedDb.AuthenticateUser("legacy@mabis.local", "LegacyPass99!")
    assert authenticated is not None
    upgradedRecord = isolatedDb.GetUserByEmail("legacy@mabis.local")
    assert upgradedRecord is not None
    assert upgradedRecord["password_hash"].startswith("pbkdf2_sha256$")


def test_signed_tokens_and_hardcoded_admin_token_removal() -> None:
    """Sahte statik admin belirteçleri reddedilmeli, gerçek HMAC imzalı belirteçler kabul edilmelidir."""
    # Eski sahte belirteçler 403 almalı
    assert client.get("/admin/stats", headers={"Authorization": "Bearer admin_token"}).status_code == 403
    assert client.get("/admin/stats", headers={"Authorization": "Bearer demo_admin_jwt_2026"}).status_code == 403

    # Standart kullanıcı admin rotasına erişememeli
    userToken = CreateAccessToken(userId="usr_plain", email="user@mabis.local", role="user")
    assert client.get("/admin/stats", headers={"Authorization": f"Bearer {userToken}"}).status_code == 403

    # İmzalı admin belirteci kabul edilmeli
    adminToken = CreateAccessToken(userId="usr_admin", email="admin@mabis.local", role="admin")
    assert client.get("/admin/stats", headers={"Authorization": f"Bearer {adminToken}"}).status_code == 200

    # Kurcalanmış imza reddedilmeli
    tampered = adminToken[:-4] + ("aaaa" if not adminToken.endswith("aaaa") else "bbbb")
    assert VerifyAccessToken(tampered) is None
    assert client.get("/admin/stats", headers={"Authorization": f"Bearer {tampered}"}).status_code == 403


def test_new_facility_and_profile_never_leak_yesil_vadi(tmp_path: Path) -> None:
    """Yeni bir kullanıcı veya tesis kendi kaydını okurken Yeşil Vadi / Ahmet Yılmaz sızıntısı olmamalıdır."""
    isolatedDb = DatabaseManager(databasePath=tmp_path / "isolation.db")
    createdUser = isolatedDb.RegisterUser(
        email="yeni.kurum@anadolu.com",
        passwordText="Anadolu2026!",
        fullName="Mehmet Anadolu",
        role="barn_owner",
        barnName="Anadolu Besi Çiftliği",
    )

    profile = isolatedDb.GetUserProfile(createdUser["id"])
    assert profile["fullName"] == "Mehmet Anadolu"
    assert profile["email"] == "yeni.kurum@anadolu.com"

    facility = isolatedDb.GetFacility(f"FAC-{createdUser['id']}")
    assert facility["facilityName"] == "Anadolu Besi Çiftliği"
    assert facility["taxOrLicenseNumber"] is None
    assert "Yeşil Vadi" not in facility["facilityName"]
