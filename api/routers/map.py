"""ZooID (MABIS) - Harita ve Canlı Coğrafi Konum Uç Noktaları (Map & Location Router).

Bu modül harita işaretçileri (besleme odakları, barınaklar, veteriner klinikleri,
otlak alanları, damızlık çiftlikleri ve ihbarlar) ile GPS koordinatlarından
otomatik il/ilçe/mahalle çözümleme (Reverse Geocoding) API işlevlerini sunar.
"""

from datetime import datetime, timedelta, timezone
import json
import math
from pathlib import Path
import re
import uuid
from typing import Any, Dict, List, Optional, Tuple
import cv2
import numpy as np
from fastapi import APIRouter, Depends, File, HTTPException, Query, UploadFile, status
from fastapi.concurrency import run_in_threadpool
from fastapi.responses import FileResponse

from api.schemas import (
    AddMapPointReplyRequest,
    AddMapPointRequest,
    AddMapPointResponse,
    MapFocusPoint,
    MapFocusPointsResponse,
    MapPointRepliesResponse,
    MapPointReplyItem,
    MyMapPointsResponse,
    MyMapPointWithRepliesItem,
    NearbyInstitutionItem,
    NearbyInstitutionsResponse,
    ReverseGeocodeResponse,
)
from src.database.db_manager import DatabaseManager, ShouldSeedDemoData
from src.utils.geo_hierarchy import GEO_HIERARCHY_DATA
from src.utils.logger import GetLogger
from src.utils.security import GetOptionalAuthenticatedUser, RequireAuthenticatedUser, SanitizeText

loggerInstance = GetLogger("ApiMap")
router = APIRouter(prefix="/map", tags=["Map & Geographic Services"])
databaseManagerInstance = DatabaseManager()

# Türkiye 5 İl & İlçe Merkez Koordinatları (Latitude, Longitude)
DISTRICT_CENTROIDS: Dict[str, Dict[str, tuple[float, float]]] = {
    "İstanbul": {
        "Kadıköy": (40.991, 29.027),
        "Beşiktaş": (41.042, 29.006),
        "Üsküdar": (41.026, 29.016),
        "Şişli": (41.060, 28.987),
        "Fatih": (41.018, 28.950),
        "Beyoğlu": (41.036, 28.977),
        "Bakırköy": (40.983, 28.871),
        "Maltepe": (40.925, 29.131),
        "Ataşehir": (40.984, 29.106),
        "Sarıyer": (41.166, 29.050),
        "Kartal": (40.889, 29.185),
        "Pendik": (40.876, 29.233),
    },
    "Ankara": {
        "Çankaya": (39.919, 32.854),
        "Yenimahalle": (39.972, 32.812),
        "Keçiören": (40.003, 32.864),
        "Mamak": (39.932, 32.915),
        "Etimesgut": (39.949, 32.668),
        "Sincan": (39.959, 32.578),
        "Altındağ": (39.941, 32.864),
        "Gölbaşı": (39.791, 32.808),
        "Pursaklar": (40.038, 32.901),
        "Polatlı": (39.584, 32.145),
        "Çubuk": (40.238, 33.032),
        "Kahramankazan": (40.198, 32.684),
    },
    "İzmir": {
        "Konak": (38.419, 27.128),
        "Karşıyaka": (38.459, 27.110),
        "Bornova": (38.468, 27.218),
        "Buca": (38.384, 27.176),
        "Çiğli": (38.494, 27.058),
        "Bayraklı": (38.462, 27.166),
        "Karabağlar": (38.373, 27.124),
        "Gaziemir": (38.322, 27.135),
        "Balçova": (38.389, 27.054),
        "Narlıdere": (38.396, 26.994),
        "Urla": (38.322, 26.764),
        "Seferihisar": (38.198, 26.839),
    },
    "Bursa": {
        "Nilüfer": (40.213, 28.983),
        "Osmangazi": (40.188, 29.061),
        "Yıldırım": (40.193, 29.096),
        "Mudanya": (40.375, 28.882),
        "Gemlik": (40.431, 29.158),
        "Gürsu": (40.218, 29.194),
        "Kestel": (40.199, 29.214),
        "İnegöl": (40.078, 29.513),
        "Yenişehir": (40.264, 29.653),
        "Karacabey": (40.215, 28.358),
        "Mustafakemalpaşa": (40.035, 28.411),
        "Orhangazi": (40.491, 29.308),
    },
    "Antalya": {
        "Muratpaşa": (36.886, 30.706),
        "Konyaaltı": (36.872, 30.648),
        "Kepez": (36.929, 30.702),
        "Alanya": (36.543, 31.999),
        "Manavgat": (36.786, 31.442),
        "Serik": (36.917, 31.099),
        "Kemer": (36.603, 30.560),
        "Kaş": (36.200, 29.637),
        "Kumluca": (36.370, 30.288),
        "Finike": (36.297, 30.143),
        "Gazipaşa": (36.269, 32.317),
        "Döşemealtı": (37.018, 30.604),
    },
}

# Başlangıç Örnek Harita Noktaları Veritabanı (Besleme Odakları, Klinikler, Ahırlar, İhbarlar)
INITIAL_MAP_POINTS: List[MapFocusPoint] = [
    # İstanbul - Kadıköy & Beşiktaş (Sokak)
    MapFocusPoint(
        id="pnt_ist_001",
        title="Moda Sahil Besleme & Yaşam Odağı",
        pointType="feeding_point",
        latitude=40.9845,
        longitude=29.0252,
        animalCount=24,
        species="dog",
        province="İstanbul",
        district="Kadıköy",
        neighborhood="Moda",
        status="active",
        details="Belediye destekli mama istasyonu ve su otomatı. 18 kayıtlı köpek, 6 kedi.",
    ),
    MapFocusPoint(
        id="pnt_ist_002",
        title="Kadıköy Belediyesi Hayvan Sağlığı Merkezi",
        pointType="vet_clinic",
        latitude=40.9932,
        longitude=29.0354,
        animalCount=12,
        species="all",
        province="İstanbul",
        district="Kadıköy",
        neighborhood="Caferağa",
        status="active",
        details="7/24 Acil müdahale, aşılama ve kısırlaştırma merkezi.",
    ),
    MapFocusPoint(
        id="pnt_ist_003",
        title="Abbasağa Parkı Kedi Yaşam Alanı",
        pointType="shelter",
        latitude=41.0456,
        longitude=29.0041,
        animalCount=32,
        species="cat",
        province="İstanbul",
        district="Beşiktaş",
        neighborhood="Abbasağa",
        status="normal",
        details="Kedi evleri ve gönüllü veteriner kontrol noktası.",
    ),
    # Ankara - Çankaya (Sokak)
    MapFocusPoint(
        id="pnt_ank_001",
        title="Kuğulu Park Çevresi Sokak Odak Noktası",
        pointType="feeding_point",
        latitude=39.9002,
        longitude=32.8596,
        animalCount=18,
        species="dog",
        province="Ankara",
        district="Çankaya",
        neighborhood="Kavaklıdere",
        status="active",
        details="Düzenli aşılanan ve künyelenen dostlarımızın yaşam alanı.",
    ),
    MapFocusPoint(
        id="pnt_ank_002",
        title="İhbar #2041 - Çayyolu Kesişimi",
        pointType="report",
        latitude=39.8821,
        longitude=32.7054,
        animalCount=1,
        species="dog",
        province="Ankara",
        district="Çankaya",
        neighborhood="Çayyolu",
        status="inspection",
        details="Küpesiz sahipsiz köpek bildirimi. Saha ekibi incelemede.",
    ),
    # Bursa - Osmangazi & Nilüfer (Büyükbaş & Çiftlik Odakları)
    MapFocusPoint(
        id="pnt_brs_001",
        title="Yeşilova Damızlık Sığır Ahırı (AHIR-1042)",
        pointType="barn",
        latitude=40.1925,
        longitude=29.0521,
        animalCount=84,
        species="cattle",
        province="Bursa",
        district="Osmangazi",
        neighborhood="Çekirge",
        status="active",
        details="Biyometrik burun deseni ile %100 taranmış damızlık Holstein sürüsü.",
    ),
    MapFocusPoint(
        id="pnt_brs_002",
        title="Uludağ Etekleri Yayla Merası",
        pointType="pasture",
        latitude=40.1450,
        longitude=29.0750,
        animalCount=56,
        species="cattle",
        province="Bursa",
        district="Osmangazi",
        neighborhood="Soğanlı",
        status="normal",
        details="Mevsimlik serbest otlatma bölgesi. GPS ve burun deseni denetimli.",
    ),
    MapFocusPoint(
        id="pnt_brs_003",
        title="Nilüfer İlçe Tarım Veteriner Denetim Noktası",
        pointType="vet_clinic",
        latitude=40.2185,
        longitude=28.9765,
        animalCount=8,
        species="cattle",
        province="Bursa",
        district="Nilüfer",
        neighborhood="İhsaniye",
        status="inspection",
        details="Şap aşılama ve biyometrik sevk kontrol merkezi.",
    ),
    MapFocusPoint(
        id="pnt_brs_004",
        title="Bursa Büyükşehir Belediyesi Veteriner İşleri",
        pointType="municipality",
        latitude=40.1956,
        longitude=29.0601,
        animalCount=12,
        species="all",
        province="Bursa",
        district="Osmangazi",
        neighborhood="Santral Garaj",
        status="active",
        details="Belediye sokak hayvanları kısırlaştırma, tedavi ve ihbar koordinasyon merkezi.",
    ),
    # İzmir - Konak & Karşıyaka (Sokak)
    MapFocusPoint(
        id="pnt_izm_001",
        title="Bostanlı Sahil Besleme Odağı",
        pointType="feeding_point",
        latitude=38.4552,
        longitude=27.0984,
        animalCount=21,
        species="dog",
        province="İzmir",
        district="Karşıyaka",
        neighborhood="Bostanlı",
        status="active",
        details="Sahil şeridi gönüllü mama ve su noktası.",
    ),
    # Antalya - Muratpaşa (Sokak)
    MapFocusPoint(
        id="pnt_ant_001",
        title="Lara Falezler Kedi Köyü & Yaşam Alanı",
        pointType="shelter",
        latitude=36.8624,
        longitude=30.7351,
        animalCount=45,
        species="cat",
        province="Antalya",
        district="Muratpaşa",
        neighborhood="Lara",
        status="active",
        details="Korumalı ahşap kedi evleri ve klinik destek ünitesi.",
    ),
]

