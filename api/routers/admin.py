"""ZooID (MABIS) - Güvenli Yönetici Paneli Uç Noktaları (Admin Router).

Bu modül sistem yöneticisinin (Admin) gelen şikayet/ihbarları okumasını, geri cevap
yazabilmesini, ahır ve belediye yöneticilik izinlerini kabul/reddetmesini ve denetim
izlerini görüntülemesini sağlar. Tüm uç noktalar RBAC ve API anahtarı ile korunur.
"""

from typing import Any, Dict, List, Optional
from fastapi import APIRouter, Depends, HTTPException, Query, status

from api.schemas import (
    AdminDashboardStatsResponse,
    AuditLogResponse,
    FacilityLocationChangeReviewRequest,
    FacilityLocationChangeReviewResponse,
    ManagerApplicationReviewRequest,
    ManagerApplicationReviewResponse,
    MunicipalReportReplyRequest,
    MunicipalReportReplyResponse,
)
from src.database.admin_store import globalAdminStore
from src.database.db_manager import DatabaseManager
from src.utils.logger import GetLogger
from src.utils.security import RequireAdminAuth, SanitizeText

loggerInstance = GetLogger("ApiAdmin")
router = APIRouter(
    prefix="/admin",
    tags=["Admin Management & Security Hub"],
    dependencies=[Depends(RequireAdminAuth)],  # Tüm Admin rotalarını RBAC ile koru
)
databaseManagerInstance = DatabaseManager()


@router.get(
    "/stats",
    response_model=AdminDashboardStatsResponse,
    summary="Admin Paneli Genel Durum ve Güvenlik İstatistikleri",
    description="Bekleyen yönetici başvuruları, vatandaş ihbarları ve sistem denetim metriklerini döner.",
)
async def GetAdminStatsEndpoint() -> AdminDashboardStatsResponse:
    """Genel istatistikleri döner."""
    statsData = globalAdminStore.GetDashboardStats()
    return AdminDashboardStatsResponse(
        managerApplications=statsData["managerApplications"],
        citizenReports=statsData["citizenReports"],
        locationChangeRequests=statsData.get("locationChangeRequests"),
        security=statsData["security"],
    )


@router.get(
    "/manager-applications",
    summary="Yönetici Başvurularını Listele (Admin)",
    description="Ahır ve belediyelerden gelen onay bekleyen, kabul edilen veya reddedilen yönetici başvurularını listeler.",
)
async def ListManagerApplicationsEndpoint(
    statusFilter: Optional[str] = Query(None, description="Durum filtresi ('pending_admin_approval', 'approved', 'rejected')"),
) -> Dict[str, Any]:
    """Yönetici başvurularını listeler."""
    applications = globalAdminStore.GetManagerApplications(statusFilter)
    return {
        "success": True,
        "total": len(applications),
        "applications": applications,
    }


@router.post(
    "/manager-applications/{applicantId}/review",
    response_model=ManagerApplicationReviewResponse,
    status_code=status.HTTP_200_OK,
    summary="Yönetici Başvurusunu Değerlendir ve Geri Cevap Yaz (Admin)",
    description="Yönetici başvurusunu onaylar veya ret gerekçesi ile reddeder, kullanıcıya geri cevap notu kaydeder.",
)
async def ReviewManagerApplicationEndpoint(
    applicantId: str,
    request: ManagerApplicationReviewRequest,
) -> ManagerApplicationReviewResponse:
    """Başvuruyu onaylar veya gerekçeli olarak reddeder."""
    action = request.action.strip().lower()
    if action not in ("approve", "reject"):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz işlem. 'action' parametresi 'approve' veya 'reject' olmalıdır.",
        )

    reviewedRecord = globalAdminStore.ReviewManagerApplication(
        applicantId=applicantId,
        action=action,
        adminResponseNote=request.adminResponseNote,
        adminId=request.adminId,
    )

    if not reviewedRecord:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"'{applicantId}' kimlikli yönetici başvurusu bulunamadı.",
        )

    assignedRole = (
        reviewedRecord.get("managerType", "farm_manager")
        if reviewedRecord["status"] == "approved"
        else "standard_user"
    )
    targetUserIdentifier = reviewedRecord.get("userId") or reviewedRecord.get("email") or applicantId
    databaseManagerInstance.UpdateUserRole(targetUserIdentifier, assignedRole)

    statusMessage = (
        "Yöneticilik başvurusu onaylandı ve işletme yetkileri tanımlandı."
        if action == "approve"
        else "Yöneticilik başvurusu gerekçeli olarak reddedildi."
    )

    return ManagerApplicationReviewResponse(
        success=True,
        applicantId=applicantId,
        status=reviewedRecord["status"],
        assignedRole=assignedRole,
        adminResponseNote=reviewedRecord["adminResponseNote"],
        reviewedAt=reviewedRecord.get("reviewedAt", ""),
        statusMessage=statusMessage,
    )


@router.get(
    "/citizen-reports",
    summary="Vatandaş Şikayet ve İhbar Bildirimlerini Listele (Admin)",
    description="Sistemdeki tüm sahipsiz sokak hayvanı şikayet ve ihbar bildirimlerini listeler.",
)
async def ListCitizenReportsEndpoint(
    statusFilter: Optional[str] = Query(None, description="Durum filtresi ('in_review', 'dispatched', 'resolved', 'rejected')"),
    provinceFilter: Optional[str] = Query(None, description="İl filtresi"),
    districtFilter: Optional[str] = Query(None, description="İlçe filtresi"),
) -> Dict[str, Any]:
    """Vatandaş şikayet ve ihbarlarını listeler."""
    reports = globalAdminStore.GetCitizenReports(
        provinceFilter=provinceFilter,
        districtFilter=districtFilter,
        statusFilter=statusFilter,
    )
    return {
        "success": True,
        "total": len(reports),
        "reports": reports,
    }


