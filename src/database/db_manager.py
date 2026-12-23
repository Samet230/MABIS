import json
import math
import os
from pathlib import Path
import secrets
import sqlite3
import threading
import uuid
from typing import Any, Dict, List, Optional, Set, Tuple, Union
import numpy as np

from src.utils.config import DATA_DIR, VALID_SPECIES
from src.utils.geo_hierarchy import GEO_HIERARCHY_DATA
from src.utils.image_io import ValidateSpecies
from src.utils.logger import GetLogger

loggerInstance = GetLogger("DatabaseManager")

DEFAULT_DATABASE_PATH: Path = DATA_DIR / "database" / "mabis_features.db"
SQLITE_BUSY_TIMEOUT_MS: int = 5000
SQLITE_CACHE_SIZE_KB: int = -16000  # 16 MB bellek önbelleği
NUMERIC_USER_ID_MIN: int = 10_000_000
NUMERIC_USER_ID_RANGE: int = 90_000_000
LEGACY_DEMO_NUMERIC_IDS: Dict[str, str] = {
    "usr_default_vet": "10492801",
    "usr_default_mgr": "10492802",
    "usr_default_muni": "10492803",
}
FALLBACK_CENTER_LATITUDE: float = 40.991
FALLBACK_CENTER_LONGITUDE: float = 29.027
_SCHEMA_INIT_LOCK = threading.Lock()
_INITIALIZED_DB_PATHS: Set[str] = set()
_GALLERY_CACHE_LOCK = threading.RLock()
_SPECIES_GALLERY_CACHE: Dict[Tuple[str, str], List[Tuple[str, np.ndarray, Dict[str, Any]]]] = {}
_SPECIES_GALLERY_CACHE_VERSIONS: Dict[Tuple[str, str], Tuple[int, int, int, int]] = {}
_HYBRID_GALLERY_CACHE: Dict[Tuple[str, str], List[Tuple[str, np.ndarray, Dict[str, Any], Dict[str, np.ndarray]]]] = {}
_HYBRID_GALLERY_CACHE_VERSIONS: Dict[Tuple[str, str], Tuple[int, int, int, int]] = {}


def ShouldSeedDemoData() -> bool:
    """Ortam değişkenine göre başlangıç demo verilerinin eklenip eklenmeyeceğini döndürür."""
    return os.getenv("MABIS_SEED_DEMO", "true").strip().lower() in ("1", "true", "yes")


