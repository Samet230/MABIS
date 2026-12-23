"""ZooID (MABIS) - Yönetici ve Belediye Şikayet/Başvuru Veri Deposu (Admin Store).

Bu modül gelen vatandaş şikayetleri/ihbarları, belediye takip talepleri ve
yöneticilik başvurularının durumlarını, geri cevaplarını ve onay süreçlerini
SQLite veritabanı üzerinde kalıcı olarak yönetir.
"""

import datetime
import json
from typing import Any, Dict, List, Optional
import uuid

from src.database.db_manager import DatabaseManager, ShouldSeedDemoData
from src.utils.logger import GetLogger
from src.utils.security import SanitizeText

loggerInstance = GetLogger("AdminStore")
databaseManagerInstance = DatabaseManager()

INITIAL_MANAGER_APPLICATIONS: List[Dict[str, Any]] = [
    {
        "applicantId": "app_mgr_001",
        "userId": "usr_mgr_001",
        "email": "ciftlik_yoneticisi@toros.com",
        "fullName": "Ahmet Toros",
        "managerType": "barn_owner",
        "managerTypeLabel": "Ahır / Çiftlik Sahibi",
        "facilityName": "Toros Damızlık Sığır Çiftliği",
        "taxOrLicenseNumber": "VRG-1049281-TR",
        "applicationNotes": "250 baş büyükbaş damızlık kapasiteli işletme. Biyometrik tescil için yönetici onayı talep ediyoruz.",
        "status": "pending_admin_approval",
        "adminResponseNote": "",
        "submittedAt": "07.10.2026 10:30",
        "reviewedAt": None,
        "reviewedBy": None,
    },
    {
        "applicantId": "app_mgr_002",
        "userId": "usr_mgr_002",
        "email": "barinak_muduru@kadikoy.bel.tr",
        "fullName": "Dr. Sevgi Demir",
        "managerType": "municipality",
        "managerTypeLabel": "Belediye Barınağı / Veteriner İşleri",
        "facilityName": "Kadıköy Belediyesi Geçici Hayvan Bakımevi",
        "taxOrLicenseNumber": "BELD-SICIL-3401-KD",
        "applicationNotes": "İlçe genelinde sahipsiz sokak hayvanı kısırlaştırma ve mikroçip/biyometrik kayıt entegrasyonu.",
        "status": "approved",
        "adminResponseNote": "Belediye resmi protokol belgesi doğrulandı. Yönetici yetkileri tanımlandı.",
        "submittedAt": "06.10.2026 14:15",
        "reviewedAt": "06.10.2026 16:00",
        "reviewedBy": "admin_master",
    },
]

INITIAL_CITIZEN_REPORTS: List[Dict[str, Any]] = [
    {
        "reportId": "rep_init_001",
        "trackingNumber": "MUNI-2026-4819",
        "species": "dog",
        "province": "İstanbul",
        "district": "Kadıköy",
        "neighborhood": "Moda",
        "latitude": 40.9856,
        "longitude": 29.0289,
        "healthStatus": "needs_neutering",
        "notes": "Moda sahil parkında kulak küpesiz, uysal sarman köpek. Kısırlaştırma ve aşı kontrolü talep ediliyor.",
        "reporterName": "Ahmet Yılmaz",
        "reporterPhone": "0532 555 1234",
        "status": "in_review",
        "adminReplies": [
            {
                "replyId": "rep_reply_01",
                "adminId": "admin_master",
                "message": "İhbarınız Kadıköy Belediyesi Veteriner İşleri 2 No'lu Mobil Kısırlaştırma Ekibine sevk edildi.",
                "dispatchedUnit": "Kadıköy Mobil Kısırlaştırma Ekibi-2",
                "timestamp": "07.10.2026 12:05",
            }
        ],
        "submittedAt": "07.10.2026 11:45",
    },
    {
        "reportId": "rep_init_002",
        "trackingNumber": "MUNI-2026-7732",
        "species": "cat",
        "province": "Ankara",
        "district": "Çankaya",
        "neighborhood": "Tunalı Hilmi",
        "latitude": 39.9042,
        "longitude": 32.8601,
        "healthStatus": "injured",
        "notes": "Kuğulu Park civarında sol ön patisi aksayan tekir kedi. Acil veteriner müdahalesi gerekebilir.",
        "reporterName": "Zeynep Kaya",
        "reporterPhone": "0544 333 9876",
        "status": "dispatched",
        "adminReplies": [
            {
                "replyId": "rep_reply_02",
                "adminId": "admin_master",
                "message": "Acil veteriner nakil aracı olay yerine yönlendirildi. Tedavi sonrası bilgi paylaşılacaktır.",
                "dispatchedUnit": "Çankaya Acil Veteriner Müdahale Ekibi",
                "timestamp": "07.10.2026 14:25",
            }
        ],
        "submittedAt": "07.10.2026 14:10",
    },
]


