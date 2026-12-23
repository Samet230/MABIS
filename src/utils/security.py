"""ZooID (MABIS) - Yönetici Güvenliği, Yetkilendirme ve Veri Temizleme Modülü (Security & RBAC).

Bu modül admin paneli ve hassas yönetim uç noktaları için Rol Tabanlı Erişim Denetimi (RBAC),
PBKDF2-HMAC-SHA256 parola özetleme, HMAC imzalı oturum belirteci (Bearer token) doğrulama
ve XSS enjeksiyonu önleme mekanizmalarını yürütür.
"""

import base64
import hashlib
import hmac
import html
import json
import os
from pathlib import Path
import re
import time
from typing import Any, Dict, Optional, Set
from fastapi import Header, HTTPException, status

from src.utils.logger import GetLogger

loggerInstance = GetLogger("SecurityRBAC")

# Güvenli Admin Anahtarı (.env veya ortam değişkeninden okunur; koda sabit anahtar gömülmez)
PROJECT_ROOT_DIR: Path = Path(__file__).resolve().parents[2]
ENV_FILE_PATH: Path = PROJECT_ROOT_DIR / ".env"


def _ReadEnvFileValue(variableName: str) -> str:
    """Ortam değişkeni yoksa proje kökündeki .env dosyasından güvenli şekilde değer okur."""
    directEnvValue = os.getenv(variableName, "").strip()
    if directEnvValue:
        return directEnvValue
    try:
        if not ENV_FILE_PATH.is_file():
            return ""
        for rawLine in ENV_FILE_PATH.read_text(encoding="utf-8").splitlines():
            cleanLine = rawLine.strip()
            if not cleanLine or cleanLine.startswith("#") or "=" not in cleanLine:
                continue
            entryKey, entryValue = cleanLine.split("=", 1)
            if entryKey.strip() == variableName:
                return entryValue.strip().strip('"').strip("'")
    except OSError as readError:
        loggerInstance.warning(f".env dosyası okunamadı ({variableName}): {readError}")
    return ""


ADMIN_API_KEY: str = _ReadEnvFileValue("ZOOID_ADMIN_KEY")
VALID_ADMIN_KEYS: Set[str] = {ADMIN_API_KEY} if ADMIN_API_KEY else set()

# Parola Hash Sabitleri (PBKDF2-HMAC-SHA256)
PBKDF2_PREFIX: str = "pbkdf2_sha256"
PBKDF2_ITERATIONS: int = 200_000
PBKDF2_SALT_BYTES: int = 16
LEGACY_STATIC_SALT: str = "mabis_salt_secure_2026"

# Oturum Belirteci Sabitleri (Standart Kütüphane HMAC-SHA256)
TOKEN_ISSUER: str = "zooid-mabis"
DEFAULT_TOKEN_TTL_SECONDS: int = 7 * 24 * 60 * 60
DEMO_VET_USER_ID: str = "usr_default_vet"
DEMO_VET_EMAIL: str = "ahmet.yilmaz@email.com"
DEMO_PROFILE_ALIAS: str = "USR-104928"
DEMO_FACILITY_ALIAS: str = "FAC-1042"


def _GetTokenSigningKey() -> bytes:
    """Sunucu tarafında oturum belirteci imzalama anahtarını döndürür."""
    configuredSecret = os.getenv("ZOOID_TOKEN_SECRET", "").strip()
    if configuredSecret:
        return configuredSecret.encode("utf-8")
    return hashlib.sha256(f"mabis_token_kdf_2026::{ADMIN_API_KEY}".encode("utf-8")).digest()


def _Base64UrlEncode(rawBytes: bytes) -> str:
    """Bayt dizisini dolgusuz Base64URL dizgesine kodlar."""
    return base64.urlsafe_b64encode(rawBytes).rstrip(b"=").decode("ascii")


def _Base64UrlDecode(encodedText: str) -> bytes:
    """Dolgusuz Base64URL dizgesini baytlara çözer."""
    paddingLength = (-len(encodedText)) % 4
    paddedText = encodedText + ("=" * paddingLength)
    return base64.urlsafe_b64decode(paddedText.encode("ascii"))


def _ExtractBearerToken(authorization: Optional[str]) -> Optional[str]:
    """Authorization başlığından Bearer belirtecini ayrıştırır."""
    if not authorization:
        return None
    authParts = authorization.strip().split()
    if len(authParts) == 2 and authParts[0].lower() == "bearer":
        return authParts[1].strip()
    return None


