"""ZooID (MABIS) - Davetiye ve Ekip Yönetimi API Router (Invitations Router).

Belediyelerin ve çiftlik sahiplerinin bireysel hesapları (çalışanlar, veterinerler, saha personeli)
kullanıcı kimlikleri (User ID) üzerinden arayarak ekibe davet etmelerini,
bireysel kullanıcıların ise gelen kutularından bu davetleri inceleyip kabul/reddetmelerini sağlar.
"""

import datetime
from typing import Any, Dict, List, Optional
import uuid
from fastapi import APIRouter, Depends, HTTPException, Query, status

from api.schemas import (
    InvitationItem,
    InvitationsListResponse,
    RespondInvitationRequest,
    RespondInvitationResponse,
    SendInvitationRequest,
    SendInvitationResponse,
    UserSearchResponse,
    UserSearchResult,
)
from src.database.db_manager import DatabaseManager, ShouldSeedDemoData
from src.utils.logger import GetLogger
from src.utils.security import AssertUserOwnershipOrAdmin, RequireAuthenticatedUser, SanitizeText

loggerInstance = GetLogger("ApiInvitations")
router = APIRouter(prefix="/invitations", tags=["Invitations & Team Management"])
databaseManagerInstance = DatabaseManager()


# =============================================================================
# VERİ DEPOSU (IN-MEMORY & MOCK REGISTERED USERS)
# =============================================================================

INITIAL_REGISTERED_USERS: List[Dict[str, Any]] = [
    {
        "userId": "USR-104928",
        "fullName": "Ahmet Yılmaz",
        "email": "ahmet.yilmaz@email.com",
        "role": "individual",
        "accountType": "individual",
        "location": "Bursa / Türkiye",
        "avatarUrl": "mabis_avatar_ahmet",
    },
    {
        "userId": "USR-209144",
        "fullName": "Dr. Mehmet Can",
        "email": "mehmet.can@veteriner.com",
        "role": "veterinarian",
        "accountType": "individual",
        "location": "Nilüfer / Bursa",
        "avatarUrl": None,
    },
    {
        "userId": "USR-305812",
        "fullName": "Ayşe Kaya",
        "email": "ayse.kaya@tarim.gov.tr",
        "role": "field_worker",
        "accountType": "individual",
        "location": "Osmangazi / Bursa",
        "avatarUrl": None,
    },
    {
        "userId": "USR-401925",
        "fullName": "Caner Öztürk",
        "email": "caner.ozturk@ciftlik.com",
        "role": "worker",
        "accountType": "individual",
        "location": "Yeşilova / Bursa",
        "avatarUrl": None,
    },
    {
        "userId": "USR-512039",
        "fullName": "Zeynep Arslan",
        "email": "zeynep.arslan@animalcare.org",
        "role": "volunteer",
        "accountType": "individual",
        "location": "Kadıköy / İstanbul",
        "avatarUrl": None,
    },
]

INITIAL_INVITATIONS: List[Dict[str, Any]] = [
    {
        "id": "inv_001",
        "senderId": "muni_osmangazi",
        "senderName": "Osmangazi Belediyesi",
        "senderType": "municipality",
        "recipientUserId": "USR-104928",
        "recipientName": "Ahmet Yılmaz",
        "title": "Biyometrik Kayıt Saha Ekibi Daveti",
        "message": "Osmangazi ilçesi sahipsiz can dostlarımızın tescil ve aşı takip saha ekibine davetlisiniz.",
        "role": "Saha Ekibi",
        "status": "pending",
        "createdAt": "12.10.2026 09:15",
        "respondedAt": None,
    },
    {
        "id": "inv_002",
        "senderId": "farm_yesil_vadi",
        "senderName": "Yeşil Vadi Damızlık Çiftliği",
        "senderType": "farm_owner",
        "recipientUserId": "USR-209144",
        "recipientName": "Dr. Mehmet Can",
        "title": "Çiftlik Sağlık & Aşılama Denetçisi",
        "message": "Holstein sürümüzün periyodik burun deseni tescili ve sağlık kayıtları için ekibimize katılın.",
        "role": "Veteriner Hekim",
        "status": "accepted",
        "createdAt": "11.10.2026 14:30",
        "respondedAt": "11.10.2026 16:00",
    },
]


