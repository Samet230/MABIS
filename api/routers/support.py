"""ZooID (MABIS) - Yardım, Destek ve SSS API Router (Support Router).

Kullanıcıların ve kurumların yardım dokümantasyonuna erişmesini,
sıkça sorulan soruları (SSS) incelemesini ve teknik/operasyonel destek
talebi oluşturmasını sağlar.
"""

import datetime
from typing import Any, Dict, List, Optional
import uuid
from fastapi import APIRouter, Depends, HTTPException, Query, status

from api.schemas import (
    FaqItem,
    FaqListResponse,
    SupportTicketItem,
    SupportTicketRequest,
    SupportTicketResponse,
)
from src.database.db_manager import DatabaseManager, ShouldSeedDemoData
from src.utils.logger import GetLogger
from src.utils.security import AssertUserOwnershipOrAdmin, RequireAuthenticatedUser, SanitizeText

loggerInstance = GetLogger("ApiSupport")
router = APIRouter(prefix="/support", tags=["Help & Support Center"])
databaseManagerInstance = DatabaseManager()

# =============================================================================
# SIKÇA SORULAN SORULAR (SSS) LİSTESİ
# =============================================================================

INITIAL_FAQS: List[Dict[str, Any]] = [
    {
        "id": 1,
        "category": "Biyometrik Tanıma",
        "question": "Biyometrik burun deseni taraması nasıl çalışır?",
        "answer": "Sığırlarda ve köpeklerde burun deseni insanların parmak izi gibi benzersizdir. MABIS; CLAHE ve iki yönlü filtreleme ile aydınlatma farklarını giderir, morfolojik segmentasyon ile burun desenini izole eder ve LBP/GLCM/ORB algoritmalarıyla öznitelik vektörü çıkarıp kayıt altına alır.",
    },
    {
        "id": 2,
        "category": "Kayıt ve Eşleme",
        "question": "Kayıt için en az kaç fotoğraf çekmeliyim?",
        "answer": "Yüksek doğruluk ve güvenilirlik için her hayvan kaydında en az 3 farklı açıdan (ön, hafif sağ, hafif sol) net ve odaklanmış burun görüntüsü alınması önerilir.",
    },
    {
        "id": 3,
        "category": "Saha ve Çevre",
        "question": "Çamurlu veya ıslak burun desenleri tanınabilir mi?",
        "answer": "Yüzeydeki aşırı çamur ve yabancı maddeler doku desenini maskeleyebilir. Tarama öncesinde burun aynasının nemli bir bezle nazikçe temizlenmesi tanıma başarısını %99 seviyesine çıkarır.",
    },
    {
        "id": 4,
        "category": "Kurumsal ve Ekip",
        "question": "Ekibime veteriner veya saha görevlisi nasıl eklerim?",
        "answer": "Kurumsal profilinizdeki 'Ekip Davet Et' seçeneğini kullanarak görevlinin 6 haneli kullanıcı kimliğini (#USR-XXXXXX) aratabilir ve ekibinize katılma daveti gönderebilirsiniz.",
    },
    {
        "id": 5,
        "category": "Sokak Hayvanları",
        "question": "Vatandaş ihbarları belediye sistemine nasıl aktarılır?",
        "answer": "Vatandaşların harita üzerinden yaptığı sahipsiz hayvan ihbarları belediye veteriner işleri paneline düşer. Yetkili ekipler sahaya yönlendirilir ve süreç harita üzerinde canlı takip edilir.",
    },
]

INITIAL_SUPPORT_TICKETS: List[Dict[str, Any]] = [
    {
        "ticketId": "TCK-8041",
        "userId": "USR-104928",
        "userEmail": "ahmet.yilmaz@email.com",
        "category": "biometric",
        "subject": "Düşük ışıkta burun deseni kalite skoru",
        "message": "Akşam saatlerinde yapılan çekimlerde kalite skoru %60 altına düşüyor, aydınlatma tavsiyeniz nedir?",
        "status": "resolved",
        "createdAt": "08.10.2026 11:20",
    }
]