def _IsValidAdminKey(rawKey: Optional[str]) -> bool:
    """Verilen yönetici API anahtarının geçerli olup olmadığını zamanlama güvenli kontrol eder."""
    if not rawKey or not ADMIN_API_KEY:
        return False
    cleanKey = rawKey.strip()
    if hmac.compare_digest(cleanKey, ADMIN_API_KEY):
        return True
    return any(hmac.compare_digest(cleanKey, candidateKey) for candidateKey in VALID_ADMIN_KEYS)


def SanitizeText(rawText: Optional[str]) -> str:
    """Kullanıcı veya yönetici tarafından girilen serbest metinleri XSS ve enjeksiyonlara karşı temizler.

    Args:
        rawText: Temizlenecek ham metin.

    Returns:
        str: Güvenli hale getirilmiş metin.
    """
    if not rawText or not isinstance(rawText, str):
        return ""

    # 1. HTML özel karakterlerini kaçış karakterlerine dönüştür (& < > " ')
    escapedText = html.escape(rawText.strip())

    # 2. Zararlı komut dizilimlerini temizle (<script>, javascript:, onerror= vb.)
    cleanText = re.sub(r"(?i)javascript:", "", escapedText)
    cleanText = re.sub(r"(?i)vbscript:", "", cleanText)
    cleanText = re.sub(r"(?i)data:", "", cleanText)
    cleanText = re.sub(r"(?i)onload=", "", cleanText)
    cleanText = re.sub(r"(?i)onerror=", "", cleanText)

    return cleanText


def CreateAccessToken(
    userId: str,
    email: str,
    role: str = "user",
    ttlSeconds: int = DEFAULT_TOKEN_TTL_SECONDS,
) -> str:
    """Kullanıcı oturumu için HMAC-SHA256 imzalı erişim belirteci üretir."""
    issuedAtSeconds = int(time.time())
    headerJson = json.dumps({"alg": "HS256", "typ": "JWT"}, separators=(",", ":")).encode("utf-8")
    payloadJson = json.dumps(
        {
            "sub": userId.strip(),
            "email": email.strip().lower(),
            "role": role.strip(),
            "iss": TOKEN_ISSUER,
            "iat": issuedAtSeconds,
            "exp": issuedAtSeconds + ttlSeconds,
        },
        separators=(",", ":"),
    ).encode("utf-8")

    signingInput = f"{_Base64UrlEncode(headerJson)}.{_Base64UrlEncode(payloadJson)}"
    signatureBytes = hmac.new(
        _GetTokenSigningKey(),
        signingInput.encode("ascii"),
        hashlib.sha256,
    ).digest()
    return f"{signingInput}.{_Base64UrlEncode(signatureBytes)}"


def VerifyAccessToken(tokenValue: str) -> Optional[Dict[str, Any]]:
    """HMAC-SHA256 imzalı oturum belirtecini doğrular ve gövde sözlüğünü döner."""
    if not tokenValue or not isinstance(tokenValue, str):
        return None

    tokenSegments = tokenValue.strip().split(".")
    if len(tokenSegments) != 3:
        return None

    headerSegment, payloadSegment, signatureSegment = tokenSegments
    signingInput = f"{headerSegment}.{payloadSegment}"
    try:
        expectedSignature = hmac.new(
            _GetTokenSigningKey(),
            signingInput.encode("ascii"),
            hashlib.sha256,
        ).digest()
        providedSignature = _Base64UrlDecode(signatureSegment)
        if not hmac.compare_digest(expectedSignature, providedSignature):
            return None

        payloadDict = json.loads(_Base64UrlDecode(payloadSegment).decode("utf-8"))
        expirationTime = int(payloadDict.get("exp", 0))
        subjectId = str(payloadDict.get("sub", "")).strip()
        if not subjectId or expirationTime < int(time.time()):
            return None
        if payloadDict.get("iss") != TOKEN_ISSUER:
            return None
        return payloadDict
    except Exception:
        return None