class DatabaseManager:
    """Hayvan biyometrik öznitelik kayıtlarını SQLite veritabanında saklayan ve yöneten sınıf."""

    def __init__(self, databasePath: Path = DEFAULT_DATABASE_PATH) -> None:
        """Veritabanı yöneticisini başlatır ve tablo şemasını (yol başına tek sefer) oluşturur."""
        self.databasePath = Path(databasePath).resolve()
        self.databasePath.parent.mkdir(parents=True, exist_ok=True)
        pathKey = str(self.databasePath)
        with _SCHEMA_INIT_LOCK:
            if pathKey not in _INITIALIZED_DB_PATHS or not self.databasePath.exists():
                self.InitializeSchema()
                _INITIALIZED_DB_PATHS.add(pathKey)

    def GetConnection(self) -> sqlite3.Connection:
        """WAL modu ve performans PRAGMA'ları ile optimize SQLite bağlantısı oluşturur."""
        databaseConnection = sqlite3.connect(
            str(self.databasePath),
            timeout=SQLITE_BUSY_TIMEOUT_MS / 1000.0,
        )
        try:
            databaseConnection.execute("PRAGMA journal_mode=WAL;")
            databaseConnection.execute("PRAGMA synchronous=NORMAL;")
            databaseConnection.execute(f"PRAGMA busy_timeout={SQLITE_BUSY_TIMEOUT_MS};")
            databaseConnection.execute(f"PRAGMA cache_size={SQLITE_CACHE_SIZE_KB};")
            databaseConnection.execute("PRAGMA temp_store=MEMORY;")
            databaseConnection.execute("PRAGMA foreign_keys=ON;")
        except Exception as pragmaException:
            loggerInstance.warning(f"SQLite PRAGMA yapılandırma uyarısı: {pragmaException}")
        return databaseConnection

    def InitializeSchema(self) -> None:
        """Öznitelik kayıt tablosunu ve indeksleri başlatır."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS animal_records (
                    record_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    animal_id TEXT NOT NULL,
                    species TEXT NOT NULL,
                    feature_bytes BLOB NOT NULL,
                    feature_shape TEXT NOT NULL,
                    feature_dtype TEXT NOT NULL,
                    metadata_json TEXT,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE INDEX IF NOT EXISTS idx_species 
                ON animal_records (species);
                """
            )
            cursorInstance.execute(
                """
                CREATE INDEX IF NOT EXISTS idx_animal_id 
                ON animal_records (animal_id);
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS animal_aux_features (
                    record_id INTEGER NOT NULL,
                    method TEXT NOT NULL,
                    feature_bytes BLOB NOT NULL,
                    feature_shape TEXT NOT NULL,
                    feature_dtype TEXT NOT NULL,
                    PRIMARY KEY (record_id, method)
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE INDEX IF NOT EXISTS idx_aux_method
                ON animal_aux_features (method);
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS audit_logs (
                    log_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    action_type TEXT NOT NULL,
                    animal_id TEXT NOT NULL,
                    species TEXT NOT NULL,
                    operator_id TEXT NOT NULL,
                    details_json TEXT
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE INDEX IF NOT EXISTS idx_audit_animal_id 
                ON audit_logs (animal_id);
                """
            )
            cursorInstance.execute(
                """
                CREATE INDEX IF NOT EXISTS idx_audit_timestamp 
                ON audit_logs (timestamp);
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS users (
                    id TEXT PRIMARY KEY,
                    email TEXT UNIQUE NOT NULL,
                    password_hash TEXT NOT NULL,
                    full_name TEXT,
                    role TEXT DEFAULT 'user',
                    barn_name TEXT,
                    is_manager_applicant INTEGER DEFAULT 0,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE INDEX IF NOT EXISTS idx_users_email 
                ON users (email);
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS manager_applications (
                    applicant_id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    email TEXT NOT NULL,
                    full_name TEXT NOT NULL,
                    manager_type TEXT NOT NULL,
                    manager_type_label TEXT NOT NULL,
                    facility_name TEXT NOT NULL,
                    tax_or_license_number TEXT,
                    application_notes TEXT,
                    status TEXT NOT NULL,
                    admin_response_note TEXT,
                    submitted_at TEXT NOT NULL,
                    reviewed_at TEXT,
                    reviewed_by TEXT,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS citizen_reports (
                    report_id TEXT PRIMARY KEY,
                    tracking_number TEXT UNIQUE NOT NULL,
                    species TEXT NOT NULL,
                    province TEXT NOT NULL,
                    district TEXT NOT NULL,
                    neighborhood TEXT NOT NULL,
                    latitude REAL NOT NULL,
                    longitude REAL NOT NULL,
                    health_status TEXT NOT NULL,
                    notes TEXT,
                    reporter_name TEXT,
                    reporter_phone TEXT,
                    status TEXT NOT NULL,
                    admin_replies_json TEXT DEFAULT '[]',
                    submitted_at TEXT NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS support_tickets (
                    ticket_id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    user_email TEXT NOT NULL,
                    category TEXT NOT NULL,
                    subject TEXT NOT NULL,
                    message TEXT NOT NULL,
                    status TEXT NOT NULL,
                    created_at TEXT NOT NULL
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS map_focus_points (
                    id TEXT PRIMARY KEY,
                    title TEXT NOT NULL,
                    point_type TEXT NOT NULL,
                    latitude REAL NOT NULL,
                    longitude REAL NOT NULL,
                    animal_count INTEGER DEFAULT 0,
                    species TEXT NOT NULL,
                    province TEXT NOT NULL,
                    district TEXT NOT NULL,
                    neighborhood TEXT NOT NULL,
                    status TEXT NOT NULL,
                    details TEXT,
                    visibility TEXT DEFAULT 'public',
                    target_facility_id TEXT,
                    target_facility_ids_json TEXT DEFAULT '[]',
                    target_institution_name TEXT,
                    created_by_user_id TEXT,
                    created_at TEXT,
                    duration_hours INTEGER,
                    expires_at TEXT,
                    tags_json TEXT DEFAULT '[]',
                    image_url TEXT
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS team_users (
                    user_id TEXT PRIMARY KEY,
                    full_name TEXT NOT NULL,
                    email TEXT NOT NULL,
                    role TEXT NOT NULL,
                    account_type TEXT DEFAULT 'individual',
                    location TEXT,
                    avatar_url TEXT
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS team_invitations (
                    id TEXT PRIMARY KEY,
                    sender_id TEXT NOT NULL,
                    sender_name TEXT NOT NULL,
                    sender_type TEXT NOT NULL,
                    recipient_user_id TEXT NOT NULL,
                    recipient_name TEXT NOT NULL,
                    title TEXT NOT NULL,
                    message TEXT NOT NULL,
                    role TEXT NOT NULL,
                    status TEXT NOT NULL,
                    response_note TEXT,
                    created_at TEXT NOT NULL,
                    responded_at TEXT
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS user_profiles (
                    user_id TEXT PRIMARY KEY,
                    full_name TEXT NOT NULL,
                    email TEXT NOT NULL,
                    phone_number TEXT,
                    location TEXT,
                    bio TEXT,
                    sms_enabled INTEGER DEFAULT 1,
                    email_enabled INTEGER DEFAULT 1,
                    push_enabled INTEGER DEFAULT 1,
                    stray_alerts_enabled INTEGER DEFAULT 1,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS facilities (
                    facility_id TEXT PRIMARY KEY,
                    facility_name TEXT NOT NULL,
                    facility_type TEXT DEFAULT 'farm',
                    province TEXT NOT NULL,
                    district TEXT NOT NULL,
                    tax_or_license_number TEXT,
                    description TEXT,
                    phone TEXT,
                    email TEXT,
                    address TEXT,
                    working_hours TEXT,
                    latitude REAL,
                    longitude REAL,
                    map_visible INTEGER DEFAULT 1,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS facility_operations (
                    operation_id TEXT PRIMARY KEY,
                    facility_id TEXT NOT NULL,
                    category TEXT NOT NULL,
                    title TEXT NOT NULL,
                    animal_count INTEGER DEFAULT 0,
                    status TEXT NOT NULL,
                    scheduled_date TEXT NOT NULL,
                    responsible_staff TEXT NOT NULL
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS animal_follows (
                    follow_id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    animal_id TEXT NOT NULL,
                    species TEXT NOT NULL DEFAULT 'cattle',
                    animal_name TEXT DEFAULT '',
                    last_health_status TEXT DEFAULT 'healthy',
                    last_notes TEXT DEFAULT '',
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    UNIQUE(user_id, animal_id)
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS user_notifications (
                    notification_id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    category TEXT NOT NULL,
                    title TEXT NOT NULL,
                    message TEXT NOT NULL,
                    related_animal_id TEXT,
                    related_point_id TEXT,
                    is_read INTEGER DEFAULT 0,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS map_point_replies (
                    reply_id TEXT PRIMARY KEY,
                    point_id TEXT NOT NULL,
                    responder_user_id TEXT NOT NULL,
                    responder_facility_id TEXT,
                    responder_name TEXT NOT NULL,
                    responder_role TEXT NOT NULL,
                    reply_message TEXT NOT NULL,
                    status_update TEXT DEFAULT '',
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """
            )
            cursorInstance.execute(
                """
                CREATE TABLE IF NOT EXISTS facility_location_change_requests (
                    request_id TEXT PRIMARY KEY,
                    facility_id TEXT NOT NULL,
                    requester_user_id TEXT NOT NULL,
                    requester_email TEXT DEFAULT '',
                    facility_name TEXT NOT NULL,
                    current_province TEXT DEFAULT '',
                    current_district TEXT DEFAULT '',
                    current_address TEXT DEFAULT '',
                    current_latitude REAL,
                    current_longitude REAL,
                    requested_province TEXT NOT NULL,
                    requested_district TEXT NOT NULL,
                    requested_address TEXT NOT NULL,
                    requested_latitude REAL NOT NULL,
                    requested_longitude REAL NOT NULL,
                    change_reason TEXT DEFAULT '',
                    status TEXT NOT NULL DEFAULT 'pending_admin_approval',
                    admin_response_note TEXT DEFAULT '',
                    submitted_at TEXT NOT NULL,
                    reviewed_at TEXT,
                    reviewed_by TEXT,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
                """
            )
            migrationColumns = (
                ("map_focus_points", "visibility", "TEXT DEFAULT 'public'"),
                ("map_focus_points", "target_facility_id", "TEXT"),
                ("map_focus_points", "target_facility_ids_json", "TEXT DEFAULT '[]'"),
                ("map_focus_points", "target_institution_name", "TEXT"),
                ("map_focus_points", "created_by_user_id", "TEXT"),
                ("map_focus_points", "created_at", "TEXT"),
                ("map_focus_points", "duration_hours", "INTEGER"),
                ("map_focus_points", "expires_at", "TEXT"),
                ("map_focus_points", "tags_json", "TEXT DEFAULT '[]'"),
                ("map_focus_points", "image_url", "TEXT"),
                ("map_focus_points", "linked_animal_id", "TEXT"),
                ("map_focus_points", "linked_animal_snapshot_json", "TEXT"),
                ("facilities", "latitude", "REAL"),
                ("facilities", "longitude", "REAL"),
                ("facilities", "map_visible", "INTEGER DEFAULT 1"),
                ("manager_applications", "province", "TEXT"),
                ("manager_applications", "district", "TEXT"),
                ("manager_applications", "address", "TEXT"),
                ("manager_applications", "latitude", "REAL"),
                ("manager_applications", "longitude", "REAL"),
            )
            for tableName, columnName, columnSql in migrationColumns:
                self._EnsureColumnExists(cursorInstance, tableName, columnName, columnSql)
            indexDefinitions = (
                ("idx_team_invitations_sender", "team_invitations (sender_id)"),
                ("idx_team_invitations_recipient", "team_invitations (recipient_user_id)"),
                ("idx_support_tickets_user", "support_tickets (user_id)"),
                ("idx_citizen_reports_status_loc", "citizen_reports (status, province, district)"),
                ("idx_map_focus_points_filter", "map_focus_points (species, point_type)"),
                ("idx_map_focus_points_visibility", "map_focus_points (visibility, target_facility_id)"),
                ("idx_map_focus_points_expires", "map_focus_points (expires_at)"),
                ("idx_facility_operations_facility", "facility_operations (facility_id)"),
                ("idx_animal_follows_user", "animal_follows (user_id)"),
                ("idx_animal_follows_animal", "animal_follows (animal_id)"),
                ("idx_user_notifications_user_read", "user_notifications (user_id, is_read)"),
                ("idx_map_point_replies_point", "map_point_replies (point_id)"),
                ("idx_facility_loc_req_status", "facility_location_change_requests (status, facility_id)"),
            )
            for indexName, targetColumns in indexDefinitions:
                cursorInstance.execute(
                    f"CREATE INDEX IF NOT EXISTS {indexName} ON {targetColumns};"
                )
            if ShouldSeedDemoData():
                self._SeedDefaultUsers(cursorInstance)
            databaseConnection.commit()
        except Exception as schemaException:
            loggerInstance.error(f"Veritabanı şema başlatma hatası: {schemaException}")
            raise
        finally:
            databaseConnection.close()

    @staticmethod
    def _EnsureColumnExists(
        cursorInstance: sqlite3.Cursor,
        tableName: str,
        columnName: str,
        columnSql: str,
    ) -> None:
        """Mevcut tabloda belirtilen sütun yoksa güvenli biçimde ALTER TABLE ile ekler."""
        cursorInstance.execute(f"PRAGMA table_info('{tableName}');")
        existingColumns = {row[1] for row in cursorInstance.fetchall()}
        if columnName not in existingColumns:
            cursorInstance.execute(f"ALTER TABLE {tableName} ADD COLUMN {columnName} {columnSql};")

    def _SeedDefaultUsers(self, cursorInstance: sqlite3.Cursor) -> None:
        """Varsayılan veteriner ve yönetici demo kullanıcılarını oluşturur."""
        from src.utils.security import HashPassword
        cursorInstance.execute("SELECT COUNT(*) FROM users;")
        userCount = cursorInstance.fetchone()[0]
        if userCount == 0:
            defaultUsers = [
                (
                    LEGACY_DEMO_NUMERIC_IDS["usr_default_vet"],
                    "ahmet.yilmaz@email.com",
                    HashPassword("password123"),
                    "Ahmet Yılmaz",
                    "veterinarian",
                    "Yeşil Vadi Damızlık Ahırı - AHIR-1042",
                    0,
                ),
                (
                    LEGACY_DEMO_NUMERIC_IDS["usr_default_mgr"],
                    "ciftlik_yoneticisi@toros.com",
                    HashPassword("password123"),
                    "Ahmet Toros",
                    "barn_owner",
                    "Toros Damızlık Sığır Çiftliği",
                    1,
                ),
                (
                    LEGACY_DEMO_NUMERIC_IDS["usr_default_muni"],
                    "barinak_muduru@kadikoy.bel.tr",
                    HashPassword("password123"),
                    "Dr. Sevgi Demir",
                    "municipality",
                    "Kadıköy Belediyesi Geçici Hayvan Bakımevi",
                    1,
                ),
            ]
            cursorInstance.executemany(
                """
                INSERT OR IGNORE INTO users (id, email, password_hash, full_name, role, barn_name, is_manager_applicant)
                VALUES (?, ?, ?, ?, ?, ?, ?);
                """,
                defaultUsers,
            )

    def RegisterAnimal(
        self,
        animalId: str,
        speciesName: str,
        featureVector: np.ndarray,
        metadataDict: Optional[Dict[str, Any]] = None,
        auxFeatures: Optional[Dict[str, np.ndarray]] = None,
    ) -> None:
        """Yeni bir hayvan öznitelik kaydını ve isteğe bağlı yardımcı hibrit tanımlayıcılarını ekler."""
        if not animalId or not isinstance(animalId, str):
            raise ValueError("Geçersiz animalId.")

        if not ValidateSpecies(speciesName):
            raise ValueError(
                f"Geçersiz tür '{speciesName}'. Desteklenenler: {VALID_SPECIES}"
            )

        if featureVector is None:
            raise ValueError("Kaydedilecek öznitelik vektörü None olamaz.")

        if featureVector.size == 0:
            columnCount = featureVector.shape[1] if featureVector.ndim > 1 else 1
            featureVector = np.zeros((1, columnCount), dtype=featureVector.dtype)

        normalizedSpecies = speciesName.strip().lower()
        featureBytes = featureVector.tobytes()
        featureShapeString = json.dumps(list(featureVector.shape))
        featureDtypeString = str(featureVector.dtype)
        metadataJsonString = json.dumps(metadataDict if metadataDict else {}, ensure_ascii=False)

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO animal_records (
                    animal_id, species, feature_bytes, feature_shape, feature_dtype, metadata_json
                ) VALUES (?, ?, ?, ?, ?, ?);
                """,
                (
                    animalId,
                    normalizedSpecies,
                    featureBytes,
                    featureShapeString,
                    featureDtypeString,
                    metadataJsonString,
                ),
            )
            insertedRecordId = int(cursorInstance.lastrowid)
            if auxFeatures:
                from src.features.hybrid_extractor import PackCompactSift

                for auxMethod, auxMatrix in auxFeatures.items():
                    if auxMatrix is None or auxMatrix.size == 0:
                        continue
                    auxBytes, auxShape, auxDtype = PackCompactSift(auxMatrix)
                    cursorInstance.execute(
                        """
                        INSERT OR REPLACE INTO animal_aux_features (
                            record_id, method, feature_bytes, feature_shape, feature_dtype
                        ) VALUES (?, ?, ?, ?, ?);
                        """,
                        (insertedRecordId, auxMethod.strip().lower(), auxBytes, auxShape, auxDtype),
                    )
            cursorInstance.execute(
                """
                INSERT INTO audit_logs (
                    action_type, animal_id, species, operator_id, details_json
                ) VALUES (?, ?, ?, ?, ?);
                """,
                (
                    "REGISTER",
                    animalId,
                    normalizedSpecies,
                    metadataDict.get("operator_id", "system") if metadataDict else "system",
                    metadataJsonString,
                ),
            )
            databaseConnection.commit()
            self.InvalidateRecordsCache(normalizedSpecies)
        except Exception as insertException:
            loggerInstance.error(
                f"Hayvan kaydı eklenemedi ({animalId}, {speciesName}): {insertException}"
            )
            raise
        finally:
            databaseConnection.close()

    def InvalidateRecordsCache(self, speciesName: Optional[str] = None) -> None:
        """Belirtilen veritabanı ve tür için bellek içi biyometrik galeri önbelleğini temizler."""
        dbPathKey = str(self.databasePath)
        with _GALLERY_CACHE_LOCK:
            if speciesName:
                targetKey = (dbPathKey, speciesName.strip().lower())
                _SPECIES_GALLERY_CACHE.pop(targetKey, None)
                _SPECIES_GALLERY_CACHE_VERSIONS.pop(targetKey, None)
                _HYBRID_GALLERY_CACHE.pop(targetKey, None)
                _HYBRID_GALLERY_CACHE_VERSIONS.pop(targetKey, None)
            else:
                keysToDelete = [
                    cacheKey for cacheKey in _SPECIES_GALLERY_CACHE if cacheKey[0] == dbPathKey
                ]
                for cacheKey in keysToDelete:
                    _SPECIES_GALLERY_CACHE.pop(cacheKey, None)
                    _SPECIES_GALLERY_CACHE_VERSIONS.pop(cacheKey, None)
                hybridKeysToDelete = [
                    cacheKey for cacheKey in _HYBRID_GALLERY_CACHE if cacheKey[0] == dbPathKey
                ]
                for cacheKey in hybridKeysToDelete:
                    _HYBRID_GALLERY_CACHE.pop(cacheKey, None)
                    _HYBRID_GALLERY_CACHE_VERSIONS.pop(cacheKey, None)

    def _GetDatabaseFileStamp(self) -> Tuple[int, int, int, int]:
        """SQLite bağlantısı açmadan ana veritabanı ve WAL dosyasının değişim imzasını döndürür."""
        dbPath = Path(self.databasePath)
        walPath = Path(f"{self.databasePath}-wal")
        dbMtime, dbSize = 0, 0
        walMtime, walSize = 0, 0
        try:
            dbStat = dbPath.stat()
            dbMtime, dbSize = dbStat.st_mtime_ns, dbStat.st_size
        except OSError:
            pass
        try:
            walStat = walPath.stat()
            walMtime, walSize = walStat.st_mtime_ns, walStat.st_size
        except OSError:
            pass
        return (dbMtime, dbSize, walMtime, walSize)

    def GetRecordsBySpecies(
        self,
        speciesName: str,
    ) -> List[Tuple[str, np.ndarray, Dict[str, Any]]]:
        """Belirtilen türe ait tüm kayıtlı öznitelikleri dosya imzası kontrollü önbellekten veya SQLite'tan döndürür."""
        if not ValidateSpecies(speciesName):
            raise ValueError(f"Geçersiz tür: {speciesName}")

        normalizedSpecies = speciesName.strip().lower()
        cacheKey = (str(self.databasePath), normalizedSpecies)
        currentVersion = self._GetDatabaseFileStamp()

        with _GALLERY_CACHE_LOCK:
            cachedEntries = _SPECIES_GALLERY_CACHE.get(cacheKey)
            cachedVersion = _SPECIES_GALLERY_CACHE_VERSIONS.get(cacheKey)
            if cachedEntries is not None and cachedVersion == currentVersion:
                return [
                    (animalId, featureArray, dict(metadataDict))
                    for animalId, featureArray, metadataDict in cachedEntries
                ]

        retrievedRecords: List[Tuple[str, np.ndarray, Dict[str, Any]]] = []
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT animal_id, feature_bytes, feature_shape, feature_dtype, metadata_json
                FROM animal_records
                WHERE species = ?;
                """,
                (normalizedSpecies,),
            )
            queryRows = cursorInstance.fetchall()

            for queryRow in queryRows:
                animalId = queryRow[0]
                rawBytes = queryRow[1]
                shapeList = json.loads(queryRow[2])
                dtypeObject = np.dtype(queryRow[3])
                metadataDictionary = json.loads(queryRow[4]) if queryRow[4] else {}

                reconstructedArray = np.frombuffer(rawBytes, dtype=dtypeObject).reshape(
                    tuple(shapeList)
                )
                retrievedRecords.append((animalId, reconstructedArray, metadataDictionary))

            with _GALLERY_CACHE_LOCK:
                _SPECIES_GALLERY_CACHE[cacheKey] = [
                    (animalId, featureArray, dict(metadataDict))
                    for animalId, featureArray, metadataDict in retrievedRecords
                ]
                _SPECIES_GALLERY_CACHE_VERSIONS[cacheKey] = currentVersion

            return retrievedRecords

        except Exception as queryException:
            loggerInstance.error(
                f"Kayıtlar getirilemedi ({speciesName}): {queryException}"
            )
            raise
        finally:
            databaseConnection.close()

    def GetHybridRecordsBySpecies(
        self,
        speciesName: str,
    ) -> List[Tuple[str, np.ndarray, Dict[str, Any], Dict[str, np.ndarray]]]:
        """Belirtilen türe ait ana ORB kaydını ve yardımcı SIFT hibrit özniteliklerini önbellekli döndürür."""
        if not ValidateSpecies(speciesName):
            raise ValueError(f"Geçersiz tür: {speciesName}")

        from src.features.hybrid_extractor import UnpackCompactSift

        normalizedSpecies = speciesName.strip().lower()
        cacheKey = (str(self.databasePath), normalizedSpecies)
        currentVersion = self._GetDatabaseFileStamp()

        with _GALLERY_CACHE_LOCK:
            cachedEntries = _HYBRID_GALLERY_CACHE.get(cacheKey)
            cachedVersion = _HYBRID_GALLERY_CACHE_VERSIONS.get(cacheKey)
            if cachedEntries is not None and cachedVersion == currentVersion:
                return [
                    (animalId, orbArray, dict(metadataDict), dict(auxDict))
                    for animalId, orbArray, metadataDict, auxDict in cachedEntries
                ]

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT record_id, animal_id, feature_bytes, feature_shape, feature_dtype, metadata_json
                FROM animal_records
                WHERE species = ?;
                """,
                (normalizedSpecies,),
            )
            baseRows = cursorInstance.fetchall()

            auxByRecordId: Dict[int, Dict[str, np.ndarray]] = {}
            if baseRows:
                recordIds = [int(row[0]) for row in baseRows]
                placeholders = ",".join("?" for _ in recordIds)
                cursorInstance.execute(
                    f"""
                    SELECT record_id, method, feature_bytes, feature_shape, feature_dtype
                    FROM animal_aux_features
                    WHERE record_id IN ({placeholders});
                    """,
                    tuple(recordIds),
                )
                for auxRow in cursorInstance.fetchall():
                    recId = int(auxRow[0])
                    methodKey = str(auxRow[1]).strip().lower()
                    auxMatrix = UnpackCompactSift(
                        auxRow[2],
                        json.loads(auxRow[3]),
                        str(auxRow[4]),
                    )
                    auxByRecordId.setdefault(recId, {})[methodKey] = auxMatrix

            combinedRecords: List[Tuple[str, np.ndarray, Dict[str, Any], Dict[str, np.ndarray]]] = []
            for baseRow in baseRows:
                recId = int(baseRow[0])
                animalId = baseRow[1]
                orbArray = np.frombuffer(baseRow[2], dtype=np.dtype(baseRow[4])).reshape(
                    tuple(json.loads(baseRow[3]))
                )
                metadataDictionary = json.loads(baseRow[5]) if baseRow[5] else {}
                combinedRecords.append(
                    (animalId, orbArray, metadataDictionary, auxByRecordId.get(recId, {}))
                )

            with _GALLERY_CACHE_LOCK:
                _HYBRID_GALLERY_CACHE[cacheKey] = [
                    (animalId, orbArray, dict(metadataDict), dict(auxDict))
                    for animalId, orbArray, metadataDict, auxDict in combinedRecords
                ]
                _HYBRID_GALLERY_CACHE_VERSIONS[cacheKey] = currentVersion

            return combinedRecords
        except Exception as queryException:
            loggerInstance.error(f"Hibrit kayıtlar getirilemedi ({speciesName}): {queryException}")
            raise
        finally:
            databaseConnection.close()

    def GetHybridRecordsByAnimalId(
        self,
        animalId: str,
        speciesName: Optional[str] = None,
    ) -> List[Tuple[str, np.ndarray, Dict[str, Any], Dict[str, np.ndarray]]]:
        """Belirli bir hayvana ait ana ORB kaydını ve yardımcı SIFT hibrit özniteliklerini döndürür."""
        from src.features.hybrid_extractor import UnpackCompactSift

        cleanAnimalId = animalId.strip()
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if speciesName:
                cursorInstance.execute(
                    """
                    SELECT record_id, animal_id, feature_bytes, feature_shape, feature_dtype, metadata_json
                    FROM animal_records
                    WHERE animal_id = ? AND species = ?;
                    """,
                    (cleanAnimalId, speciesName.strip().lower()),
                )
            else:
                cursorInstance.execute(
                    """
                    SELECT record_id, animal_id, feature_bytes, feature_shape, feature_dtype, metadata_json
                    FROM animal_records
                    WHERE animal_id = ?;
                    """,
                    (cleanAnimalId,),
                )
            baseRows = cursorInstance.fetchall()
            auxByRecordId: Dict[int, Dict[str, np.ndarray]] = {}
            if baseRows:
                recordIds = [int(row[0]) for row in baseRows]
                placeholders = ",".join("?" for _ in recordIds)
                cursorInstance.execute(
                    f"""
                    SELECT record_id, method, feature_bytes, feature_shape, feature_dtype
                    FROM animal_aux_features
                    WHERE record_id IN ({placeholders});
                    """,
                    tuple(recordIds),
                )
                for auxRow in cursorInstance.fetchall():
                    recId = int(auxRow[0])
                    methodKey = str(auxRow[1]).strip().lower()
                    auxByRecordId.setdefault(recId, {})[methodKey] = UnpackCompactSift(
                        auxRow[2],
                        json.loads(auxRow[3]),
                        str(auxRow[4]),
                    )
            return [
                (
                    row[1],
                    np.frombuffer(row[2], dtype=np.dtype(row[4])).reshape(tuple(json.loads(row[3]))),
                    json.loads(row[5]) if row[5] else {},
                    auxByRecordId.get(int(row[0]), {}),
                )
                for row in baseRows
            ]
        finally:
            databaseConnection.close()

    def GetRecordsByAnimalId(
        self,
        animalId: str,
        speciesName: Optional[str] = None,
    ) -> List[Tuple[str, np.ndarray, Dict[str, Any]]]:
        """Belirtilen hayvana ait tüm kayıtlı öznitelikleri döndürür."""
        if not animalId or not isinstance(animalId, str):
            raise ValueError("Geçersiz animalId.")

        retrievedRecords: List[Tuple[str, np.ndarray, Dict[str, Any]]] = []
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if speciesName:
                cursorInstance.execute(
                    """
                    SELECT animal_id, feature_bytes, feature_shape, feature_dtype, metadata_json
                    FROM animal_records
                    WHERE animal_id = ? AND species = ?;
                    """,
                    (animalId.strip(), speciesName.strip().lower()),
                )
            else:
                cursorInstance.execute(
                    """
                    SELECT animal_id, feature_bytes, feature_shape, feature_dtype, metadata_json
                    FROM animal_records
                    WHERE animal_id = ?;
                    """,
                    (animalId.strip(),),
                )
            queryRows = cursorInstance.fetchall()

            for queryRow in queryRows:
                retrievedId = queryRow[0]
                rawBytes = queryRow[1]
                shapeList = json.loads(queryRow[2])
                dtypeObject = np.dtype(queryRow[3])
                metadataDictionary = json.loads(queryRow[4]) if queryRow[4] else {}

                reconstructedArray = np.frombuffer(rawBytes, dtype=dtypeObject).reshape(
                    tuple(shapeList)
                )
                retrievedRecords.append((retrievedId, reconstructedArray, metadataDictionary))

            return retrievedRecords

        except Exception as queryException:
            loggerInstance.error(
                f"Kayıtlar getirilemedi ({animalId}): {queryException}"
            )
            raise
        finally:
            databaseConnection.close()

    def ClearDatabase(self, speciesName: Optional[str] = None) -> None:
        """Veritabanındaki kayıtları temizler."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if speciesName:
                cursorInstance.execute(
                    """
                    DELETE FROM animal_aux_features
                    WHERE record_id IN (SELECT record_id FROM animal_records WHERE species = ?);
                    """,
                    (speciesName.strip().lower(),),
                )
                cursorInstance.execute(
                    "DELETE FROM animal_records WHERE species = ?;",
                    (speciesName.strip().lower(),),
                )
            else:
                cursorInstance.execute("DELETE FROM animal_aux_features;")
                cursorInstance.execute("DELETE FROM animal_records;")
            databaseConnection.commit()
            self.InvalidateRecordsCache(speciesName)
        except Exception as deleteException:
            loggerInstance.error(f"Veritabanı temizleme hatası: {deleteException}")
            raise
        finally:
            databaseConnection.close()

    def CountRecords(self, speciesName: Optional[str] = None) -> int:
        """Kayıtlı hayvan öznitelik sayısını döndürür."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if speciesName:
                cursorInstance.execute(
                    "SELECT COUNT(*) FROM animal_records WHERE species = ?;",
                    (speciesName.strip().lower(),),
                )
            else:
                cursorInstance.execute("SELECT COUNT(*) FROM animal_records;")
            countResult = cursorInstance.fetchone()[0]
            return int(countResult)
        except Exception as countException:
            loggerInstance.error(f"Kayıt sayımı hatası: {countException}")
            return 0
        finally:
            databaseConnection.close()

    def DeleteAnimal(
        self,
        animalId: str,
        speciesName: Optional[str] = None,
        operatorId: str = "system",
        reason: str = "manual_deletion",
    ) -> int:
        """Belirtilen hayvana ait tüm kayıtları siler ve denetim izine kaydeder (FR-10)."""
        if not animalId or not isinstance(animalId, str):
            raise ValueError("Geçersiz animalId.")

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            normalizedSpecies = speciesName.strip().lower() if speciesName else None

            if normalizedSpecies:
                cursorInstance.execute(
                    "SELECT COUNT(*) FROM animal_records WHERE animal_id = ? AND species = ?;",
                    (animalId.strip(), normalizedSpecies),
                )
            else:
                cursorInstance.execute(
                    "SELECT COUNT(*), species FROM animal_records WHERE animal_id = ? GROUP BY species;",
                    (animalId.strip(),),
                )
            rows = cursorInstance.fetchall()
            if not rows:
                return 0

            totalCount = sum(row[0] for row in rows)
            detectedSpecies = normalizedSpecies or (rows[0][1] if rows else "unknown")

            if normalizedSpecies:
                cursorInstance.execute(
                    """
                    DELETE FROM animal_aux_features
                    WHERE record_id IN (
                        SELECT record_id FROM animal_records WHERE animal_id = ? AND species = ?
                    );
                    """,
                    (animalId.strip(), normalizedSpecies),
                )
                cursorInstance.execute(
                    "DELETE FROM animal_records WHERE animal_id = ? AND species = ?;",
                    (animalId.strip(), normalizedSpecies),
                )
            else:
                cursorInstance.execute(
                    """
                    DELETE FROM animal_aux_features
                    WHERE record_id IN (
                        SELECT record_id FROM animal_records WHERE animal_id = ?
                    );
                    """,
                    (animalId.strip(),),
                )
                cursorInstance.execute(
                    "DELETE FROM animal_records WHERE animal_id = ?;",
                    (animalId.strip(),),
                )

            detailsJson = json.dumps({"deletedCount": totalCount, "reason": reason}, ensure_ascii=False)
            cursorInstance.execute(
                """
                INSERT INTO audit_logs (
                    action_type, animal_id, species, operator_id, details_json
                ) VALUES (?, ?, ?, ?, ?);
                """,
                ("DELETE", animalId.strip(), detectedSpecies, operatorId, detailsJson),
            )
            databaseConnection.commit()
            self.InvalidateRecordsCache(normalizedSpecies if normalizedSpecies else None)
            return totalCount
        except Exception as deleteException:
            loggerInstance.error(f"Hayvan silme hatası ({animalId}): {deleteException}")
            raise
        finally:
            databaseConnection.close()

    def UpdateAnimal(
        self,
        animalId: str,
        newAnimalId: Optional[str] = None,
        metadataUpdates: Optional[Dict[str, Any]] = None,
        speciesName: Optional[str] = None,
        operatorId: str = "system",
    ) -> int:
        """Hayvan kimliğini veya meta verilerini günceller ve denetim izine kaydeder (FR-10)."""
        if not animalId or not isinstance(animalId, str):
            raise ValueError("Geçersiz animalId.")

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            normalizedSpecies = speciesName.strip().lower() if speciesName else None

            if normalizedSpecies:
                cursorInstance.execute(
                    "SELECT record_id, species, metadata_json FROM animal_records WHERE animal_id = ? AND species = ?;",
                    (animalId.strip(), normalizedSpecies),
                )
            else:
                cursorInstance.execute(
                    "SELECT record_id, species, metadata_json FROM animal_records WHERE animal_id = ?;",
                    (animalId.strip(),),
                )
            records = cursorInstance.fetchall()
            if not records:
                return 0

            targetAnimalId = newAnimalId.strip() if newAnimalId else animalId.strip()
            detectedSpecies = normalizedSpecies or records[0][1]
            previousMetadata = json.loads(records[0][2]) if records[0][2] else {}
            previousHealth = str(
                previousMetadata.get("healthStatus") or previousMetadata.get("health_status") or "healthy"
            )
            previousNotes = str(previousMetadata.get("notes") or "")
            previousVaccine = str(
                previousMetadata.get("vaccinations") or previousMetadata.get("vaccinationStatus") or ""
            )

            latestMergedMetadata = dict(previousMetadata)
            for recordRow in records:
                recordId = recordRow[0]
                existingMetadata = json.loads(recordRow[2]) if recordRow[2] else {}
                if metadataUpdates:
                    existingMetadata.update(metadataUpdates)
                latestMergedMetadata = existingMetadata
                mergedJson = json.dumps(existingMetadata, ensure_ascii=False)

                cursorInstance.execute(
                    """
                    UPDATE animal_records
                    SET animal_id = ?, metadata_json = ?
                    WHERE record_id = ?;
                    """,
                    (targetAnimalId, mergedJson, recordId),
                )

            if targetAnimalId != animalId.strip():
                cursorInstance.execute(
                    "UPDATE animal_follows SET animal_id = ? WHERE animal_id = ?;",
                    (targetAnimalId, animalId.strip()),
                )

            detailsJson = json.dumps({
                "oldAnimalId": animalId.strip(),
                "newAnimalId": targetAnimalId,
                "metadataUpdates": metadataUpdates or {},
                "affectedRecords": len(records),
            }, ensure_ascii=False)

            cursorInstance.execute(
                """
                INSERT INTO audit_logs (
                    action_type, animal_id, species, operator_id, details_json
                ) VALUES (?, ?, ?, ?, ?);
                """,
                ("UPDATE", targetAnimalId, detectedSpecies, operatorId, detailsJson),
            )
            databaseConnection.commit()
            self.InvalidateRecordsCache(detectedSpecies if detectedSpecies else None)

            newHealth = str(
                latestMergedMetadata.get("healthStatus") or latestMergedMetadata.get("health_status") or "healthy"
            )
            newNotes = str(latestMergedMetadata.get("notes") or "")
            newVaccine = str(
                latestMergedMetadata.get("vaccinations") or latestMergedMetadata.get("vaccinationStatus") or ""
            )
            changeTokens: List[str] = []
            if newHealth != previousHealth:
                changeTokens.append(f"Sağlık durumu '{previousHealth}' -> '{newHealth}' olarak güncellendi")
            if newVaccine != previousVaccine:
                changeTokens.append("Aşı/tedavi bilgisi güncellendi")
            if newNotes != previousNotes and newNotes:
                changeTokens.append(f"Not: {newNotes}")
            elif targetAnimalId != animalId.strip():
                changeTokens.append(f"Kimlik '{animalId.strip()}' -> '{targetAnimalId}' oldu")

            if changeTokens:
                try:
                    self.NotifyAnimalFollowers(
                        animalId=targetAnimalId,
                        changeDescription="; ".join(changeTokens),
                        newHealthStatus=newHealth,
                        newNotes=newNotes,
                    )
                except Exception as notifyException:
                    loggerInstance.warning(f"Takipçi bildirimi oluşturulamadı ({targetAnimalId}): {notifyException}")

            return len(records)
        except Exception as updateException:
            loggerInstance.error(f"Hayvan güncelleme hatası ({animalId}): {updateException}")
            raise
        finally:
            databaseConnection.close()

    def LogAudit(
        self,
        actionType: str,
        animalId: str,
        species: str,
        operatorId: str = "system",
        details: Optional[Dict[str, Any]] = None,
    ) -> None:
        """Harici denetim eylemini (örn. doğrulama, sorgulama) audit log'a kaydeder (FR-10)."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            detailsJson = json.dumps(details or {}, ensure_ascii=False)
            cursorInstance.execute(
                """
                INSERT INTO audit_logs (
                    action_type, animal_id, species, operator_id, details_json
                ) VALUES (?, ?, ?, ?, ?);
                """,
                (actionType.upper(), animalId.strip(), species.strip().lower(), operatorId, detailsJson),
            )
            databaseConnection.commit()
        except Exception as auditException:
            loggerInstance.error(f"Audit log kaydetme hatası: {auditException}")
            raise
        finally:
            databaseConnection.close()

    def GetAuditLogs(
        self,
        animalId: Optional[str] = None,
        actionType: Optional[str] = None,
        limit: int = 100,
    ) -> List[Dict[str, Any]]:
        """Denetim izi (audit log) kayıtlarını listeler (FR-10)."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            queryParts = ["SELECT log_id, timestamp, action_type, animal_id, species, operator_id, details_json FROM audit_logs"]
            whereClauses = []
            params = []

            if animalId:
                whereClauses.append("animal_id = ?")
                params.append(animalId.strip())
            if actionType:
                whereClauses.append("action_type = ?")
                params.append(actionType.strip().upper())

            if whereClauses:
                queryParts.append("WHERE " + " AND ".join(whereClauses))

            queryParts.append("ORDER BY log_id DESC LIMIT ?;")
            params.append(max(1, limit))

            cursorInstance.execute(" ".join(queryParts), tuple(params))
            rows = cursorInstance.fetchall()

            auditList = []
            for row in rows:
                auditList.append({
                    "logId": row[0],
                    "timestamp": row[1],
                    "actionType": row[2],
                    "animalId": row[3],
                    "species": row[4],
                    "operatorId": row[5],
                    "details": json.loads(row[6]) if row[6] else {},
                })
            return auditList
        except Exception as queryException:
            loggerInstance.error(f"Audit logları okunamadı: {queryException}")
            raise
        finally:
            databaseConnection.close()

    def EnsureNumericUserIds(self) -> Dict[str, str]:
        """Sayısal olmayan eski kullanıcı kimliklerini tüm ilişkili tablolarda 8 haneli benzersiz sayısal ID'lere taşır."""
        databaseConnection = self.GetConnection()
        idMapping: Dict[str, str] = {}
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute("SELECT id FROM users;")
            allUserRows = [str(row[0] or "") for row in cursorInstance.fetchall()]
            usedIds: Set[str] = {uid for uid in allUserRows if uid.isdigit() and len(uid) >= 6}
            nonNumericIds = [uid for uid in allUserRows if not uid.isdigit()]
            if not nonNumericIds:
                return {}

            cursorInstance.execute("SELECT user_id FROM user_profiles;")
            for profileRow in cursorInstance.fetchall():
                existingProfileId = str(profileRow[0] or "")
                if existingProfileId.isdigit():
                    usedIds.add(existingProfileId)

            def _AllocateId(oldUserId: str) -> str:
                preferredId = LEGACY_DEMO_NUMERIC_IDS.get(oldUserId)
                if preferredId and preferredId not in usedIds:
                    usedIds.add(preferredId)
                    return preferredId
                for _ in range(64):
                    candidateId = str(NUMERIC_USER_ID_MIN + secrets.randbelow(NUMERIC_USER_ID_RANGE))
                    if candidateId not in usedIds:
                        usedIds.add(candidateId)
                        return candidateId
                raise RuntimeError(f"Benzersiz sayısal kullanıcı kimliği üretilemedi: {oldUserId}")

            for oldId in nonNumericIds:
                if not oldId.strip():
                    continue
                idMapping[oldId] = _AllocateId(oldId)

            if not idMapping:
                return {}

            facilityMapping: Dict[str, str] = {
                f"FAC-{oldId}": f"FAC-{newId}" for oldId, newId in idMapping.items()
            }

            cursorInstance.execute("PRAGMA foreign_keys=OFF;")
            for oldId, newId in idMapping.items():
                oldFacId = f"FAC-{oldId}"
                newFacId = f"FAC-{newId}"
                cursorInstance.execute("UPDATE users SET id = ? WHERE id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE OR IGNORE user_profiles SET user_id = ? WHERE user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE OR IGNORE animal_follows SET user_id = ? WHERE user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE user_notifications SET user_id = ? WHERE user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE map_focus_points SET created_by_user_id = ? WHERE created_by_user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE map_focus_points SET target_facility_id = ? WHERE target_facility_id = ?;", (newFacId, oldFacId))
                cursorInstance.execute("UPDATE map_point_replies SET responder_user_id = ? WHERE responder_user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE map_point_replies SET responder_facility_id = ? WHERE responder_facility_id = ?;", (newFacId, oldFacId))
                cursorInstance.execute("UPDATE OR IGNORE team_users SET user_id = ? WHERE user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE team_invitations SET sender_id = ? WHERE sender_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE team_invitations SET recipient_user_id = ? WHERE recipient_user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE support_tickets SET user_id = ? WHERE user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE manager_applications SET user_id = ? WHERE user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE OR IGNORE facilities SET facility_id = ? WHERE facility_id = ?;", (newFacId, oldFacId))
                cursorInstance.execute("UPDATE facility_operations SET facility_id = ? WHERE facility_id = ?;", (newFacId, oldFacId))
                cursorInstance.execute("UPDATE facility_location_change_requests SET requester_user_id = ? WHERE requester_user_id = ?;", (newId, oldId))
                cursorInstance.execute("UPDATE facility_location_change_requests SET facility_id = ? WHERE facility_id = ?;", (newFacId, oldFacId))
                cursorInstance.execute("UPDATE audit_logs SET operator_id = ? WHERE operator_id = ?;", (newId, oldId))

            cursorInstance.execute("SELECT id, target_facility_ids_json FROM map_focus_points WHERE target_facility_ids_json IS NOT NULL;")
            for pointId, rawIdsJson in cursorInstance.fetchall():
                try:
                    parsedIds = json.loads(rawIdsJson)
                except Exception:
                    continue
                if isinstance(parsedIds, list):
                    updatedIds = [facilityMapping.get(str(fid), str(fid)) for fid in parsedIds]
                    if updatedIds != parsedIds:
                        cursorInstance.execute(
                            "UPDATE map_focus_points SET target_facility_ids_json = ? WHERE id = ?;",
                            (json.dumps(updatedIds), pointId),
                        )

            cursorInstance.execute("SELECT record_id, metadata_json FROM animal_records WHERE metadata_json IS NOT NULL;")
            for recordId, rawMetaJson in cursorInstance.fetchall():
                try:
                    metaDict = json.loads(rawMetaJson)
                except Exception:
                    continue
                if not isinstance(metaDict, dict):
                    continue
                isChanged = False
                ownerVal = str(metaDict.get("ownerUserId") or "").strip()
                if ownerVal in idMapping:
                    metaDict["ownerUserId"] = idMapping[ownerVal]
                    isChanged = True
                facVal = str(metaDict.get("facilityId") or "").strip()
                if facVal in facilityMapping:
                    metaDict["facilityId"] = facilityMapping[facVal]
                    isChanged = True
                if isChanged:
                    cursorInstance.execute(
                        "UPDATE animal_records SET metadata_json = ? WHERE record_id = ?;",
                        (json.dumps(metaDict, ensure_ascii=False), recordId),
                    )

            databaseConnection.commit()
            cursorInstance.execute("PRAGMA foreign_keys=ON;")
            self.InvalidateRecordsCache()
            return idMapping
        except Exception as migrationException:
            databaseConnection.rollback()
            loggerInstance.error(f"Sayısal kullanıcı ID dönüşüm hatası: {migrationException}")
            raise
        finally:
            databaseConnection.close()

    def GenerateUniqueNumericUserId(self) -> str:
        """Yalnızca sayılardan oluşan benzersiz 8 haneli kullanıcı kimliği üretir."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            for _ in range(32):
                candidateId = str(NUMERIC_USER_ID_MIN + secrets.randbelow(NUMERIC_USER_ID_RANGE))
                cursorInstance.execute(
                    """
                    SELECT 1 FROM users WHERE id = ?
                    UNION ALL
                    SELECT 1 FROM user_profiles WHERE user_id = ?
                    LIMIT 1;
                    """,
                    (candidateId, candidateId),
                )
                if cursorInstance.fetchone() is None:
                    return candidateId
            raise RuntimeError("Benzersiz sayısal kullanıcı kimliği üretilemedi.")
        finally:
            databaseConnection.close()

    def RegisterUser(
        self,
        email: str,
        passwordText: str,
        fullName: str = "",
        role: str = "user",
        barnName: str = "",
        isManagerApplicant: bool = False,
    ) -> Dict[str, Any]:
        """Yerel SQLite veritabanında yeni bir kullanıcı oluşturur."""
        from src.utils.security import HashPassword

        cleanEmail = email.strip().lower()
        if not cleanEmail or "@" not in cleanEmail:
            raise ValueError("Geçersiz e-posta adresi.")
        if len(passwordText) < 6:
            raise ValueError("Şifre en az 6 karakter olmalıdır.")

        existing = self.GetUserByEmail(cleanEmail)
        if existing is not None:
            raise ValueError(f"'{cleanEmail}' adresi ile kayıtlı bir kullanıcı zaten mevcut.")

        userId = self.GenerateUniqueNumericUserId()
        passwordHash = HashPassword(passwordText)
        effectiveRole = "pending_admin_approval" if isManagerApplicant else role

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO users (id, email, password_hash, full_name, role, barn_name, is_manager_applicant)
                VALUES (?, ?, ?, ?, ?, ?, ?);
                """,
                (
                    userId,
                    cleanEmail,
                    passwordHash,
                    fullName.strip(),
                    effectiveRole,
                    barnName.strip(),
                    1 if isManagerApplicant else 0,
                ),
            )
            databaseConnection.commit()
            return {
                "id": userId,
                "email": cleanEmail,
                "full_name": fullName.strip(),
                "role": effectiveRole,
                "barn_name": barnName.strip(),
                "is_manager_applicant": isManagerApplicant,
            }
        except Exception as exception:
            loggerInstance.error(f"Yerel kullanıcı kaydı hatası: {exception}")
            raise
        finally:
            databaseConnection.close()

    def SyncExternalUser(
        self,
        userId: str,
        email: str,
        passwordText: str,
        fullName: str = "",
        role: str = "user",
        barnName: str = "",
    ) -> None:
        """Bulut (Supabase) ile doğrulanan kullanıcıyı hızlı sonraki girişler için yerel SQLite'a önbellekler."""
        from src.utils.security import HashPassword

        cleanEmail = email.strip().lower()
        if not cleanEmail or not passwordText:
            return
        passwordHash = HashPassword(passwordText)
        cleanExternalId = (userId or "").strip()
        resolvedNumericId = cleanExternalId if cleanExternalId.isdigit() else self.GenerateUniqueNumericUserId()
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO users (id, email, password_hash, full_name, role, barn_name, is_manager_applicant)
                VALUES (?, ?, ?, ?, ?, ?, 0)
                ON CONFLICT(email) DO UPDATE SET
                    password_hash = excluded.password_hash,
                    full_name = CASE WHEN excluded.full_name != '' THEN excluded.full_name ELSE users.full_name END,
                    role = CASE WHEN excluded.role != '' THEN excluded.role ELSE users.role END,
                    barn_name = CASE WHEN excluded.barn_name != '' THEN excluded.barn_name ELSE users.barn_name END;
                """,
                (
                    resolvedNumericId,
                    cleanEmail,
                    passwordHash,
                    (fullName or "").strip(),
                    (role or "user").strip(),
                    (barnName or "").strip(),
                ),
            )
            databaseConnection.commit()
        except Exception as syncException:
            loggerInstance.warning(f"Yerel kullanıcı önbellek senkronizasyonu atlandı: {syncException}")
        finally:
            databaseConnection.close()

    def AuthenticateUser(self, email: str, passwordText: str) -> Optional[Dict[str, Any]]:
        """E-posta ve şifreyi doğrular, eski özetleri PBKDF2'ye yükseltir ve kullanıcıyı döner."""
        from src.utils.security import HashPassword, NeedsPasswordRehash, VerifyPassword

        cleanEmail = email.strip().lower()
        userRecord = self.GetUserByEmail(cleanEmail)
        if userRecord is None:
            return None

        storedHash = userRecord.get("password_hash")
        if not storedHash or not VerifyPassword(passwordText, storedHash):
            return None

        if NeedsPasswordRehash(storedHash):
            try:
                upgradedHash = HashPassword(passwordText)
                databaseConnection = self.GetConnection()
                try:
                    cursorInstance = databaseConnection.cursor()
                    cursorInstance.execute(
                        "UPDATE users SET password_hash = ? WHERE id = ?;",
                        (upgradedHash, userRecord["id"]),
                    )
                    databaseConnection.commit()
                finally:
                    databaseConnection.close()
            except Exception as rehashError:
                loggerInstance.warning(f"Parola özeti PBKDF2 yükseltmesi atlandı: {rehashError}")

        return {
            "id": userRecord["id"],
            "email": userRecord["email"],
            "full_name": userRecord["full_name"],
            "role": userRecord["role"],
            "barn_name": userRecord["barn_name"],
            "is_manager_applicant": bool(userRecord.get("is_manager_applicant", 0)),
        }

    def GetUserByEmail(self, email: str) -> Optional[Dict[str, Any]]:
        """E-posta adresine göre kullanıcı kaydını döner."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT id, email, password_hash, full_name, role, barn_name, is_manager_applicant, created_at
                FROM users
                WHERE email = ?;
                """,
                (email.strip().lower(),),
            )
            row = cursorInstance.fetchone()
            if row is None:
                return None
            return {
                "id": row[0],
                "email": row[1],
                "password_hash": row[2],
                "full_name": row[3],
                "role": row[4],
                "barn_name": row[5],
                "is_manager_applicant": row[6],
                "created_at": row[7],
            }
        finally:
            databaseConnection.close()

    def GetUserById(self, userId: str) -> Optional[Dict[str, Any]]:
        """Kullanıcı ID'sine göre kaydı döner."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT id, email, password_hash, full_name, role, barn_name, is_manager_applicant, created_at
                FROM users
                WHERE id = ?;
                """,
                (userId.strip(),),
            )
            row = cursorInstance.fetchone()
            if row is None:
                return None
            return {
                "id": row[0],
                "email": row[1],
                "password_hash": row[2],
                "full_name": row[3],
                "role": row[4],
                "barn_name": row[5],
                "is_manager_applicant": row[6],
                "created_at": row[7],
            }
        finally:
            databaseConnection.close()

    def UpdateUserRole(self, identifier: str, newRole: str) -> bool:
        """Kullanıcının veritabanındaki rolünü e-posta veya kullanıcı kimliğine göre günceller."""
        cleanIdentifier = identifier.strip()
        if not cleanIdentifier:
            return False

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                UPDATE users
                SET role = ?
                WHERE id = ? OR LOWER(email) = LOWER(?);
                """,
                (newRole.strip(), cleanIdentifier, cleanIdentifier),
            )
            databaseConnection.commit()
            return cursorInstance.rowcount > 0
        except Exception as updateException:
            loggerInstance.error(f"Kullanıcı rolü güncellenemedi ({identifier}): {updateException}")
            raise
        finally:
            databaseConnection.close()

    def ResolveAuthUser(self, identifier: str) -> Optional[Dict[str, Any]]:
        """Kullanıcı kimliği, e-posta veya profil takma adına göre kayıtlı kullanıcıyı çözümler."""
        cleanIdentifier = (identifier or "").strip()
        if not cleanIdentifier:
            return None

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT id, email, password_hash, full_name, role, barn_name, is_manager_applicant, created_at
                FROM users
                WHERE id = ? OR LOWER(email) = LOWER(?);
                """,
                (cleanIdentifier, cleanIdentifier),
            )
            matchedRow = cursorInstance.fetchone()

            if matchedRow is None and cleanIdentifier.upper() == "USR-104928":
                cursorInstance.execute(
                    """
                    SELECT id, email, password_hash, full_name, role, barn_name, is_manager_applicant, created_at
                    FROM users
                    WHERE id IN (?, 'usr_default_vet') OR LOWER(email) = 'ahmet.yilmaz@email.com';
                    """,
                    (LEGACY_DEMO_NUMERIC_IDS["usr_default_vet"],),
                )
                matchedRow = cursorInstance.fetchone()

            if matchedRow is None:
                cursorInstance.execute(
                    "SELECT email FROM user_profiles WHERE user_id = ?;",
                    (cleanIdentifier,),
                )
                profileEmailRow = cursorInstance.fetchone()
                if profileEmailRow and profileEmailRow[0]:
                    cursorInstance.execute(
                        """
                        SELECT id, email, password_hash, full_name, role, barn_name, is_manager_applicant, created_at
                        FROM users
                        WHERE LOWER(email) = LOWER(?);
                        """,
                        (profileEmailRow[0].strip(),),
                    )
                    matchedRow = cursorInstance.fetchone()

            if matchedRow is None:
                return None

            return {
                "id": matchedRow[0],
                "email": matchedRow[1],
                "password_hash": matchedRow[2],
                "full_name": matchedRow[3],
                "role": matchedRow[4],
                "barn_name": matchedRow[5],
                "is_manager_applicant": matchedRow[6],
                "created_at": matchedRow[7],
            }
        finally:
            databaseConnection.close()

    def VerifyAndUpdateUserPassword(
        self,
        identifier: str,
        currentPassword: str,
        newPassword: str,
    ) -> str:
        """Mevcut parolayı doğrulayarak kullanıcının şifre özetini PBKDF2 ile günceller."""
        from src.utils.security import HashPassword, VerifyPassword

        cleanIdentifier = (identifier or "").strip()
        if not cleanIdentifier or not currentPassword or len(newPassword) < 6:
            return "invalid_input"

        userRecord = self.ResolveAuthUser(cleanIdentifier)
        if userRecord is None:
            return "not_found"

        storedHash = userRecord.get("password_hash") or ""
        if not VerifyPassword(currentPassword, storedHash):
            return "wrong_password"

        newPasswordHash = HashPassword(newPassword)
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                "UPDATE users SET password_hash = ? WHERE id = ?;",
                (newPasswordHash, userRecord["id"]),
            )
            databaseConnection.commit()
            return "updated" if cursorInstance.rowcount > 0 else "not_found"
        except Exception as passwordException:
            loggerInstance.error(f"Şifre güncellenemedi ({identifier}): {passwordException}")
            raise
        finally:
            databaseConnection.close()

    def UpdateUserPassword(self, identifier: str, newPassword: str) -> bool:
        """Kullanıcının yerel SQLite şifre özetini günceller."""
        from src.utils.security import HashPassword

        cleanIdentifier = identifier.strip()
        if not cleanIdentifier or len(newPassword) < 6:
            return False

        userRecord = self.ResolveAuthUser(cleanIdentifier)
        if userRecord is None:
            return False

        newPasswordHash = HashPassword(newPassword)
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                "UPDATE users SET password_hash = ? WHERE id = ?;",
                (newPasswordHash, userRecord["id"]),
            )
            databaseConnection.commit()
            return cursorInstance.rowcount > 0
        except Exception as passwordException:
            loggerInstance.error(f"Şifre güncellenemedi ({identifier}): {passwordException}")
            raise
        finally:
            databaseConnection.close()

    def _EnsureDefaultUserProfile(self, cursorInstance: sqlite3.Cursor) -> None:
        """Varsayılan demo kullanıcı profilini tablo boşsa ekler."""
        cursorInstance.execute("SELECT COUNT(*) FROM user_profiles;")
        profileCount = cursorInstance.fetchone()[0]
        if profileCount == 0:
            cursorInstance.execute(
                """
                INSERT OR IGNORE INTO user_profiles (
                    user_id, full_name, email, phone_number, location, bio,
                    sms_enabled, email_enabled, push_enabled, stray_alerts_enabled
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                """,
                (
                    "USR-104928",
                    "Ahmet Yılmaz",
                    "ahmet.yilmaz@email.com",
                    "+90 532 555 01 24",
                    "Bursa / Türkiye",
                    "Saha Veteriner Sağlık Teknikeri & Biyometrik Kayıt Operatörü",
                    1,
                    1,
                    1,
                    1,
                ),
            )

    def GetUserProfile(self, userId: str = "USR-104928") -> Dict[str, Any]:
        """Kullanıcı profilini ve bildirim tercihlerini veritabanından getirir."""
        cleanUserId = (userId or "USR-104928").strip()
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if cleanUserId == "USR-104928":
                self._EnsureDefaultUserProfile(cursorInstance)
                databaseConnection.commit()

            cursorInstance.execute(
                """
                SELECT user_id, full_name, email, phone_number, location, bio,
                       sms_enabled, email_enabled, push_enabled, stray_alerts_enabled
                FROM user_profiles
                WHERE user_id = ?;
                """,
                (cleanUserId,),
            )
            profileRow = cursorInstance.fetchone()
            if profileRow is None:
                cursorInstance.execute(
                    """
                    SELECT id, full_name, email, barn_name
                    FROM users
                    WHERE id = ?;
                    """,
                    (cleanUserId,),
                )
                userRow = cursorInstance.fetchone()
                if userRow is not None:
                    return {
                        "userId": userRow[0],
                        "fullName": userRow[1] or "MABIS Kullanıcısı",
                        "email": userRow[2],
                        "phoneNumber": None,
                        "location": "Belirtilmedi",
                        "bio": userRow[3] or "Bireysel MABIS Hesabı",
                        "smsEnabled": True,
                        "emailEnabled": True,
                        "pushEnabled": True,
                        "strayAlertsEnabled": True,
                    }

                return {
                    "userId": cleanUserId,
                    "fullName": "MABIS Kullanıcısı",
                    "email": "",
                    "phoneNumber": None,
                    "location": "Belirtilmedi",
                    "bio": None,
                    "smsEnabled": True,
                    "emailEnabled": True,
                    "pushEnabled": True,
                    "strayAlertsEnabled": True,
                }

            return {
                "userId": profileRow[0],
                "fullName": profileRow[1],
                "email": profileRow[2],
                "phoneNumber": profileRow[3],
                "location": profileRow[4] or "Belirtilmedi",
                "bio": profileRow[5],
                "smsEnabled": bool(profileRow[6]),
                "emailEnabled": bool(profileRow[7]),
                "pushEnabled": bool(profileRow[8]),
                "strayAlertsEnabled": bool(profileRow[9]),
            }
        except Exception as profileException:
            loggerInstance.error(f"Kullanıcı profili okunamadı ({cleanUserId}): {profileException}")
            raise
        finally:
            databaseConnection.close()

    def UpsertUserProfile(self, profileData: Dict[str, Any]) -> Dict[str, Any]:
        """Kullanıcı profilini veritabanına kaydeder veya günceller."""
        cleanUserId = str(profileData.get("userId") or "USR-104928").strip()
        existingProfile = self.GetUserProfile(cleanUserId)

        fullName = profileData.get("fullName", existingProfile["fullName"])
        emailAddress = profileData.get("email", existingProfile["email"])
        phoneNumber = (
            profileData["phoneNumber"]
            if profileData.get("phoneNumber") is not None
            else existingProfile.get("phoneNumber")
        )
        locationText = (
            profileData["location"]
            if profileData.get("location") is not None
            else existingProfile.get("location", "Bursa / Türkiye")
        )
        bioText = (
            profileData["bio"]
            if profileData.get("bio") is not None
            else existingProfile.get("bio")
        )

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO user_profiles (
                    user_id, full_name, email, phone_number, location, bio,
                    sms_enabled, email_enabled, push_enabled, stray_alerts_enabled, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT(user_id) DO UPDATE SET
                    full_name = excluded.full_name,
                    email = excluded.email,
                    phone_number = excluded.phone_number,
                    location = excluded.location,
                    bio = excluded.bio,
                    updated_at = CURRENT_TIMESTAMP;
                """,
                (
                    cleanUserId,
                    fullName,
                    emailAddress,
                    phoneNumber,
                    locationText,
                    bioText,
                    1 if existingProfile["smsEnabled"] else 0,
                    1 if existingProfile["emailEnabled"] else 0,
                    1 if existingProfile["pushEnabled"] else 0,
                    1 if existingProfile["strayAlertsEnabled"] else 0,
                ),
            )
            databaseConnection.commit()
            return self.GetUserProfile(cleanUserId)
        except Exception as upsertException:
            loggerInstance.error(f"Kullanıcı profili kaydedilemedi ({cleanUserId}): {upsertException}")
            raise
        finally:
            databaseConnection.close()

    def UpdateNotificationPreferences(
        self,
        userId: str,
        smsEnabled: bool,
        emailEnabled: bool,
        pushEnabled: bool,
        strayAlertsEnabled: bool,
    ) -> Dict[str, Any]:
        """Kullanıcının bildirim tercihlerini SQLite veritabanında günceller."""
        cleanUserId = (userId or "USR-104928").strip()
        existingProfile = self.GetUserProfile(cleanUserId)

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO user_profiles (
                    user_id, full_name, email, phone_number, location, bio,
                    sms_enabled, email_enabled, push_enabled, stray_alerts_enabled, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT(user_id) DO UPDATE SET
                    sms_enabled = excluded.sms_enabled,
                    email_enabled = excluded.email_enabled,
                    push_enabled = excluded.push_enabled,
                    stray_alerts_enabled = excluded.stray_alerts_enabled,
                    updated_at = CURRENT_TIMESTAMP;
                """,
                (
                    cleanUserId,
                    existingProfile["fullName"],
                    existingProfile["email"],
                    existingProfile.get("phoneNumber"),
                    existingProfile.get("location", "Bursa / Türkiye"),
                    existingProfile.get("bio"),
                    1 if smsEnabled else 0,
                    1 if emailEnabled else 0,
                    1 if pushEnabled else 0,
                    1 if strayAlertsEnabled else 0,
                ),
            )
            databaseConnection.commit()
            return self.GetUserProfile(cleanUserId)
        except Exception as prefException:
            loggerInstance.error(f"Bildirim tercihleri güncellenemedi ({cleanUserId}): {prefException}")
            raise
        finally:
            databaseConnection.close()

    def _EnsureDefaultFacility(self, cursorInstance: sqlite3.Cursor) -> None:
        """Varsayılan tesis kaydını tablo boşsa ekler."""
        cursorInstance.execute("SELECT COUNT(*) FROM facilities;")
        facilityCount = cursorInstance.fetchone()[0]
        if facilityCount == 0:
            cursorInstance.execute(
                """
                INSERT OR IGNORE INTO facilities (
                    facility_id, facility_name, facility_type, province, district,
                    tax_or_license_number, description, phone, email, address, working_hours
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                """,
                (
                    "FAC-1042",
                    "Yeşil Vadi Damızlık Çiftliği",
                    "farm",
                    "Bursa",
                    "Nilüfer",
                    "VRG-98412-TR",
                    "Büyükbaş damızlık sığır yetiştiriciliği ve biyometrik burun deseni tescil merkezi.",
                    "+90 224 444 16 00",
                    "iletisim@yesilvadi.com.tr",
                    "Alaaddinbey Mah. Çiftlik Yolu No: 12, Nilüfer / Bursa",
                    "08:30 - 18:00 (Hafta içi & Cumartesi)",
                ),
            )

    def GetFacility(self, facilityId: str = "FAC-1042") -> Dict[str, Any]:
        """Tesis/kurum bilgilerini SQLite veritabanından getirir."""
        cleanFacilityId = (facilityId or "FAC-1042").strip()
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if cleanFacilityId == "FAC-1042":
                self._EnsureDefaultFacility(cursorInstance)
                databaseConnection.commit()

            cursorInstance.execute(
                """
                SELECT facility_id, facility_name, facility_type, province, district,
                       tax_or_license_number, description, phone, email, address, working_hours,
                       COALESCE(map_visible, 1), latitude, longitude
                FROM facilities
                WHERE facility_id = ?;
                """,
                (cleanFacilityId,),
            )
            facilityRow = cursorInstance.fetchone()
            if facilityRow is None:
                linkedUserId = (
                    cleanFacilityId[4:].strip()
                    if cleanFacilityId.upper().startswith("FAC-")
                    else cleanFacilityId
                )
                cursorInstance.execute(
                    """
                    SELECT barn_name, email, role
                    FROM users
                    WHERE id = ?;
                    """,
                    (linkedUserId,),
                )
                ownerRow = cursorInstance.fetchone()
                if ownerRow is not None:
                    ownerRole = str(ownerRow[2] or "farm").lower()
                    inferredType = "municipality" if "muni" in ownerRole else "farm"
                    return {
                        "facilityId": cleanFacilityId,
                        "facilityName": ownerRow[0] or "Kurumsal Hesap",
                        "facilityType": inferredType,
                        "province": "Belirtilmedi",
                        "district": "Merkez",
                        "taxOrLicenseNumber": None,
                        "description": None,
                        "phone": None,
                        "email": ownerRow[1],
                        "address": None,
                        "workingHours": "08:30 - 17:30",
                        "isMapVisible": True,
                        "latitude": None,
                        "longitude": None,
                    }

                return {
                    "facilityId": cleanFacilityId,
                    "facilityName": "Kurumsal Tesis",
                    "facilityType": "farm",
                    "province": "Belirtilmedi",
                    "district": "Merkez",
                    "taxOrLicenseNumber": None,
                    "description": None,
                    "phone": None,
                    "email": None,
                    "address": None,
                    "workingHours": "08:30 - 17:30",
                    "isMapVisible": True,
                    "latitude": None,
                    "longitude": None,
                }

            return {
                "facilityId": facilityRow[0],
                "facilityName": facilityRow[1],
                "facilityType": facilityRow[2] or "farm",
                "province": facilityRow[3] or "Belirtilmedi",
                "district": facilityRow[4] or "Merkez",
                "taxOrLicenseNumber": facilityRow[5],
                "description": facilityRow[6],
                "phone": facilityRow[7],
                "email": facilityRow[8],
                "address": facilityRow[9],
                "workingHours": facilityRow[10] or "08:30 - 17:30",
                "isMapVisible": bool(facilityRow[11]),
                "latitude": float(facilityRow[12]) if facilityRow[12] is not None else None,
                "longitude": float(facilityRow[13]) if facilityRow[13] is not None else None,
            }
        except Exception as facilityException:
            loggerInstance.error(f"Tesis bilgisi okunamadı ({cleanFacilityId}): {facilityException}")
            raise
        finally:
            databaseConnection.close()

    def UpsertFacility(self, facilityData: Dict[str, Any]) -> Dict[str, Any]:
        """Tesis temel bilgilerini veritabanında günceller."""
        cleanFacilityId = str(facilityData.get("facilityId") or "FAC-1042").strip()
        existingFacility = self.GetFacility(cleanFacilityId)

        facilityName = facilityData.get("facilityName", existingFacility["facilityName"])
        facilityType = facilityData.get("facilityType", existingFacility["facilityType"])
        provinceName = facilityData.get("province", existingFacility["province"])
        districtName = facilityData.get("district", existingFacility["district"])
        taxOrLicenseNumber = (
            facilityData["taxOrLicenseNumber"]
            if facilityData.get("taxOrLicenseNumber") is not None
            else existingFacility.get("taxOrLicenseNumber")
        )
        descriptionText = (
            facilityData["description"]
            if facilityData.get("description") is not None
            else existingFacility.get("description")
        )
        isMapVisibleFlag = (
            1
            if bool(
                facilityData["isMapVisible"]
                if facilityData.get("isMapVisible") is not None
                else existingFacility.get("isMapVisible", True)
            )
            else 0
        )
        latitudeValue = (
            float(facilityData["latitude"])
            if facilityData.get("latitude") is not None
            else existingFacility.get("latitude")
        )
        longitudeValue = (
            float(facilityData["longitude"])
            if facilityData.get("longitude") is not None
            else existingFacility.get("longitude")
        )
        addressValue = (
            facilityData["address"]
            if facilityData.get("address") is not None
            else existingFacility.get("address")
        )
        emailValue = (
            facilityData["email"]
            if facilityData.get("email") is not None
            else existingFacility.get("email")
        )
        phoneValue = (
            facilityData["phone"]
            if facilityData.get("phone") is not None
            else existingFacility.get("phone")
        )

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO facilities (
                    facility_id, facility_name, facility_type, province, district,
                    tax_or_license_number, description, phone, email, address, working_hours,
                    latitude, longitude, map_visible, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT(facility_id) DO UPDATE SET
                    facility_name = excluded.facility_name,
                    facility_type = excluded.facility_type,
                    province = excluded.province,
                    district = excluded.district,
                    tax_or_license_number = excluded.tax_or_license_number,
                    description = excluded.description,
                    phone = COALESCE(excluded.phone, facilities.phone),
                    email = COALESCE(excluded.email, facilities.email),
                    address = COALESCE(excluded.address, facilities.address),
                    latitude = COALESCE(excluded.latitude, facilities.latitude),
                    longitude = COALESCE(excluded.longitude, facilities.longitude),
                    map_visible = excluded.map_visible,
                    updated_at = CURRENT_TIMESTAMP;
                """,
                (
                    cleanFacilityId,
                    facilityName,
                    facilityType,
                    provinceName,
                    districtName,
                    taxOrLicenseNumber,
                    descriptionText,
                    phoneValue,
                    emailValue,
                    addressValue,
                    existingFacility.get("workingHours"),
                    latitudeValue,
                    longitudeValue,
                    isMapVisibleFlag,
                ),
            )
            databaseConnection.commit()
            return self.GetFacility(cleanFacilityId)
        except Exception as facilityUpsertException:
            loggerInstance.error(f"Tesis bilgisi güncellenemedi ({cleanFacilityId}): {facilityUpsertException}")
            raise
        finally:
            databaseConnection.close()

    def UpdateFacilityContact(self, contactData: Dict[str, Any]) -> Dict[str, Any]:
        """Tesis adres ve iletişim bilgilerini veritabanında günceller."""
        cleanFacilityId = str(contactData.get("facilityId") or "FAC-1042").strip()
        existingFacility = self.GetFacility(cleanFacilityId)

        phoneText = contactData.get("phone", existingFacility.get("phone"))
        emailText = contactData.get("email", existingFacility.get("email"))
        addressText = contactData.get("address", existingFacility.get("address"))
        workingHoursText = (
            contactData["workingHours"]
            if contactData.get("workingHours") is not None
            else existingFacility.get("workingHours", "08:30 - 17:30")
        )

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO facilities (
                    facility_id, facility_name, facility_type, province, district,
                    tax_or_license_number, description, phone, email, address, working_hours, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT(facility_id) DO UPDATE SET
                    phone = excluded.phone,
                    email = excluded.email,
                    address = excluded.address,
                    working_hours = excluded.working_hours,
                    updated_at = CURRENT_TIMESTAMP;
                """,
                (
                    cleanFacilityId,
                    existingFacility["facilityName"],
                    existingFacility["facilityType"],
                    existingFacility["province"],
                    existingFacility["district"],
                    existingFacility.get("taxOrLicenseNumber"),
                    existingFacility.get("description"),
                    phoneText,
                    emailText,
                    addressText,
                    workingHoursText,
                ),
            )
            databaseConnection.commit()
            return self.GetFacility(cleanFacilityId)
        except Exception as contactException:
            loggerInstance.error(f"Tesis iletişimi güncellenemedi ({cleanFacilityId}): {contactException}")
            raise
        finally:
            databaseConnection.close()

    def _EnsureDefaultFacilityOperations(self, cursorInstance: sqlite3.Cursor) -> None:
        """Demo tesis FAC-1042 için başlangıç operasyon kayıtlarını tablo boşsa ekler."""
        cursorInstance.execute(
            "SELECT COUNT(*) FROM facility_operations WHERE facility_id = 'FAC-1042';"
        )
        if cursorInstance.fetchone()[0] > 0:
            return

        defaultRows = [
            ("OP-841", "FAC-1042", "active", "Büyükbaş Burun Deseni Tescil Protokolü", 8, "in_progress", "Bugün, 14:00", "Dr. Mehmet Can"),
            ("OP-842", "FAC-1042", "active", "Şap ve Çiçek Aşısı Saha Uygulaması", 24, "scheduled", "Yarın, 09:30", "Ahmet Yılmaz"),
            ("OP-843", "FAC-1042", "active", "Karantina Bölgesi Sağlık Muayenesi", 3, "in_progress", "14.10.2026", "Dr. Sevgi Demir"),
            ("OP-844", "FAC-1042", "active", "Kulak Küpesi & Çip Entegrasyon Kontrolü", 15, "scheduled", "16.10.2026", "Saha Ekibi"),
            ("HL-101", "FAC-1042", "health", "Laktasyon Dönemi Rutin Biyokimya", 12, "scheduled", "15.10.2026", "Dr. Mehmet Can"),
            ("HL-102", "FAC-1042", "health", "Genç Buzağı Solunum Yolu Tarama", 6, "scheduled", "18.10.2026", "Ahmet Yılmaz"),
            ("HL-103", "FAC-1042", "health", "Tırnak Bakımı ve Genel Kondisyon Muayenesi", 18, "scheduled", "20.10.2026", "Veteriner Sağlık Ekibi"),
        ]
        cursorInstance.executemany(
            """
            INSERT OR IGNORE INTO facility_operations (
                operation_id, facility_id, category, title, animal_count, status, scheduled_date, responsible_staff
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?);
            """,
            defaultRows,
        )

    def GetFacilityOperations(self, facilityId: str) -> Tuple[List[Dict[str, Any]], List[Dict[str, Any]]]:
        """Belirtilen tesise özel aktif operasyon ve sağlık kontrollerini SQLite üzerinden getirir."""
        cleanFacilityId = (facilityId or "").strip()
        activeOps: List[Dict[str, Any]] = []
        healthChecks: List[Dict[str, Any]] = []

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if cleanFacilityId == "FAC-1042" and ShouldSeedDemoData():
                self._EnsureDefaultFacilityOperations(cursorInstance)
                databaseConnection.commit()

            cursorInstance.execute(
                """
                SELECT operation_id, category, title, animal_count, status, scheduled_date, responsible_staff
                FROM facility_operations
                WHERE facility_id = ?
                ORDER BY operation_id ASC;
                """,
                (cleanFacilityId,),
            )
            for opRow in cursorInstance.fetchall():
                itemDict = {
                    "operationId": opRow[0],
                    "title": opRow[2],
                    "animalCount": int(opRow[3]),
                    "status": opRow[4],
                    "scheduledDate": opRow[5],
                    "responsibleStaff": opRow[6],
                }
                if str(opRow[1]).lower() == "health":
                    healthChecks.append(itemDict)
                else:
                    activeOps.append(itemDict)
            return activeOps, healthChecks
        finally:
            databaseConnection.close()

    def UpdateFacilityMapVisibility(self, facilityId: str, isMapVisible: bool) -> Dict[str, Any]:
        """Kurumun harita görünürlüğünü ve bildirim alıcısı olarak seçilebilirliğini günceller."""
        cleanFacilityId = (facilityId or "FAC-1042").strip()
        existingFacility = self.GetFacility(cleanFacilityId)
        updatedPayload = dict(existingFacility)
        updatedPayload["facilityId"] = cleanFacilityId
        updatedPayload["isMapVisible"] = bool(isMapVisible)
        return self.UpsertFacility(updatedPayload)

    def UpdateFacilityApprovedLocation(
        self,
        facilityId: str,
        province: str,
        district: str,
        address: str,
        latitude: Optional[float],
        longitude: Optional[float],
        facilityName: Optional[str] = None,
        facilityType: Optional[str] = None,
        email: Optional[str] = None,
        taxOrLicenseNumber: Optional[str] = None,
    ) -> Dict[str, Any]:
        """Root onayı veya ilk kayıt onayıyla kurumun canlı konum ve adres bilgisini günceller."""
        cleanFacilityId = (facilityId or "FAC-1042").strip()
        existingFacility = self.GetFacility(cleanFacilityId)
        mergedFacilityName = (facilityName or existingFacility["facilityName"] or "Kurumsal Tesis").strip()
        mergedFacilityType = (facilityType or existingFacility["facilityType"] or "farm").strip()
        mergedEmail = email if email is not None else existingFacility.get("email")
        mergedTax = (
            taxOrLicenseNumber
            if taxOrLicenseNumber is not None
            else existingFacility.get("taxOrLicenseNumber")
        )
        ownerUserId = (
            self.ResolveFacilityOwnerUserId(cleanFacilityId) or LEGACY_DEMO_NUMERIC_IDS["usr_default_vet"]
            if cleanFacilityId == "FAC-1042"
            else (cleanFacilityId[4:].strip() if cleanFacilityId.upper().startswith("FAC-") else cleanFacilityId)
        )

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO facilities (
                    facility_id, facility_name, facility_type, province, district,
                    tax_or_license_number, description, phone, email, address, working_hours,
                    latitude, longitude, map_visible, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT(facility_id) DO UPDATE SET
                    facility_name = excluded.facility_name,
                    facility_type = excluded.facility_type,
                    province = excluded.province,
                    district = excluded.district,
                    tax_or_license_number = COALESCE(excluded.tax_or_license_number, facilities.tax_or_license_number),
                    email = COALESCE(excluded.email, facilities.email),
                    address = excluded.address,
                    latitude = excluded.latitude,
                    longitude = excluded.longitude,
                    updated_at = CURRENT_TIMESTAMP;
                """,
                (
                    cleanFacilityId,
                    mergedFacilityName,
                    mergedFacilityType,
                    province.strip(),
                    district.strip(),
                    mergedTax,
                    existingFacility.get("description"),
                    existingFacility.get("phone"),
                    mergedEmail,
                    address.strip(),
                    existingFacility.get("workingHours") or "08:30 - 17:30",
                    float(latitude) if latitude is not None else existingFacility.get("latitude"),
                    float(longitude) if longitude is not None else existingFacility.get("longitude"),
                    1 if existingFacility.get("isMapVisible", True) else 0,
                ),
            )
            if latitude is not None and longitude is not None:
                # Kurumun mevcut sabit harita pinlerini yeni onaylı konuma senkronize et
                cursorInstance.execute(
                    """
                    UPDATE map_focus_points
                    SET latitude = ?, longitude = ?, province = ?, district = ?, neighborhood = ?
                    WHERE point_type IN ('municipality', 'vet_clinic', 'shelter', 'barn', 'pasture')
                      AND (target_facility_id = ? OR created_by_user_id = ?);
                    """,
                    (
                        float(latitude),
                        float(longitude),
                        province.strip(),
                        district.strip(),
                        address.strip()[:80],
                        cleanFacilityId,
                        ownerUserId,
                    ),
                )
            databaseConnection.commit()
            return self.GetFacility(cleanFacilityId)
        except Exception as approvedLocError:
            loggerInstance.error(f"Onaylı tesis konumu güncellenemedi ({cleanFacilityId}): {approvedLocError}")
            raise
        finally:
            databaseConnection.close()

    def GetMappedFacilities(self, onlyMapVisible: bool = True) -> List[Dict[str, Any]]:
        """Harita koordinatı (latitude/longitude) tanımlı kurumsal tesisleri döner."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            querySql = """
                SELECT facility_id, facility_name, facility_type, province, district,
                       phone, email, address, working_hours, latitude, longitude, COALESCE(map_visible, 1)
                FROM facilities
                WHERE latitude IS NOT NULL AND longitude IS NOT NULL
            """
            if onlyMapVisible:
                querySql += " AND COALESCE(map_visible, 1) = 1"
            querySql += ";"
            cursorInstance.execute(querySql)
            results: List[Dict[str, Any]] = []
            for rowItem in cursorInstance.fetchall():
                results.append(
                    {
                        "facilityId": str(rowItem[0]),
                        "facilityName": str(rowItem[1] or "Kurumsal Tesis"),
                        "facilityType": str(rowItem[2] or "farm").lower(),
                        "province": str(rowItem[3] or "Belirtilmedi"),
                        "district": str(rowItem[4] or "Merkez"),
                        "phone": rowItem[5],
                        "email": rowItem[6],
                        "address": rowItem[7],
                        "workingHours": rowItem[8] or "08:30 - 17:30",
                        "latitude": float(rowItem[9]),
                        "longitude": float(rowItem[10]),
                        "isMapVisible": bool(rowItem[11]),
                    }
                )
            return results
        finally:
            databaseConnection.close()

    def ResolveFacilityOwnerUserId(self, facilityId: str) -> Optional[str]:
        """Tesis kimliğinden sahip kullanıcının user_id değerini çözer."""
        cleanFacilityId = (facilityId or "").strip()
        if cleanFacilityId == "FAC-1042":
            databaseConnection = self.GetConnection()
            try:
                cursorInstance = databaseConnection.cursor()
                cursorInstance.execute(
                    "SELECT id FROM users WHERE LOWER(email) = 'ahmet.yilmaz@email.com' OR id IN (?, 'usr_default_vet') LIMIT 1;",
                    (LEGACY_DEMO_NUMERIC_IDS["usr_default_vet"],),
                )
                vetRow = cursorInstance.fetchone()
                return str(vetRow[0]) if vetRow and vetRow[0] else LEGACY_DEMO_NUMERIC_IDS["usr_default_vet"]
            finally:
                databaseConnection.close()
        candidateUserId = (
            cleanFacilityId[4:].strip()
            if cleanFacilityId.upper().startswith("FAC-")
            else cleanFacilityId
        )
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute("SELECT id FROM users WHERE id = ? LIMIT 1;", (candidateUserId,))
            userRow = cursorInstance.fetchone()
            if userRow and userRow[0]:
                return str(userRow[0])
            cursorInstance.execute(
                "SELECT email FROM facilities WHERE facility_id = ? LIMIT 1;",
                (cleanFacilityId,),
            )
            facRow = cursorInstance.fetchone()
            if facRow and facRow[0]:
                cursorInstance.execute(
                    "SELECT id FROM users WHERE LOWER(email) = LOWER(?) LIMIT 1;",
                    (str(facRow[0]).strip(),),
                )
                matchedUser = cursorInstance.fetchone()
                if matchedUser and matchedUser[0]:
                    return str(matchedUser[0])
            return candidateUserId or None
        finally:
            databaseConnection.close()

    def GetHiddenFacilitiesAndOwners(self) -> Tuple[set[str], set[str]]:
        """Harita görünürlüğü kapalı (map_visible=0) olan tesis ve sahip kullanıcı kimliklerini döner."""
        databaseConnection = self.GetConnection()
        hiddenFacilityIds: set[str] = set()
        hiddenOwnerUserIds: set[str] = set()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT facility_id, email
                FROM facilities
                WHERE COALESCE(map_visible, 1) = 0;
                """
            )
            hiddenEmails: List[str] = []
            for rowItem in cursorInstance.fetchall():
                facId = str(rowItem[0] or "").strip()
                facEmail = str(rowItem[1] or "").strip().lower()
                if facId:
                    hiddenFacilityIds.add(facId)
                    if facId == "FAC-1042":
                        hiddenOwnerUserIds.add("usr_default_vet")
                        hiddenOwnerUserIds.add(LEGACY_DEMO_NUMERIC_IDS["usr_default_vet"])
                    elif facId.upper().startswith("FAC-") and len(facId) > 4:
                        hiddenOwnerUserIds.add(facId[4:].strip())
                if facEmail:
                    hiddenEmails.append(facEmail)

            if hiddenEmails:
                placeholders = ", ".join(["?"] * len(hiddenEmails))
                cursorInstance.execute(
                    f"SELECT id FROM users WHERE LOWER(email) IN ({placeholders});",
                    tuple(hiddenEmails),
                )
                for userRow in cursorInstance.fetchall():
                    if userRow[0]:
                        hiddenOwnerUserIds.add(str(userRow[0]).strip())
            return hiddenFacilityIds, hiddenOwnerUserIds
        finally:
            databaseConnection.close()

    def GetRegisteredInstitutions(self, onlyMapVisible: bool = True) -> List[Dict[str, Any]]:
        """Sistemde kayıtlı kurumsal tesis ve kullanıcı hesaplarını döner (varsayılan: haritada görünür olanlar)."""
        databaseConnection = self.GetConnection()
        institutionsById: Dict[str, Dict[str, Any]] = {}
        hiddenFacilityIds: set[str] = set()
        hiddenEmails: set[str] = set()
        try:
            cursorInstance = databaseConnection.cursor()
            if ShouldSeedDemoData():
                self._EnsureDefaultFacility(cursorInstance)
                databaseConnection.commit()

            cursorInstance.execute(
                """
                SELECT facility_id, facility_name, facility_type, province, district,
                       phone, email, address, latitude, longitude, COALESCE(map_visible, 1)
                FROM facilities;
                """
            )
            for facilityRow in cursorInstance.fetchall():
                facId = facilityRow[0]
                isVisible = bool(facilityRow[10])
                facEmail = str(facilityRow[6] or "").strip().lower()
                if not isVisible:
                    hiddenFacilityIds.add(facId)
                    if facEmail:
                        hiddenEmails.add(facEmail)
                    if onlyMapVisible:
                        continue
                institutionsById[facId] = {
                    "institutionId": facId,
                    "name": facilityRow[1],
                    "institutionType": (facilityRow[2] or "farm").lower(),
                    "province": facilityRow[3] or "Belirtilmedi",
                    "district": facilityRow[4] or "Merkez",
                    "phone": facilityRow[5],
                    "email": facilityRow[6],
                    "address": facilityRow[7],
                    "latitude": facilityRow[8],
                    "longitude": facilityRow[9],
                    "isMapVisible": isVisible,
                }

            corporateRoles = ("municipality", "farm_manager", "barn_owner", "veterinarian", "vet_clinic", "shelter")
            cursorInstance.execute(
                """
                SELECT u.id, u.full_name, u.email, u.role, u.barn_name, p.location
                FROM users u
                LEFT JOIN user_profiles p ON p.user_id = u.id
                WHERE LOWER(u.role) IN (?, ?, ?, ?, ?, ?);
                """,
                corporateRoles,
            )
            existingEmails = {
                str(item.get("email") or "").strip().lower()
                for item in institutionsById.values()
                if item.get("email")
            }
            for userRow in cursorInstance.fetchall():
                userId = userRow[0]
                userEmail = str(userRow[2] or "").strip().lower()
                resolvedFacilityId = (
                    "FAC-1042"
                    if userId in ("usr_default_vet", LEGACY_DEMO_NUMERIC_IDS["usr_default_vet"])
                    or userEmail == "ahmet.yilmaz@email.com"
                    else f"FAC-{userId}"
                )
                if onlyMapVisible and (
                    resolvedFacilityId in hiddenFacilityIds
                    or (userEmail and userEmail in hiddenEmails)
                ):
                    continue
                if resolvedFacilityId in institutionsById or (userEmail and userEmail in existingEmails):
                    continue
                roleLower = str(userRow[3] or "farm").lower()
                if "muni" in roleLower:
                    instType = "municipality"
                elif "shelter" in roleLower:
                    instType = "shelter"
                elif "vet" in roleLower:
                    instType = "vet_clinic"
                else:
                    instType = "farm"

                rawLocation = str(userRow[5] or "").strip()
                resolvedProvince = "Belirtilmedi"
                resolvedDistrict = "Merkez"
                if "/" in rawLocation:
                    locationParts = [part.strip() for part in rawLocation.split("/", 1)]
                    if len(locationParts) == 2:
                        resolvedDistrict = locationParts[0] or resolvedDistrict
                        resolvedProvince = locationParts[1] or resolvedProvince

                institutionsById[resolvedFacilityId] = {
                    "institutionId": resolvedFacilityId,
                    "name": (userRow[4] or userRow[1] or "Kurumsal Kurum").strip(),
                    "institutionType": instType,
                    "province": resolvedProvince,
                    "district": resolvedDistrict,
                    "phone": None,
                    "email": userRow[2],
                    "address": rawLocation or None,
                    "latitude": None,
                    "longitude": None,
                    "isMapVisible": resolvedFacilityId not in hiddenFacilityIds,
                }
            return list(institutionsById.values())
        finally:
            databaseConnection.close()

    def GetAnimalReportSummaries(self, regionFilter: Optional[str] = None) -> List[Dict[str, Any]]:
        """Rapor dışa aktarma için benzersiz hayvan kayıtlarını ve meta verilerini özetler."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT animal_id, species, metadata_json, created_at
                FROM animal_records
                ORDER BY record_id DESC;
                """
            )
            rawRows = cursorInstance.fetchall()

            aggregatedByAnimal: Dict[str, Dict[str, Any]] = {}
            for rowItem in rawRows:
                animalId = rowItem[0]
                speciesName = rowItem[1]
                metadataDict = json.loads(rowItem[2]) if rowItem[2] else {}
                createdAt = str(rowItem[3] or "")

                compositeKey = f"{animalId}::{speciesName}"
                if compositeKey not in aggregatedByAnimal:
                    aggregatedByAnimal[compositeKey] = {
                        "animalId": animalId,
                        "species": speciesName,
                        "healthStatus": str(metadataDict.get("healthStatus") or metadataDict.get("health_status") or "healthy"),
                        "vaccinationStatus": str(metadataDict.get("vaccinations") or metadataDict.get("vaccinationStatus") or "Tamamlandı"),
                        "operatorId": str(metadataDict.get("operator_id") or metadataDict.get("operatorId") or "Sistem Operatörü"),
                        "province": str(metadataDict.get("province") or ""),
                        "district": str(metadataDict.get("district") or ""),
                        "createdAt": createdAt,
                        "shotCount": 1,
                    }
                else:
                    aggregatedByAnimal[compositeKey]["shotCount"] += 1

            summaryList = list(aggregatedByAnimal.values())
            if regionFilter and summaryList:
                cleanRegionLower = regionFilter.strip().lower()
                regionFiltered = [
                    item for item in summaryList
                    if (
                        item["province"]
                        and (item["province"].lower() in cleanRegionLower or item["district"].lower() in cleanRegionLower)
                    )
                ]
                if regionFiltered:
                    return regionFiltered
            return summaryList
        except Exception as reportException:
            loggerInstance.error(f"Hayvan özet raporu sorgulama hatası: {reportException}")
            raise
        finally:
            databaseConnection.close()

    def GetAnimalSnapshot(self, animalId: str, speciesName: Optional[str] = None) -> Optional[Dict[str, Any]]:
        """Bir hayvanın güncel durum ve meta veri özetini döner."""
        cleanAnimalId = (animalId or "").strip()
        if not cleanAnimalId:
            return None

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if speciesName:
                cursorInstance.execute(
                    """
                    SELECT animal_id, species, metadata_json, created_at
                    FROM animal_records
                    WHERE animal_id = ? AND LOWER(species) = LOWER(?)
                    ORDER BY record_id DESC
                    LIMIT 1;
                    """,
                    (cleanAnimalId, speciesName.strip()),
                )
            else:
                cursorInstance.execute(
                    """
                    SELECT animal_id, species, metadata_json, created_at
                    FROM animal_records
                    WHERE animal_id = ?
                    ORDER BY record_id DESC
                    LIMIT 1;
                    """,
                    (cleanAnimalId,),
                )
            matchedRow = cursorInstance.fetchone()
            if matchedRow is None:
                return None

            metaDict = json.loads(matchedRow[2]) if matchedRow[2] else {}
            return {
                "animalId": matchedRow[0],
                "species": matchedRow[1],
                "name": str(metaDict.get("name") or metaDict.get("animal_name") or ""),
                "breed": str(metaDict.get("breed") or ""),
                "healthStatus": str(metaDict.get("healthStatus") or metaDict.get("health_status") or "healthy"),
                "vaccinationStatus": str(metaDict.get("vaccinations") or metaDict.get("vaccinationStatus") or ""),
                "notes": str(metaDict.get("notes") or ""),
                "province": str(metaDict.get("province") or ""),
                "district": str(metaDict.get("district") or ""),
                "latitude": metaDict.get("latitude"),
                "longitude": metaDict.get("longitude"),
                "updatedAt": str(matchedRow[3] or ""),
            }
        finally:
            databaseConnection.close()

    def GetAnimalPublicProfile(
        self,
        animalId: str,
        speciesName: Optional[str] = None,
    ) -> Optional[Dict[str, Any]]:
        """Sahip dışı ve misafir görüntülemeleri için 3 fotoğraf ve iletişim bilgisini içeren salt okunur hayvan kartını döner."""
        from src.utils.animal_media import ListExistingAnimalPhotoUrls

        cleanAnimalId = (animalId or "").strip()
        if not cleanAnimalId:
            return None

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if speciesName:
                cursorInstance.execute(
                    """
                    SELECT animal_id, species, metadata_json, created_at
                    FROM animal_records
                    WHERE animal_id = ? AND LOWER(species) = LOWER(?)
                    ORDER BY record_id DESC;
                    """,
                    (cleanAnimalId, speciesName.strip()),
                )
            else:
                cursorInstance.execute(
                    """
                    SELECT animal_id, species, metadata_json, created_at
                    FROM animal_records
                    WHERE animal_id = ?
                    ORDER BY record_id DESC;
                    """,
                    (cleanAnimalId,),
                )
            matchedRows = cursorInstance.fetchall()
            if not matchedRows:
                return None

            latestRow = matchedRows[0]
            oldestCreatedAt = str(matchedRows[-1][3] or "")
            mergedMeta: Dict[str, Any] = {}
            for rowItem in reversed(matchedRows):
                if rowItem[2]:
                    try:
                        parsedDict = json.loads(rowItem[2])
                        if isinstance(parsedDict, dict):
                            mergedMeta.update(parsedDict)
                    except Exception:
                        continue

            ownerUserId = str(mergedMeta.get("ownerUserId") or "").strip() or None
            facilityId = str(mergedMeta.get("facilityId") or "").strip() or None
            contactName = str(mergedMeta.get("contactName") or mergedMeta.get("operatorId") or "").strip()
            contactPhone = str(mergedMeta.get("contactPhone") or "").strip()
            contactEmail = str(mergedMeta.get("contactEmail") or "").strip()
            barnName = str(mergedMeta.get("barnName") or "").strip()
            addressText = str(mergedMeta.get("address") or "").strip()

            if facilityId:
                cursorInstance.execute(
                    """
                    SELECT facility_name, phone, email, address
                    FROM facilities
                    WHERE facility_id = ?
                    LIMIT 1;
                    """,
                    (facilityId,),
                )
                facRow = cursorInstance.fetchone()
                if facRow:
                    barnName = barnName or str(facRow[0] or "").strip()
                    contactPhone = contactPhone or str(facRow[1] or "").strip()
                    contactEmail = contactEmail or str(facRow[2] or "").strip()
                    addressText = addressText or str(facRow[3] or "").strip()

            if ownerUserId:
                cursorInstance.execute(
                    """
                    SELECT u.full_name, u.email, u.barn_name, p.phone_number, p.location
                    FROM users u
                    LEFT JOIN user_profiles p ON p.user_id = u.id
                    WHERE u.id = ?
                    LIMIT 1;
                    """,
                    (ownerUserId,),
                )
                ownerRow = cursorInstance.fetchone()
                if ownerRow:
                    contactName = contactName or str(ownerRow[0] or "").strip()
                    contactEmail = contactEmail or str(ownerRow[1] or "").strip()
                    barnName = barnName or str(ownerRow[2] or "").strip()
                    contactPhone = contactPhone or str(ownerRow[3] or "").strip()
                    addressText = addressText or str(ownerRow[4] or "").strip()

            storedPhotoUrls = mergedMeta.get("photoUrls")
            photoUrlsList: List[str] = []
            if isinstance(storedPhotoUrls, list):
                photoUrlsList = [str(urlItem).strip() for urlItem in storedPhotoUrls if str(urlItem).strip()][:3]
            diskPhotoUrls = ListExistingAnimalPhotoUrls(cleanAnimalId)
            if diskPhotoUrls:
                photoUrlsList = diskPhotoUrls[:3]

            return {
                "success": True,
                "animalId": str(latestRow[0]),
                "species": str(latestRow[1]),
                "name": str(mergedMeta.get("name") or mergedMeta.get("animal_name") or "").strip(),
                "breed": str(mergedMeta.get("breed") or "").strip(),
                "age": str(mergedMeta.get("age") or "").strip(),
                "gender": str(mergedMeta.get("gender") or "").strip(),
                "coatColor": str(mergedMeta.get("coatColor") or "").strip(),
                "neuteredStatus": str(mergedMeta.get("neuteredStatus") or "").strip(),
                "ownershipType": str(mergedMeta.get("ownershipType") or "").strip(),
                "microchipOrTag": str(mergedMeta.get("microchipOrTag") or "").strip(),
                "healthStatus": str(mergedMeta.get("healthStatus") or mergedMeta.get("health_status") or "healthy").strip(),
                "vaccinationStatus": str(mergedMeta.get("vaccinations") or mergedMeta.get("vaccinationStatus") or "").strip(),
                "notes": str(mergedMeta.get("notes") or "").strip(),
                "province": str(mergedMeta.get("province") or "").strip(),
                "district": str(mergedMeta.get("district") or "").strip(),
                "address": addressText,
                "latitude": mergedMeta.get("latitude"),
                "longitude": mergedMeta.get("longitude"),
                "photoUrls": photoUrlsList,
                "ownerUserId": ownerUserId,
                "facilityId": facilityId,
                "barnName": barnName,
                "contactName": contactName,
                "contactPhone": contactPhone,
                "contactEmail": contactEmail,
                "shotCount": len(matchedRows),
                "createdAt": oldestCreatedAt,
                "updatedAt": str(latestRow[3] or ""),
            }
        finally:
            databaseConnection.close()

    def CreateUserNotification(
        self,
        userId: str,
        category: str,
        title: str,
        message: str,
        relatedAnimalId: Optional[str] = None,
        relatedPointId: Optional[str] = None,
    ) -> Dict[str, Any]:
        """Kullanıcı için kalıcı profil/sistem bildirimi oluşturur."""
        cleanUserId = (userId or "").strip()
        notificationId = f"ntf_{uuid.uuid4().hex[:12]}"
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO user_notifications (
                    notification_id, user_id, category, title, message,
                    related_animal_id, related_point_id, is_read
                ) VALUES (?, ?, ?, ?, ?, ?, ?, 0);
                """,
                (
                    notificationId,
                    cleanUserId,
                    category.strip(),
                    title.strip(),
                    message.strip(),
                    relatedAnimalId,
                    relatedPointId,
                ),
            )
            databaseConnection.commit()
            return {
                "notificationId": notificationId,
                "userId": cleanUserId,
                "category": category.strip(),
                "title": title.strip(),
                "message": message.strip(),
                "relatedAnimalId": relatedAnimalId,
                "relatedPointId": relatedPointId,
                "isRead": False,
            }
        finally:
            databaseConnection.close()

    def FollowAnimal(
        self,
        userId: str,
        animalId: str,
        speciesName: Optional[str] = None,
        animalName: Optional[str] = None,
    ) -> Dict[str, Any]:
        """Kullanıcının belirtilen hayvanı durum/sağlık takibine almasını sağlar."""
        cleanUserId = (userId or "").strip()
        cleanAnimalId = (animalId or "").strip()
        if not cleanUserId or not cleanAnimalId:
            raise ValueError("userId ve animalId boş olamaz.")

        snapshot = self.GetAnimalSnapshot(cleanAnimalId, speciesName)
        resolvedSpecies = (speciesName or (snapshot["species"] if snapshot else "cattle") or "cattle").strip().lower()
        resolvedName = (animalName or (snapshot["name"] if snapshot else "") or "").strip()
        resolvedHealth = (snapshot["healthStatus"] if snapshot else "healthy")
        resolvedNotes = (snapshot["notes"] if snapshot else "")
        followId = f"flw_{uuid.uuid4().hex[:12]}"

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO animal_follows (
                    follow_id, user_id, animal_id, species, animal_name, last_health_status, last_notes
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(user_id, animal_id) DO UPDATE SET
                    species = excluded.species,
                    animal_name = CASE WHEN excluded.animal_name != '' THEN excluded.animal_name ELSE animal_follows.animal_name END,
                    last_health_status = excluded.last_health_status,
                    last_notes = excluded.last_notes;
                """,
                (
                    followId,
                    cleanUserId,
                    cleanAnimalId,
                    resolvedSpecies,
                    resolvedName,
                    resolvedHealth,
                    resolvedNotes,
                ),
            )
            databaseConnection.commit()
            return {
                "animalId": cleanAnimalId,
                "species": resolvedSpecies,
                "animalName": resolvedName,
                "healthStatus": resolvedHealth,
                "notes": resolvedNotes,
                "isFollowing": True,
            }
        finally:
            databaseConnection.close()

    def UnfollowAnimal(self, userId: str, animalId: str) -> bool:
        """Kullanıcının hayvan takibini sonlandırır."""
        cleanUserId = (userId or "").strip()
        cleanAnimalId = (animalId or "").strip()
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                "DELETE FROM animal_follows WHERE user_id = ? AND animal_id = ?;",
                (cleanUserId, cleanAnimalId),
            )
            deletedRows = cursorInstance.rowcount
            databaseConnection.commit()
            return deletedRows > 0
        finally:
            databaseConnection.close()

    def BulkSetAnimalFollows(
        self,
        userId: str,
        items: List[Dict[str, Any]],
        action: str = "follow",
    ) -> List[str]:
        """Birden çok hayvanı tek SQLite işleminde toplu takibe alır veya takipten çıkarır."""
        cleanUserId = (userId or "").strip()
        if not cleanUserId:
            raise ValueError("userId boş olamaz.")

        normalizedAction = (action or "follow").strip().lower()
        if normalizedAction not in ("follow", "unfollow"):
            raise ValueError("action yalnızca 'follow' veya 'unfollow' olabilir.")

        deduplicatedItems: Dict[str, Dict[str, Any]] = {}
        for rawItem in items:
            rawAnimalId = str(rawItem.get("animalId") or "").strip()
            if not rawAnimalId:
                continue
            dedupKey = rawAnimalId.lower()
            if dedupKey in deduplicatedItems:
                continue
            deduplicatedItems[dedupKey] = {
                "animalId": rawAnimalId,
                "species": str(rawItem.get("species") or "").strip().lower() or None,
                "animalName": str(rawItem.get("animalName") or "").strip(),
            }

        if not deduplicatedItems:
            return []

        processedIds: List[str] = []
        preparedSnapshots: List[Tuple[str, str, str, str, str, str]] = []
        if normalizedAction == "follow":
            for entry in deduplicatedItems.values():
                animalId = entry["animalId"]
                snapshot = self.GetAnimalSnapshot(animalId, entry["species"])
                resolvedSpecies = (
                    entry["species"]
                    or (snapshot["species"] if snapshot else "cattle")
                    or "cattle"
                ).strip().lower()
                resolvedName = (
                    entry["animalName"]
                    or (snapshot["name"] if snapshot else "")
                    or ""
                ).strip()
                resolvedHealth = snapshot["healthStatus"] if snapshot else "healthy"
                resolvedNotes = snapshot["notes"] if snapshot else ""
                preparedSnapshots.append(
                    (
                        f"flw_{uuid.uuid4().hex[:12]}",
                        animalId,
                        resolvedSpecies,
                        resolvedName,
                        resolvedHealth,
                        resolvedNotes,
                    )
                )

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if normalizedAction == "follow":
                for followId, animalId, speciesName, animalName, healthStatus, notesText in preparedSnapshots:
                    cursorInstance.execute(
                        """
                        INSERT INTO animal_follows (
                            follow_id, user_id, animal_id, species, animal_name, last_health_status, last_notes
                        ) VALUES (?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT(user_id, animal_id) DO UPDATE SET
                            species = excluded.species,
                            animal_name = CASE WHEN excluded.animal_name != '' THEN excluded.animal_name ELSE animal_follows.animal_name END,
                            last_health_status = excluded.last_health_status,
                            last_notes = excluded.last_notes;
                        """,
                        (followId, cleanUserId, animalId, speciesName, animalName, healthStatus, notesText),
                    )
                    processedIds.append(animalId)
            else:
                for entry in deduplicatedItems.values():
                    animalId = entry["animalId"]
                    cursorInstance.execute(
                        "DELETE FROM animal_follows WHERE user_id = ? AND LOWER(animal_id) = LOWER(?);",
                        (cleanUserId, animalId),
                    )
                    processedIds.append(animalId)
            databaseConnection.commit()
            return processedIds
        finally:
            databaseConnection.close()

    def GetFollowedAnimals(self, userId: str) -> List[Dict[str, Any]]:
        """Kullanıcının takip ettiği hayvanları güncel veritabanı durumuyla döner."""
        cleanUserId = (userId or "").strip()
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT follow_id, animal_id, species, animal_name, last_health_status, last_notes, created_at
                FROM animal_follows
                WHERE user_id = ?
                ORDER BY created_at DESC;
                """,
                (cleanUserId,),
            )
            followRows = cursorInstance.fetchall()
            followedList: List[Dict[str, Any]] = []
            for followRow in followRows:
                animalId = followRow[1]
                snapshot = self.GetAnimalSnapshot(animalId, followRow[2])
                currentHealth = snapshot["healthStatus"] if snapshot else (followRow[4] or "healthy")
                currentNotes = snapshot["notes"] if snapshot else (followRow[5] or "")
                currentName = (snapshot["name"] if snapshot and snapshot["name"] else followRow[3]) or ""
                hasUnread = bool(
                    snapshot
                    and (
                        currentHealth != (followRow[4] or "healthy")
                        or currentNotes != (followRow[5] or "")
                    )
                )
                followedList.append(
                    {
                        "followId": followRow[0],
                        "animalId": animalId,
                        "species": snapshot["species"] if snapshot else followRow[2],
                        "animalName": currentName,
                        "healthStatus": currentHealth,
                        "vaccinationStatus": snapshot["vaccinationStatus"] if snapshot else "",
                        "notes": currentNotes,
                        "province": snapshot["province"] if snapshot else "",
                        "district": snapshot["district"] if snapshot else "",
                        "hasRecentChange": hasUnread,
                        "followedAt": str(followRow[6] or ""),
                    }
                )
            return followedList
        finally:
            databaseConnection.close()

    def NotifyAnimalFollowers(
        self,
        animalId: str,
        changeDescription: str,
        newHealthStatus: Optional[str] = None,
        newNotes: Optional[str] = None,
    ) -> int:
        """Bir hayvanın durumu değiştiğinde tüm takipçilerine profil bildirimi oluşturur."""
        cleanAnimalId = (animalId or "").strip()
        if not cleanAnimalId:
            return 0

        databaseConnection = self.GetConnection()
        notifiedCount = 0
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT follow_id, user_id, animal_name
                FROM animal_follows
                WHERE animal_id = ?;
                """,
                (cleanAnimalId,),
            )
            followers = cursorInstance.fetchall()
            for followRow in followers:
                followId, followerUserId, storedName = followRow[0], followRow[1], followRow[2]
                displayLabel = f"{storedName} ({cleanAnimalId})" if storedName else cleanAnimalId
                notificationId = f"ntf_{uuid.uuid4().hex[:12]}"
                cursorInstance.execute(
                    """
                    INSERT INTO user_notifications (
                        notification_id, user_id, category, title, message,
                        related_animal_id, related_point_id, is_read
                    ) VALUES (?, ?, 'animal_update', ?, ?, ?, NULL, 0);
                    """,
                    (
                        notificationId,
                        followerUserId,
                        f"Takip Edilen Hayvan Güncellendi: {displayLabel}",
                        changeDescription,
                        cleanAnimalId,
                    ),
                )
                cursorInstance.execute(
                    """
                    UPDATE animal_follows
                    SET last_health_status = COALESCE(?, last_health_status),
                        last_notes = COALESCE(?, last_notes)
                    WHERE follow_id = ?;
                    """,
                    (newHealthStatus, newNotes, followId),
                )
                notifiedCount += 1

            databaseConnection.commit()
            return notifiedCount
        finally:
            databaseConnection.close()

    def GetUserNotifications(self, userId: str, limit: int = 50) -> Dict[str, Any]:
        """Kullanıcının profil bildirimlerini ve okunmamış sayısını getirir."""
        cleanUserId = (userId or "").strip()
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT notification_id, user_id, category, title, message,
                       related_animal_id, related_point_id, is_read, created_at
                FROM user_notifications
                WHERE user_id = ?
                ORDER BY created_at DESC, rowid DESC
                LIMIT ?;
                """,
                (cleanUserId, limit),
            )
            rows = cursorInstance.fetchall()
            items = [
                {
                    "notificationId": rowItem[0],
                    "userId": rowItem[1],
                    "category": rowItem[2],
                    "title": rowItem[3],
                    "message": rowItem[4],
                    "relatedAnimalId": rowItem[5],
                    "relatedPointId": rowItem[6],
                    "isRead": bool(rowItem[7]),
                    "createdAt": str(rowItem[8] or ""),
                }
                for rowItem in rows
            ]
            unreadCount = sum(1 for item in items if not item["isRead"])
            return {"notifications": items, "unreadCount": unreadCount}
        finally:
            databaseConnection.close()

    def MarkNotificationRead(self, userId: str, notificationId: Optional[str] = None) -> int:
        """Belirtilen bildirimi veya kullanıcının tüm bildirimlerini okundu olarak işaretler."""
        cleanUserId = (userId or "").strip()
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if notificationId:
                cursorInstance.execute(
                    """
                    UPDATE user_notifications
                    SET is_read = 1
                    WHERE user_id = ? AND notification_id = ?;
                    """,
                    (cleanUserId, notificationId.strip()),
                )
            else:
                cursorInstance.execute(
                    "UPDATE user_notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0;",
                    (cleanUserId,),
                )
            updatedCount = cursorInstance.rowcount
            databaseConnection.commit()
            return updatedCount
        finally:
            databaseConnection.close()

    def AddMapPointReply(
        self,
        pointId: str,
        responderUserId: str,
        responderFacilityId: Optional[str],
        responderName: str,
        responderRole: str,
        replyMessage: str,
        statusUpdate: str = "",
    ) -> Dict[str, Any]:
        """Harita bildirimine kurumsal cevap ekler ve bildiri sahibine profil bildirimi gönderir."""
        cleanPointId = (pointId or "").strip()
        replyId = f"rpl_{uuid.uuid4().hex[:12]}"
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                "SELECT id, title, created_by_user_id FROM map_focus_points WHERE id = ?;",
                (cleanPointId,),
            )
            pointRow = cursorInstance.fetchone()
            if pointRow is None:
                raise LookupError(f"'{cleanPointId}' kimlikli harita bildirimi bulunamadı.")

            pointTitle = pointRow[1]
            ownerUserId = pointRow[2]
            cursorInstance.execute(
                """
                INSERT INTO map_point_replies (
                    reply_id, point_id, responder_user_id, responder_facility_id,
                    responder_name, responder_role, reply_message, status_update
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?);
                """,
                (
                    replyId,
                    cleanPointId,
                    responderUserId.strip(),
                    responderFacilityId,
                    responderName.strip(),
                    responderRole.strip(),
                    replyMessage.strip(),
                    statusUpdate.strip(),
                ),
            )
            if statusUpdate.strip():
                cursorInstance.execute(
                    "UPDATE map_focus_points SET status = ? WHERE id = ?;",
                    (statusUpdate.strip(), cleanPointId),
                )

            if ownerUserId and ownerUserId.strip() != responderUserId.strip():
                notificationId = f"ntf_{uuid.uuid4().hex[:12]}"
                cursorInstance.execute(
                    """
                    INSERT INTO user_notifications (
                        notification_id, user_id, category, title, message,
                        related_animal_id, related_point_id, is_read
                    ) VALUES (?, ?, 'report_reply', ?, ?, NULL, ?, 0);
                    """,
                    (
                        notificationId,
                        ownerUserId.strip(),
                        f"Bildiriminize Kurumsal Yanıt: {pointTitle}",
                        f"{responderName.strip()}: {replyMessage.strip()}",
                        cleanPointId,
                    ),
                )

            cursorInstance.execute(
                """
                SELECT reply_id, point_id, responder_user_id, responder_facility_id,
                       responder_name, responder_role, reply_message, status_update, created_at
                FROM map_point_replies
                WHERE reply_id = ?;
                """,
                (replyId,),
            )
            savedRow = cursorInstance.fetchone()
            databaseConnection.commit()
            return {
                "replyId": savedRow[0],
                "pointId": savedRow[1],
                "responderUserId": savedRow[2],
                "responderFacilityId": savedRow[3],
                "responderName": savedRow[4],
                "responderRole": savedRow[5],
                "replyMessage": savedRow[6],
                "statusUpdate": savedRow[7] or "",
                "createdAt": str(savedRow[8] or ""),
            }
        finally:
            databaseConnection.close()

    def GetRepliesForPoints(self, pointIds: List[str]) -> Dict[str, List[Dict[str, Any]]]:
        """Verilen harita noktalarının kurumsal cevaplarını nokta ID bazında gruplayarak döner."""
        cleanIds = [pointId.strip() for pointId in pointIds if pointId and pointId.strip()]
        if not cleanIds:
            return {}

        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            placeholders = ", ".join(["?"] * len(cleanIds))
            cursorInstance.execute(
                f"""
                SELECT reply_id, point_id, responder_user_id, responder_facility_id,
                       responder_name, responder_role, reply_message, status_update, created_at
                FROM map_point_replies
                WHERE point_id IN ({placeholders})
                ORDER BY created_at ASC, rowid ASC;
                """,
                tuple(cleanIds),
            )
            groupedReplies: Dict[str, List[Dict[str, Any]]] = {pointId: [] for pointId in cleanIds}
            for rowItem in cursorInstance.fetchall():
                groupedReplies.setdefault(rowItem[1], []).append(
                    {
                        "replyId": rowItem[0],
                        "pointId": rowItem[1],
                        "responderUserId": rowItem[2],
                        "responderFacilityId": rowItem[3],
                        "responderName": rowItem[4],
                        "responderRole": rowItem[5],
                        "replyMessage": rowItem[6],
                        "statusUpdate": rowItem[7] or "",
                        "createdAt": str(rowItem[8] or ""),
                    }
                )
            return groupedReplies
        finally:
            databaseConnection.close()

    def GetNearbyRegisteredAnimals(
        self,
        latitude: float,
        longitude: float,
        radiusKm: float = 5.0,
        speciesFilter: Optional[str] = None,
        currentUserId: Optional[str] = None,
        districtCentroids: Optional[Dict[str, Dict[str, Tuple[float, float]]]] = None,
    ) -> List[Dict[str, Any]]:
        """Belirtilen koordinat ve yarıçap içindeki kayıtlı hayvanları detaylarıyla döner."""
        databaseConnection = self.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if speciesFilter and speciesFilter.strip().lower() not in ("all", ""):
                cursorInstance.execute(
                    """
                    SELECT animal_id, species, metadata_json, created_at
                    FROM animal_records
                    WHERE LOWER(species) = LOWER(?)
                    ORDER BY record_id DESC;
                    """,
                    (speciesFilter.strip(),),
                )
            else:
                cursorInstance.execute(
                    """
                    SELECT animal_id, species, metadata_json, created_at
                    FROM animal_records
                    ORDER BY record_id DESC;
                    """
                )
            rawRows = cursorInstance.fetchall()

            followedIds: Set[str] = set()
            if currentUserId:
                cursorInstance.execute(
                    "SELECT animal_id FROM animal_follows WHERE user_id = ?;",
                    (currentUserId.strip(),),
                )
                followedIds = {rowItem[0] for rowItem in cursorInstance.fetchall()}

            aggregatedByKey: Dict[str, Dict[str, Any]] = {}
            for rowItem in rawRows:
                animalId = rowItem[0]
                speciesName = rowItem[1]
                compositeKey = f"{animalId}::{speciesName}"
                metaDict = json.loads(rowItem[2]) if rowItem[2] else {}
                if compositeKey not in aggregatedByKey:
                    rawPhotoUrls = metaDict.get("photoUrls")
                    parsedPhotoUrls = (
                        [str(urlItem).strip() for urlItem in rawPhotoUrls if str(urlItem).strip()][:3]
                        if isinstance(rawPhotoUrls, list)
                        else []
                    )
                    aggregatedByKey[compositeKey] = {
                        "animalId": animalId,
                        "species": speciesName,
                        "name": str(metaDict.get("name") or metaDict.get("animal_name") or ""),
                        "breed": str(metaDict.get("breed") or ""),
                        "healthStatus": str(metaDict.get("healthStatus") or metaDict.get("health_status") or "healthy"),
                        "vaccinationStatus": str(metaDict.get("vaccinations") or metaDict.get("vaccinationStatus") or ""),
                        "notes": str(metaDict.get("notes") or ""),
                        "province": str(metaDict.get("province") or ""),
                        "district": str(metaDict.get("district") or ""),
                        "latitude": metaDict.get("latitude"),
                        "longitude": metaDict.get("longitude"),
                        "createdAt": str(rowItem[3] or ""),
                        "shotCount": 1,
                        "isFollowed": animalId in followedIds,
                        "photoUrls": parsedPhotoUrls,
                        "contactName": str(metaDict.get("contactName") or metaDict.get("operatorId") or "").strip(),
                        "contactPhone": str(metaDict.get("contactPhone") or "").strip(),
                        "contactEmail": str(metaDict.get("contactEmail") or "").strip(),
                        "coatColor": str(metaDict.get("coatColor") or "").strip(),
                        "age": str(metaDict.get("age") or "").strip(),
                        "gender": str(metaDict.get("gender") or "").strip(),
                        "ownerUserId": str(metaDict.get("ownerUserId") or "").strip() or None,
                        "barnName": str(metaDict.get("barnName") or "").strip(),
                        "neuteredStatus": str(metaDict.get("neuteredStatus") or "").strip(),
                        "ownershipType": str(metaDict.get("ownershipType") or "").strip(),
                        "microchipOrTag": str(metaDict.get("microchipOrTag") or "").strip(),
                    }
                else:
                    aggregatedByKey[compositeKey]["shotCount"] += 1
                    if not aggregatedByKey[compositeKey]["photoUrls"]:
                        rawPhotoUrls = metaDict.get("photoUrls")
                        if isinstance(rawPhotoUrls, list) and rawPhotoUrls:
                            aggregatedByKey[compositeKey]["photoUrls"] = [
                                str(urlItem).strip() for urlItem in rawPhotoUrls if str(urlItem).strip()
                            ][:3]

            def _ResolveAnimalCoords(recordItem: Dict[str, Any]) -> Optional[Tuple[float, float]]:
                rawLat = recordItem.get("latitude")
                rawLon = recordItem.get("longitude")
                if rawLat is not None and rawLon is not None:
                    try:
                        return float(rawLat), float(rawLon)
                    except (TypeError, ValueError):
                        pass

                provinceStr = str(recordItem.get("province") or "").strip().lower()
                districtStr = str(recordItem.get("district") or "").strip().lower()
                if districtCentroids and provinceStr:
                    for provKey, districtMap in districtCentroids.items():
                        if provKey.lower() == provinceStr:
                            for distKey, coords in districtMap.items():
                                if distKey.lower() == districtStr:
                                    return coords
                            return next(iter(districtMap.values()), None)
                return None

            nearbyResults: List[Dict[str, Any]] = []
            for animalItem in aggregatedByKey.values():
                coords = _ResolveAnimalCoords(animalItem)
                if coords is None:
                    continue
                deltaLatRad = math.radians(coords[0] - latitude)
                deltaLonRad = math.radians(coords[1] - longitude)
                lat1Rad = math.radians(latitude)
                lat2Rad = math.radians(coords[0])
                haversineA = (
                    math.sin(deltaLatRad / 2.0) ** 2
                    + math.cos(lat1Rad) * math.cos(lat2Rad) * math.sin(deltaLonRad / 2.0) ** 2
                )
                distanceKm = round(
                    6371.0 * 2.0 * math.atan2(math.sqrt(haversineA), math.sqrt(1.0 - haversineA)),
                    2,
                )
                if distanceKm <= radiusKm:
                    animalItem["latitude"] = coords[0]
                    animalItem["longitude"] = coords[1]
                    animalItem["distanceKm"] = distanceKm
                    nearbyResults.append(animalItem)

            nearbyResults.sort(key=lambda item: (item["distanceKm"], item["animalId"]))
            return nearbyResults
        finally:
            databaseConnection.close()



# Standart sözleşme için varsayılan tekil veritabanı örneği (AGENTS.md ve ARCHITECTURE.md)
_defaultDatabaseManager = DatabaseManager()


def register(animal_id: str, species: str, feature_vector: np.ndarray) -> None:
    """ZooID standart modül sözleşmesine uygun hayvan kayıt fonksiyonu.

    Args:
        animal_id: Hayvan kimliği (string).
        species: Tür adı ('cattle' | 'dog' | 'cat').
        feature_vector: Kaydedilecek öznitelik vektörü.
    """
    _defaultDatabaseManager.RegisterAnimal(
        animalId=animal_id,
        speciesName=species,
        featureVector=feature_vector,
    )