@router.post(
    "/citizen-reports/{reportId}/reply",
    response_model=MunicipalReportReplyResponse,
    status_code=status.HTTP_200_OK,
    summary="Şikayet/İhbardan Sorumlu Ekip Ata ve Vatandaşa Geri Cevap Yaz (Admin)",
    description="Şikayet veya ihbar için durum güncellemesi yapar, belediye müdahale ekibi atar ve geri bildirim mesajı iletir.",
)
async def ReplyToCitizenReportEndpoint(
    reportId: str,
    request: MunicipalReportReplyRequest,
) -> MunicipalReportReplyResponse:
    """Vatandaş ihbarına cevap verir ve durumunu günceller."""
    updatedReport = globalAdminStore.ReplyToCitizenReport(
        reportIdOrTracking=reportId,
        newStatus=request.newStatus,
        replyMessage=request.adminReplyMessage,
        dispatchedUnit=request.dispatchedUnit,
        adminId=request.adminId,
    )

    if not updatedReport:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"'{reportId}' kimlikli şikayet/ihbar kaydı bulunamadı.",
        )

    return MunicipalReportReplyResponse(
        success=True,
        reportId=updatedReport["reportId"],
        trackingNumber=updatedReport["trackingNumber"],
        updatedStatus=updatedReport["status"],
        adminReplyMessage=request.adminReplyMessage,
        dispatchedUnit=request.dispatchedUnit,
        repliedAt=updatedReport["adminReplies"][-1]["timestamp"] if updatedReport.get("adminReplies") else "",
        statusMessage="Vatandaş bildirimine resmi geri cevap ve görevlendirme başarıyla kaydedildi.",
    )


@router.get(
    "/location-change-requests",
    summary="Kurum Konum ve Adres Değişiklik Taleplerini Listele (Root/Admin)",
    description="İlk kayıt sonrasında kurumsal hesapların harita üzerinden talep ettiği konum/adres değişikliklerini listeler.",
)
async def ListLocationChangeRequestsEndpoint(
    statusFilter: Optional[str] = Query(
        None,
        description="Durum filtresi ('pending_admin_approval', 'approved', 'rejected')",
    ),
) -> Dict[str, Any]:
    """Kurum konum değişiklik taleplerini listeler."""
    requestsList = globalAdminStore.GetLocationChangeRequests(statusFilter=statusFilter)
    return {
        "success": True,
        "total": len(requestsList),
        "requests": requestsList,
    }


@router.post(
    "/location-change-requests/{requestId}/review",
    response_model=FacilityLocationChangeReviewResponse,
    status_code=status.HTTP_200_OK,
    summary="Kurum Konum Değişikliğini Onayla veya Reddet (Root/Admin)",
    description="Root onayı verildiğinde kurumun canlı harita koordinatları, ili/ilçesi ve açık adresi güncellenir ve sahibine bildirim gönderilir.",
)
async def ReviewLocationChangeRequestEndpoint(
    requestId: str,
    request: FacilityLocationChangeReviewRequest,
) -> FacilityLocationChangeReviewResponse:
    """Kurum konum değişiklik talebini onaylar veya gerekçeli olarak reddeder."""
    action = request.action.strip().lower()
    if action not in ("approve", "reject"):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz işlem. 'action' parametresi 'approve' veya 'reject' olmalıdır.",
        )

    reviewedRecord = globalAdminStore.ReviewLocationChangeRequest(
        requestId=requestId,
        action=action,
        adminResponseNote=request.adminResponseNote,
        adminId=request.adminId,
    )
    if not reviewedRecord:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"'{requestId}' kimlikli konum değişiklik talebi bulunamadı.",
        )

    statusMessage = (
        "Kurum konum ve adres değişikliği onaylandı; harita ve bildirim konumları güncellendi."
        if action == "approve"
        else "Kurum konum değişiklik talebi gerekçeli olarak reddedildi; mevcut konum korundu."
    )
    return FacilityLocationChangeReviewResponse(
        success=True,
        requestId=reviewedRecord["requestId"],
        facilityId=reviewedRecord["facilityId"],
        status=reviewedRecord["status"],
        adminResponseNote=reviewedRecord["adminResponseNote"],
        reviewedAt=reviewedRecord.get("reviewedAt", ""),
        statusMessage=statusMessage,
    )


@router.get(
    "/audit-logs",
    response_model=AuditLogResponse,
    summary="Sistem Güvenlik ve Denetim İzi Kayıtları (Admin)",
    description="Tüm biyometrik, yönetici ve sistem operasyonlarının güvenlik denetim izini listeler.",
)
async def GetAuditLogsEndpoint(
    animalId: Optional[str] = Query(None, description="Hayvan/İşlem kimliği"),
    actionType: Optional[str] = Query(None, description="İşlem türü ('REGISTER', 'UPDATE', 'DELETE')"),
    limit: int = Query(50, ge=1, le=500, description="Kayıt limiti"),
) -> AuditLogResponse:
    """Denetim izlerini listeler."""
    try:
        logsList = databaseManagerInstance.GetAuditLogs(
            animalId=animalId,
            actionType=actionType,
            limit=limit,
        )
        return AuditLogResponse(
            total=len(logsList),
            logs=logsList,
        )
    except Exception as auditException:
        loggerInstance.error(f"Denetim izi okuma hatası: {auditException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail="Denetim kayıtları getirilemedi.",
        )
