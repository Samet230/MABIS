"""ZooID (MABIS) - Bireysel Kullanıcı Takip, Profil Bildirimi ve 5 km Yakın Hayvan Rotaları.

Bireysel hesapların hayvan takibi (follow/unfollow), hayvan durumu veya kurumsal yanıt
kaynaklı profil bildirimleri ile 5 km çapındaki kayıtlı hayvan sorgularını sunar.
"""

from typing import Any, Dict, Optional
from fastapi import APIRouter, Depends, HTTPException, Query, status
from starlette.concurrency import run_in_threadpool

from api.routers.map import (
    DEFAULT_FALLBACK_LATITUDE,
    DEFAULT_FALLBACK_LONGITUDE,
    DISTRICT_CENTROIDS,
)
from api.schemas import (
    BulkFollowAnimalsRequest,
    BulkFollowAnimalsResponse,
    FollowActionResponse,
    FollowAnimalRequest,
    FollowedAnimalItem,
    FollowedAnimalsResponse,
    NearbyAnimalDetailItem,
    NearbyAnimalsResponse,
    UserNotificationItem,
    UserNotificationsResponse,
)
from src.database.db_manager import DatabaseManager
from src.utils.config import VALID_SPECIES
from src.utils.logger import GetLogger
from src.utils.security import GetOptionalAuthenticatedUser, RequireAuthenticatedUser, SanitizeText

loggerInstance = GetLogger("ApiIndividual")
router = APIRouter(prefix="", tags=["Individual Reports & Notifications"])
databaseManagerInstance = DatabaseManager()


@router.post(
    "/animals/{animal_id}/follow",
    response_model=FollowActionResponse,
    status_code=status.HTTP_200_OK,
    summary="Hayvanı Durum Takibine Al",
    description="Kullanıcının belirli bir hayvanı durum/sağlık değişiklikleri için takibe almasını sağlar.",
)
async def FollowAnimalEndpoint(
    animal_id: str,
    requestBody: Optional[FollowAnimalRequest] = None,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> FollowActionResponse:
    """Hayvanı kullanıcının takip listesine ekler."""
    cleanAnimalId = animal_id.strip()
    if not cleanAnimalId:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Hayvan kimliği boş olamaz.",
        )

    userId = str(authenticatedUser.get("userId") or "").strip()
    speciesParam = requestBody.species.strip().lower() if requestBody and requestBody.species else None
    if speciesParam and speciesParam not in VALID_SPECIES:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Geçersiz tür '{speciesParam}'. Desteklenenler: {VALID_SPECIES}",
        )

    nameParam = SanitizeText(requestBody.animalName) if requestBody and requestBody.animalName else None

    try:
        await run_in_threadpool(
            databaseManagerInstance.FollowAnimal,
            userId=userId,
            animalId=cleanAnimalId,
            speciesName=speciesParam,
            animalName=nameParam,
        )
        return FollowActionResponse(
            success=True,
            animalId=cleanAnimalId,
            isFollowing=True,
            message=f"'{cleanAnimalId}' takibe alındı. Sağlık/durum değişikliklerinde profilinize bildirim düşecektir.",
        )
    except Exception as followException:
        loggerInstance.error(f"Hayvan takip hatası ({cleanAnimalId}): {followException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Takip işlemi başarısız: {followException}",
        )