def NormalizeUserId(rawId: str) -> str:
    """Kullanıcı kimliğini temizler; saf sayısal kimlikleri korur, eski önekleri standartlaştırır."""
    cleanString = rawId.strip().replace("#", "")
    if cleanString.isdigit():
        return cleanString
    return cleanString.upper()


class InvitationDataStore:
    """Davetiye ve kullanıcı arama SQLite kalıcı veri deposu."""

    def __init__(self, databaseManager: Optional[DatabaseManager] = None) -> None:
        self.databaseManager: DatabaseManager = databaseManager or databaseManagerInstance
        self._EnsureInitialSeedData()

    def _EnsureInitialSeedData(self) -> None:
        """Tablolar boşsa ve demo doldurma aktifse örnek kullanıcı ve davetiyeleri SQLite'a yazar."""
        if not ShouldSeedDemoData():
            return
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()

            cursorInstance.execute("SELECT COUNT(*) FROM team_users;")
            if cursorInstance.fetchone()[0] == 0:
                for userItem in INITIAL_REGISTERED_USERS:
                    cursorInstance.execute(
                        """
                        INSERT OR IGNORE INTO team_users (
                            user_id, full_name, email, role, account_type, location, avatar_url
                        ) VALUES (?, ?, ?, ?, ?, ?, ?);
                        """,
                        (
                            userItem["userId"],
                            userItem["fullName"],
                            userItem["email"],
                            userItem["role"],
                            userItem.get("accountType", "individual"),
                            userItem.get("location", "Bursa / Türkiye"),
                            userItem.get("avatarUrl"),
                        ),
                    )

            cursorInstance.execute("SELECT COUNT(*) FROM team_invitations;")
            if cursorInstance.fetchone()[0] == 0:
                for invItem in INITIAL_INVITATIONS:
                    cursorInstance.execute(
                        """
                        INSERT OR IGNORE INTO team_invitations (
                            id, sender_id, sender_name, sender_type, recipient_user_id,
                            recipient_name, title, message, role, status, response_note,
                            created_at, responded_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                        """,
                        (
                            invItem["id"],
                            invItem["senderId"],
                            invItem["senderName"],
                            invItem["senderType"],
                            invItem["recipientUserId"],
                            invItem["recipientName"],
                            invItem["title"],
                            invItem["message"],
                            invItem["role"],
                            invItem["status"],
                            invItem.get("responseNote"),
                            invItem["createdAt"],
                            invItem.get("respondedAt"),
                        ),
                    )

            databaseConnection.commit()
        except Exception as seedException:
            loggerInstance.error(f"Davetiye seed verisi eklenemedi: {seedException}")
            raise
        finally:
            databaseConnection.close()

    @staticmethod
    def _RowToUser(rowItem: tuple) -> Dict[str, Any]:
        """Veritabanı satırını kullanıcı sözlüğüne dönüştürür."""
        return {
            "userId": rowItem[0],
            "fullName": rowItem[1],
            "email": rowItem[2],
            "role": rowItem[3],
            "accountType": rowItem[4] or "individual",
            "location": rowItem[5] or "Bursa / Türkiye",
            "avatarUrl": rowItem[6],
        }

    @staticmethod
    def _RowToInvitation(rowItem: tuple) -> Dict[str, Any]:
        """Veritabanı satırını davetiye sözlüğüne dönüştürür."""
        return {
            "id": rowItem[0],
            "senderId": rowItem[1],
            "senderName": rowItem[2],
            "senderType": rowItem[3],
            "recipientUserId": rowItem[4],
            "recipientName": rowItem[5],
            "title": rowItem[6],
            "message": rowItem[7],
            "role": rowItem[8],
            "status": rowItem[9],
            "responseNote": rowItem[10],
            "createdAt": rowItem[11],
            "respondedAt": rowItem[12],
        }

    def _FetchAllUsers(self) -> List[Dict[str, Any]]:
        """Tüm aranabilir ekip kullanıcılarını SQLite'tan getirir."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT user_id, full_name, email, role, account_type, location, avatar_url
                FROM team_users
                ORDER BY rowid ASC;
                """
            )
            teamRows = cursorInstance.fetchall()
            usersList = [self._RowToUser(rowItem) for rowItem in teamRows]
            knownEmails = {userItem["email"].lower() for userItem in usersList}

            cursorInstance.execute(
                """
                SELECT id, full_name, email, role, barn_name
                FROM users
                ORDER BY created_at ASC;
                """
            )
            authRows = cursorInstance.fetchall()
            for authRow in authRows:
                if authRow[2] and authRow[2].lower() not in knownEmails:
                    usersList.append(
                        {
                            "userId": authRow[0],
                            "fullName": authRow[1] or authRow[2],
                            "email": authRow[2],
                            "role": authRow[3] or "individual",
                            "accountType": "individual",
                            "location": authRow[4] or "Türkiye",
                            "avatarUrl": None,
                        }
                    )
            return usersList
        finally:
            databaseConnection.close()

    def SearchUsers(self, rawQuery: str) -> List[Dict[str, Any]]:
        """ID, ad soyad veya e-posta ile kullanıcı arar."""
        allUsers = self._FetchAllUsers()
        cleanQuery = SanitizeText(rawQuery).strip().lower()
        if not cleanQuery or cleanQuery == "*":
            return allUsers

        normalizedQueryId = NormalizeUserId(cleanQuery)
        results: List[Dict[str, Any]] = []
        for userItem in allUsers:
            userIdUpper = userItem["userId"].upper()
            fullNameLower = userItem["fullName"].lower()
            emailLower = userItem["email"].lower()

            if (
                normalizedQueryId in userIdUpper
                or cleanQuery in fullNameLower
                or cleanQuery in emailLower
            ):
                results.append(userItem)
        return results

    def FindUserById(self, rawUserId: str) -> Optional[Dict[str, Any]]:
        """Kimlik numarasına göre kullanıcı bulur."""
        targetId = NormalizeUserId(rawUserId)
        for userItem in self._FetchAllUsers():
            if NormalizeUserId(userItem["userId"]) == targetId:
                return userItem
        return None

    def AddInvitation(self, invitationData: Dict[str, Any]) -> Dict[str, Any]:
        """Yeni davetiyeyi SQLite veritabanına kalıcı olarak ekler."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO team_invitations (
                    id, sender_id, sender_name, sender_type, recipient_user_id,
                    recipient_name, title, message, role, status, response_note,
                    created_at, responded_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                """,
                (
                    invitationData["id"],
                    invitationData["senderId"],
                    invitationData["senderName"],
                    invitationData["senderType"],
                    invitationData["recipientUserId"],
                    invitationData["recipientName"],
                    invitationData["title"],
                    invitationData["message"],
                    invitationData["role"],
                    invitationData["status"],
                    invitationData.get("responseNote"),
                    invitationData["createdAt"],
                    invitationData.get("respondedAt"),
                ),
            )
            databaseConnection.commit()
            return invitationData
        except Exception as insertException:
            loggerInstance.error(f"Davetiye eklenemedi: {insertException}")
            raise
        finally:
            databaseConnection.close()

    def GetSentInvitations(self, senderId: Optional[str] = None) -> List[Dict[str, Any]]:
        """Kurumun gönderdiği davetiyeleri SQLite veritabanından listeler."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            if senderId:
                cursorInstance.execute(
                    """
                    SELECT id, sender_id, sender_name, sender_type, recipient_user_id,
                           recipient_name, title, message, role, status, response_note,
                           created_at, responded_at
                    FROM team_invitations
                    WHERE sender_id = ?
                    ORDER BY rowid DESC;
                    """,
                    (senderId.strip(),),
                )
            else:
                cursorInstance.execute(
                    """
                    SELECT id, sender_id, sender_name, sender_type, recipient_user_id,
                           recipient_name, title, message, role, status, response_note,
                           created_at, responded_at
                    FROM team_invitations
                    ORDER BY rowid DESC;
                    """
                )
            rows = cursorInstance.fetchall()
            return [self._RowToInvitation(rowItem) for rowItem in rows]
        finally:
            databaseConnection.close()

    def GetInboxInvitations(self, rawUserId: str) -> List[Dict[str, Any]]:
        """Bireysel kullanıcının gelen kutusundaki davetiyeleri SQLite veritabanından listeler."""
        targetId = NormalizeUserId(rawUserId)
        allInvitations = self.GetSentInvitations()
        return [
            invItem for invItem in allInvitations
            if NormalizeUserId(invItem["recipientUserId"]) == targetId
        ]

    def GetInvitationById(self, invitationId: str) -> Optional[Dict[str, Any]]:
        """Kimlik numarasına göre tek davetiye kaydını döner."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT id, sender_id, sender_name, sender_type, recipient_user_id,
                       recipient_name, title, message, role, status, response_note,
                       created_at, responded_at
                FROM team_invitations
                WHERE id = ?;
                """,
                (invitationId.strip(),),
            )
            matchedRow = cursorInstance.fetchone()
            return self._RowToInvitation(matchedRow) if matchedRow else None
        finally:
            databaseConnection.close()

    def RespondInvitation(
        self, invitationId: str, action: str, responseNote: Optional[str] = None
    ) -> Optional[Dict[str, Any]]:
        """Davetiyeyi kabul eder veya reddeder ve veritabanında günceller."""
        nowString = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")
        newStatus = "accepted" if action == "accept" else "rejected"

        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT id FROM team_invitations WHERE id = ?;
                """,
                (invitationId.strip(),),
            )
            if cursorInstance.fetchone() is None:
                return None

            cursorInstance.execute(
                """
                UPDATE team_invitations
                SET status = ?, responded_at = ?, response_note = ?
                WHERE id = ?;
                """,
                (newStatus, nowString, responseNote, invitationId.strip()),
            )
            databaseConnection.commit()

            cursorInstance.execute(
                """
                SELECT id, sender_id, sender_name, sender_type, recipient_user_id,
                       recipient_name, title, message, role, status, response_note,
                       created_at, responded_at
                FROM team_invitations
                WHERE id = ?;
                """,
                (invitationId.strip(),),
            )
            updatedRow = cursorInstance.fetchone()
            return self._RowToInvitation(updatedRow) if updatedRow else None
        finally:
            databaseConnection.close()

    def CancelInvitation(self, invitationId: str) -> Optional[Dict[str, Any]]:
        """Bekleyen davetiyeyi kalıcı olarak iptal eder."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                "SELECT id FROM team_invitations WHERE id = ?;",
                (invitationId.strip(),),
            )
            if cursorInstance.fetchone() is None:
                return None

            cursorInstance.execute(
                "UPDATE team_invitations SET status = 'cancelled' WHERE id = ?;",
                (invitationId.strip(),),
            )
            databaseConnection.commit()

            cursorInstance.execute(
                """
                SELECT id, sender_id, sender_name, sender_type, recipient_user_id,
                       recipient_name, title, message, role, status, response_note,
                       created_at, responded_at
                FROM team_invitations
                WHERE id = ?;
                """,
                (invitationId.strip(),),
            )
            updatedRow = cursorInstance.fetchone()
            return self._RowToInvitation(updatedRow) if updatedRow else None
        finally:
            databaseConnection.close()


globalInvitationStore = InvitationDataStore()


# =============================================================================
# REST API UÇ NOKTALARI
# =============================================================================


@router.get(
    "/search-users",
    response_model=UserSearchResponse,
    summary="Kayıtlı Kullanıcıları ID veya İsimle Ara",
    description="Kurumsal profilden davet göndermek üzere kullanıcı ID'si (Örn: #USR-104928) veya ad ile arama yapar.",
)
async def SearchUsersEndpoint(
    query: str = Query("", description="Arama terimi (ID, ad soyad veya e-posta)"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> UserSearchResponse:
    """Kayıtlı kullanıcıları arar."""
    _ = authenticatedUser
    try:
        foundUsers = globalInvitationStore.SearchUsers(query)
        userResults = [
            UserSearchResult(
                userId=u["userId"],
                fullName=u["fullName"],
                email=u["email"],
                role=u["role"],
                accountType=u.get("accountType", "individual"),
                location=u.get("location", "Bursa / Türkiye"),
                avatarUrl=u.get("avatarUrl"),
            )
            for u in foundUsers
        ]
        return UserSearchResponse(
            success=True,
            users=userResults,
            totalCount=len(userResults),
        )
    except Exception as exception:
        loggerInstance.error(f"Kullanıcı arama hatası: {exception}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Kullanıcı araması gerçekleştirilemedi: {exception}",
        )


@router.post(
    "/send",
    response_model=SendInvitationResponse,
    status_code=status.HTTP_201_CREATED,
    summary="Bireysel Kullanıcıya Davetiye Gönder",
    description="Belediye veya çiftlik sahibi tarafından bir kullanıcıya ekip davetiyesi iletir.",
)
async def SendInvitationEndpoint(
    request: SendInvitationRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> SendInvitationResponse:
    """Kurumsal hesaptan yeni ekip davetiyesi oluşturur."""
    AssertUserOwnershipOrAdmin(authenticatedUser, request.senderId)
    try:
        normalizedRecipientId = NormalizeUserId(request.recipientUserId)
        targetUser = globalInvitationStore.FindUserById(normalizedRecipientId)
        recipientName = targetUser["fullName"] if targetUser else f"Kullanıcı ({normalizedRecipientId})"

        newInvitationId = f"inv_{uuid.uuid4().hex[:8]}"
        nowString = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")

        invitationRecord = {
            "id": newInvitationId,
            "senderId": request.senderId.strip(),
            "senderName": request.senderName.strip(),
            "senderType": request.senderType.strip(),
            "recipientUserId": normalizedRecipientId,
            "recipientName": recipientName,
            "title": request.title.strip(),
            "message": request.message.strip(),
            "role": request.role.strip(),
            "status": "pending",
            "createdAt": nowString,
            "respondedAt": None,
        }

        globalInvitationStore.AddInvitation(invitationRecord)
        loggerInstance.info(
            f"Davetiye oluşturuldu: {newInvitationId} ({request.senderName} -> {normalizedRecipientId})"
        )

        return SendInvitationResponse(
            success=True,
            invitation=InvitationItem(**invitationRecord),
            message=f"{recipientName} adlı kullanıcıya davetiye başarıyla iletildi.",
        )
    except Exception as exception:
        loggerInstance.error(f"Davetiye gönderme hatası: {exception}")
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Davetiye gönderilemedi: {exception}",
        )


@router.get(
    "/sent",
    response_model=InvitationsListResponse,
    summary="Kurumun Gönderdiği Davetiyeleri Listele",
    description="Belirtilen kurum ID'sine ait gönderilmiş davetiyeleri ve durumlarını getirir.",
)
async def GetSentInvitationsEndpoint(
    senderId: Optional[str] = Query(None, description="Gönderen kurum kimliği"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> InvitationsListResponse:
    """Gönderilen davetiyeleri listeler."""
    targetSenderId = senderId or authenticatedUser["userId"]
    AssertUserOwnershipOrAdmin(authenticatedUser, targetSenderId)
    try:
        invitationsList = globalInvitationStore.GetSentInvitations(targetSenderId)
        items = [InvitationItem(**item) for item in invitationsList]
        return InvitationsListResponse(
            success=True,
            invitations=items,
            totalCount=len(items),
        )
    except Exception as exception:
        loggerInstance.error(f"Giden davetiyeleri listeleme hatası: {exception}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=str(exception),
        )


@router.get(
    "/inbox",
    response_model=InvitationsListResponse,
    summary="Bireysel Kullanıcı Gelen Kutusu (Davetler)",
    description="Bireysel kullanıcının gelen kutusundaki davetiyeleri listeler.",
)
async def GetInboxInvitationsEndpoint(
    userId: str = Query("USR-104928", description="Alıcı kullanıcı ID'si (Örn: #USR-104928)"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> InvitationsListResponse:
    """Gelen kutusundaki davetiyeleri listeler."""
    AssertUserOwnershipOrAdmin(authenticatedUser, userId)
    try:
        inboxList = globalInvitationStore.GetInboxInvitations(userId)
        items = [InvitationItem(**item) for item in inboxList]
        return InvitationsListResponse(
            success=True,
            invitations=items,
            totalCount=len(items),
        )
    except Exception as exception:
        loggerInstance.error(f"Gelen kutusu listeleme hatası: {exception}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=str(exception),
        )


@router.post(
    "/{invitationId}/respond",
    response_model=RespondInvitationResponse,
    summary="Davetiyeyi Kabul Et veya Reddet",
    description="Gelen kutusundaki davetiyeyi onaylar veya geri çevirir.",
)
async def RespondInvitationEndpoint(
    invitationId: str,
    request: RespondInvitationRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> RespondInvitationResponse:
    """Davetiye yanıtını işler."""
    try:
        existingInvitation = globalInvitationStore.GetInvitationById(invitationId)
        if existingInvitation is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"'{invitationId}' kimlikli davetiye bulunamadı.",
            )
        AssertUserOwnershipOrAdmin(authenticatedUser, existingInvitation["recipientUserId"])
        updatedInvitation = globalInvitationStore.RespondInvitation(
            invitationId=invitationId,
            action=request.action,
            responseNote=request.responseNote,
        )
        if not updatedInvitation:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"'{invitationId}' kimlikli davetiye bulunamadı.",
            )

        statusMsg = (
            "Davetiye başarıyla kabul edildi. Kurum ekibine dahil oldunuz."
            if request.action == "accept"
            else "Davetiye reddedildi."
        )

        return RespondInvitationResponse(
            success=True,
            invitation=InvitationItem(**updatedInvitation),
            message=statusMsg,
        )
    except HTTPException:
        raise
    except Exception as exception:
        loggerInstance.error(f"Davetiye yanıtlama hatası: {exception}")
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=str(exception),
        )


@router.post(
    "/{invitationId}/cancel",
    response_model=RespondInvitationResponse,
    summary="Bekleyen Davetiyeyi İptal Et",
    description="Kurum tarafından henüz yanıtlanmamış davetiyeyi geri çeker.",
)
async def CancelInvitationEndpoint(
    invitationId: str,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> RespondInvitationResponse:
    """Davetiyeyi iptal eder."""
    try:
        existingInvitation = globalInvitationStore.GetInvitationById(invitationId)
        if existingInvitation is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"'{invitationId}' kimlikli davetiye bulunamadı.",
            )
        AssertUserOwnershipOrAdmin(authenticatedUser, existingInvitation["senderId"])
        updatedInvitation = globalInvitationStore.CancelInvitation(invitationId=invitationId)
        if not updatedInvitation:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"'{invitationId}' kimlikli davetiye bulunamadı.",
            )

        return RespondInvitationResponse(
            success=True,
            invitation=InvitationItem(**updatedInvitation),
            message="Davetiye iptal edildi.",
        )
    except HTTPException:
        raise
    except Exception as exception:
        loggerInstance.error(f"Davetiye iptal hatası: {exception}")
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=str(exception),
        )
