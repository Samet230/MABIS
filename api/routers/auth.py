"""ZooID (MABIS) - FastAPI Kimlik Doğrulama ve Kullanıcı Yönetimi Uç Noktaları (Auth Router).

Supabase Auth entegrasyonu ile veteriner ve çiftçi kullanıcılarının kayıt ve giriş
işlemlerini güvenle yürütür.
"""

from typing import Any, Dict, List, Optional
from fastapi import APIRouter, BackgroundTasks, Depends, HTTPException, Query, status
from starlette.concurrency import run_in_threadpool
from api.schemas import (
    AuthResponse,
    ChangePasswordRequest,
    ChangePasswordResponse,
    FacilityContactUpdateRequest,
    FacilityInfoResponse,
    FacilityLocationChangeRequestCreate,
    FacilityMapVisibilityUpdateRequest,
    FacilityOperationItem,
    FacilityOperationsResponse,
    FacilityUpdateRequest,
    NotificationPreferencesRequest,
    NotificationPreferencesResponse,
    UserLoginRequest,
    UserProfileResponse,
    UserProfileUpdateRequest,
    UserRegisterRequest,
)
from src.database.admin_store import globalAdminStore
from src.database.db_manager import DatabaseManager
from src.database.supabase_client import SupabaseClient
from src.utils.logger import GetLogger
from src.utils.security import (
    AssertFacilityOwnershipOrAdmin,
    AssertUserOwnershipOrAdmin,
    CreateAccessToken,
    RequireAdminAuth,
    RequireAuthenticatedUser,
    SanitizeText,
)

loggerInstance = GetLogger("ApiAuth")
router = APIRouter(prefix="/auth", tags=["Authentication & User Management"])
supabaseClientInstance = SupabaseClient()
databaseManagerInstance = DatabaseManager()


async def _SyncUserRegistrationToSupabaseBackground(
    email: str,
    password: str,
    fullName: str,
    role: str,
    barnName: str,
) -> None:
    """Yeni yerel kullanıcı kaydını arka planda Supabase bulutuna senkronize eder."""
    if not supabaseClientInstance.isConfigured:
        return
    try:
        await supabaseClientInstance.SignUp(
            email=email,
            password=password,
            fullName=fullName,
            role=role,
            barnName=barnName,
        )
    except Exception as backgroundSyncError:
        loggerInstance.warning(
            f"Arka plan Supabase kayıt senkronizasyonu atlandı ({email}): {backgroundSyncError}"
        )


@router.post(
    "/register",
    response_model=AuthResponse,
    status_code=status.HTTP_200_OK,
    summary="Yeni Kullanıcı Kaydı (Hızlı Yerel-Öncelikli + Arka Plan Bulut Senkronizasyonu)",
    description="E-posta, şifre ve işletme rolü ile yeni kullanıcı profili oluşturur.",
)
async def RegisterUserEndpoint(
    request: UserRegisterRequest,
    backgroundTasks: BackgroundTasks,
) -> AuthResponse:
    """Kullanıcı kaydı oluşturur (yerel SQLite'ta anında kaydeder, bulutu arka planda senkronize eder)."""
    effectiveRole = "pending_admin_approval" if request.isManagerApplicant else (request.role or "user")
    rawBarn = (request.facilityName or request.barnName or "").strip()
    effectiveBarn = "" if rawBarn == "Yeşil Vadi Damızlık Ahırı - AHIR-1042" and effectiveRole in ("user", "individual") else rawBarn

    try:
        localUser = await run_in_threadpool(
            databaseManagerInstance.RegisterUser,
            email=request.email,
            passwordText=request.password,
            fullName=request.fullName,
            role=effectiveRole,
            barnName=effectiveBarn,
            isManagerApplicant=request.isManagerApplicant,
        )
        userId = localUser["id"]
        accessToken = CreateAccessToken(userId=userId, email=request.email, role=effectiveRole)

        if request.isManagerApplicant:
            globalAdminStore.AddManagerApplication({
                "userId": userId,
                "email": request.email,
                "fullName": request.fullName,
                "managerType": request.managerType or "barn_owner",
                "facilityName": effectiveBarn,
                "taxOrLicenseNumber": request.taxOrLicenseNumber or "",
                "applicationNotes": request.applicationNotes or "",
                "province": request.province or "",
                "district": request.district or "",
                "address": request.address or "",
                "latitude": request.latitude,
                "longitude": request.longitude,
            })
            statusMsg = "Yönetici başvurunuz alındı. Sistem yöneticisi onayından sonra tam yetkileriniz tanımlanacaktır."
        else:
            statusMsg = "Kullanıcı kaydı başarıyla tamamlandı."

        if supabaseClientInstance.isConfigured:
            backgroundTasks.add_task(
                _SyncUserRegistrationToSupabaseBackground,
                request.email,
                request.password,
                request.fullName,
                effectiveRole,
                effectiveBarn,
            )

        return AuthResponse(
            success=True,
            accessToken=accessToken,
            userId=userId,
            email=request.email,
            fullName=localUser.get("full_name") or request.fullName,
            role=effectiveRole,
            barnName=effectiveBarn,
            statusMessage=statusMsg,
            requiresAdminApproval=request.isManagerApplicant,
        )
    except ValueError as valException:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=str(valException),
        )
    except Exception as localException:
        loggerInstance.error(f"Kullanıcı kayıt hatası: {localException}")
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=str(localException),
        )