@router.delete(
    "/animals/{animal_id}/follow",
    response_model=FollowActionResponse,
    status_code=status.HTTP_200_OK,
    summary="Hayvan Takibini Bırak",
)
async def UnfollowAnimalEndpoint(
    animal_id: str,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> FollowActionResponse:
    """Hayvanı kullanıcının takip listesinden çıkarır."""
    cleanAnimalId = animal_id.strip()
    userId = str(authenticatedUser.get("userId") or "").strip()
    try:
        await run_in_threadpool(
            databaseManagerInstance.UnfollowAnimal,
            userId=userId,
            animalId=cleanAnimalId,
        )
        return FollowActionResponse(
            success=True,
            animalId=cleanAnimalId,
            isFollowing=False,
            message=f"'{cleanAnimalId}' takipten çıkarıldı.",
        )
    except Exception as unfollowException:
        loggerInstance.error(f"Hayvan takipten çıkma hatası ({cleanAnimalId}): {unfollowException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Takipten çıkma başarısız: {unfollowException}",
        )


MAX_BULK_FOLLOW_ITEMS = 100


@router.post(
    "/animals/follow/bulk",
    response_model=BulkFollowAnimalsResponse,
    status_code=status.HTTP_200_OK,
    summary="Birden Çok Hayvanı Toplu Takibe Al veya Takipten Çıkar",
)
async def BulkFollowAnimalsEndpoint(
    requestBody: BulkFollowAnimalsRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> BulkFollowAnimalsResponse:
    """Seçilen birden çok hayvanı tek veritabanı işleminde toplu takip eder veya takipten çıkarır."""
    cleanAction = (requestBody.action or "follow").strip().lower()
    if cleanAction not in ("follow", "unfollow"):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçersiz işlem. 'follow' veya 'unfollow' gönderilmelidir.",
        )

    if not requestBody.items:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="En az bir hayvan seçilmelidir.",
        )

    if len(requestBody.items) > MAX_BULK_FOLLOW_ITEMS:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Tek seferde en fazla {MAX_BULK_FOLLOW_ITEMS} hayvan işlenebilir.",
        )

    sanitizedItems = []
    for rawItem in requestBody.items:
        cleanId = (rawItem.animalId or "").strip()
        if not cleanId:
            continue
        speciesValue = rawItem.species.strip().lower() if rawItem.species else None
        if speciesValue and speciesValue not in VALID_SPECIES:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Geçersiz tür '{speciesValue}'. Desteklenenler: {VALID_SPECIES}",
            )
        sanitizedName = SanitizeText(rawItem.animalName) if rawItem.animalName else ""
        sanitizedItems.append(
            {
                "animalId": cleanId,
                "species": speciesValue,
                "animalName": sanitizedName,
            }
        )

    if not sanitizedItems:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Geçerli hayvan kimliği bulunamadı.",
        )

    userId = str(authenticatedUser.get("userId") or "").strip()
    try:
        processedIds = await run_in_threadpool(
            databaseManagerInstance.BulkSetAnimalFollows,
            userId,
            sanitizedItems,
            cleanAction,
        )
        processedCount = len(processedIds)
        statusMessage = (
            f"{processedCount} hayvan toplu takibe alındı."
            if cleanAction == "follow"
            else f"{processedCount} hayvan takipten çıkarıldı."
        )
        return BulkFollowAnimalsResponse(
            success=True,
            action=cleanAction,
            processedCount=processedCount,
            animalIds=processedIds,
            message=statusMessage,
        )
    except Exception as bulkException:
        loggerInstance.error(f"Toplu takip hatası ({userId}, {cleanAction}): {bulkException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Toplu takip işlemi başarısız: {bulkException}",
        )