class MapDataStore:
    """Harita odak noktaları için SQLite tabanlı kalıcı veri deposu."""

    def __init__(self, databaseManager: Optional[DatabaseManager] = None) -> None:
        self.databaseManager: DatabaseManager = databaseManager or databaseManagerInstance
        self._EnsureInitialSeedData()

    def _EnsureInitialSeedData(self) -> None:
        """Tablo boşsa ve demo doldurma aktifse örnek harita odak noktalarını SQLite'a yazar."""
        if not ShouldSeedDemoData():
            return
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute("SELECT COUNT(*) FROM map_focus_points;")
            if cursorInstance.fetchone()[0] == 0:
                for pointItem in INITIAL_MAP_POINTS:
                    cursorInstance.execute(
                        """
                        INSERT OR IGNORE INTO map_focus_points (
                            id, title, point_type, latitude, longitude, animal_count,
                            species, province, district, neighborhood, status, details,
                            visibility, target_facility_id, target_facility_ids_json,
                            target_institution_name, created_by_user_id,
                            created_at, duration_hours, expires_at, tags_json, image_url,
                            linked_animal_id, linked_animal_snapshot_json
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                        """,
                        (
                            pointItem.id,
                            pointItem.title,
                            pointItem.pointType,
                            pointItem.latitude,
                            pointItem.longitude,
                            pointItem.animalCount,
                            pointItem.species,
                            pointItem.province,
                            pointItem.district,
                            pointItem.neighborhood,
                            pointItem.status,
                            pointItem.details,
                            pointItem.visibility or "public",
                            pointItem.targetFacilityId,
                            json.dumps(pointItem.targetFacilityIds or []),
                            pointItem.targetInstitutionName,
                            pointItem.createdByUserId,
                            pointItem.createdAt,
                            pointItem.durationHours,
                            pointItem.expiresAt,
                            json.dumps(pointItem.tags or []),
                            pointItem.imageUrl,
                            pointItem.linkedAnimalId,
                            json.dumps(pointItem.linkedAnimalSnapshot, ensure_ascii=False)
                            if pointItem.linkedAnimalSnapshot is not None
                            else None,
                        ),
                    )
                databaseConnection.commit()
        finally:
            databaseConnection.close()

    @staticmethod
    def _ParseFacilityIdsJson(rawJson: Optional[str], legacyFacilityId: Optional[str]) -> List[str]:
        """Tekil ve çoklu hedef kurum kimliklerini tekilleştirerek liste halinde döner."""
        parsedIds: List[str] = []
        if rawJson:
            try:
                loadedList = json.loads(rawJson)
                if isinstance(loadedList, list):
                    parsedIds.extend(str(item).strip() for item in loadedList if str(item).strip())
            except Exception:
                pass
        if legacyFacilityId and legacyFacilityId.strip():
            cleanLegacy = legacyFacilityId.strip()
            if cleanLegacy not in parsedIds:
                parsedIds.insert(0, cleanLegacy)
        return parsedIds

    @classmethod
    def _IsPointExpired(cls, expiresAtIso: Optional[str]) -> bool:
        """ISO-8601 UTC bitiş zaman damgası geçmişse True döner."""
        if not expiresAtIso or not str(expiresAtIso).strip():
            return False
        try:
            parsedExpiry = datetime.fromisoformat(str(expiresAtIso).replace("Z", "+00:00"))
            if parsedExpiry.tzinfo is None:
                parsedExpiry = parsedExpiry.replace(tzinfo=timezone.utc)
            return parsedExpiry <= datetime.now(timezone.utc)
        except Exception:
            return False

    @staticmethod
    def _ParseTagsJson(rawJson: Optional[str]) -> List[str]:
        """Bildirim etiketlerini JSON sütunundan tekilleştirilmiş liste olarak okur."""
        if not rawJson:
            return []
        try:
            loadedList = json.loads(rawJson)
            if isinstance(loadedList, list):
                resultTags: List[str] = []
                for item in loadedList:
                    cleanTag = str(item or "").strip().lower()
                    if cleanTag and cleanTag not in resultTags:
                        resultTags.append(cleanTag)
                return resultTags
        except Exception:
            pass
        return []

    @classmethod
    def _RowToMapFocusPoint(cls, rowItem: Tuple[Any, ...]) -> MapFocusPoint:
        """SQLite sorgu satırını MapFocusPoint modeline dönüştürür."""
        targetFacilityIds = cls._ParseFacilityIdsJson(rowItem[13], rowItem[12])
        expiresAtIso = rowItem[18]
        parsedTags = cls._ParseTagsJson(rowItem[20]) if len(rowItem) > 20 else []
        parsedImageUrl = str(rowItem[21]).strip() if len(rowItem) > 21 and rowItem[21] else None
        parsedLinkedAnimalId = str(rowItem[22]).strip() if len(rowItem) > 22 and rowItem[22] else None
        parsedLinkedSnapshot: Optional[Dict[str, Any]] = None
        if len(rowItem) > 23 and rowItem[23]:
            try:
                loadedSnapshot = json.loads(rowItem[23])
                if isinstance(loadedSnapshot, dict):
                    parsedLinkedSnapshot = loadedSnapshot
            except Exception:
                parsedLinkedSnapshot = None
        return MapFocusPoint(
            id=rowItem[0],
            title=rowItem[1],
            pointType=rowItem[2],
            latitude=rowItem[3],
            longitude=rowItem[4],
            animalCount=rowItem[5],
            species=rowItem[6],
            province=rowItem[7],
            district=rowItem[8],
            neighborhood=rowItem[9],
            status=rowItem[10],
            details=rowItem[11] or "",
            visibility=rowItem[19] or "public",
            targetFacilityId=targetFacilityIds[0] if targetFacilityIds else rowItem[12],
            targetFacilityIds=targetFacilityIds,
            targetInstitutionName=rowItem[14],
            createdByUserId=rowItem[15],
            createdAt=rowItem[16],
            durationHours=rowItem[17],
            expiresAt=expiresAtIso,
            isExpired=cls._IsPointExpired(expiresAtIso),
            tags=parsedTags,
            imageUrl=parsedImageUrl,
            linkedAnimalId=parsedLinkedAnimalId,
            linkedAnimalSnapshot=parsedLinkedSnapshot,
        )

    def GetFocusPoints(
        self,
        species: Optional[str] = None,
        province: Optional[str] = None,
        district: Optional[str] = None,
        pointType: Optional[str] = None,
        includeExpired: bool = False,
        tags: Optional[str] = None,
    ) -> List[MapFocusPoint]:
        """Filtrelenmiş harita odak noktalarını SQLite veritabanından getirir."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            queryParts = [
                """
                SELECT id, title, point_type, latitude, longitude, animal_count,
                       species, province, district, neighborhood, status, details,
                       target_facility_id, target_facility_ids_json,
                       target_institution_name, created_by_user_id,
                       created_at, duration_hours, expires_at, visibility,
                       COALESCE(tags_json, '[]'), image_url,
                       linked_animal_id, linked_animal_snapshot_json
                FROM map_focus_points
                """
            ]
            whereClauses: List[str] = []
            queryParams: List[str] = []

            if species and species != "all":
                whereClauses.append("(LOWER(species) = 'all' OR LOWER(species) = LOWER(?))")
                queryParams.append(species.strip())

            if province:
                whereClauses.append("LOWER(province) = LOWER(?)")
                queryParams.append(province.strip())

            if district:
                whereClauses.append("LOWER(district) = LOWER(?)")
                queryParams.append(district.strip())

            requestedTypes = (
                [
                    typeToken.strip().lower()
                    for typeToken in pointType.split(",")
                    if typeToken.strip() and typeToken.strip().lower() != "all"
                ]
                if pointType and pointType != "all"
                else []
            )
            requestedTags = (
                [
                    _NormalizeReportTag(tagToken)
                    for tagToken in tags.split(",")
                    if tagToken.strip() and tagToken.strip().lower() != "all"
                ]
                if tags and tags != "all"
                else []
            )

            # Hem kurumsal tür hem tag birlikte verildiyse birleşik (OR) filtre uygula
            if requestedTypes and not requestedTags:
                placeholders = ", ".join(["?"] * len(requestedTypes))
                whereClauses.append(f"LOWER(point_type) IN ({placeholders})")
                queryParams.extend(requestedTypes)

            if whereClauses:
                queryParts.append("WHERE " + " AND ".join(whereClauses))
            queryParts.append("ORDER BY rowid ASC;")

            cursorInstance.execute(" ".join(queryParts), tuple(queryParams))
            rows = cursorInstance.fetchall()
            parsedPoints = [self._RowToMapFocusPoint(rowItem) for rowItem in rows]
            if not includeExpired:
                parsedPoints = [pointItem for pointItem in parsedPoints if not pointItem.isExpired]

            if requestedTags:
                requestedTagSet = {tagItem for tagItem in requestedTags if tagItem}
                requestedTypeSet = set(requestedTypes)
                parsedPoints = [
                    pointItem
                    for pointItem in parsedPoints
                    if (
                        any(pointTag in requestedTagSet for pointTag in (pointItem.tags or []))
                        or (requestedTypeSet and pointItem.pointType.strip().lower() in requestedTypeSet)
                    )
                ]
            return parsedPoints
        finally:
            databaseConnection.close()

    def AddFocusPoint(self, newPoint: MapFocusPoint) -> MapFocusPoint:
        """Yeni harita odak noktasını SQLite veritabanına kalıcı olarak ekler."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO map_focus_points (
                    id, title, point_type, latitude, longitude, animal_count,
                    species, province, district, neighborhood, status, details,
                    visibility, target_facility_id, target_facility_ids_json,
                    target_institution_name, created_by_user_id,
                    created_at, duration_hours, expires_at, tags_json, image_url,
                    linked_animal_id, linked_animal_snapshot_json
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                """,
                (
                    newPoint.id,
                    newPoint.title,
                    newPoint.pointType,
                    newPoint.latitude,
                    newPoint.longitude,
                    newPoint.animalCount,
                    newPoint.species,
                    newPoint.province,
                    newPoint.district,
                    newPoint.neighborhood,
                    newPoint.status,
                    newPoint.details,
                    newPoint.visibility or "public",
                    newPoint.targetFacilityId,
                    json.dumps(newPoint.targetFacilityIds or []),
                    newPoint.targetInstitutionName,
                    newPoint.createdByUserId,
                    newPoint.createdAt,
                    newPoint.durationHours,
                    newPoint.expiresAt,
                    json.dumps(newPoint.tags or []),
                    newPoint.imageUrl,
                    newPoint.linkedAnimalId,
                    json.dumps(newPoint.linkedAnimalSnapshot, ensure_ascii=False)
                    if newPoint.linkedAnimalSnapshot is not None
                    else None,
                ),
            )
            databaseConnection.commit()
            return newPoint
        finally:
            databaseConnection.close()

    def GetFocusPointById(self, pointId: str) -> Optional[MapFocusPoint]:
        """Tek bir harita noktasını kimliğine göre getirir."""
        cleanPointId = (pointId or "").strip()
        if not cleanPointId:
            return None
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT id, title, point_type, latitude, longitude, animal_count,
                       species, province, district, neighborhood, status, details,
                       target_facility_id, target_facility_ids_json,
                       target_institution_name, created_by_user_id,
                       created_at, duration_hours, expires_at, visibility,
                       COALESCE(tags_json, '[]'), image_url,
                       linked_animal_id, linked_animal_snapshot_json
                FROM map_focus_points
                WHERE id = ?;
                """,
                (cleanPointId,),
            )
            rowItem = cursorInstance.fetchone()
            if rowItem is None:
                return None
            return self._RowToMapFocusPoint(rowItem)
        finally:
            databaseConnection.close()

    def GetFocusPointsByCreator(self, creatorUserId: str) -> List[MapFocusPoint]:
        """Kullanıcının geçmişte oluşturduğu harita bildirimlerini sırayla döner."""
        cleanCreatorId = (creatorUserId or "").strip()
        if not cleanCreatorId:
            return []
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT id, title, point_type, latitude, longitude, animal_count,
                       species, province, district, neighborhood, status, details,
                       target_facility_id, target_facility_ids_json,
                       target_institution_name, created_by_user_id,
                       created_at, duration_hours, expires_at, visibility,
                       COALESCE(tags_json, '[]'), image_url,
                       linked_animal_id, linked_animal_snapshot_json
                FROM map_focus_points
                WHERE created_by_user_id = ?
                ORDER BY rowid DESC;
                """,
                (cleanCreatorId,),
            )
            return [self._RowToMapFocusPoint(rowItem) for rowItem in cursorInstance.fetchall()]
        finally:
            databaseConnection.close()


globalMapStore = MapDataStore()


DEFAULT_FALLBACK_LATITUDE = 40.991
DEFAULT_FALLBACK_LONGITUDE = 29.027
NEARBY_INSTITUTION_RADIUS_KM = 10.0
MIN_REPORT_DURATION_HOURS = 12
MAX_REPORT_DURATION_HOURS = 720
DEFAULT_REPORT_DURATION_HOURS = 72
EPHEMERAL_REPORT_TYPES = {"report", "feeding_point"}
PRIORITY_MUNICIPALITY = 1
PRIORITY_VET_CLINIC = 2
PRIORITY_OTHER_INSTITUTION = 3
ALLOWED_MAP_VISIBILITIES = ("public", "private_institution")
ALLOWED_REPORT_TAGS = ("saldirgan", "hasta", "ac", "basibos", "kayip")
MAP_POINT_UPLOAD_DIR = Path("data/uploads/map_points")
MAP_POINT_UPLOAD_MAX_BYTES = 5 * 1024 * 1024
MAP_POINT_UPLOAD_MAX_WIDTH = 1280
MAP_POINT_FILENAME_PATTERN = re.compile(r"^mp_[a-f0-9]{12}\.jpg$")
MAP_POINT_IMAGE_URL_PATTERN = re.compile(r"^/map/uploads/mp_[a-f0-9]{12}\.jpg$")
CORPORATE_ONLY_POINT_TYPES = {"municipality", "vet_clinic", "shelter", "barn", "pasture"}


def _NormalizeReportTag(rawTag: str) -> str:
    """Türkçe karakterleri ASCII küçük harf tag anahtarına normalize eder."""
    translationTable = str.maketrans("ıİşŞğĞüÜöÖçÇ", "iissgguuoocc")
    return str(rawTag or "").strip().translate(translationTable).lower()


def _ValidateAndNormalizeReportTags(rawTags: List[str]) -> List[str]:
    """Bildirim etiket listesini doğrular ve tekilleştirir."""
    normalizedTags: List[str] = []
    for rawItem in rawTags or []:
        if not str(rawItem or "").strip():
            continue
        cleanTag = _NormalizeReportTag(rawItem)
        if cleanTag not in ALLOWED_REPORT_TAGS:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=(
                    f"Geçersiz bildirim etiketi: '{rawItem}'. "
                    f"Geçerli etiketler: {', '.join(ALLOWED_REPORT_TAGS)}."
                ),
            )
        if cleanTag not in normalizedTags:
            normalizedTags.append(cleanTag)
    return normalizedTags
INDIVIDUAL_ROLES = {"user", "individual", "volunteer", "citizen", "guest"}
ALLOWED_CORPORATE_REPLY_ROLES = {
    "municipality",
    "vet_clinic",
    "veterinarian",
    "shelter",
    "farm_manager",
    "barn_owner",
    "admin",
}
VALID_REPLY_STATUSES = {"", "inceleniyor", "ekip_yonlendirildi", "cozuldu"}


def _IsCorporateResponderRole(roleName: str) -> bool:
    """Kullanıcı rolünün kurumsal cevap yazma yetkisine sahip olup olmadığını denetler."""
    roleLower = (roleName or "").strip().lower()
    if roleLower in ALLOWED_CORPORATE_REPLY_ROLES:
        return True
    return any(token in roleLower for token in ("muni", "vet", "shelter", "farm", "barn", "admin"))


def CalculateHaversineDistanceKm(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    """İki koordinat arasındaki Haversine küresel mesafesini kilometre cinsinden hesaplar."""
    radiusOfEarthKm = 6371.0
    deltaLatRad = math.radians(lat2 - lat1)
    deltaLonRad = math.radians(lon2 - lon1)
    lat1Rad = math.radians(lat1)
    lat2Rad = math.radians(lat2)

    haversineA = (
        math.sin(deltaLatRad / 2.0) ** 2
        + math.cos(lat1Rad) * math.cos(lat2Rad) * math.sin(deltaLonRad / 2.0) ** 2
    )
    haversineC = 2.0 * math.atan2(math.sqrt(haversineA), math.sqrt(1.0 - haversineA))
    return radiusOfEarthKm * haversineC


def _ClassifyInstitutionPriority(institutionType: str, institutionName: str) -> tuple[str, int, str]:
    """Kurum türü ve adına göre belediye öncelik sırasını ve etiketini belirler."""
    typeLower = (institutionType or "").strip().lower()
    nameLower = (institutionName or "").strip().lower()

    if (
        typeLower in ("municipality", "shelter")
        or "belediye" in typeLower
        or "belediye" in nameLower
        or "büyükşehir" in nameLower
        or "barınak" in nameLower
        or "bakımev" in nameLower
    ):
        resolvedType = "shelter" if typeLower == "shelter" or "barınak" in nameLower else "municipality"
        return (resolvedType, PRIORITY_MUNICIPALITY, "Belediye Öncelikli")

    if (
        typeLower in ("vet_clinic", "veterinarian", "vet")
        or "veteriner" in nameLower
        or "klinik" in nameLower
    ):
        return ("vet_clinic", PRIORITY_VET_CLINIC, "Veteriner Kliniği")

    return ("farm", PRIORITY_OTHER_INSTITUTION, "Çiftlik / Diğer Kurum")


def _ResolveInstitutionCoordinates(rawInstitution: Dict[str, Any]) -> tuple[float, float]:
    """Kayıtlı kurum için açık koordinatı veya il/ilçe merkez koordinatını döner."""
    explicitLat = rawInstitution.get("latitude")
    explicitLon = rawInstitution.get("longitude")
    if explicitLat is not None and explicitLon is not None:
        return (float(explicitLat), float(explicitLon))

    provinceName = str(rawInstitution.get("province") or "").strip()
    districtName = str(rawInstitution.get("district") or "").strip()

    for candidateProvince, districtMap in DISTRICT_CENTROIDS.items():
        if provinceName and candidateProvince.lower() == provinceName.lower():
            for candidateDistrict, coords in districtMap.items():
                if districtName and candidateDistrict.lower() == districtName.lower():
                    return coords
            firstCoords = next(iter(districtMap.values()), None)
            if firstCoords is not None:
                return firstCoords

    searchableText = f"{rawInstitution.get('name') or ''} {rawInstitution.get('address') or ''}".lower()
    if searchableText.strip():
        for candidateProvince, districtMap in DISTRICT_CENTROIDS.items():
            for candidateDistrict, coords in districtMap.items():
                if candidateDistrict.lower() in searchableText:
                    return coords
        for candidateProvince, districtMap in DISTRICT_CENTROIDS.items():
            if candidateProvince.lower() in searchableText:
                firstCoords = next(iter(districtMap.values()), None)
                if firstCoords is not None:
                    return firstCoords

    return (DEFAULT_FALLBACK_LATITUDE, DEFAULT_FALLBACK_LONGITUDE)


def _ResolveUserFacilityIds(currentUser: Optional[Dict[str, Any]]) -> set[str]:
    """Kimliği doğrulanmış kullanıcının erişebildiği kurum/tesis kimliklerini çözümler."""
    if not currentUser:
        return set()

    userId = str(currentUser.get("userId") or "").strip()
    userEmail = str(currentUser.get("email") or "").strip().lower()
    facilityIds: set[str] = set()
    if userId:
        facilityIds.add(f"FAC-{userId}")
        if userId in ("usr_default_vet", "10492801") or userEmail == "ahmet.yilmaz@email.com":
            facilityIds.add("FAC-1042")

    if userEmail:
        try:
            for instRow in databaseManagerInstance.GetRegisteredInstitutions(onlyMapVisible=False):
                instEmail = str(instRow.get("email") or "").strip().lower()
                instId = str(instRow.get("institutionId") or "").strip()
                if instId and instEmail and instEmail == userEmail:
                    facilityIds.add(instId)
        except Exception as lookupException:
            loggerInstance.warning(f"Kullanıcı tesis eşleşmesi okunamadı: {lookupException}")

    return facilityIds


def _CanUserViewMapPoint(
    pointItem: MapFocusPoint,
    currentUser: Optional[Dict[str, Any]],
    userFacilityIds: set[str],
    hiddenFacilityIds: Optional[set[str]] = None,
    hiddenOwnerUserIds: Optional[set[str]] = None,
) -> bool:
    """Özel bildirileri ve görünürlüğünü kapatan kurum pinlerini yalnızca yetkili taraflara gösterir."""
    userRole = str(currentUser.get("role") or "").strip().lower() if currentUser else ""
    currentUserId = str(currentUser.get("userId") or "").strip() if currentUser else ""
    isAdminUser = userRole == "admin"
    isCreatorOwner = bool(
        currentUserId and pointItem.createdByUserId and currentUserId == pointItem.createdByUserId
    )
    matchesUserFacility = bool(
        (pointItem.targetFacilityId and pointItem.targetFacilityId.strip() in userFacilityIds)
        or any(targetId and targetId.strip() in userFacilityIds for targetId in pointItem.targetFacilityIds)
    )

    visibilityMode = (pointItem.visibility or "public").strip().lower()
    if visibilityMode == "private_institution":
        if currentUser is None:
            return False
        return isAdminUser or isCreatorOwner or matchesUserFacility

    if (
        (hiddenFacilityIds or hiddenOwnerUserIds)
        and pointItem.pointType.strip().lower() in CORPORATE_ONLY_POINT_TYPES
    ):
        isHiddenFacility = bool(
            (hiddenFacilityIds and pointItem.targetFacilityId and pointItem.targetFacilityId.strip() in hiddenFacilityIds)
            or (
                hiddenFacilityIds
                and any(targetId and targetId.strip() in hiddenFacilityIds for targetId in pointItem.targetFacilityIds)
            )
            or (hiddenOwnerUserIds and pointItem.createdByUserId and pointItem.createdByUserId.strip() in hiddenOwnerUserIds)
        )
        if isHiddenFacility and not (isAdminUser or isCreatorOwner or matchesUserFacility):
            return False

    return True


def ValidateAndResolveInstitutionsWithinRadius(
    latitude: float,
    longitude: float,
    requestedIds: List[str],
    registeredInstitutions: List[Dict[str, Any]],
    maxDistanceKm: float = NEARBY_INSTITUTION_RADIUS_KM,
) -> Tuple[List[str], List[str]]:
    """Seçilen kurumsal alıcıların sistemde kayıtlı ve belirtilen yarıçap (10 km) içinde olduğunu doğrular."""
    dedupedIds: List[str] = []
    for rawId in requestedIds:
        cleanId = str(rawId or "").strip()
        if cleanId and cleanId not in dedupedIds:
            dedupedIds.append(cleanId)

    if not dedupedIds:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Özel kurumsal bildiri için sistemde kayıtlı en az bir kurum seçilmelidir.",
        )

    institutionsById = {
        str(instRow.get("institutionId") or "").strip(): instRow
        for instRow in registeredInstitutions
        if str(instRow.get("institutionId") or "").strip()
    }

    resolvedIds: List[str] = []
    resolvedNames: List[str] = []
    for selectedId in dedupedIds:
        matchedInstitution = institutionsById.get(selectedId)
        if matchedInstitution is None:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Seçilen kurum sistemde kayıtlı değil: '{selectedId}'. Yalnızca listedeki kayıtlı kurumlar seçilebilir.",
            )
        instLat, instLon = _ResolveInstitutionCoordinates(matchedInstitution)
        distanceKm = CalculateHaversineDistanceKm(latitude, longitude, instLat, instLon)
        if distanceKm > maxDistanceKm:
            instLabel = str(matchedInstitution.get("name") or selectedId)
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"'{instLabel}' konuma {distanceKm:.1f} km uzaklıkta (izin verilen sınır: {maxDistanceKm:.0f} km).",
            )
        resolvedIds.append(selectedId)
        resolvedNames.append(str(matchedInstitution.get("name") or selectedId))

    return resolvedIds, resolvedNames


@router.get(
    "/nearby-institutions",
    response_model=NearbyInstitutionsResponse,
    status_code=status.HTTP_200_OK,
    summary="10 km Çevresindeki En Yakın Kayıtlı Kurumları Öner (Belediye Öncelikli)",
    description="Özel bildiri göndermek isteyen kullanıcılar için belirtilen konuma 10 km çevresinde bulunan sistemde kayıtlı kurumları belediye önceliği ve mesafeye göre sıralar.",
)
async def GetNearbyInstitutionsEndpoint(
    latitude: float = Query(DEFAULT_FALLBACK_LATITUDE, description="Referans enlem koordinatı"),
    longitude: float = Query(DEFAULT_FALLBACK_LONGITUDE, description="Referans boylam koordinatı"),
    maxDistanceKm: float = Query(NEARBY_INSTITUTION_RADIUS_KM, gt=0, le=50.0, description="Maksimum uzaklık yarıçapı (km)"),
    maxResults: int = Query(25, ge=1, le=50, description="Döndürülecek maksimum kurum sayısı"),
) -> NearbyInstitutionsResponse:
    """Kayıtlı kurumları yarıçapa göre filtreleyip önce belediye önceliğine, sonra mesafeye göre sıralar."""
    try:
        rawInstitutions = await run_in_threadpool(databaseManagerInstance.GetRegisteredInstitutions)
        scoredInstitutions: List[NearbyInstitutionItem] = []

        for rawItem in rawInstitutions:
            institutionName = str(rawItem.get("name") or "Kurumsal Kurum").strip()
            normalizedType, priorityRank, priorityBadge = _ClassifyInstitutionPriority(
                institutionType=str(rawItem.get("institutionType") or ""),
                institutionName=institutionName,
            )
            instLat, instLon = _ResolveInstitutionCoordinates(rawItem)
            distanceValueKm = round(
                CalculateHaversineDistanceKm(latitude, longitude, instLat, instLon),
                2,
            )
            if distanceValueKm > maxDistanceKm:
                continue
            scoredInstitutions.append(
                NearbyInstitutionItem(
                    institutionId=str(rawItem.get("institutionId") or ""),
                    name=institutionName,
                    institutionType=normalizedType,
                    priorityRank=priorityRank,
                    priorityBadge=priorityBadge,
                    province=str(rawItem.get("province") or "Belirtilmedi"),
                    district=str(rawItem.get("district") or "Merkez"),
                    latitude=instLat,
                    longitude=instLon,
                    distanceKm=distanceValueKm,
                    phone=rawItem.get("phone"),
                    address=rawItem.get("address"),
                )
            )

        scoredInstitutions.sort(
            key=lambda institutionItem: (
                institutionItem.priorityRank,
                institutionItem.distanceKm,
                institutionItem.name.lower(),
            )
        )
        limitedInstitutions = scoredInstitutions[:maxResults]

        return NearbyInstitutionsResponse(
            success=True,
            institutions=limitedInstitutions,
            totalCount=len(limitedInstitutions),
        )
    except Exception as nearbyException:
        loggerInstance.error(f"En yakın kurumları sorgulama hatası: {nearbyException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Kayıtlı kurumlar listelenirken hata oluştu: {str(nearbyException)}",
        )


@router.get(
    "/focus-points",
    response_model=MapFocusPointsResponse,
    status_code=status.HTTP_200_OK,
    summary="Harita Odak Noktalarını Listele (Koordinat, Yarıçap ve Tür Bazlı)",
    description="Filtreleme kriterlerine (koordinat, yarıçap km, metin araması, görünürlük veya çoklu nokta türü) göre aktif harita işaretçilerini SQLite veritabanından döndürür.",
)
async def GetMapFocusPointsEndpoint(
    species: Optional[str] = Query(None, description="Tür filtresi ('dog', 'cat', 'cattle', 'all')"),
    province: Optional[str] = Query(None, description="İsteğe bağlı il filtresi"),
    district: Optional[str] = Query(None, description="İsteğe bağlı ilçe filtresi"),
    pointType: Optional[str] = Query(None, description="Nokta türü filtresi (virgülle ayrılmış çoklu tip destekler)"),
    latitude: Optional[float] = Query(None, description="Merkez enlem koordinatı (mesafe hesabı ve yarıçap filtresi için)"),
    longitude: Optional[float] = Query(None, description="Merkez boylam koordinatı (mesafe hesabı ve yarıçap filtresi için)"),
    radiusKm: Optional[float] = Query(None, gt=0, description="Arama yarıçapı (km)"),
    searchQuery: Optional[str] = Query(None, description="Başlık, açıklama veya konum içinde metin araması"),
    visibilityFilter: Optional[str] = Query(None, description="Görünürlük filtresi ('all', 'public', 'private_institution')"),
    tags: Optional[str] = Query(None, description="Bildirim etiket filtresi (virgülle ayrılmış: saldirgan,hasta,ac,basibos,kayip)"),
    includeExpired: bool = Query(False, description="Süresi dolmuş bildirimleri dahil et"),
    currentUser: Optional[Dict[str, Any]] = Depends(GetOptionalAuthenticatedUser),
) -> MapFocusPointsResponse:
    """Harita odak noktalarını görünürlük, geçerlilik süresi, koordinat, yarıçap, çoklu tür ve etiket kriterlerine göre filtreleyip döner."""
    try:
        filteredPoints = await run_in_threadpool(
            globalMapStore.GetFocusPoints,
            species=species,
            province=province,
            district=district,
            pointType=pointType,
            includeExpired=includeExpired,
            tags=tags,
        )

        requestedTagSet = (
            {
                _NormalizeReportTag(token)
                for token in tags.split(",")
                if token.strip() and token.strip().lower() != "all"
            }
            if tags and tags != "all"
            else set()
        )

        # Onaylı, koordinatı kayıtlı tesisleri otomatik harita pini olarak ekle
        mappedFacilities = await run_in_threadpool(
            databaseManagerInstance.GetMappedFacilities,
            False,
        )
        existingFacilityIdsOnMap = {
            pointItem.targetFacilityId.strip()
            for pointItem in filteredPoints
            if pointItem.targetFacilityId
            and pointItem.pointType.strip().lower() in CORPORATE_ONLY_POINT_TYPES
        }
        allowedPointTypes = (
            {token.strip().lower() for token in pointType.split(",") if token.strip()}
            if pointType and pointType.strip()
            else set()
        )
        for facilityItem in mappedFacilities:
            facId = facilityItem["facilityId"]
            if facId in existingFacilityIdsOnMap:
                continue
            facTypeRaw = facilityItem.get("facilityType", "farm")
            if "muni" in facTypeRaw:
                pinType = "municipality"
                pinSpecies = "all"
            elif "vet" in facTypeRaw:
                pinType = "vet_clinic"
                pinSpecies = "all"
            elif "shelter" in facTypeRaw:
                pinType = "shelter"
                pinSpecies = "all"
            else:
                pinType = "barn"
                pinSpecies = "cattle"

            if allowedPointTypes and pinType not in allowedPointTypes:
                continue
            # Yalnızca tag filtresi seçildiyse otomatik kurum pinlerini gizle
            if requestedTagSet and not allowedPointTypes:
                continue
            if species and species.strip().lower() not in ("", "all"):
                requestedSpecies = species.strip().lower()
                if pinSpecies != "all" and pinSpecies != requestedSpecies:
                    continue
            if province and province.strip() and province.strip().lower() != facilityItem["province"].lower():
                continue
            if district and district.strip() and district.strip().lower() != facilityItem["district"].lower():
                continue

            addressText = (facilityItem.get("address") or "").strip()
            detailParts = [
                f"Adres: {addressText}" if addressText else f"{facilityItem['district']} / {facilityItem['province']}",
            ]
            if facilityItem.get("phone"):
                detailParts.append(f"Tel: {facilityItem['phone']}")
            if facilityItem.get("workingHours"):
                detailParts.append(f"Saatler: {facilityItem['workingHours']}")

            filteredPoints.append(
                MapFocusPoint(
                    id=f"fac_pin_{facId}",
                    title=facilityItem["facilityName"],
                    pointType=pinType,
                    latitude=facilityItem["latitude"],
                    longitude=facilityItem["longitude"],
                    animalCount=0,
                    species=pinSpecies,
                    province=facilityItem["province"],
                    district=facilityItem["district"],
                    neighborhood=addressText[:80] if addressText else facilityItem["district"],
                    status="active",
                    details=" • ".join(detailParts),
                    visibility="public",
                    targetFacilityId=facId,
                    targetFacilityIds=[facId],
                    targetInstitutionName=facilityItem["facilityName"],
                    isExpired=False,
                )
            )

        hasPrivatePoints = any(
            (pointItem.visibility or "public").lower() == "private_institution"
            for pointItem in filteredPoints
        )
        hiddenFacilityIds, hiddenOwnerUserIds = await run_in_threadpool(
            databaseManagerInstance.GetHiddenFacilitiesAndOwners
        )
        hasHiddenCorpPoints = bool(hiddenFacilityIds or hiddenOwnerUserIds)
        userFacilityIds = (
            await run_in_threadpool(_ResolveUserFacilityIds, currentUser)
            if (hasPrivatePoints or hasHiddenCorpPoints) and currentUser is not None
            else set()
        )
        filteredPoints = [
            pointItem
            for pointItem in filteredPoints
            if _CanUserViewMapPoint(
                pointItem,
                currentUser,
                userFacilityIds,
                hiddenFacilityIds=hiddenFacilityIds,
                hiddenOwnerUserIds=hiddenOwnerUserIds,
            )
        ]

        if visibilityFilter and visibilityFilter.strip().lower() in ALLOWED_MAP_VISIBILITIES:
            expectedVisibility = visibilityFilter.strip().lower()
            filteredPoints = [
                pointItem
                for pointItem in filteredPoints
                if (pointItem.visibility or "public").lower() == expectedVisibility
            ]

        # Metin araması varsa uygula
        if searchQuery and searchQuery.strip():
            normalizedSearch = searchQuery.strip().lower()
            filteredPoints = [
                pointItem
                for pointItem in filteredPoints
                if (
                    normalizedSearch in pointItem.title.lower()
                    or normalizedSearch in pointItem.details.lower()
                    or normalizedSearch in pointItem.pointType.lower()
                    or normalizedSearch in pointItem.province.lower()
                    or normalizedSearch in pointItem.district.lower()
                    or normalizedSearch in pointItem.neighborhood.lower()
                    or normalizedSearch in (pointItem.targetInstitutionName or "").lower()
                )
            ]

        # Merkez koordinat verildiyse Haversine uzaklık hesapla ve yarıçapa göre filtrele/sırala
        if latitude is not None and longitude is not None:
            pointsWithDistance: List[MapFocusPoint] = []
            for pointItem in filteredPoints:
                distanceValueKm = round(
                    CalculateHaversineDistanceKm(
                        latitude, longitude, pointItem.latitude, pointItem.longitude
                    ),
                    2,
                )
                if radiusKm is not None and distanceValueKm > radiusKm:
                    continue
                pointsWithDistance.append(
                    pointItem.model_copy(update={"distanceKm": distanceValueKm})
                )
            pointsWithDistance.sort(
                key=lambda sortedPoint: sortedPoint.distanceKm if sortedPoint.distanceKm is not None else float("inf")
            )
            filteredPoints = pointsWithDistance

        return MapFocusPointsResponse(
            success=True,
            points=filteredPoints,
            totalCount=len(filteredPoints),
        )
    except Exception as generalException:
        loggerInstance.error(f"Harita noktaları getirme hatası: {generalException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Harita verileri yüklenirken hata oluştu: {str(generalException)}",
        )


@router.post(
    "/focus-points",
    response_model=AddMapPointResponse,
    status_code=status.HTTP_201_CREATED,
    summary="Yeni Harita Odak Noktası veya Bildirim Ekle",
    description="Kullanıcı veya saha personeli tarafından topluluğa açık veya seçilen kuruma özel bildiri oluşturur.",
)
async def AddMapPointEndpoint(
    requestData: AddMapPointRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> AddMapPointResponse:
    """Yeni harita işaretçisini doğrulayarak sisteme kaydeder."""
    sanitizedPointType = SanitizeText(requestData.pointType).strip().lower()
    callerRole = str(authenticatedUser.get("role") or "user").strip().lower()
    if callerRole in INDIVIDUAL_ROLES and sanitizedPointType in CORPORATE_ONLY_POINT_TYPES:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Bireysel kullanıcılar haritaya kuruluş/tesis ekleyemez; yalnızca 'Acil İhbar' veya 'Besleme Odağı' bildirimi ekleyebilirsiniz.",
        )

    visibilityMode = (requestData.visibility or "public").strip().lower()
    if visibilityMode not in ALLOWED_MAP_VISIBILITIES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz görünürlük değeri. 'public' veya 'private_institution' kullanın.",
        )

    requestedFacilityIds: List[str] = list(requestData.targetFacilityIds or [])
    if requestData.targetFacilityId and requestData.targetFacilityId.strip():
        cleanLegacyId = requestData.targetFacilityId.strip()
        if cleanLegacyId not in requestedFacilityIds:
            requestedFacilityIds.insert(0, cleanLegacyId)

    resolvedFacilityIds: List[str] = []
    resolvedInstitutionNames: List[str] = []
    cleanTargetFacilityId: Optional[str] = None
    cleanTargetInstitutionName: Optional[str] = None

    if visibilityMode == "private_institution":
        registeredInstitutions = await run_in_threadpool(databaseManagerInstance.GetRegisteredInstitutions)
        resolvedFacilityIds, resolvedInstitutionNames = ValidateAndResolveInstitutionsWithinRadius(
            latitude=requestData.latitude,
            longitude=requestData.longitude,
            requestedIds=requestedFacilityIds,
            registeredInstitutions=registeredInstitutions,
            maxDistanceKm=NEARBY_INSTITUTION_RADIUS_KM,
        )
        cleanTargetFacilityId = resolvedFacilityIds[0]
        cleanTargetInstitutionName = ", ".join(resolvedInstitutionNames)

    createdUtc = datetime.now(timezone.utc)
    createdAtIso = createdUtc.isoformat()
    effectiveDurationHours: Optional[int] = requestData.durationHours
    if effectiveDurationHours is None and (
        callerRole in INDIVIDUAL_ROLES or sanitizedPointType in EPHEMERAL_REPORT_TYPES
    ):
        effectiveDurationHours = DEFAULT_REPORT_DURATION_HOURS

    if effectiveDurationHours is not None and not (
        MIN_REPORT_DURATION_HOURS <= effectiveDurationHours <= MAX_REPORT_DURATION_HOURS
    ):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Bildirim süresi 12 saat ile 1 ay (720 saat) arasında olmalıdır.",
        )

    expiresAtIso: Optional[str] = (
        (createdUtc + timedelta(hours=effectiveDurationHours)).isoformat()
        if effectiveDurationHours is not None
        else None
    )

    validatedTags = _ValidateAndNormalizeReportTags(requestData.tags)
    cleanImageUrl: Optional[str] = None
    if requestData.imageUrl and requestData.imageUrl.strip():
        candidateUrl = requestData.imageUrl.strip()
        if not MAP_POINT_IMAGE_URL_PATTERN.match(candidateUrl):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Geçersiz bildirim görsel yolu. Önce '/map/focus-points/upload-image' ile görsel yükleyin.",
            )
        cleanImageUrl = candidateUrl

    cleanLinkedAnimalId: Optional[str] = None
    resolvedLinkedSnapshot: Optional[Dict[str, Any]] = None
    if requestData.linkedAnimalId and requestData.linkedAnimalId.strip():
        cleanLinkedAnimalId = SanitizeText(requestData.linkedAnimalId.strip())
        serverProfile = await run_in_threadpool(
            databaseManagerInstance.GetAnimalPublicProfile,
            cleanLinkedAnimalId,
        )
        clientSnapshot = (
            requestData.linkedAnimalSnapshot
            if isinstance(requestData.linkedAnimalSnapshot, dict)
            else {}
        )
        snapshotPhotoUrls: List[str] = []
        if serverProfile and serverProfile.get("photoUrls"):
            snapshotPhotoUrls = [str(urlItem).strip() for urlItem in serverProfile["photoUrls"] if str(urlItem).strip()][:3]
        elif isinstance(clientSnapshot.get("photoUrls"), list):
            for rawUrl in clientSnapshot["photoUrls"][:3]:
                candidatePhotoUrl = str(rawUrl or "").strip()
                if re.match(r"^(/animals/|/map/uploads/|https?://)", candidatePhotoUrl):
                    snapshotPhotoUrls.append(candidatePhotoUrl)

        def _PickSanitizedField(fieldKey: str) -> str:
            serverValue = str((serverProfile or {}).get(fieldKey) or "").strip()
            clientValue = str(clientSnapshot.get(fieldKey) or "").strip()
            return SanitizeText(serverValue or clientValue)

        resolvedLinkedSnapshot = {
            "animalId": cleanLinkedAnimalId,
            "species": _PickSanitizedField("species") or requestData.species,
            "name": _PickSanitizedField("name"),
            "breed": _PickSanitizedField("breed"),
            "age": _PickSanitizedField("age"),
            "gender": _PickSanitizedField("gender"),
            "coatColor": _PickSanitizedField("coatColor"),
            "healthStatus": _PickSanitizedField("healthStatus") or "healthy",
            "vaccinationStatus": _PickSanitizedField("vaccinationStatus"),
            "notes": _PickSanitizedField("notes"),
            "contactName": _PickSanitizedField("contactName"),
            "contactPhone": _PickSanitizedField("contactPhone"),
            "contactEmail": _PickSanitizedField("contactEmail"),
            "barnName": _PickSanitizedField("barnName"),
            "province": _PickSanitizedField("province") or SanitizeText(requestData.province),
            "district": _PickSanitizedField("district") or SanitizeText(requestData.district),
            "ownerUserId": str(
                (serverProfile or {}).get("ownerUserId")
                or authenticatedUser.get("userId")
                or ""
            ).strip() or None,
            "photoUrls": snapshotPhotoUrls,
        }

    try:
        newPointId = f"pnt_dyn_{uuid.uuid4().hex[:8]}"
        newFocusPoint = MapFocusPoint(
            id=newPointId,
            title=SanitizeText(requestData.title),
            pointType=SanitizeText(requestData.pointType),
            latitude=requestData.latitude,
            longitude=requestData.longitude,
            animalCount=requestData.animalCount,
            species=requestData.species,
            province=SanitizeText(requestData.province),
            district=SanitizeText(requestData.district),
            neighborhood=SanitizeText(requestData.neighborhood),
            status="active",
            details=SanitizeText(requestData.details),
            visibility=visibilityMode,
            targetFacilityId=cleanTargetFacilityId,
            targetFacilityIds=resolvedFacilityIds,
            targetInstitutionName=cleanTargetInstitutionName,
            createdByUserId=str(authenticatedUser.get("userId") or "").strip() or None,
            createdAt=createdAtIso,
            durationHours=effectiveDurationHours,
            expiresAt=expiresAtIso,
            isExpired=False,
            tags=validatedTags,
            imageUrl=cleanImageUrl,
            linkedAnimalId=cleanLinkedAnimalId,
            linkedAnimalSnapshot=resolvedLinkedSnapshot,
        )

        await run_in_threadpool(globalMapStore.AddFocusPoint, newFocusPoint)
        loggerInstance.info(
            f"Yeni harita noktası eklendi ({visibilityMode}): {newPointId} - {newFocusPoint.title}"
        )

        return AddMapPointResponse(
            success=True,
            pointId=newPointId,
            message="Harita odak noktası başarıyla kaydedildi.",
        )
    except HTTPException:
        raise
    except Exception as generalException:
        loggerInstance.error(f"Harita noktası ekleme hatası: {generalException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Harita noktası eklenirken hata: {str(generalException)}",
        )


@router.post(
    "/focus-points/upload-image",
    status_code=status.HTTP_201_CREATED,
    summary="Harita Bildirimi Fotoğrafı Yükle",
    description="Harita bildirimi için doğrulanan JPEG fotoğrafını kaydeder ve güvenli sunum yolunu döner.",
)
async def UploadMapPointImageEndpoint(
    image: UploadFile = File(..., description="Bildirim fotoğrafı (JPEG/PNG/WEBP, maks 5 MB)"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> Dict[str, Any]:
    """Bildirim görselini OpenCV ile doğrular, yeniden boyutlandırıp JPEG olarak saklar."""
    rawBytes = await image.read()
    if not rawBytes or len(rawBytes) > MAP_POINT_UPLOAD_MAX_BYTES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Fotoğraf boş olamaz ve en fazla 5 MB boyutunda olabilir.",
        )

    imageArray = np.frombuffer(rawBytes, dtype=np.uint8)
    decodedImage = cv2.imdecode(imageArray, cv2.IMREAD_COLOR)
    if decodedImage is None or decodedImage.size == 0:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz görüntü dosyası. Lütfen JPEG veya PNG formatında fotoğraf yükleyin.",
        )

    heightPx, widthPx = decodedImage.shape[:2]
    if widthPx > MAP_POINT_UPLOAD_MAX_WIDTH:
        scaleRatio = MAP_POINT_UPLOAD_MAX_WIDTH / float(widthPx)
        newHeightPx = max(1, int(heightPx * scaleRatio))
        decodedImage = cv2.resize(
            decodedImage,
            (MAP_POINT_UPLOAD_MAX_WIDTH, newHeightPx),
            interpolation=cv2.INTER_AREA,
        )

    MAP_POINT_UPLOAD_DIR.mkdir(parents=True, exist_ok=True)
    fileName = f"mp_{uuid.uuid4().hex[:12]}.jpg"
    outputPath = (MAP_POINT_UPLOAD_DIR / fileName).resolve()
    isSaved = cv2.imwrite(str(outputPath), decodedImage, [cv2.IMWRITE_JPEG_QUALITY, 86])
    if not isSaved or not outputPath.is_file():
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail="Bildirim fotoğrafı sunucuya kaydedilemedi.",
        )

    loggerInstance.info(
        f"Bildirim fotoğrafı yüklendi ({authenticatedUser.get('userId')}): {fileName}"
    )
    return {
        "success": True,
        "imageUrl": f"/map/uploads/{fileName}",
        "filename": fileName,
    }


@router.get(
    "/uploads/{filename}",
    summary="Harita Bildirim Fotoğrafını Getir",
    description="Sıkı dosya adı doğrulaması ile yüklenen harita bildirimi fotoğrafını döner.",
)
async def GetMapPointImageEndpoint(filename: str) -> FileResponse:
    """Path traversal korumalı bildirim fotoğrafı sunumu."""
    cleanName = (filename or "").strip()
    if not MAP_POINT_FILENAME_PATTERN.match(cleanName):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz dosya adı.",
        )
    resolvedPath = (MAP_POINT_UPLOAD_DIR / cleanName).resolve()
    uploadRoot = MAP_POINT_UPLOAD_DIR.resolve()
    if uploadRoot not in resolvedPath.parents or not resolvedPath.is_file():
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Fotoğraf bulunamadı.",
        )
    return FileResponse(path=str(resolvedPath), media_type="image/jpeg")


@router.get(
    "/my-points",
    response_model=MyMapPointsResponse,
    status_code=status.HTTP_200_OK,
    summary="Kullanıcının Yaptığı Harita Bildirimleri ve Kurumsal Cevapları",
)
async def GetMyMapPointsEndpoint(
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> MyMapPointsResponse:
    """Kullanıcının geçmişte oluşturduğu harita bildirimlerini ve kurumsal yanıtlarını döner."""
    userId = str(authenticatedUser.get("userId") or "").strip()
    try:
        userPoints = await run_in_threadpool(globalMapStore.GetFocusPointsByCreator, userId)
        repliesMap = await run_in_threadpool(
            databaseManagerInstance.GetRepliesForPoints,
            [pointItem.id for pointItem in userPoints],
        )
        itemsList = [
            MyMapPointWithRepliesItem(
                point=pointItem,
                replies=[MapPointReplyItem(**replyDict) for replyDict in repliesMap.get(pointItem.id, [])],
            )
            for pointItem in userPoints
        ]
        return MyMapPointsResponse(
            success=True,
            items=itemsList,
            totalCount=len(itemsList),
        )
    except Exception as myPointsException:
        loggerInstance.error(f"Kullanıcı harita bildirimleri alınamadı ({userId}): {myPointsException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Bildirimleriniz yüklenemedi: {myPointsException}",
        )


@router.get(
    "/focus-points/{point_id}/replies",
    response_model=MapPointRepliesResponse,
    status_code=status.HTTP_200_OK,
    summary="Harita Bildiriminin Kurumsal Cevaplarını Listele",
)
async def GetMapPointRepliesEndpoint(
    point_id: str,
    currentUser: Optional[Dict[str, Any]] = Depends(GetOptionalAuthenticatedUser),
) -> MapPointRepliesResponse:
    """Belirtilen harita bildirimine yazılmış kurumsal cevapları döner."""
    cleanPointId = point_id.strip()
    pointObj = await run_in_threadpool(globalMapStore.GetFocusPointById, cleanPointId)
    if pointObj is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Harita bildirimi bulunamadı.")

    userFacilityIds = await run_in_threadpool(_ResolveUserFacilityIds, currentUser) if currentUser else set()
    if not _CanUserViewMapPoint(pointObj, currentUser, userFacilityIds):
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Bu bildirime erişim yetkiniz yok.")

    repliesMap = await run_in_threadpool(databaseManagerInstance.GetRepliesForPoints, [cleanPointId])
    replyItems = [MapPointReplyItem(**replyDict) for replyDict in repliesMap.get(cleanPointId, [])]
    return MapPointRepliesResponse(success=True, replies=replyItems)


@router.post(
    "/focus-points/{point_id}/replies",
    response_model=MapPointReplyItem,
    status_code=status.HTTP_201_CREATED,
    summary="Harita Bildirimine Kurumsal Cevap Yaz",
)
async def AddMapPointReplyEndpoint(
    point_id: str,
    requestData: AddMapPointReplyRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> MapPointReplyItem:
    """Kurumsal hesapların harita bildirimlerine resmi cevap ve durum güncellemesi yazmasını sağlar."""
    userRole = str(authenticatedUser.get("role") or "user").strip()
    if not _IsCorporateResponderRole(userRole):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Yalnızca kurumsal hesaplar harita bildirimlerine resmi cevap yazabilir.",
        )

    cleanPointId = point_id.strip()
    pointObj = await run_in_threadpool(globalMapStore.GetFocusPointById, cleanPointId)
    if pointObj is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Harita bildirimi bulunamadı.")

    cleanStatus = SanitizeText(requestData.statusUpdate or "").strip().lower()
    if cleanStatus not in VALID_REPLY_STATUSES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz durum güncellemesi. 'inceleniyor', 'ekip_yonlendirildi' veya 'cozuldu' kullanın.",
        )

    userId = str(authenticatedUser.get("userId") or "").strip()
    userEmail = str(authenticatedUser.get("email") or "").strip().lower()
    userFacilityIds = await run_in_threadpool(_ResolveUserFacilityIds, authenticatedUser)
    if not _CanUserViewMapPoint(pointObj, authenticatedUser, userFacilityIds):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Bu özel bildirime yanıt verme yetkiniz yok.",
        )

    resolvedFacilityId = next(iter(userFacilityIds), None)
    responderName = "Kurumsal Yetkili"
    registeredInstitutions = await run_in_threadpool(
        databaseManagerInstance.GetRegisteredInstitutions,
        onlyMapVisible=False,
    )
    matchedInst = next(
        (
            instRow
            for instRow in registeredInstitutions
            if str(instRow.get("institutionId") or "") in userFacilityIds
            or (userEmail and str(instRow.get("email") or "").strip().lower() == userEmail)
        ),
        None,
    )
    if matchedInst is not None:
        resolvedFacilityId = str(matchedInst.get("institutionId") or resolvedFacilityId)
        responderName = str(matchedInst.get("name") or responderName)
    else:
        userRow = await run_in_threadpool(databaseManagerInstance.GetUserById, userId)
        if userRow:
            responderName = str(userRow.get("barn_name") or userRow.get("full_name") or responderName)

    savedReply = await run_in_threadpool(
        databaseManagerInstance.AddMapPointReply,
        pointId=cleanPointId,
        responderUserId=userId,
        responderFacilityId=resolvedFacilityId,
        responderName=responderName,
        responderRole=userRole,
        replyMessage=SanitizeText(requestData.replyMessage),
        statusUpdate=cleanStatus,
    )
    return MapPointReplyItem(**savedReply)


@router.get(
    "/reverse-geocode",
    response_model=ReverseGeocodeResponse,
    status_code=status.HTTP_200_OK,
    summary="GPS Koordinatlarından Otomatik İl / İlçe / Mahalle Çözümleme (Reverse Geocode)",
    description="Cihazın canlı GPS enlem ve boylam koordinatını Türkiye coğrafi hiyerarşisindeki en yakın il, ilçe ve mahalleye eşleştirir.",
)
async def ReverseGeocodeEndpoint(
    latitude: float = Query(..., description="Cihaz enlem koordinatı (örn: 40.9876)"),
    longitude: float = Query(..., description="Cihaz boylam koordinatı (örn: 29.0258)"),
) -> ReverseGeocodeResponse:
    """Enlem ve boylamdan en yakın ilçe ve mahalleyi hesaplar."""
    try:
        closestProvince = "İstanbul"
        closestDistrict = "Kadıköy"
        minDistanceKm = float("inf")

        for provinceName, districtsMap in DISTRICT_CENTROIDS.items():
            for districtName, coords in districtsMap.items():
                distanceKm = CalculateHaversineDistanceKm(
                    latitude, longitude, coords[0], coords[1]
                )
                if distanceKm < minDistanceKm:
                    minDistanceKm = distanceKm
                    closestProvince = provinceName
                    closestDistrict = districtName

        # Seçilen ilçenin ilk mahallesini varsayılan olarak belirle
        neighborhoodsList = (
            GEO_HIERARCHY_DATA.get(closestProvince, {})
            .get(closestDistrict, ["Merkez"])
        )
        selectedNeighborhood = neighborhoodsList[0] if neighborhoodsList else "Merkez"

        formattedAddress = f"{selectedNeighborhood}, {closestDistrict} / {closestProvince}"

        loggerInstance.info(
            f"Reverse Geocode çözümlendi: ({latitude}, {longitude}) -> {formattedAddress} (Mesafe: {minDistanceKm:.2f} km)"
        )

        return ReverseGeocodeResponse(
            success=True,
            province=closestProvince,
            district=closestDistrict,
            neighborhood=selectedNeighborhood,
            latitude=latitude,
            longitude=longitude,
            formattedAddress=formattedAddress,
            distanceKm=round(minDistanceKm, 2),
        )
    except Exception as generalException:
        loggerInstance.error(f"Reverse geocode hatası: {generalException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Konum çözümleme hatası: {str(generalException)}",
        )