class SupportDataStore:
    """Destek talepleri için SQLite tabanlı kalıcı veri deposu."""

    def __init__(self, databaseManager: Optional[DatabaseManager] = None) -> None:
        self.databaseManager: DatabaseManager = databaseManager or databaseManagerInstance
        self._EnsureInitialSeedData()

    def _EnsureInitialSeedData(self) -> None:
        """Tablo boşsa ve demo doldurma aktifse örnek destek talebini SQLite'a yazar."""
        if not ShouldSeedDemoData():
            return
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute("SELECT COUNT(*) FROM support_tickets;")
            if cursorInstance.fetchone()[0] == 0:
                for ticketItem in INITIAL_SUPPORT_TICKETS:
                    cursorInstance.execute(
                        """
                        INSERT OR IGNORE INTO support_tickets (
                            ticket_id, user_id, user_email, category, subject, message, status, created_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?);
                        """,
                        (
                            ticketItem["ticketId"],
                            ticketItem["userId"],
                            ticketItem["userEmail"],
                            ticketItem["category"],
                            ticketItem["subject"],
                            ticketItem["message"],
                            ticketItem["status"],
                            ticketItem["createdAt"],
                        ),
                    )
                databaseConnection.commit()
        finally:
            databaseConnection.close()

    def CreateTicket(self, ticketData: Dict[str, Any]) -> Dict[str, Any]:
        """Yeni destek talebini kalıcı olarak veritabanına ekler."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                INSERT INTO support_tickets (
                    ticket_id, user_id, user_email, category, subject, message, status, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?);
                """,
                (
                    ticketData["ticketId"],
                    ticketData["userId"],
                    ticketData["userEmail"],
                    ticketData["category"],
                    ticketData["subject"],
                    ticketData["message"],
                    ticketData["status"],
                    ticketData["createdAt"],
                ),
            )
            databaseConnection.commit()
            return ticketData
        finally:
            databaseConnection.close()

    def GetTicketsByUser(self, userId: str) -> List[Dict[str, Any]]:
        """Belirtilen kullanıcının tüm destek taleplerini döndürür."""
        databaseConnection = self.databaseManager.GetConnection()
        try:
            cursorInstance = databaseConnection.cursor()
            cursorInstance.execute(
                """
                SELECT ticket_id, user_id, user_email, category, subject, message, status, created_at
                FROM support_tickets
                WHERE user_id = ?
                ORDER BY rowid DESC;
                """,
                (userId.strip(),),
            )
            rows = cursorInstance.fetchall()
            return [
                {
                    "ticketId": rowItem[0],
                    "userId": rowItem[1],
                    "userEmail": rowItem[2],
                    "category": rowItem[3],
                    "subject": rowItem[4],
                    "message": rowItem[5],
                    "status": rowItem[6],
                    "createdAt": rowItem[7],
                }
                for rowItem in rows
            ]
        finally:
            databaseConnection.close()


globalSupportStore = SupportDataStore()


@router.get(
    "/faqs",
    response_model=FaqListResponse,
    summary="Sıkça Sorulan Soruları Listele",
    description="Kullanıcı ve kurumlara yönelik yardım rehberi ve SSS listesini döner.",
)
async def GetFaqsEndpoint(
    category: Optional[str] = Query(None, description="Kategori filtresi"),
) -> FaqListResponse:
    """SSS listesini döner."""
    faqsToReturn = INITIAL_FAQS
    if category:
        cleanCategory = category.strip().lower()
        faqsToReturn = [faqItem for faqItem in INITIAL_FAQS if cleanCategory in faqItem["category"].lower()]

    return FaqListResponse(
        success=True,
        faqs=[FaqItem(**faqItem) for faqItem in faqsToReturn],
    )


@router.post(
    "/ticket",
    response_model=SupportTicketResponse,
    status_code=status.HTTP_201_CREATED,
    summary="Yeni Destek Talebi Oluştur",
    description="Kullanıcının teknik, operasyonel veya biyometrik destek talebini kalıcı olarak kaydeder.",
)
async def CreateSupportTicketEndpoint(
    request: SupportTicketRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> SupportTicketResponse:
    """Destek talebi oluşturur."""
    targetUserId = (request.userId or authenticatedUser["userId"]).strip()
    AssertUserOwnershipOrAdmin(authenticatedUser, targetUserId)
    ticketId = f"TCK-{uuid.uuid4().hex[:6].upper()}"
    currentTimeStr = datetime.datetime.now().strftime("%d.%m.%Y %H:%M")

    newTicket = {
        "ticketId": ticketId,
        "userId": SanitizeText(targetUserId),
        "userEmail": SanitizeText(request.userEmail or "kullanici@zooid.com"),
        "category": SanitizeText(request.category),
        "subject": SanitizeText(request.subject),
        "message": SanitizeText(request.message),
        "status": "open",
        "createdAt": currentTimeStr,
    }

    try:
        globalSupportStore.CreateTicket(newTicket)
        loggerInstance.info(f"Yeni destek talebi oluşturuldu: {ticketId} - {newTicket['subject']}")
    except Exception as ticketException:
        loggerInstance.error(f"Destek talebi kaydedilemedi: {ticketException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Destek talebi kaydedilemedi: {ticketException}",
        )

    return SupportTicketResponse(
        success=True,
        ticket=SupportTicketItem(**newTicket),
        message=f"Destek talebiniz ({ticketId}) başarıyla iletildi. Uzman ekibimiz en kısa sürede dönüş sağlayacaktır.",
    )


@router.get(
    "/tickets",
    summary="Kullanıcının Destek Taleplerini Listele",
    description="Kullanıcının açtığı destek taleplerinin durumunu SQLite veritabanından döner.",
)
async def GetUserTicketsEndpoint(
    userId: Optional[str] = Query(None, description="Kullanıcı kimliği"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> dict:
    """Kullanıcı destek taleplerini döner."""
    cleanUserId = (userId or authenticatedUser["userId"]).strip()
    AssertUserOwnershipOrAdmin(authenticatedUser, cleanUserId)
    try:
        userTickets = globalSupportStore.GetTicketsByUser(cleanUserId)
        return {
            "success": True,
            "total": len(userTickets),
            "tickets": userTickets,
        }
    except Exception as listException:
        loggerInstance.error(f"Destek talepleri listelenemedi: {listException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Destek talepleri okunamadı: {listException}",
        )
