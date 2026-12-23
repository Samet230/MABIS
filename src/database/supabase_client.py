"""ZooID (MABIS) - Supabase Bulut Entegrasyon İstemcisi (Supabase Client).

Supabase Auth (GoTrue) ve PostgreSQL (PostgREST) API'leri ile doğrudan,
güvenli ve harici ağır SDK bağımlılığı olmadan (httpx tabanlı) iletişim kurar.
Ağ kopması durumunda yerel SQLite veritabanına otomatik geri çekilir (fallback).
"""

from typing import Any, Dict, List, Optional
import httpx
from src.utils.config import (
    SUPABASE_KEY,
    SUPABASE_SERVICE_ROLE_KEY,
    SUPABASE_URL,
)
from src.utils.logger import GetLogger

loggerInstance = GetLogger("SupabaseClient")


DEFAULT_CONNECT_TIMEOUT_SEC: float = 1.5
DEFAULT_READ_TIMEOUT_SEC: float = 3.5
DEFAULT_MAX_CONNECTIONS: int = 10
DEFAULT_MAX_KEEPALIVE_CONNECTIONS: int = 5


class SupabaseClient:
    """Supabase Auth, Veritabanı ve Depolama İşlemlerini Yöneten İstemci."""

    def __init__(
        self,
        supabaseUrl: Optional[str] = None,
        supabaseKey: Optional[str] = None,
        timeoutSeconds: float = DEFAULT_READ_TIMEOUT_SEC,
    ) -> None:
        """Supabase bağlantı parametrelerini ve paylaşımlı HTTP havuzu ayarlarını başlatır."""
        self.baseUrl = (supabaseUrl or SUPABASE_URL).rstrip("/")
        self.apiKey = supabaseKey or SUPABASE_SERVICE_ROLE_KEY or SUPABASE_KEY
        self.timeoutSeconds = timeoutSeconds
        self._sharedClient: Optional[httpx.AsyncClient] = None

    def _GetHttpClient(self) -> httpx.AsyncClient:
        """Bağlantı havuzlu ve kısa zaman aşımlı paylaşımlı httpx istemcisini döndürür."""
        if self._sharedClient is None or self._sharedClient.is_closed:
            timeoutConfig = httpx.Timeout(
                connect=DEFAULT_CONNECT_TIMEOUT_SEC,
                read=self.timeoutSeconds,
                write=self.timeoutSeconds,
                pool=DEFAULT_CONNECT_TIMEOUT_SEC,
            )
            connectionLimits = httpx.Limits(
                max_connections=DEFAULT_MAX_CONNECTIONS,
                max_keepalive_connections=DEFAULT_MAX_KEEPALIVE_CONNECTIONS,
            )
            self._sharedClient = httpx.AsyncClient(
                timeout=timeoutConfig,
                limits=connectionLimits,
            )
        return self._sharedClient

    @property
    def isConfigured(self) -> bool:
        """Supabase URL ve API anahtarının tanımlı olup olmadığını kontrol eder."""
        return bool(self.baseUrl and self.apiKey and "supabase.co" in self.baseUrl)

    def _GetHeaders(self, token: Optional[str] = None) -> Dict[str, str]:
        """Supabase REST API çağrıları için standart yetkilendirme başlıklarını oluşturur."""
        headers = {
            "apikey": self.apiKey,
            "Content-Type": "application/json",
            "Prefer": "return=representation",
        }
        if token:
            headers["Authorization"] = f"Bearer {token}"
        else:
            headers["Authorization"] = f"Bearer {self.apiKey}"
        return headers

    # =========================================================================
    # AUTH İŞLEMLERİ (Kullanıcı Kaydı ve Girişi)
    # =========================================================================

    async def SignUp(
        self,
        email: str,
        password: str,
        fullName: str = "",
        role: str = "user",
        barnName: str = "",
    ) -> Dict[str, Any]:
        """Supabase Auth üzerinden yeni kullanıcı hesabı oluşturur."""
        if not self.isConfigured:
            raise ValueError("Supabase yapılandırması (.env) eksik.")

        url = f"{self.baseUrl}/auth/v1/signup"
        payload = {
            "email": email.strip().lower(),
            "password": password,
            "data": {
                "full_name": fullName.strip(),
                "role": role.strip(),
                "barn_name": barnName.strip(),
            },
        }

        try:
            client = self._GetHttpClient()
            response = await client.post(url, json=payload, headers=self._GetHeaders())
            if response.status_code in (200, 201):
                return response.json()
            errorData = response.json() if response.content else {}
            errorMessage = errorData.get("msg") or errorData.get("error_description") or response.text
            raise RuntimeError(f"Kayıt başarısız ({response.status_code}): {errorMessage}")
        except Exception as exception:
            loggerInstance.error(f"Supabase SignUp hatası: {exception}")
            raise

    async def SignInWithPassword(self, email: str, password: str) -> Dict[str, Any]:
        """Supabase Auth üzerinden e-posta ve şifre ile giriş yapar."""
        if not self.isConfigured:
            raise ValueError("Supabase yapılandırması (.env) eksik.")

        url = f"{self.baseUrl}/auth/v1/token?grant_type=password"
        payload = {
            "email": email.strip().lower(),
            "password": password,
        }

        try:
            client = self._GetHttpClient()
            response = await client.post(url, json=payload, headers=self._GetHeaders())
            if response.status_code == 200:
                return response.json()
            errorData = response.json() if response.content else {}
            errorMessage = errorData.get("error_description") or errorData.get("msg") or "Geçersiz e-posta veya şifre."
            raise RuntimeError(f"Giriş başarısız: {errorMessage}")
        except Exception as exception:
            loggerInstance.error(f"Supabase SignIn hatası: {exception}")
            raise

    # =========================================================================
    # VERİTABANI İŞLEMLERİ (PostgreSQL PostgREST)
    # =========================================================================

    async def GetAnimals(self, species: Optional[str] = "cattle") -> List[Dict[str, Any]]:
        """Supabase 'animals' tablosundan filtrelenmiş hayvan listesini çeker."""
        if not self.isConfigured:
            return []

        url = f"{self.baseUrl}/rest/v1/animals?select=*"
        if species:
            url += f"&species=eq.{species.strip().lower()}"

        try:
            client = self._GetHttpClient()
            response = await client.get(url, headers=self._GetHeaders())
            if response.status_code == 200:
                return response.json()
            loggerInstance.warning(f"Supabase GetAnimals yanıt kodu: {response.status_code}")
            return []
        except Exception as exception:
            loggerInstance.warning(f"Supabase GetAnimals ağ hatası: {exception}")
            return []

    async def UpsertAnimal(self, animalData: Dict[str, Any]) -> bool:
        """Supabase 'animals' tablosuna kayıt ekler veya günceller."""
        if not self.isConfigured:
            return False

        url = f"{self.baseUrl}/rest/v1/animals"
        headers = self._GetHeaders()
        headers["Prefer"] = "resolution=merge-duplicates"

        try:
            client = self._GetHttpClient()
            response = await client.post(url, json=animalData, headers=headers)
            return response.status_code in (200, 201)
        except Exception as exception:
            loggerInstance.error(f"Supabase UpsertAnimal hatası: {exception}")
            return False

    async def LogAudit(self, auditData: Dict[str, Any]) -> bool:
        """Supabase 'audit_logs' tablosuna işlem denetim kaydı yazar."""
        if not self.isConfigured:
            return False

        url = f"{self.baseUrl}/rest/v1/audit_logs"
        try:
            client = self._GetHttpClient()
            response = await client.post(url, json=auditData, headers=self._GetHeaders())
            return response.status_code in (200, 201)
        except Exception as exception:
            loggerInstance.warning(f"Supabase LogAudit hatası: {exception}")
            return False

    async def Close(self) -> None:
        """Paylaşımlı httpx bağlantı havuzunu güvenle kapatır."""
        if self._sharedClient is not None and not self._sharedClient.is_closed:
            await self._sharedClient.aclose()
        self._sharedClient = None