@router.post(
    "/login",
    response_model=AuthResponse,
    status_code=status.HTTP_200_OK,
    summary="Kullanıcı Girişi (Hızlı Yerel-Öncelikli + Bulut Fallback)",
    description="E-posta ve şifre ile oturum açarak JWT erişim belirteci döner.",
)
async def LoginUserEndpoint(request: UserLoginRequest) -> AuthResponse:
    """Kullanıcı girişi yapar (önce ~3ms yerel SQLite kontrolü, yalnızca yerel kayıt yoksa buluta gider)."""
    # 1. Hızlı Yerel SQLite Doğrulaması (event loop bloklamadan threadpool'da)
    localUser = await run_in_threadpool(
        databaseManagerInstance.AuthenticateUser,
        email=request.email,
        passwordText=request.password,
    )
    if localUser is not None:
        userId = localUser["id"]
        role = localUser["role"]
        barnName = localUser["barn_name"] or ""
        fullName = localUser.get("full_name")
        signedToken = CreateAccessToken(userId=userId, email=localUser["email"], role=role)
        return AuthResponse(
            success=True,
            accessToken=signedToken,
            userId=userId,
            email=localUser["email"],
            fullName=fullName,
            role=role,
            barnName=barnName,
            statusMessage="Oturum başarıyla açıldı.",
            requiresAdminApproval=(role == "pending_admin_approval"),
        )

    # Kullanıcı yerel DB'de mevcut ancak şifre yanlışsa buluta giderek zaman kaybetme
    existingLocalUser = await run_in_threadpool(databaseManagerInstance.GetUserByEmail, request.email)
    if existingLocalUser is not None:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Geçersiz e-posta veya şifre.",
        )

    # 2. Yalnızca Yerel DB'de Hiç Bulunmayan Hesaplar İçin Supabase Bulut Doğrulaması
    if supabaseClientInstance.isConfigured:
        try:
            responseDict = await supabaseClientInstance.SignInWithPassword(
                email=request.email,
                password=request.password,
            )

            accessToken = responseDict.get("access_token")
            userObj = responseDict.get("user") or {}
            userMetadata = userObj.get("user_metadata") or {}
            userId = userObj.get("id") or "usr_logged_in"
            role = userMetadata.get("role") or "user"
            barnName = userMetadata.get("barn_name") or ""
            fullName = userMetadata.get("full_name")

            # Sonraki tüm girişlerin < 10 ms olması için yerel SQLite'a önbellekle
            databaseManagerInstance.SyncExternalUser(
                userId=userId,
                email=request.email,
                passwordText=request.password,
                fullName=fullName or "",
                role=role,
                barnName=barnName,
            )
            signedToken = CreateAccessToken(userId=userId, email=request.email, role=role)

            return AuthResponse(
                success=True,
                accessToken=signedToken,
                userId=userId,
                email=request.email,
                fullName=fullName,
                role=role,
                barnName=barnName,
                statusMessage="Oturum başarıyla açıldı (Bulut).",
                requiresAdminApproval=(role == "pending_admin_approval"),
            )
        except Exception as supabaseException:
            loggerInstance.warning(
                f"Supabase SignIn doğrulaması başarısız ({request.email}): {supabaseException}"
            )

    # Kullanıcı bulunamadı veya şifre yanlış
    raise HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="Geçersiz e-posta veya şifre.",
    )