def ResolveUserFromHeaders(
    xAdminKey: Optional[str] = None,
    authorization: Optional[str] = None,
) -> Optional[Dict[str, Any]]:
    """İstek başlıklarından yönetici anahtarını veya Bearer JWT kullanıcısını çözümler; yoksa None döner."""
    if _IsValidAdminKey(xAdminKey):
        return {
            "userId": "admin",
            "email": "admin@zooid.local",
            "role": "admin",
            "authType": "admin_key",
        }

    bearerToken = _ExtractBearerToken(authorization)
    if bearerToken:
        if _IsValidAdminKey(bearerToken):
            return {
                "userId": "admin",
                "email": "admin@zooid.local",
                "role": "admin",
                "authType": "admin_key",
            }
        verifiedPayload = VerifyAccessToken(bearerToken)
        if verifiedPayload is not None:
            return {
                "userId": str(verifiedPayload.get("sub", "")).strip(),
                "email": str(verifiedPayload.get("email", "")).strip().lower(),
                "role": str(verifiedPayload.get("role", "user")).strip(),
                "authType": "bearer",
            }
    return None


async def GetOptionalAuthenticatedUser(
    xAdminKey: Optional[str] = Header(None, alias="X-Admin-Key"),
    authorization: Optional[str] = Header(None, alias="Authorization"),
) -> Optional[Dict[str, Any]]:
    """Geçerli kimlik bilgisi varsa kullanıcıyı, yoksa None döner (public+private Karma rotalar için)."""
    return ResolveUserFromHeaders(xAdminKey=xAdminKey, authorization=authorization)


async def RequireAuthenticatedUser(
    xAdminKey: Optional[str] = Header(None, alias="X-Admin-Key"),
    authorization: Optional[str] = Header(None, alias="Authorization"),
) -> Dict[str, Any]:
    """Geçerli kullanıcı Bearer belirteci veya yönetici anahtarı zorunluluğu."""
    resolvedUser = ResolveUserFromHeaders(xAdminKey=xAdminKey, authorization=authorization)
    if resolvedUser is not None:
        return resolvedUser

    loggerInstance.warning("Kimlik doğrulaması olmadan korumalı uç noktaya erişim engellendi.")
    raise HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="Kimlik doğrulaması gerekli: Lütfen geçerli bir oturum belirteci ile giriş yapın.",
    )


async def RequireAdminAuth(
    xAdminKey: Optional[str] = Header(None, alias="X-Admin-Key"),
    authorization: Optional[str] = Header(None, alias="Authorization"),
) -> str:
    """Admin paneli uç noktalarını koruyan FastAPI güvenlik bağımlılığı.

    İstemcinin geçerli bir 'X-Admin-Key' başlığı veya admin rolüne sahip imzalı 'Bearer <token>'
    sağladığını doğrular.

    Raises:
        HTTPException: Yetkisiz veya geçersiz kimlik doğrulamada 403 fırlatır.
    """
    if _IsValidAdminKey(xAdminKey):
        return "admin_authenticated_by_key"

    bearerToken = _ExtractBearerToken(authorization)
    if bearerToken:
        if _IsValidAdminKey(bearerToken):
            return "admin_authenticated_by_key"
        verifiedPayload = VerifyAccessToken(bearerToken)
        if verifiedPayload is not None and verifiedPayload.get("role") == "admin":
            return "admin_authenticated_by_token"

    loggerInstance.warning("Yetkisiz admin paneli erişim denemesi engellendi.")
    raise HTTPException(
        status_code=status.HTTP_403_FORBIDDEN,
        detail="Yetkisiz erişim: Bu işlemi gerçekleştirmek için Sistem Yöneticisi (Admin) yetkisi gereklidir.",
    )


def BuildOwnedAliases(authenticatedUser: Dict[str, Any]) -> Set[str]:
    """Oturum açmış kullanıcının sahip olduğu kimlik/e-posta/tesis takma adlarını üretir."""
    callerId = str(authenticatedUser.get("userId", "")).strip()
    callerEmail = str(authenticatedUser.get("email", "")).strip().lower()
    aliases: Set[str] = set()

    for rawValue in (callerId, callerEmail):
        if rawValue:
            aliases.add(rawValue.lower())
            aliases.add(rawValue.replace("#", "").lower())

    if callerId:
        cleanId = callerId.replace("#", "")
        aliases.add(f"fac-{cleanId}".lower())
        if cleanId.lower().startswith("fac-"):
            aliases.add(cleanId[4:].lower())

    # Varsayılan demo veteriner hesabı için geriye dönük profil/tesis eşleşmesi
    if callerId in (DEMO_VET_USER_ID, "10492801") or callerEmail == DEMO_VET_EMAIL:
        aliases.update(
            {
                DEMO_VET_USER_ID.lower(),
                "10492801",
                DEMO_PROFILE_ALIAS.lower(),
                DEMO_FACILITY_ALIAS.lower(),
                DEMO_VET_EMAIL.lower(),
            }
        )

    return aliases