class AdminDataStore:
    """Yönetici onay ve vatandaş şikayet/ihbar takip veritabanı yöneticisi."""

    def __init__(self, databaseManager: Optional[DatabaseManager] = None) -> None:
        self.databaseManager: DatabaseManager = databaseManager or databaseManagerInstance
        self._EnsureInitialSeedData()

    def _EnsureInitialSeedData(self) -> None:
        """Tablolar boşsa ve demo doldurma aktifse başlangıç örnek verilerini SQLite'a yazar."""
        if not ShouldSeedDemoData():
            return
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()

            cursorInstance.execute("SELECT COUNT(*) FROM manager_applications;")
            if cursorInstance.fetchone()[0] == 0:
                for applicationItem in INITIAL_MANAGER_APPLICATIONS:
                    cursorInstance.execute(
                        """
                        INSERT OR IGNORE INTO manager_applications (
                            applicant_id, user_id, email, full_name, manager_type,
                            manager_type_label, facility_name, tax_or_license_number,
                            application_notes, status, admin_response_note,
                            submitted_at, reviewed_at, reviewed_by
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                        """,
                        (
                            applicationItem["applicantId"],
                            applicationItem["userId"],
                            applicationItem["email"],
                            applicationItem["fullName"],
                            applicationItem["managerType"],
                            applicationItem["managerTypeLabel"],
                            applicationItem["facilityName"],
                            applicationItem["taxOrLicenseNumber"],
                            applicationItem["applicationNotes"],
                            applicationItem["status"],
                            applicationItem["adminResponseNote"],
                            applicationItem["submittedAt"],
                            applicationItem["reviewedAt"],
                            applicationItem["reviewedBy"],
                        ),
                    )

            cursorInstance.execute("SELECT COUNT(*) FROM citizen_reports;")
            if cursorInstance.fetchone()[0] == 0:
                for reportItem in INITIAL_CITIZEN_REPORTS:
                    cursorInstance.execute(
                        """
                        INSERT OR IGNORE INTO citizen_reports (
                            report_id, tracking_number, species, province, district,
                            neighborhood, latitude, longitude, health_status, notes,
                            reporter_name, reporter_phone, status, admin_replies_json, submitted_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                        """,
                        (
                            reportItem["reportId"],
                            reportItem["trackingNumber"],
                            reportItem["species"],
                            reportItem["province"],
                            reportItem["district"],
                            reportItem["neighborhood"],
                            reportItem["latitude"],
                            reportItem["longitude"],
                            reportItem["healthStatus"],
                            reportItem["notes"],
                            reportItem["reporterName"],
                            reportItem["reporterPhone"],
                            reportItem["status"],
                            json.dumps(reportItem.get("adminReplies", []), ensure_ascii=False),
                            reportItem["submittedAt"],
                        ),
                    )

            databaseConnection.commit()
        except Exception as seedException:
            loggerInstance.error(f"Admin seed verisi eklenemedi: {seedException}")
            raise
        finally:
            databaseConnection.close()

    @staticmethod
    def _RowToManagerApplication(rowItem: tuple) -> Dict[str, Any]:
        """Veritabanı satırını yönetici başvuru sözlüğüne dönüştürür."""
        return {
            "applicantId": rowItem[0],
            "userId": rowItem[1],
            "email": rowItem[2],
            "fullName": rowItem[3],
            "managerType": rowItem[4],
            "managerTypeLabel": rowItem[5],
            "facilityName": rowItem[6],
            "taxOrLicenseNumber": rowItem[7] or "",
            "applicationNotes": rowItem[8] or "",
            "status": rowItem[9],
            "adminResponseNote": rowItem[10] or "",
            "submittedAt": rowItem[11],
            "reviewedAt": rowItem[12],
            "reviewedBy": rowItem[13],
            "province": rowItem[14] if len(rowItem) > 14 else None,
            "district": rowItem[15] if len(rowItem) > 15 else None,
            "address": rowItem[16] if len(rowItem) > 16 else None,
            "latitude": float(rowItem[17]) if len(rowItem) > 17 and rowItem[17] is not None else None,
            "longitude": float(rowItem[18]) if len(rowItem) > 18 and rowItem[18] is not None else None,
        }

    @staticmethod
    def _RowToLocationChangeRequest(rowItem: tuple) -> Dict[str, Any]:
        """Veritabanı satırını kurum konum değişiklik talebi sözlüğüne dönüştürür."""
        return {
            "requestId": rowItem[0],
            "facilityId": rowItem[1],
            "requesterUserId": rowItem[2],
            "requesterEmail": rowItem[3] or "",
            "facilityName": rowItem[4],
            "currentProvince": rowItem[5] or "",
            "currentDistrict": rowItem[6] or "",
            "currentAddress": rowItem[7] or "",
            "currentLatitude": float(rowItem[8]) if rowItem[8] is not None else None,
            "currentLongitude": float(rowItem[9]) if rowItem[9] is not None else None,
            "requestedProvince": rowItem[10],
            "requestedDistrict": rowItem[11],
            "requestedAddress": rowItem[12],
            "requestedLatitude": float(rowItem[13]),
            "requestedLongitude": float(rowItem[14]),
            "changeReason": rowItem[15] or "",
            "status": rowItem[16],
            "adminResponseNote": rowItem[17] or "",
            "submittedAt": rowItem[18],
            "reviewedAt": rowItem[19],
            "reviewedBy": rowItem[20],
        }

    @staticmethod
    def _RowToCitizenReport(rowItem: tuple) -> Dict[str, Any]:
        """Veritabanı satırını vatandaş ihbar sözlüğüne dönüştürür."""
        return {
            "reportId": rowItem[0],
            "trackingNumber": rowItem[1],
            "species": rowItem[2],
            "province": rowItem[3],
            "district": rowItem[4],
            "neighborhood": rowItem[5],
            "latitude": rowItem[6],
            "longitude": rowItem[7],
            "healthStatus": rowItem[8],
            "notes": rowItem[9] or "",
            "reporterName": rowItem[10] or "Anonim Vatandaş",
            "reporterPhone": rowItem[11] or "",
            "status": rowItem[12],
            "adminReplies": json.loads(rowItem[13]) if rowItem[13] else [],
            "submittedAt": rowItem[14],
        }

    # --- YÖNETİCİ BAŞVURULARI ---
    def AddManagerApplication(self, applicationData: Dict[str, Any]) -> Dict[str, Any]:
        """Yeni bir yönetici başvurusunu kalıcı olarak kaydeder."""
        applicantId = f"app_mgr_{uuid.uuid4().hex[:8]}"
        nowTimestamp = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")
        managerType = applicationData.get("managerType", "barn_owner")
        managerTypeLabel = (
            "Ahır / Çiftlik Sahibi"
            if managerType == "barn_owner"
            else "Belediye Barınağı / Yetkilisi"
        )

        newRecord = {
            "applicantId": applicantId,
            "userId": applicationData.get("userId", f"usr_{applicantId}"),
            "email": applicationData.get("email", ""),
            "fullName": SanitizeText(applicationData.get("fullName", "")),
            "managerType": managerType,
            "managerTypeLabel": managerTypeLabel,
            "facilityName": SanitizeText(applicationData.get("facilityName", "")),
            "taxOrLicenseNumber": SanitizeText(applicationData.get("taxOrLicenseNumber", "")),
            "applicationNotes": SanitizeText(applicationData.get("applicationNotes", "")),
            "status": "pending_admin_approval",
            "adminResponseNote": "",
            "submittedAt": nowTimestamp,
            "reviewedAt": None,
            "reviewedBy": None,
            "province": SanitizeText(applicationData.get("province") or ""),
            "district": SanitizeText(applicationData.get("district") or ""),
            "address": SanitizeText(applicationData.get("address") or ""),
            "latitude": float(applicationData["latitude"]) if applicationData.get("latitude") is not None else None,
            "longitude": float(applicationData["longitude"]) if applicationData.get("longitude") is not None else None,
        }

        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO manager_applications (
                    applicant_id, user_id, email, full_name, manager_type,
                    manager_type_label, facility_name, tax_or_license_number,
                    application_notes, status, admin_response_note,
                    submitted_at, reviewed_at, reviewed_by,
                    province, district, address, latitude, longitude
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                """,
                (
                    newRecord["applicantId"],
                    newRecord["userId"],
                    newRecord["email"],
                    newRecord["fullName"],
                    newRecord["managerType"],
                    newRecord["managerTypeLabel"],
                    newRecord["facilityName"],
                    newRecord["taxOrLicenseNumber"],
                    newRecord["applicationNotes"],
                    newRecord["status"],
                    newRecord["adminResponseNote"],
                    newRecord["submittedAt"],
                    newRecord["reviewedAt"],
                    newRecord["reviewedBy"],
                    newRecord["province"],
                    newRecord["district"],
                    newRecord["address"],
                    newRecord["latitude"],
                    newRecord["longitude"],
                ),
            )
            databaseConnection.commit()
        except Exception as insertException:
            loggerInstance.error(f"Yönetici başvurusu eklenemedi: {insertException}")
            raise
        finally:
            databaseConnection.close()

        self.databaseManager.LogAudit(
            actionType="REGISTER",
            animalId=applicantId,
            species="user_management",
            operatorId="system",
            details={
                "type": "MANAGER_APPLICATION",
                "email": newRecord["email"],
                "facility": newRecord["facilityName"],
            },
        )
        return newRecord

    def GetManagerApplications(self, statusFilter: Optional[str] = None) -> List[Dict[str, Any]]:
        """Yönetici başvurularını SQLite veritabanından listeler."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if statusFilter:
                cursorInstance.execute(
                    """
                    SELECT applicant_id, user_id, email, full_name, manager_type,
                           manager_type_label, facility_name, tax_or_license_number,
                           application_notes, status, admin_response_note,
                           submitted_at, reviewed_at, reviewed_by,
                           province, district, address, latitude, longitude
                    FROM manager_applications
                    WHERE status = ?
                    ORDER BY rowid DESC;
                    """,
                    (statusFilter.strip(),),
                )
            else:
                cursorInstance.execute(
                    """
                    SELECT applicant_id, user_id, email, full_name, manager_type,
                           manager_type_label, facility_name, tax_or_license_number,
                           application_notes, status, admin_response_note,
                           submitted_at, reviewed_at, reviewed_by,
                           province, district, address, latitude, longitude
                    FROM manager_applications
                    ORDER BY rowid DESC;
                    """
                )
            rows = cursorInstance.fetchall()
            return [self._RowToManagerApplication(rowItem) for rowItem in rows]
        except Exception as queryException:
            loggerInstance.error(f"Yönetici başvuruları okunamadı: {queryException}")
            raise
        finally:
            databaseConnection.close()

    def ReviewManagerApplication(
        self, applicantId: str, action: str, adminResponseNote: str, adminId: str = "admin_master"
    ) -> Optional[Dict[str, Any]]:
        """Yönetici başvurusunu onaylar veya gerekçe ile reddeder ve veritabanında günceller."""
        nowTimestamp = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")
        sanitizedNote = SanitizeText(adminResponseNote)
        newStatus = "approved" if action.lower() == "approve" else "rejected"

        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT applicant_id, user_id, email, full_name, manager_type,
                       manager_type_label, facility_name, tax_or_license_number,
                       application_notes, status, admin_response_note,
                       submitted_at, reviewed_at, reviewed_by,
                       province, district, address, latitude, longitude
                FROM manager_applications
                WHERE applicant_id = ? OR LOWER(email) = LOWER(?)
                LIMIT 1;
                """,
                (applicantId.strip(), applicantId.strip()),
            )
            foundRow = cursorInstance.fetchone()
            if foundRow is None:
                return None

            applicationItem = self._RowToManagerApplication(foundRow)
            cursorInstance.execute(
                """
                UPDATE manager_applications
                SET status = ?, admin_response_note = ?, reviewed_at = ?, reviewed_by = ?
                WHERE applicant_id = ?;
                """,
                (
                    newStatus,
                    sanitizedNote,
                    nowTimestamp,
                    adminId,
                    applicationItem["applicantId"],
                ),
            )
            databaseConnection.commit()

            applicationItem["status"] = newStatus
            applicationItem["adminResponseNote"] = sanitizedNote
            applicationItem["reviewedAt"] = nowTimestamp
            applicationItem["reviewedBy"] = adminId
        except Exception as reviewException:
            loggerInstance.error(f"Başvuru değerlendirme hatası ({applicantId}): {reviewException}")
            raise
        finally:
            databaseConnection.close()

        assignedUserRole = (
            applicationItem.get("managerType", "barn_owner")
            if newStatus == "approved"
            else "standard_user"
        )
        if applicationItem.get("email"):
            self.databaseManager.UpdateUserRole(applicationItem["email"], assignedUserRole)

        if newStatus == "approved":
            appUserId = str(applicationItem.get("userId") or "").strip()
            targetFacilityId = "FAC-1042" if appUserId == "usr_default_vet" else f"FAC-{appUserId or applicationItem['applicantId']}"
            appManagerType = str(applicationItem.get("managerType") or "farm").strip().lower()
            mappedFacilityType = (
                "municipality"
                if "muni" in appManagerType or "belediye" in appManagerType
                else ("vet_clinic" if "vet" in appManagerType else ("shelter" if "shelter" in appManagerType or "barınak" in appManagerType else "farm"))
            )
            self.databaseManager.UpdateFacilityApprovedLocation(
                facilityId=targetFacilityId,
                province=str(applicationItem.get("province") or "Belirtilmedi"),
                district=str(applicationItem.get("district") or "Merkez"),
                address=str(applicationItem.get("address") or ""),
                latitude=applicationItem.get("latitude"),
                longitude=applicationItem.get("longitude"),
                facilityName=applicationItem.get("facilityName") or "Kurumsal Tesis",
                facilityType=mappedFacilityType,
                email=applicationItem.get("email") or None,
                taxOrLicenseNumber=applicationItem.get("taxOrLicenseNumber") or None,
            )

        self.databaseManager.LogAudit(
            actionType="UPDATE",
            animalId=applicationItem["applicantId"],
            species="user_management",
            operatorId=adminId,
            details={
                "action": action.upper(),
                "newStatus": newStatus,
                "facility": applicationItem["facilityName"],
                "note": sanitizedNote,
            },
        )
        return applicationItem

    # --- VATANDAŞ ŞİKAYET / İHBAR RAPORLARI ---
    def AddCitizenReport(self, reportData: Dict[str, Any]) -> Dict[str, Any]:
        """Yeni belediye ihbar / şikayet kaydını kalıcı olarak veritabanına ekler."""
        cleanRecord = {
            "reportId": reportData.get("reportId") or f"rep_{uuid.uuid4().hex[:8]}",
            "trackingNumber": reportData.get("trackingNumber") or f"MUNI-2026-{uuid.uuid4().hex[:4].upper()}",
            "species": reportData.get("species", "dog"),
            "province": SanitizeText(reportData.get("province", "")),
            "district": SanitizeText(reportData.get("district", "")),
            "neighborhood": SanitizeText(reportData.get("neighborhood", "")),
            "latitude": float(reportData.get("latitude", 41.0082)),
            "longitude": float(reportData.get("longitude", 28.9784)),
            "healthStatus": reportData.get("healthStatus", "pending_inspection"),
            "notes": SanitizeText(reportData.get("notes", "")),
            "reporterName": SanitizeText(reportData.get("reporterName") or "Anonim Vatandaş"),
            "reporterPhone": SanitizeText(reportData.get("reporterPhone") or ""),
            "status": reportData.get("status", "pending_inspection"),
            "adminReplies": reportData.get("adminReplies", []),
            "submittedAt": reportData.get("submittedAt") or datetime.datetime.now().strftime("%d.%m.%Y %H:%M"),
        }

        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO citizen_reports (
                    report_id, tracking_number, species, province, district,
                    neighborhood, latitude, longitude, health_status, notes,
                    reporter_name, reporter_phone, status, admin_replies_json, submitted_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                """,
                (
                    cleanRecord["reportId"],
                    cleanRecord["trackingNumber"],
                    cleanRecord["species"],
                    cleanRecord["province"],
                    cleanRecord["district"],
                    cleanRecord["neighborhood"],
                    cleanRecord["latitude"],
                    cleanRecord["longitude"],
                    cleanRecord["healthStatus"],
                    cleanRecord["notes"],
                    cleanRecord["reporterName"],
                    cleanRecord["reporterPhone"],
                    cleanRecord["status"],
                    json.dumps(cleanRecord["adminReplies"], ensure_ascii=False),
                    cleanRecord["submittedAt"],
                ),
            )
            databaseConnection.commit()
            return cleanRecord
        except Exception as reportInsertException:
            loggerInstance.error(f"Vatandaş ihbarı eklenemedi: {reportInsertException}")
            raise
        finally:
            databaseConnection.close()

    def GetCitizenReports(
        self,
        provinceFilter: Optional[str] = None,
        districtFilter: Optional[str] = None,
        statusFilter: Optional[str] = None,
    ) -> List[Dict[str, Any]]:
        """Vatandaş şikayet ve ihbar bildirimlerini SQLite veritabanından listeler."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            queryParts = [
                """
                SELECT report_id, tracking_number, species, province, district,
                       neighborhood, latitude, longitude, health_status, notes,
                       reporter_name, reporter_phone, status, admin_replies_json, submitted_at
                FROM citizen_reports
                """
            ]
            whereClauses: List[str] = []
            queryParams: List[str] = []

            if provinceFilter:
                whereClauses.append("LOWER(province) = LOWER(?)")
                queryParams.append(provinceFilter.strip())
            if districtFilter:
                whereClauses.append("LOWER(district) = LOWER(?)")
                queryParams.append(districtFilter.strip())
            if statusFilter:
                whereClauses.append("LOWER(status) = LOWER(?)")
                queryParams.append(statusFilter.strip())

            if whereClauses:
                queryParts.append("WHERE " + " AND ".join(whereClauses))
            queryParts.append("ORDER BY rowid DESC;")

            cursorInstance.execute(" ".join(queryParts), tuple(queryParams))
            rows = cursorInstance.fetchall()
            return [self._RowToCitizenReport(rowItem) for rowItem in rows]
        except Exception as queryException:
            loggerInstance.error(f"Vatandaş ihbarları listelenemedi: {queryException}")
            raise
        finally:
            databaseConnection.close()

    def ReplyToCitizenReport(
        self,
        reportIdOrTracking: str,
        newStatus: str,
        replyMessage: str,
        dispatchedUnit: Optional[str] = None,
        adminId: str = "admin_master",
    ) -> Optional[Dict[str, Any]]:
        """Vatandaş şikayetine/ihbarına resmi geri cevap yazar ve durumunu kalıcı günceller."""
        nowTimestamp = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")
        sanitizedMessage = SanitizeText(replyMessage)
        sanitizedUnit = SanitizeText(dispatchedUnit) if dispatchedUnit else "Yetkili Belediye Ekipleri"

        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT report_id, tracking_number, species, province, district,
                       neighborhood, latitude, longitude, health_status, notes,
                       reporter_name, reporter_phone, status, admin_replies_json, submitted_at
                FROM citizen_reports
                WHERE report_id = ? OR tracking_number = ?
                LIMIT 1;
                """,
                (reportIdOrTracking.strip(), reportIdOrTracking.strip()),
            )
            foundRow = cursorInstance.fetchone()
            if foundRow is None:
                return None

            reportItem = self._RowToCitizenReport(foundRow)
            repliesList = reportItem.get("adminReplies", [])
            replyEntry = {
                "replyId": f"reply_{len(repliesList) + 1:02d}",
                "adminId": adminId,
                "message": sanitizedMessage,
                "dispatchedUnit": sanitizedUnit,
                "timestamp": nowTimestamp,
            }
            repliesList.append(replyEntry)

            cursorInstance.execute(
                """
                UPDATE citizen_reports
                SET status = ?, admin_replies_json = ?
                WHERE report_id = ?;
                """,
                (
                    newStatus.strip(),
                    json.dumps(repliesList, ensure_ascii=False),
                    reportItem["reportId"],
                ),
            )
            databaseConnection.commit()

            reportItem["status"] = newStatus.strip()
            reportItem["adminReplies"] = repliesList
        except Exception as replyException:
            loggerInstance.error(f"İhbar yanıtlama hatası ({reportIdOrTracking}): {replyException}")
            raise
        finally:
            databaseConnection.close()

        self.databaseManager.LogAudit(
            actionType="UPDATE",
            animalId=reportItem["trackingNumber"],
            species="municipal_service",
            operatorId=adminId,
            details={
                "action": "ADMIN_REPLY_AND_DISPATCH",
                "status": newStatus,
                "dispatchedUnit": sanitizedUnit,
                "reply": sanitizedMessage,
            },
        )
        return reportItem

    # --- KURUM KONUM & ADRES DEĞİŞİKLİK TALEPLERİ (ROOT ONAYI) ---
    def AddOrUpdateLocationChangeRequest(
        self,
        facilityId: str,
        requesterUserId: str,
        requesterEmail: str,
        requestedProvince: str,
        requestedDistrict: str,
        requestedAddress: str,
        requestedLatitude: float,
        requestedLongitude: float,
        changeReason: str = "",
    ) -> Dict[str, Any]:
        """İlk kayıt sonrası kurum konum/adres değişikliği talebini Root onay kuyruğuna ekler/günceller."""
        cleanFacilityId = (facilityId or "FAC-1042").strip()
        currentFacility = self.databaseManager.GetFacility(cleanFacilityId)
        nowTimestamp = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")

        sanitizedProvince = SanitizeText(requestedProvince)
        sanitizedDistrict = SanitizeText(requestedDistrict)
        sanitizedAddress = SanitizeText(requestedAddress)
        sanitizedReason = SanitizeText(changeReason)

        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT request_id
                FROM facility_location_change_requests
                WHERE facility_id = ? AND status = 'pending_admin_approval'
                ORDER BY rowid DESC
                LIMIT 1;
                """,
                (cleanFacilityId,),
            )
            existingPending = cursorInstance.fetchone()
            if existingPending and existingPending[0]:
                requestId = str(existingPending[0])
                cursorInstance.execute(
                    """
                    UPDATE facility_location_change_requests
                    SET requester_user_id = ?, requester_email = ?, facility_name = ?,
                        current_province = ?, current_district = ?, current_address = ?,
                        current_latitude = ?, current_longitude = ?,
                        requested_province = ?, requested_district = ?, requested_address = ?,
                        requested_latitude = ?, requested_longitude = ?,
                        change_reason = ?, submitted_at = ?
                    WHERE request_id = ?;
                    """,
                    (
                        requesterUserId,
                        requesterEmail,
                        currentFacility["facilityName"],
                        currentFacility.get("province") or "",
                        currentFacility.get("district") or "",
                        currentFacility.get("address") or "",
                        currentFacility.get("latitude"),
                        currentFacility.get("longitude"),
                        sanitizedProvince,
                        sanitizedDistrict,
                        sanitizedAddress,
                        float(requestedLatitude),
                        float(requestedLongitude),
                        sanitizedReason,
                        nowTimestamp,
                        requestId,
                    ),
                )
            else:
                requestId = f"loc_req_{uuid.uuid4().hex[:8]}"
                cursorInstance.execute(
                    """
                    INSERT INTO facility_location_change_requests (
                        request_id, facility_id, requester_user_id, requester_email, facility_name,
                        current_province, current_district, current_address, current_latitude, current_longitude,
                        requested_province, requested_district, requested_address, requested_latitude, requested_longitude,
                        change_reason, status, admin_response_note, submitted_at, reviewed_at, reviewed_by
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'pending_admin_approval', '', ?, NULL, NULL);
                    """,
                    (
                        requestId,
                        cleanFacilityId,
                        requesterUserId,
                        requesterEmail,
                        currentFacility["facilityName"],
                        currentFacility.get("province") or "",
                        currentFacility.get("district") or "",
                        currentFacility.get("address") or "",
                        currentFacility.get("latitude"),
                        currentFacility.get("longitude"),
                        sanitizedProvince,
                        sanitizedDistrict,
                        sanitizedAddress,
                        float(requestedLatitude),
                        float(requestedLongitude),
                        sanitizedReason,
                        nowTimestamp,
                    ),
                )
            databaseConnection.commit()

            cursorInstance.execute(
                """
                SELECT request_id, facility_id, requester_user_id, requester_email, facility_name,
                       current_province, current_district, current_address, current_latitude, current_longitude,
                       requested_province, requested_district, requested_address, requested_latitude, requested_longitude,
                       change_reason, status, admin_response_note, submitted_at, reviewed_at, reviewed_by
                FROM facility_location_change_requests
                WHERE request_id = ?;
                """,
                (requestId,),
            )
            savedRecord = self._RowToLocationChangeRequest(cursorInstance.fetchone())
        except Exception as locReqError:
            loggerInstance.error(f"Konum değişiklik talebi kaydedilemedi ({cleanFacilityId}): {locReqError}")
            raise
        finally:
            databaseConnection.close()

        self.databaseManager.LogAudit(
            actionType="UPDATE",
            animalId=requestId,
            species="facility_location",
            operatorId=requesterUserId,
            details={
                "type": "LOCATION_CHANGE_REQUEST",
                "facilityId": cleanFacilityId,
                "requestedProvince": sanitizedProvince,
                "requestedDistrict": sanitizedDistrict,
                "requestedLat": float(requestedLatitude),
                "requestedLon": float(requestedLongitude),
            },
        )
        return savedRecord

    def GetLocationChangeRequests(
        self,
        statusFilter: Optional[str] = None,
        facilityId: Optional[str] = None,
    ) -> List[Dict[str, Any]]:
        """Kurum konum değişiklik taleplerini listeler."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            conditions: List[str] = []
            params: List[Any] = []
            if statusFilter and statusFilter.strip():
                conditions.append("status = ?")
                params.append(statusFilter.strip())
            if facilityId and facilityId.strip():
                conditions.append("facility_id = ?")
                params.append(facilityId.strip())

            whereClause = f"WHERE {' AND '.join(conditions)}" if conditions else ""
            cursorInstance.execute(
                f"""
                SELECT request_id, facility_id, requester_user_id, requester_email, facility_name,
                       current_province, current_district, current_address, current_latitude, current_longitude,
                       requested_province, requested_district, requested_address, requested_latitude, requested_longitude,
                       change_reason, status, admin_response_note, submitted_at, reviewed_at, reviewed_by
                FROM facility_location_change_requests
                {whereClause}
                ORDER BY rowid DESC;
                """,
                tuple(params),
            )
            return [self._RowToLocationChangeRequest(rowItem) for rowItem in cursorInstance.fetchall()]
        finally:
            databaseConnection.close()

    def GetLatestLocationChangeRequestForFacility(self, facilityId: str) -> Optional[Dict[str, Any]]:
        """Belirtilen kurumun en son konum/adres değişiklik talebini döner."""
        matchingRequests = self.GetLocationChangeRequests(facilityId=facilityId)
        if not matchingRequests:
            return None
        pendingItem = next(
            (item for item in matchingRequests if item.get("status") == "pending_admin_approval"),
            None,
        )
        return pendingItem or matchingRequests[0]

    def ReviewLocationChangeRequest(
        self,
        requestId: str,
        action: str,
        adminResponseNote: str,
        adminId: str = "admin_master",
    ) -> Optional[Dict[str, Any]]:
        """Root tarafından kurum konum değişiklik talebini onaylar veya reddeder."""
        normalizedAction = action.strip().lower()
        newStatus = "approved" if normalizedAction == "approve" else "rejected"
        nowTimestamp = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")
        sanitizedNote = SanitizeText(adminResponseNote)

        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT request_id, facility_id, requester_user_id, requester_email, facility_name,
                       current_province, current_district, current_address, current_latitude, current_longitude,
                       requested_province, requested_district, requested_address, requested_latitude, requested_longitude,
                       change_reason, status, admin_response_note, submitted_at, reviewed_at, reviewed_by
                FROM facility_location_change_requests
                WHERE request_id = ?
                LIMIT 1;
                """,
                (requestId.strip(),),
            )
            foundRow = cursorInstance.fetchone()
            if foundRow is None:
                return None

            requestRecord = self._RowToLocationChangeRequest(foundRow)
            cursorInstance.execute(
                """
                UPDATE facility_location_change_requests
                SET status = ?, admin_response_note = ?, reviewed_at = ?, reviewed_by = ?
                WHERE request_id = ?;
                """,
                (newStatus, sanitizedNote, nowTimestamp, adminId, requestRecord["requestId"]),
            )
            databaseConnection.commit()
            requestRecord["status"] = newStatus
            requestRecord["adminResponseNote"] = sanitizedNote
            requestRecord["reviewedAt"] = nowTimestamp
            requestRecord["reviewedBy"] = adminId
        except Exception as reviewLocError:
            loggerInstance.error(f"Konum değişikliği değerlendirilemedi ({requestId}): {reviewLocError}")
            raise
        finally:
            databaseConnection.close()

        if newStatus == "approved":
            self.databaseManager.UpdateFacilityApprovedLocation(
                facilityId=requestRecord["facilityId"],
                province=requestRecord["requestedProvince"],
                district=requestRecord["requestedDistrict"],
                address=requestRecord["requestedAddress"],
                latitude=requestRecord["requestedLatitude"],
                longitude=requestRecord["requestedLongitude"],
            )
            notificationTitle = "Konum Değişikliği Onaylandı"
            notificationBody = (
                f"{requestRecord['facilityName']} konum/adres güncellemeniz Root tarafından onaylandı "
                f"({requestRecord['requestedDistrict']} / {requestRecord['requestedProvince']}). Not: {sanitizedNote}"
            )
        else:
            notificationTitle = "Konum Değişikliği Reddedildi"
            notificationBody = (
                f"{requestRecord['facilityName']} konum/adres talebiniz Root tarafından reddedildi. "
                f"Gerekçe: {sanitizedNote}"
            )

        ownerUserId = (
            requestRecord.get("requesterUserId")
            or self.databaseManager.ResolveFacilityOwnerUserId(requestRecord["facilityId"])
        )
        if ownerUserId:
            try:
                self.databaseManager.CreateUserNotification(
                    userId=ownerUserId,
                    category="facility_location",
                    title=notificationTitle,
                    message=notificationBody,
                )
            except Exception as notifError:
                loggerInstance.warning(f"Konum kararı bildirimi kaydedilemedi ({ownerUserId}): {notifError}")

        self.databaseManager.LogAudit(
            actionType="UPDATE",
            animalId=requestRecord["requestId"],
            species="facility_location",
            operatorId=adminId,
            details={
                "action": normalizedAction.upper(),
                "facilityId": requestRecord["facilityId"],
                "newStatus": newStatus,
                "note": sanitizedNote,
            },
        )
        return requestRecord

    def GetDashboardStats(self) -> Dict[str, Any]:
        """Admin paneli için SQLite veritabanından gerçek genel istatistikleri döner."""
        applications = self.GetManagerApplications()
        reports = self.GetCitizenReports()
        locationRequests = self.GetLocationChangeRequests()

        pendingApps = len([item for item in applications if item.get("status") == "pending_admin_approval"])
        approvedApps = len([item for item in applications if item.get("status") == "approved"])
        rejectedApps = len([item for item in applications if item.get("status") == "rejected"])

        pendingReports = len([item for item in reports if item.get("status") in ("in_review", "pending_inspection")])
        dispatchedReports = len([item for item in reports if item.get("status") == "dispatched"])
        resolvedReports = len([item for item in reports if item.get("status") == "resolved"])

        pendingLocReqs = len([item for item in locationRequests if item.get("status") == "pending_admin_approval"])
        approvedLocReqs = len([item for item in locationRequests if item.get("status") == "approved"])
        rejectedLocReqs = len([item for item in locationRequests if item.get("status") == "rejected"])

        return {
            "managerApplications": {
                "total": len(applications),
                "pending": pendingApps,
                "approved": approvedApps,
                "rejected": rejectedApps,
            },
            "citizenReports": {
                "total": len(reports),
                "pending": pendingReports,
                "dispatched": dispatchedReports,
                "resolved": resolvedReports,
            },
            "locationChangeRequests": {
                "total": len(locationRequests),
                "pending": pendingLocReqs,
                "approved": approvedLocReqs,
                "rejected": rejectedLocReqs,
            },
            "security": {
                "rbacStatus": "enforced",
                "auditLogsActive": True,
                "xssSanitization": "enabled",
            },
        }


# Tekil admin depo örneği
globalAdminStore = AdminDataStore()