def _ResolveDefaultFacilityId(authenticatedUser: Dict[str, Any]) -> str:
    """Kullanıcı kimliğine göre varsayılan kurum kimliğini çözer."""
    userId = str(authenticatedUser.get("userId") or "").strip()
    userEmail = str(authenticatedUser.get("email") or "").strip().lower()
    if userId in ("usr_default_vet", "10492801") or userEmail == "ahmet.yilmaz@email.com":
        return "FAC-1042"
    return f"FAC-{userId}"


def _BuildFacilityInfoResponse(
    facilityData: Dict[str, Any],
    message: str,
    latestLocationRequest: Optional[Dict[str, Any]] = None,
) -> FacilityInfoResponse:
    """SQLite tesis sözlüğünden API yanıt şeması üretir."""
    hasPending = bool(
        latestLocationRequest
        and latestLocationRequest.get("status") == "pending_admin_approval"
    )
    return FacilityInfoResponse(
        success=True,
        facilityId=facilityData["facilityId"],
        facilityName=facilityData["facilityName"],
        facilityType=facilityData.get("facilityType", "farm"),
        province=facilityData.get("province", "Belirtilmedi"),
        district=facilityData.get("district", "Merkez"),
        taxOrLicenseNumber=facilityData.get("taxOrLicenseNumber"),
        description=facilityData.get("description"),
        phone=facilityData.get("phone"),
        email=facilityData.get("email"),
        address=facilityData.get("address"),
        workingHours=facilityData.get("workingHours", "08:30 - 17:30"),
        latitude=facilityData.get("latitude"),
        longitude=facilityData.get("longitude"),
        isMapVisible=bool(facilityData.get("isMapVisible", True)),
        hasPendingLocationChange=hasPending,
        pendingLocationRequest=latestLocationRequest,
        message=message,
    )


@router.get(
    "/manager-applications",
    dependencies=[Depends(RequireAdminAuth)],
    summary="Bekleyen Yönetici Başvuruları (Yönetici Korumalı)",
    description="Onay bekleyen yönetici başvurularını listeler.",
)
async def GetManagerApplicationsEndpoint() -> dict:
    """Bekleyen yönetici başvurularını döner."""
    apps = await run_in_threadpool(globalAdminStore.GetManagerApplications)
    return {
        "success": True,
        "total": len(apps),
        "applications": apps,
    }


@router.post(
    "/manager-applications/{applicantId}/approve",
    dependencies=[Depends(RequireAdminAuth)],
    summary="Yönetici Başvurusunu Onayla (Yönetici Korumalı)",
    description="Başvuran kullanıcının rolünü onaylayarak yönetici statüsünü aktifleştirir.",
)
async def ApproveManagerApplicationEndpoint(applicantId: str) -> dict:
    """Yönetici başvurusunu onaylar ve SQLite kullanıcı rolünü günceller."""
    reviewed = await run_in_threadpool(
        globalAdminStore.ReviewManagerApplication,
        applicantId,
        "approve",
        "Sistem yöneticisi tarafından onaylandı.",
    )
    if reviewed:
        assignedRole = reviewed.get("managerType", "farm_manager")
        targetUserIdentifier = reviewed.get("userId") or reviewed.get("email") or applicantId
        await run_in_threadpool(databaseManagerInstance.UpdateUserRole, targetUserIdentifier, assignedRole)
        return {
            "success": True,
            "userId": applicantId,
            "newRole": assignedRole,
            "statusMessage": "Yönetici başvurusu başarıyla onaylandı.",
        }
    await run_in_threadpool(databaseManagerInstance.UpdateUserRole, applicantId, "farm_manager")
    return {
        "success": True,
        "userId": applicantId,
        "newRole": "farm_manager",
        "statusMessage": "Yönetici başvurusu onaylandı.",
    }