@router.get(
    "/users/me/followed-animals",
    response_model=FollowedAnimalsResponse,
    status_code=status.HTTP_200_OK,
    summary="Takip Edilen Hayvanları Listele",
)
async def GetMyFollowedAnimalsEndpoint(
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> FollowedAnimalsResponse:
    """Kullanıcının takip ettiği hayvanları güncel durumlarıyla döner."""
    userId = str(authenticatedUser.get("userId") or "").strip()
    try:
        rawItems = await run_in_threadpool(databaseManagerInstance.GetFollowedAnimals, userId)
        items = [FollowedAnimalItem(**rowItem) for rowItem in rawItems]
        return FollowedAnimalsResponse(
            success=True,
            animals=items,
            totalCount=len(items),
        )
    except Exception as listException:
        loggerInstance.error(f"Takip listesi getirme hatası ({userId}): {listException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Takip listesi alınamadı: {listException}",
        )


@router.get(
    "/users/me/notifications",
    response_model=UserNotificationsResponse,
    status_code=status.HTTP_200_OK,
    summary="Kullanıcı Profil Bildirimlerini Getir",
)
async def GetMyNotificationsEndpoint(
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> UserNotificationsResponse:
    """Kullanıcının takip ettiği hayvan ve harita yanıt bildirimlerini listeler."""
    userId = str(authenticatedUser.get("userId") or "").strip()
    try:
        payload = await run_in_threadpool(databaseManagerInstance.GetUserNotifications, userId)
        notificationItems = [UserNotificationItem(**itemDict) for itemDict in payload["notifications"]]
        return UserNotificationsResponse(
            success=True,
            notifications=notificationItems,
            unreadCount=payload["unreadCount"],
        )
    except Exception as notifyException:
        loggerInstance.error(f"Bildirimler okunamadı ({userId}): {notifyException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Bildirimler getirilemedi: {notifyException}",
        )


@router.post(
    "/users/me/notifications/read-all",
    status_code=status.HTTP_200_OK,
    summary="Tüm Bildirimleri Okundu İşaretle",
)
async def MarkAllNotificationsReadEndpoint(
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> Dict[str, Any]:
    """Kullanıcının tüm okunmamış bildirimlerini okundu yapar."""
    userId = str(authenticatedUser.get("userId") or "").strip()
    try:
        updatedCount = await run_in_threadpool(
            databaseManagerInstance.MarkNotificationRead,
            userId,
            None,
        )
        return {"success": True, "updatedCount": updatedCount}
    except Exception as readAllException:
        loggerInstance.error(f"Bildirim okundu işaretleme hatası ({userId}): {readAllException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Bildirimler güncellenemedi: {readAllException}",
        )


@router.post(
    "/users/me/notifications/{notification_id}/read",
    status_code=status.HTTP_200_OK,
    summary="Bildirimi Okundu İşaretle",
)
async def MarkSingleNotificationReadEndpoint(
    notification_id: str,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> Dict[str, Any]:
    """Tek bir bildirimi okundu olarak işaretler."""
    userId = str(authenticatedUser.get("userId") or "").strip()
    try:
        updatedCount = await run_in_threadpool(
            databaseManagerInstance.MarkNotificationRead,
            userId,
            notification_id.strip(),
        )
        return {"success": True, "updatedCount": updatedCount}
    except Exception as readException:
        loggerInstance.error(f"Bildirim okundu işaretleme hatası ({notification_id}): {readException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Bildirim güncellenemedi: {readException}",
        )


@router.get(
    "/animals/nearby",
    response_model=NearbyAnimalsResponse,
    status_code=status.HTTP_200_OK,
    summary="5 km Çevredeki Kayıtlı Hayvanları Listele",
)
async def GetNearbyAnimalsEndpoint(
    latitude: float = Query(DEFAULT_FALLBACK_LATITUDE, description="Merkez enlem"),
    longitude: float = Query(DEFAULT_FALLBACK_LONGITUDE, description="Merkez boylam"),
    radiusKm: float = Query(5.0, gt=0, le=100, description="Arama yarıçapı (km)"),
    species: Optional[str] = Query(None, description="Opsiyonel tür filtresi"),
    currentUser: Optional[Dict[str, Any]] = Depends(GetOptionalAuthenticatedUser),
) -> NearbyAnimalsResponse:
    """Belirtilen konum ve yarıçap (varsayılan 5 km) içindeki kayıtlı hayvanları detaylarıyla döner."""
    userId = str(currentUser.get("userId") or "").strip() if currentUser else None
    try:
        rawAnimals = await run_in_threadpool(
            databaseManagerInstance.GetNearbyRegisteredAnimals,
            latitude=latitude,
            longitude=longitude,
            radiusKm=radiusKm,
            speciesFilter=species,
            currentUserId=userId,
            districtCentroids=DISTRICT_CENTROIDS,
        )
        animalItems = [NearbyAnimalDetailItem(**animalDict) for animalDict in rawAnimals]
        return NearbyAnimalsResponse(
            success=True,
            animals=animalItems,
            totalCount=len(animalItems),
            radiusKm=radiusKm,
        )
    except Exception as nearbyException:
        loggerInstance.error(f"Yakın hayvan sorgulama hatası: {nearbyException}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Bölgedeki hayvanlar getirilemedi: {nearbyException}",
        )