def AssertUserOwnershipOrAdmin(
    authenticatedUser: Dict[str, Any],
    targetIdentifier: str,
    resolvedEmail: Optional[str] = None,
) -> None:
    """İşlemin yalnızca kaynağın sahibi veya sistem yöneticisi tarafından yapılmasını doğrular."""
    if str(authenticatedUser.get("role", "")).strip().lower() == "admin":
        return

    ownedAliases = BuildOwnedAliases(authenticatedUser)
    cleanTarget = (targetIdentifier or "").strip().replace("#", "").lower()
    cleanResolvedEmail = (resolvedEmail or "").strip().lower()

    if cleanTarget and cleanTarget in ownedAliases:
        return
    if cleanResolvedEmail and cleanResolvedEmail in ownedAliases:
        return

    raise HTTPException(
        status_code=status.HTTP_403_FORBIDDEN,
        detail="Yetkisiz işlem: Yalnızca kendi hesabınıza ait bilgileri görüntüleyebilir veya değiştirebilirsiniz.",
    )


def AssertFacilityOwnershipOrAdmin(
    authenticatedUser: Dict[str, Any],
    facilityId: str,
) -> None:
    """Tesis erişim ve güncelleme işlemlerinde sahiplik veya admin yetkisini doğrular."""
    if str(authenticatedUser.get("role", "")).strip().lower() == "admin":
        return

    ownedAliases = BuildOwnedAliases(authenticatedUser)
    cleanFacilityId = (facilityId or "").strip().lower()
    if cleanFacilityId in ownedAliases:
        return

    raise HTTPException(
        status_code=status.HTTP_403_FORBIDDEN,
        detail="Yetkisiz işlem: Bu tesise ait bilgileri düzenleme yetkiniz bulunmuyor.",
    )


def HashPassword(passwordText: str) -> str:
    """Parolayı kullanıcıya özgü rastgele tuz (salt) ve PBKDF2-HMAC-SHA256 ile özetler."""
    saltBytes = os.urandom(PBKDF2_SALT_BYTES)
    digestBytes = hashlib.pbkdf2_hmac(
        "sha256",
        passwordText.encode("utf-8"),
        saltBytes,
        PBKDF2_ITERATIONS,
    )
    return f"{PBKDF2_PREFIX}${PBKDF2_ITERATIONS}${saltBytes.hex()}${digestBytes.hex()}"


def NeedsPasswordRehash(storedHash: str) -> bool:
    """Eski SHA-256 parola özetlerinin PBKDF2 formatına yükseltilmesi gerekip gerekmediğini döner."""
    if not storedHash or not isinstance(storedHash, str):
        return True
    expectedPrefix = f"{PBKDF2_PREFIX}${PBKDF2_ITERATIONS}$"
    return not storedHash.startswith(expectedPrefix)


def VerifyPassword(passwordText: str, storedHash: str) -> bool:
    """Girilen parolanın saklanan PBKDF2 veya eski SHA-256 özeti ile eşleştiğini doğrular."""
    if not storedHash or not isinstance(storedHash, str):
        return False

    if storedHash.startswith(f"{PBKDF2_PREFIX}$"):
        parts = storedHash.split("$")
        if len(parts) != 4:
            return False
        try:
            iterationsCount = int(parts[1])
            saltBytes = bytes.fromhex(parts[2])
            expectedDigestBytes = bytes.fromhex(parts[3])
            derivedBytes = hashlib.pbkdf2_hmac(
                "sha256",
                passwordText.encode("utf-8"),
                saltBytes,
                iterationsCount,
            )
            return hmac.compare_digest(derivedBytes, expectedDigestBytes)
        except Exception:
            return False

    # Eski sürüm statik tuzlu SHA-256 özetleri için geriye dönük uyumlu doğrulama
    legacyHash = hashlib.sha256(f"{LEGACY_STATIC_SALT}:{passwordText}".encode("utf-8")).hexdigest()
    return hmac.compare_digest(legacyHash, storedHash)