@router.get(
    "/status",
    summary="Supabase Auth ve Bulut Durumu",
    description="Supabase bulut servisinin aktiflik ve konfigürasyon durumunu bildirir.",
)
async def AuthStatusEndpoint() -> dict:
    """Supabase entegrasyon durumunu döner."""
    return {
        "supabaseConfigured": supabaseClientInstance.isConfigured,
        "supabaseUrl": supabaseClientInstance.baseUrl if supabaseClientInstance.isConfigured else "Not configured",
        "authBackend": "supabase" if supabaseClientInstance.isConfigured else "local",
    }


@router.get(
    "/facility/operations",
    response_model=FacilityOperationsResponse,
    summary="Kurum Aktif İşlemleri ve Sağlık Kontrolleri",
    description="Kuruma özel devam eden operasyonları ve planlanmış sağlık kontrollerini SQLite veritabanından döner.",
)
async def GetFacilityOperationsEndpoint(
    facilityId: Optional[str] = Query(None, description="Tesis kimliği"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> FacilityOperationsResponse:
    """Tesise özgü aktif işlemler ve sağlık kontrollerini döner."""
    targetFacilityId = (facilityId or _ResolveDefaultFacilityId(authenticatedUser)).strip()
    AssertFacilityOwnershipOrAdmin(authenticatedUser, targetFacilityId)
    activeOps, healthChecks = await run_in_threadpool(
        databaseManagerInstance.GetFacilityOperations,
        targetFacilityId,
    )
    return FacilityOperationsResponse(
        success=True,
        activeOperations=[FacilityOperationItem(**operationItem) for operationItem in activeOps],
        healthChecks=[FacilityOperationItem(**healthItem) for healthItem in healthChecks],
    )


@router.get(
    "/profile",
    response_model=UserProfileResponse,
    summary="Kullanıcı Profil Bilgilerini Getir",
    description="Giriş yapmış kullanıcının profil detaylarını SQLite veritabanından döner.",
)
async def GetUserProfileEndpoint(
    userId: Optional[str] = Query(None, description="Kullanıcı kimliği"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> UserProfileResponse:
    """Kullanıcı profilini getirir."""
    targetUserId = (userId or authenticatedUser["userId"]).strip()
    AssertUserOwnershipOrAdmin(authenticatedUser, targetUserId)
    try:
        profileData = await run_in_threadpool(databaseManagerInstance.GetUserProfile, targetUserId)
        return UserProfileResponse(
            success=True,
            userId=profileData["userId"],
            fullName=profileData["fullName"],
            email=profileData["email"],
            phoneNumber=profileData.get("phoneNumber"),
            location=profileData.get("location", "Belirtilmedi"),
            bio=profileData.get("bio"),
            message="Profil bilgileri başarıyla getirildi.",
        )
    except Exception as profileError:
        loggerInstance.error(f"Profil getirme hatası: {profileError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Profil bilgileri alınamadı: {profileError}",
        )


@router.put(
    "/profile",
    response_model=UserProfileResponse,
    summary="Kullanıcı Profilini Güncelle",
    description="Kullanıcının ad, e-posta, telefon, konum ve uzmanlık bilgilerini kalıcı olarak günceller.",
)
async def UpdateUserProfileEndpoint(
    request: UserProfileUpdateRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> UserProfileResponse:
    """Kullanıcı profilini günceller."""
    targetUserId = SanitizeText(request.userId or authenticatedUser["userId"])
    AssertUserOwnershipOrAdmin(authenticatedUser, targetUserId, request.email)
    try:
        payloadDict: Dict[str, Any] = {
            "userId": targetUserId,
            "fullName": SanitizeText(request.fullName),
            "email": SanitizeText(request.email),
        }
        if request.phoneNumber is not None:
            payloadDict["phoneNumber"] = SanitizeText(request.phoneNumber)
        if request.location is not None:
            payloadDict["location"] = SanitizeText(request.location)
        if request.bio is not None:
            payloadDict["bio"] = SanitizeText(request.bio)

        updatedProfile = await run_in_threadpool(databaseManagerInstance.UpsertUserProfile, payloadDict)
        loggerInstance.info(f"Profil güncellendi: {updatedProfile['fullName']} ({updatedProfile['userId']})")

        return UserProfileResponse(
            success=True,
            userId=updatedProfile["userId"],
            fullName=updatedProfile["fullName"],
            email=updatedProfile["email"],
            phoneNumber=updatedProfile.get("phoneNumber"),
            location=updatedProfile.get("location", "Belirtilmedi"),
            bio=updatedProfile.get("bio"),
            message="Profil başarıyla güncellendi.",
        )
    except HTTPException:
        raise
    except Exception as updateError:
        loggerInstance.error(f"Profil güncelleme hatası: {updateError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Profil güncellenemedi: {updateError}",
        )


@router.get(
    "/facility",
    response_model=FacilityInfoResponse,
    summary="Kurum ve Tesis Bilgilerini Getir",
    description="Giriş yapmış kurumun (çiftlik veya belediye) resmi ve iletişim bilgilerini döner.",
)
async def GetFacilityInfoEndpoint(
    facilityId: Optional[str] = Query(None, description="Tesis kimliği"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> FacilityInfoResponse:
    """Tesis bilgilerini getirir."""
    targetFacilityId = (facilityId or _ResolveDefaultFacilityId(authenticatedUser)).strip()
    AssertFacilityOwnershipOrAdmin(authenticatedUser, targetFacilityId)
    try:
        facilityData = await run_in_threadpool(databaseManagerInstance.GetFacility, targetFacilityId)
        latestLocReq = await run_in_threadpool(
            globalAdminStore.GetLatestLocationChangeRequestForFacility,
            targetFacilityId,
        )
        return _BuildFacilityInfoResponse(
            facilityData,
            "Kurum bilgileri başarıyla getirildi.",
            latestLocationRequest=latestLocReq,
        )
    except Exception as facilityError:
        loggerInstance.error(f"Tesis bilgisi getirme hatası: {facilityError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Kurum bilgileri alınamadı: {facilityError}",
        )


@router.put(
    "/facility",
    response_model=FacilityInfoResponse,
    summary="Kurum Bilgilerini Güncelle",
    description="Kurum resmi adı, ili, ilçesi, vergi/ruhsat no ve genel açıklamasını kalıcı olarak günceller.",
)
async def UpdateFacilityEndpoint(
    request: FacilityUpdateRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> FacilityInfoResponse:
    """Kurum bilgilerini günceller."""
    targetFacilityId = SanitizeText(request.facilityId or _ResolveDefaultFacilityId(authenticatedUser))
    AssertFacilityOwnershipOrAdmin(authenticatedUser, targetFacilityId)
    try:
        existingFacility = await run_in_threadpool(databaseManagerInstance.GetFacility, targetFacilityId)
        callerRole = str(authenticatedUser.get("role") or "").strip().lower()
        requestedProvince = SanitizeText(request.province)
        requestedDistrict = SanitizeText(request.district)
        existingProvince = str(existingFacility.get("province") or "").strip()
        existingDistrict = str(existingFacility.get("district") or "").strip()

        locationChangeBlocked = False
        if callerRole != "admin" and (
            (existingProvince and requestedProvince.lower() != existingProvince.lower())
            or (existingDistrict and requestedDistrict.lower() != existingDistrict.lower())
        ):
            locationChangeBlocked = True
            requestedProvince = existingProvince or requestedProvince
            requestedDistrict = existingDistrict or requestedDistrict

        payloadDict: Dict[str, Any] = {
            "facilityId": targetFacilityId,
            "facilityName": SanitizeText(request.facilityName),
            "facilityType": SanitizeText(request.facilityType),
            "province": requestedProvince,
            "district": requestedDistrict,
        }
        if request.taxOrLicenseNumber is not None:
            payloadDict["taxOrLicenseNumber"] = SanitizeText(request.taxOrLicenseNumber)
        if request.description is not None:
            payloadDict["description"] = SanitizeText(request.description)
        if request.isMapVisible is not None:
            payloadDict["isMapVisible"] = bool(request.isMapVisible)

        updatedFacility = await run_in_threadpool(databaseManagerInstance.UpsertFacility, payloadDict)
        latestLocReq = await run_in_threadpool(
            globalAdminStore.GetLatestLocationChangeRequestForFacility,
            targetFacilityId,
        )
        responseMessage = (
            "Kurum bilgileri güncellendi. İl/İlçe değişikliği için haritadan konum seçip Root onay talebi göndermelisiniz."
            if locationChangeBlocked
            else "Kurum bilgileri başarıyla güncellendi."
        )
        loggerInstance.info(f"Kurum bilgileri güncellendi: {updatedFacility['facilityName']}")

        return _BuildFacilityInfoResponse(
            updatedFacility,
            responseMessage,
            latestLocationRequest=latestLocReq,
        )
    except HTTPException:
        raise
    except Exception as facilityUpdateError:
        loggerInstance.error(f"Kurum güncelleme hatası: {facilityUpdateError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Kurum bilgileri güncellenemedi: {facilityUpdateError}",
        )


@router.put(
    "/facility/contact",
    response_model=FacilityInfoResponse,
    summary="Kurum Adres ve İletişim Bilgilerini Güncelle",
    description="Kurumun telefon, e-posta, açık adres ve çalışma saatlerini kalıcı olarak günceller.",
)
async def UpdateFacilityContactEndpoint(
    request: FacilityContactUpdateRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> FacilityInfoResponse:
    """Kurum adres ve iletişimini günceller."""
    targetFacilityId = SanitizeText(request.facilityId or _ResolveDefaultFacilityId(authenticatedUser))
    AssertFacilityOwnershipOrAdmin(authenticatedUser, targetFacilityId)
    try:
        existingFacility = await run_in_threadpool(databaseManagerInstance.GetFacility, targetFacilityId)
        callerRole = str(authenticatedUser.get("role") or "").strip().lower()
        requestedAddress = SanitizeText(request.address)
        existingAddress = str(existingFacility.get("address") or "").strip()

        addressLocked = False
        pendingLocReq = await run_in_threadpool(
            globalAdminStore.GetLatestLocationChangeRequestForFacility,
            targetFacilityId,
        )
        if callerRole != "admin" and existingAddress and requestedAddress.lower() != existingAddress.lower():
            addressLocked = True
            addressToStore = existingAddress
            if (
                existingFacility.get("latitude") is not None
                and existingFacility.get("longitude") is not None
            ):
                pendingLocReq = await run_in_threadpool(
                    globalAdminStore.AddOrUpdateLocationChangeRequest,
                    targetFacilityId,
                    str(authenticatedUser.get("userId") or ""),
                    str(authenticatedUser.get("email") or ""),
                    str(existingFacility.get("province") or "Belirtilmedi"),
                    str(existingFacility.get("district") or "Merkez"),
                    requestedAddress,
                    float(existingFacility["latitude"]),
                    float(existingFacility["longitude"]),
                    "İletişim formu üzerinden açık adres değişiklik talebi",
                )
        else:
            addressToStore = requestedAddress

        payloadDict: Dict[str, Any] = {
            "facilityId": targetFacilityId,
            "phone": SanitizeText(request.phone),
            "email": SanitizeText(request.email),
            "address": addressToStore,
        }
        if request.workingHours is not None:
            payloadDict["workingHours"] = SanitizeText(request.workingHours)

        updatedFacility = await run_in_threadpool(databaseManagerInstance.UpdateFacilityContact, payloadDict)
        loggerInstance.info(f"Kurum iletişimi güncellendi: {updatedFacility.get('phone')}")
        contactMessage = (
            "İletişim bilgileri güncellendi; açık adres değişikliği Root onayına yönlendirildi."
            if addressLocked
            else "Kurum iletişim ve adres bilgileri güncellendi."
        )

        return _BuildFacilityInfoResponse(
            updatedFacility,
            contactMessage,
            latestLocationRequest=pendingLocReq,
        )
    except HTTPException:
        raise
    except Exception as contactError:
        loggerInstance.error(f"Kurum iletişim güncelleme hatası: {contactError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Kurum iletişim bilgileri güncellenemedi: {contactError}",
        )


@router.post(
    "/facility/location-change-request",
    status_code=status.HTTP_201_CREATED,
    summary="Kurum Konum ve Adres Değişiklik Talebi Gönder (Root Onaylı)",
    description="İlk kayıt sonrası haritadan seçilen yeni konum ve açık adres değişikliğini Root (Admin) onay kuyruğuna yönlendirir.",
)
async def SubmitFacilityLocationChangeRequestEndpoint(
    request: FacilityLocationChangeRequestCreate,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> Dict[str, Any]:
    """Kurum konum/adres değişikliği talebini Root onayına gönderir; canlı konumu onaylanana kadar değiştirmez."""
    targetFacilityId = SanitizeText(request.facilityId or _ResolveDefaultFacilityId(authenticatedUser))
    AssertFacilityOwnershipOrAdmin(authenticatedUser, targetFacilityId)
    try:
        savedRequest = await run_in_threadpool(
            globalAdminStore.AddOrUpdateLocationChangeRequest,
            targetFacilityId,
            str(authenticatedUser.get("userId") or ""),
            str(authenticatedUser.get("email") or ""),
            request.province,
            request.district,
            request.address,
            request.latitude,
            request.longitude,
            request.changeReason or "",
        )
        return {
            "success": True,
            "request": savedRequest,
            "message": "Konum ve adres değişiklik talebiniz Root onayına gönderildi. Onaylandığında haritadaki konumunuz güncellenecektir.",
        }
    except HTTPException:
        raise
    except Exception as locChangeErr:
        loggerInstance.error(f"Konum değişiklik talebi hatası: {locChangeErr}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Konum değişiklik talebi oluşturulamadı: {locChangeErr}",
        )


@router.get(
    "/facility/location-change-request",
    summary="Kurumun Son Konum Değişiklik Talebini Getir",
    description="Giriş yapmış kurumun bekleyen veya son sonuçlanan konum değişiklik talebini döner.",
)
async def GetMyFacilityLocationChangeRequestEndpoint(
    facilityId: Optional[str] = Query(None, description="Tesis kimliği"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> Dict[str, Any]:
    """Kurumun bekleyen veya son konum değişiklik talebini döner."""
    targetFacilityId = SanitizeText(facilityId or _ResolveDefaultFacilityId(authenticatedUser))
    AssertFacilityOwnershipOrAdmin(authenticatedUser, targetFacilityId)
    latestRequest = await run_in_threadpool(
        globalAdminStore.GetLatestLocationChangeRequestForFacility,
        targetFacilityId,
    )
    return {
        "success": True,
        "facilityId": targetFacilityId,
        "hasPending": bool(latestRequest and latestRequest.get("status") == "pending_admin_approval"),
        "request": latestRequest,
    }


@router.patch(
    "/facility/map-visibility",
    response_model=FacilityInfoResponse,
    summary="Kurum Harita Görünürlüğünü Güncelle",
    description="Kurum konumunun haritada görünmesini ve 10 km içindeki bildirimlerde seçilebilir olmasını açıp kapatır.",
)
@router.put(
    "/facility/map-visibility",
    response_model=FacilityInfoResponse,
    summary="Kurum Harita Görünürlüğünü Güncelle (PUT)",
    description="Android HttpURLConnection uyumluluğu için PUT ile harita görünürlüğünü açıp kapatır.",
)
async def UpdateFacilityMapVisibilityEndpoint(
    request: FacilityMapVisibilityUpdateRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> FacilityInfoResponse:
    """Kurumun harita görünürlük tercihini kalıcı olarak günceller."""
    targetFacilityId = SanitizeText(request.facilityId or _ResolveDefaultFacilityId(authenticatedUser))
    AssertFacilityOwnershipOrAdmin(authenticatedUser, targetFacilityId)
    try:
        updatedFacility = await run_in_threadpool(
            databaseManagerInstance.UpdateFacilityMapVisibility,
            targetFacilityId,
            request.isMapVisible,
        )
        statusText = (
            "Kurum konumunuz haritada görünür hale getirildi; kullanıcılar size bildirim gönderebilir."
            if request.isMapVisible
            else "Kurum konumunuz haritadan gizlendi; diğer hesaplar göremez ve bildirim gönderemez."
        )
        return _BuildFacilityInfoResponse(updatedFacility, statusText)
    except HTTPException:
        raise
    except Exception as visibilityError:
        loggerInstance.error(f"Harita görünürlüğü güncelleme hatası: {visibilityError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Harita görünürlüğü güncellenemedi: {visibilityError}",
        )


@router.put(
    "/change-password",
    response_model=ChangePasswordResponse,
    summary="Kullanıcı Şifresini Değiştir",
    description="Mevcut şifreyi doğrulayarak yeni şifreyi yerel veritabanında PBKDF2 hash ile kalıcı olarak günceller.",
)
async def ChangePasswordEndpoint(
    request: ChangePasswordRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> ChangePasswordResponse:
    """Mevcut parolayı doğrulayıp kullanıcı şifresini günceller."""
    cleanCurrentPassword = request.currentPassword
    cleanNewPassword = request.newPassword.strip()
    if len(cleanNewPassword) < 6:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Yeni şifre en az 6 karakter olmalıdır.",
        )

    targetIdentifier = (request.userId or authenticatedUser["userId"]).strip()
    AssertUserOwnershipOrAdmin(authenticatedUser, targetIdentifier)

    updateResult = await run_in_threadpool(
        databaseManagerInstance.VerifyAndUpdateUserPassword,
        targetIdentifier,
        cleanCurrentPassword,
        cleanNewPassword,
    )
    if updateResult == "wrong_password":
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Mevcut şifreniz hatalı. Lütfen kontrol edip tekrar deneyin.",
        )
    if updateResult == "not_found":
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Şifre güncellenecek kullanıcı kaydı bulunamadı.",
        )
    if updateResult != "updated":
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Şifre güncelleme talebi geçersiz.",
        )

    loggerInstance.info(f"Şifre mevcut parola doğrulanarak güncellendi: {targetIdentifier}")
    return ChangePasswordResponse(
        success=True,
        message="Şifreniz başarıyla güncellendi. Güvenliğiniz için yeni şifreniz aktif edildi.",
    )


@router.get(
    "/notification-preferences",
    response_model=NotificationPreferencesResponse,
    summary="Bildirim Tercihlerini Getir",
    description="Kullanıcının kayıtlı bildirim tercihlerini SQLite veritabanından döner.",
)
async def GetNotificationPreferencesEndpoint(
    userId: Optional[str] = Query(None, description="Kullanıcı kimliği"),
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> NotificationPreferencesResponse:
    """Bildirim tercihlerini döner."""
    targetUserId = (userId or authenticatedUser["userId"]).strip()
    AssertUserOwnershipOrAdmin(authenticatedUser, targetUserId)
    try:
        profileData = await run_in_threadpool(databaseManagerInstance.GetUserProfile, targetUserId)
        return NotificationPreferencesResponse(
            success=True,
            smsEnabled=profileData["smsEnabled"],
            emailEnabled=profileData["emailEnabled"],
            pushEnabled=profileData["pushEnabled"],
            strayAlertsEnabled=profileData["strayAlertsEnabled"],
            message="Bildirim tercihleri getirildi.",
        )
    except Exception as prefError:
        loggerInstance.error(f"Bildirim tercihleri okuma hatası: {prefError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Bildirim tercihleri alınamadı: {prefError}",
        )


@router.put(
    "/notification-preferences",
    response_model=NotificationPreferencesResponse,
    summary="Bildirim Tercihlerini Güncelle",
    description="SMS, E-posta, Anlık Bildirim ve Sokak Hayvanı ihbar tercihlerini kalıcı olarak günceller.",
)
async def UpdateNotificationPreferencesEndpoint(
    request: NotificationPreferencesRequest,
    authenticatedUser: Dict[str, Any] = Depends(RequireAuthenticatedUser),
) -> NotificationPreferencesResponse:
    """Bildirim tercihlerini günceller."""
    targetUserId = (request.userId or authenticatedUser["userId"]).strip()
    AssertUserOwnershipOrAdmin(authenticatedUser, targetUserId)
    try:
        updatedProfile = await run_in_threadpool(
            databaseManagerInstance.UpdateNotificationPreferences,
            targetUserId,
            request.smsEnabled,
            request.emailEnabled,
            request.pushEnabled,
            request.strayAlertsEnabled,
        )
        loggerInstance.info(f"Bildirim tercihleri güncellendi: {updatedProfile['userId']}")
        return NotificationPreferencesResponse(
            success=True,
            smsEnabled=updatedProfile["smsEnabled"],
            emailEnabled=updatedProfile["emailEnabled"],
            pushEnabled=updatedProfile["pushEnabled"],
            strayAlertsEnabled=updatedProfile["strayAlertsEnabled"],
            message="Bildirim tercihleriniz başarıyla kaydedildi.",
        )
    except HTTPException:
        raise
    except Exception as prefUpdateError:
        loggerInstance.error(f"Bildirim tercihleri güncelleme hatası: {prefUpdateError}")
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=f"Bildirim tercihleri kaydedilemedi: {prefUpdateError}",
        )

