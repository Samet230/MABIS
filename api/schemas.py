"""ZooID (MABIS) - API Veri Modelleri (Pydantic Schemas).

FastAPI uc noktalari icin istek ve yanit veri sozlesmelerini tanimlar.
"""

from typing import List, Optional
from pydantic import BaseModel, Field


class HealthCheckResponse(BaseModel):
    """Sistem saglik durumu yanit modeli."""

    status: str = Field(..., description="Servis saglik durumu ('healthy', 'degraded')")
    service: str = Field("ZooID API", description="Servis adi")
    version: str = Field("1.0.0", description="API semantik surum bilgisi")


class QualityCheckResponse(BaseModel):
    """Goruntu kalite kapisi yanit modeli (FR-15 / AGENTS.md uyumlu)."""

    ok: bool = Field(..., description="Gorsel kalite kriterlerini sagladi mi")
    reasons: List[str] = Field(
        default_factory=list,
        description="Eger kalite reddedildiyse elenme nedenleri listesi",
    )


class QualityStubRequest(BaseModel):
    """Stub veya JSON tabanli testler icin opsiyonel istek modeli."""

    simulateQualityPass: bool = Field(
        True, description="Stub test senaryosu icin sonuc simulasyonu"
    )


class RegisterResponse(BaseModel):
    """Biyometrik kayit yanit modeli (FR-15 / AGENTS.md uyumlu: {"registered": int})."""

    registered: int = Field(..., description="Kaydedilen kaliteli kare sayisi")
    animalId: str = Field(..., description="Hayvan kimligi")
    species: str = Field(..., description="Hayvan turu")
    status: str = Field(..., description="Kayit durumu ('success', 'failed')")
    rejectionReasons: List[str] = Field(
        default_factory=list,
        description="Eger reddedilen kareler varsa elenme gerekceleri",
    )
    statusMessage: str = Field(..., description="Aciklama mesaji")


class VerifyResponse(BaseModel):
    """1:1 Hayvan kimlik dogrulama yanit modeli (FR-15 / AGENTS.md uyumlu: {"same": bool, "score": float})."""

    same: bool = Field(..., description="Iddia edilen hayvanla ayni birey mi")
    score: float = Field(..., description="Biyometrik benzerlik / guven skoru [0.0 - 1.0]")
    animalId: str = Field(..., description="Iddia edilen hayvan kimligi")
    species: str = Field(..., description="Hayvan turu")
    threshold: float = Field(..., description="Uygulanan karar esigi")


class IdentifyResponse(BaseModel):
    """1:N Hayvan kimlik tespiti yanit modeli (FR-15 / AGENTS.md uyumlu: {"match": str|null, "score": float, "known": bool})."""

    match: Optional[str] = Field(
        None,
        description="Eslesen hayvan kimligi (biliniyorsa ID, kayitsiz ise null)",
    )
    score: float = Field(..., description="Biyometrik benzerlik / guven skoru [0.0 - 1.0]")
    known: bool = Field(..., description="Hayvanin kayitli/bilinen olup olmadigi")
    species: str = Field(..., description="Hayvan turu")
    threshold: float = Field(..., description="Uygulanan acik-kume karar esigi")


class DeleteAnimalResponse(BaseModel):
    """Hayvan kaydi silme yanit modeli (FR-10)."""

    success: bool = Field(..., description="Silme islemi basarili mi")
    animalId: str = Field(..., description="Silinen hayvan kimligi")
    deletedRecordsCount: int = Field(..., description="Veritabanindan silinen oznelik kayit adedi")
    statusMessage: str = Field(..., description="Aciklama mesaji")


class UpdateAnimalRequest(BaseModel):
    """Hayvan kaydi guncelleme istek modeli (FR-10)."""

    newAnimalId: Optional[str] = Field(None, description="Yeni hayvan kimligi / kupe no")
    metadataUpdates: Optional[dict] = Field(None, description="Guncellenecek meta veriler")
    species: Optional[str] = Field(None, description="Hayvan turu ('cattle', 'dog', 'cat')")
    operatorId: str = Field("system", description="Islemi gerceklestiren operator / kullanici ID")


class UpdateAnimalResponse(BaseModel):
    """Hayvan kaydi guncelleme yanit modeli (FR-10)."""

    success: bool = Field(..., description="Guncelleme islemi basarili mi")
    oldAnimalId: str = Field(..., description="Eski hayvan kimligi")
    newAnimalId: str = Field(..., description="Guncellenen yeni hayvan kimligi")
    updatedRecordsCount: int = Field(..., description="Guncellenen kayit adedi")
    statusMessage: str = Field(..., description="Aciklama mesaji")


class AuditLogEntry(BaseModel):
    """Tekil denetim izi kayit modeli (FR-10)."""

    logId: int = Field(..., description="Denetim kaydi ID")
    timestamp: str = Field(..., description="Islem zaman damgasi")
    actionType: str = Field(..., description="Islem turu ('REGISTER', 'UPDATE', 'DELETE')")
    animalId: str = Field(..., description="Hayvan kimligi")
    species: str = Field(..., description="Hayvan turu")
    operatorId: str = Field(..., description="Operator kimligi")
    details: dict = Field(default_factory=dict, description="Islem detaylari")


class AuditLogResponse(BaseModel):
    """Denetim izi sorgulama yanit modeli (FR-10)."""

    total: int = Field(..., description="Getirilen log adedi")
    logs: List[AuditLogEntry] = Field(default_factory=list, description="Denetim log listesi")


class UserRegisterRequest(BaseModel):
    """Kullanıcı kayıt istek modeli."""

    email: str = Field(..., description="Kullanıcı e-posta adresi")
    password: str = Field(..., min_length=6, description="Kullanıcı şifresi (asgari 6 karakter)")
    fullName: str = Field("", description="Ad Soyad")
    role: str = Field("veterinarian", description="Kullanıcı rolü ('veterinarian', 'farmer', 'admin')")
    barnName: str = Field("Yeşil Vadi Damızlık Ahırı - AHIR-1042", description="Bağlı bulunulan ahır / işletme adı")
    isManagerApplicant: bool = Field(False, description="Yönetici başvurusu yapılıyor mu")
    managerType: Optional[str] = Field(None, description="Yönetici tipi ('barn_owner', 'municipality', 'veterinary_clinic')")
    facilityName: Optional[str] = Field(None, description="Tesis veya kurum resmi adı")
    taxOrLicenseNumber: Optional[str] = Field(None, description="Vergi / İşletme ruhsat no")
    applicationNotes: Optional[str] = Field(None, description="Başvuru detay ve yetki belgesi notu")
    province: Optional[str] = Field(None, description="Kurumsal ilk kayıt ili")
    district: Optional[str] = Field(None, description="Kurumsal ilk kayıt ilçesi")
    address: Optional[str] = Field(None, description="Kurumsal açık adres")
    latitude: Optional[float] = Field(None, ge=-90.0, le=90.0, description="Haritadan seçilen enlem")
    longitude: Optional[float] = Field(None, ge=-180.0, le=180.0, description="Haritadan seçilen boylam")


class UserLoginRequest(BaseModel):
    """Kullanıcı giriş istek modeli."""

    email: str = Field(..., description="Kullanıcı e-posta adresi")
    password: str = Field(..., description="Kullanıcı şifresi")


class AuthResponse(BaseModel):
    """Kullanıcı kimlik doğrulama yanıt modeli."""

    success: bool = Field(..., description="İşlem başarı durumu")
    accessToken: Optional[str] = Field(None, description="JWT erişim belirteci (token)")
    userId: Optional[str] = Field(None, description="Kullanıcı benzersiz UUID kimliği")
    email: Optional[str] = Field(None, description="Kullanıcı e-posta adresi")
    fullName: Optional[str] = Field(None, description="Kullanıcı Adı Soyadı")
    role: Optional[str] = Field("veterinarian", description="Kullanıcı rolü")
    barnName: Optional[str] = Field("Yeşil Vadi Damızlık Ahırı - AHIR-1042", description="Ahır / İşletme adı")
    statusMessage: str = Field(..., description="Bilgilendirme veya hata açıklaması")
    requiresAdminApproval: bool = Field(False, description="Yönetici başvurusu nedeniyle admin onayı bekleniyor mu")



class SearchStepDetail(BaseModel):
    """Kademeli arama adımı detay modeli."""

    level: str = Field(..., description="Arama kademesi ('neighborhood', 'district', 'province', 'country')")
    levelLabel: str = Field(..., description="Kademe Türkçe etiketi ('1. Mahalle', '2. İlçe', '3. İl', '4. Ülke Geneli')")
    checkedScope: str = Field(..., description="Sorgulanan coğrafi alan adı")
    matched: bool = Field(..., description="Bu kademede eşleşme sağlandı mı")
    candidatesChecked: int = Field(0, description="Taranan aday profil sayısı")
    bestScore: float = Field(0.0, description="Bu kademedeki en yüksek benzerlik skoru")


class HierarchicalSearchResponse(BaseModel):
    """Hiyerarşik (Mahalle -> İlçe -> İl -> Ülke) sokak hayvanı arama yanıt modeli."""

    matched: bool = Field(..., description="Herhangi bir kademede eşleşme bulundu mu")
    matchedLevel: Optional[str] = Field(None, description="Eşleşmenin bulunduğu kademe ('neighborhood', 'district', 'province', 'country')")
    matchedLevelLabel: Optional[str] = Field(None, description="Eşleşen kademenin etiketi")
    matchScore: float = Field(0.0, description="En yüksek biyometrik benzerlik skoru")
    animalRecord: Optional[dict] = Field(None, description="Bulunan sokak hayvanı profil ve künye detayları")
    steps: List[SearchStepDetail] = Field(default_factory=list, description="Adım adım arama geçmişi ve sonuçları")
    promptMunicipalReport: bool = Field(False, description="Hiçbir kademede bulunamadıysa belediyeye ihbar/kayıt formu önerilsin mi")


class MunicipalReportRequest(BaseModel):
    """Belediye sokak hayvanı resmi kayıt ve ihbar istek modeli."""

    species: str = Field("dog", description="Hayvan türü ('dog', 'cat')")
    province: str = Field(..., description="İl")
    district: str = Field(..., description="İlçe")
    neighborhood: str = Field(..., description="Mahalle")
    latitude: Optional[float] = Field(None, description="GPS Enlem")
    longitude: Optional[float] = Field(None, description="GPS Boylam")
    healthStatus: str = Field("healthy", description="Sağlık/Durum ('healthy', 'injured', 'needs_neutering', 'lost', 'aggressive')")
    notes: str = Field("", description="Vatandaş gözlem ve bildirim notları")
    reporterName: str = Field("", description="Bildiren vatandaş ad soyad")
    reporterPhone: str = Field("", description="Bildiren vatandaş telefon / iletişim")
    targetFacilityIds: List[str] = Field(default_factory=list, description="10 km içinde seçilen hedef kurumsal kimlikler")


class MunicipalReportResponse(BaseModel):
    """Belediye kayıt ve ihbar takip yanıt modeli."""

    success: bool = Field(..., description="İşlem başarı durumu")
    reportId: str = Field(..., description="Belediye ihbar/kayıt takip numarası")
    trackingNumber: str = Field(..., description="Resmi takip kodu ('MUNI-2026-XXXX')")
    species: str = Field(..., description="Hayvan türü")
    targetLocation: str = Field(..., description="Hedef bölge (Mahalle / İlçe / İl)")
    submittedAt: str = Field(..., description="Kayıt zaman damgası")
    statusMessage: str = Field(..., description="Bilgilendirme ve takip açıklaması")


class ManagerApplicationReviewRequest(BaseModel):
    """Admin yönetici başvurusu değerlendirme ve geri cevap istek modeli."""

    action: str = Field(..., description="Değerlendirme kararı ('approve' | 'reject')")
    adminResponseNote: str = Field(..., min_length=2, description="Admin geri cevap / onay veya ret gerekçesi açıklaması")
    adminId: str = Field("admin_master", description="İşlemi yürüten yönetici kimliği")


class ManagerApplicationReviewResponse(BaseModel):
    """Admin yönetici başvurusu değerlendirme yanıt modeli."""

    success: bool = Field(..., description="İşlem başarı durumu")
    applicantId: str = Field(..., description="Başvuru ID")
    status: str = Field(..., description="Güncellenen durum ('approved' | 'rejected')")
    assignedRole: str = Field(..., description="Kullanıcıya atanan nihai rol")
    adminResponseNote: str = Field(..., description="Kaydedilen geri cevap notu")
    reviewedAt: str = Field(..., description="İnceleme zaman damgası")
    statusMessage: str = Field(..., description="Bilgilendirme açıklaması")


class MunicipalReportReplyRequest(BaseModel):
    """Admin vatandaş şikayet/ihbarına geri cevap ve durum güncelleme istek modeli."""

    newStatus: str = Field(..., description="Yeni takip durumu ('in_review', 'dispatched', 'resolved', 'rejected')")
    adminReplyMessage: str = Field(..., min_length=3, description="Vatandaşa iletilecek resmi geri cevap mesajı")
    dispatchedUnit: Optional[str] = Field(None, description="Görevlendirilen belediye ekibi / müdahale birimi")
    adminId: str = Field("admin_master", description="Cevaplayan yönetici kimliği")


class MunicipalReportReplyResponse(BaseModel):
    """Admin vatandaş şikayet/ihbarına geri cevap yanıt modeli."""

    success: bool = Field(..., description="İşlem başarı durumu")
    reportId: str = Field(..., description="İhbar ID")
    trackingNumber: str = Field(..., description="Takip numarası ('MUNI-2026-XXXX')")
    updatedStatus: str = Field(..., description="Güncellenen durum")
    adminReplyMessage: str = Field(..., description="İletilen cevap mesajı")
    dispatchedUnit: Optional[str] = Field(None, description="Görevlendirilen ekip")
    repliedAt: str = Field(..., description="Cevap zaman damgası")
    statusMessage: str = Field(..., description="İşlem açıklaması")


class AdminDashboardStatsResponse(BaseModel):
    """Admin paneli güvenlik ve genel operasyon istatistikleri modeli."""

    managerApplications: dict = Field(..., description="Yönetici başvuru sayıları")
    citizenReports: dict = Field(..., description="Vatandaş şikayet ve ihbar sayıları")
    locationChangeRequests: Optional[dict] = Field(None, description="Kurum konum değişiklik talep sayıları")
    security: dict = Field(..., description="Güvenlik ve RBAC durum metrikleri")


class MapFocusPoint(BaseModel):
    """Harita üzerinde gösterilen odak noktası veya işaretçi modeli."""

    id: str = Field(..., description="Nokta benzersiz ID'si")
    title: str = Field(..., description="Nokta başlığı")
    pointType: str = Field(
        ...,
        description="Nokta tipi ('municipality', 'feeding_point', 'shelter', 'vet_clinic', 'pasture', 'barn', 'report')",
    )
    latitude: float = Field(..., description="Enlem koordinatı")
    longitude: float = Field(..., description="Boylam koordinatı")
    animalCount: int = Field(0, description="Noktadaki kayıtlı hayvan sayısı")
    species: str = Field("dog", description="Hayvan türü ('dog', 'cat', 'cattle', 'all')")
    province: str = Field(..., description="İl")
    district: str = Field(..., description="İlçe")
    neighborhood: str = Field(..., description="Mahalle")
    status: str = Field("active", description="Durum ('active', 'normal', 'inspection', 'quarantine')")
    details: str = Field("", description="Açıklama ve detay bilgisi")
    distanceKm: Optional[float] = Field(None, description="Merkez koordinata olan uzaklık (km)")
    visibility: str = Field("public", description="Görünürlük ('public' veya 'private_institution')")
    targetFacilityId: Optional[str] = Field(None, description="Özel bildiri hedef kurum ID (birincil)")
    targetFacilityIds: List[str] = Field(default_factory=list, description="Özel bildiri çoklu hedef kurum ID listesi")
    targetInstitutionName: Optional[str] = Field(None, description="Özel bildiri hedef kurum adı")
    createdByUserId: Optional[str] = Field(None, description="Bildiriyi oluşturan kullanıcı ID")
    createdAt: Optional[str] = Field(None, description="Bildirimin oluşturulma zamanı (UTC ISO-8601)")
    durationHours: Optional[int] = Field(None, description="Yayında kalma süresi (saat: 12-720; süresiz ise None)")
    expiresAt: Optional[str] = Field(None, description="Geçerlilik bitiş zamanı (UTC ISO-8601)")
    isExpired: bool = Field(False, description="Bildirim süresi doldu mu?")
    tags: List[str] = Field(default_factory=list, description="Çoklu bildirim etiketleri ('saldirgan', 'hasta', 'ac', 'basibos', 'kayip')")
    imageUrl: Optional[str] = Field(None, description="Bildirim fotoğrafının sunucu içi yolu ('/map/uploads/mp_...jpg')")
    linkedAnimalId: Optional[str] = Field(None, description="Bildirime bağlanan kayıtlı hayvan kimliği")
    linkedAnimalSnapshot: Optional[dict] = Field(None, description="Paylaşılan hayvanın anlık özet, 3 fotoğraf ve iletişim bilgileri")


class MapFocusPointsResponse(BaseModel):
    """Harita odak noktaları listesi yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    points: List[MapFocusPoint] = Field(default_factory=list, description="Harita işaretçileri listesi")
    totalCount: int = Field(..., description="Toplam nokta sayısı")


class AddMapPointRequest(BaseModel):
    """Yeni harita noktası ekleme istek modeli."""

    title: str = Field(..., min_length=2, description="Nokta adı")
    pointType: str = Field("feeding_point", description="Nokta türü")
    latitude: float = Field(..., description="Enlem")
    longitude: float = Field(..., description="Boylam")
    animalCount: int = Field(1, ge=0, description="Hayvan sayısı")
    species: str = Field("dog", description="Tür")
    province: str = Field("İstanbul", description="İl")
    district: str = Field("Kadıköy", description="İlçe")
    neighborhood: str = Field("Moda", description="Mahalle")
    details: str = Field("", description="Detaylar")
    visibility: str = Field("public", description="Paylaşım kapsamı ('public' veya 'private_institution')")
    targetFacilityId: Optional[str] = Field(None, description="Özel bildiri gönderilecek tekil kurum ID (geriye dönük uyumlu)")
    targetFacilityIds: List[str] = Field(default_factory=list, description="Özel bildiri gönderilecek kayıtlı kurum ID listesi (10 km içi)")
    targetInstitutionName: Optional[str] = Field(None, description="Yoksayılır; kurum adları sunucu tarafından kayıtlı veriden çözülür")
    durationHours: Optional[int] = Field(None, ge=12, le=720, description="Bildirim geçerlilik süresi (saat cinsinden 12 - 720 saat)")
    tags: List[str] = Field(default_factory=list, description="Çoklu bildirim etiketleri ('saldirgan', 'hasta', 'ac', 'basibos', 'kayip')")
    imageUrl: Optional[str] = Field(None, description="Sunucuya yüklenen bildirim fotoğraf yolu")
    linkedAnimalId: Optional[str] = Field(None, description="Bildirime bağlanacak kayıtlı hayvan kimliği")
    linkedAnimalSnapshot: Optional[dict] = Field(None, description="İstemciden gönderilen opsiyonel hayvan özet/iletişim bilgileri (sunucu DB ile zenginleştirilir)")


class AddMapPointResponse(BaseModel):
    """Yeni harita noktası ekleme yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    pointId: str = Field(..., description="Oluşturulan nokta kimliği")
    message: str = Field(..., description="İşlem sonucu mesajı")


class NearbyInstitutionItem(BaseModel):
    """Özel bildiri için en yakın kayıtlı kurum önerisi (Belediye öncelikli)."""

    institutionId: str = Field(..., description="Kurum veya tesis benzersiz kimliği")
    name: str = Field(..., description="Kurum adı")
    institutionType: str = Field(..., description="Kurum türü ('municipality', 'shelter', 'vet_clinic', 'farm')")
    priorityRank: int = Field(..., description="Öncelik sırası (1=Belediye/Bakımevi, 2=Veteriner, 3=Diğer)")
    priorityBadge: str = Field(..., description="Kullanıcı dostu öncelik etiketi")
    province: str = Field("Belirtilmedi", description="İl")
    district: str = Field("Merkez", description="İlçe")
    latitude: float = Field(..., description="Enlem")
    longitude: float = Field(..., description="Boylam")
    distanceKm: float = Field(..., description="Kullanıcı/pin konumuna uzaklık (km)")
    phone: Optional[str] = Field(None, description="İletişim telefonu")
    address: Optional[str] = Field(None, description="Kurumun yazılı açık adresi")


class NearbyInstitutionsResponse(BaseModel):
    """Belediye öncelikli en yakın kurumlar yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    institutions: List[NearbyInstitutionItem] = Field(default_factory=list, description="Öncelik ve mesafe sıralı kurumlar")
    totalCount: int = Field(..., description="Toplam kurum sayısı")


class ReverseGeocodeResponse(BaseModel):
    """Enlem/Boylam üzerinden coğrafi adres çözümleme yanıt modeli."""

    success: bool = Field(True, description="Çözümleme başarı durumu")
    province: str = Field(..., description="Tespit edilen İl")
    district: str = Field(..., description="Tespit edilen İlçe")
    neighborhood: str = Field(..., description="Tespit edilen Mahalle")
    latitude: float = Field(..., description="Sorgulanan Enlem")
    longitude: float = Field(..., description="Sorgulanan Boylam")
    formattedAddress: str = Field(..., description="Biçimlendirilmiş tam adres")
    distanceKm: float = Field(0.0, description="Merkez noktaya olan mesafe (km)")


# =============================================================================
# DAVETİYE VE KULLANICI ARAMA MODELLERİ (INVITATION & USER SEARCH SCHEMAS)
# =============================================================================


class UserSearchResult(BaseModel):
    """Kayıtlı bireysel/kurumsal kullanıcı arama sonuç modeli."""

    userId: str = Field(..., description="Kullanıcı kimliği (Örn: USR-104928)")
    fullName: str = Field(..., description="Ad soyad veya kurum unvanı")
    email: str = Field(..., description="Kullanıcı e-posta adresi")
    role: str = Field("individual", description="Kullanıcı rolü")
    accountType: str = Field("individual", description="Hesap türü ('individual', 'corporate')")
    location: str = Field("Bursa / Türkiye", description="Kullanıcının kayıtlı konumu")
    avatarUrl: Optional[str] = Field(None, description="Profil resmi yolu")


class UserSearchResponse(BaseModel):
    """Kullanıcı arama yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    users: List[UserSearchResult] = Field(default_factory=list, description="Bulunan kullanıcılar listesi")
    totalCount: int = Field(..., description="Toplam bulunan kullanıcı sayısı")


class InvitationItem(BaseModel):
    """Kurumsal hesaptan bireysel kullanıcıya gönderilen davetiye modeli."""

    id: str = Field(..., description="Benzersiz davetiye kimliği")
    senderId: str = Field(..., description="Davet eden kurum kimliği")
    senderName: str = Field(..., description="Davet eden kurum adı (Örn: Osmangazi Belediyesi)")
    senderType: str = Field("municipality", description="Kurum türü ('municipality', 'farm_owner')")
    recipientUserId: str = Field(..., description="Davet edilen kullanıcının ID'si (Örn: USR-104928)")
    recipientName: str = Field(..., description="Davet edilen kullanıcının adı")
    title: str = Field(..., description="Davetiye başlığı veya görev unvanı")
    message: str = Field(..., description="Davet mesajı ve açıklaması")
    role: str = Field("Saha Ekibi", description="Teklif edilen rol")
    status: str = Field("pending", description="Davetiye durumu ('pending', 'accepted', 'rejected', 'cancelled')")
    createdAt: str = Field(..., description="Gönderim tarihi ve saati")
    respondedAt: Optional[str] = Field(None, description="Yanıtlanma tarihi")


class SendInvitationRequest(BaseModel):
    """Kurumsal hesaptan davetiye gönderme istek modeli."""

    senderId: str = Field("muni_osmangazi", description="Davet eden kurum kimliği")
    senderName: str = Field("Osmangazi Belediyesi", description="Davet eden kurum unvanı")
    senderType: str = Field("municipality", description="Kurum türü ('municipality', 'farm_owner')")
    recipientUserId: str = Field(..., min_length=2, description="Davet edilecek kullanıcı kimliği (Örn: #USR-104928)")
    title: str = Field(..., min_length=2, description="Davetiye başlığı")
    message: str = Field(..., min_length=2, description="Davetiye mesajı")
    role: str = Field("Saha Ekibi", description="Teklif edilen pozisyon/görev")


class SendInvitationResponse(BaseModel):
    """Davetiye gönderme yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    invitation: InvitationItem = Field(..., description="Oluşturulan davetiye nesnesi")
    message: str = Field(..., description="İşlem sonucu mesajı")


class InvitationsListResponse(BaseModel):
    """Davetiye listeleme (gelen kutusu veya giden kutusu) yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    invitations: List[InvitationItem] = Field(default_factory=list, description="Davetiyeler listesi")
    totalCount: int = Field(..., description="Toplam davetiye sayısı")


class RespondInvitationRequest(BaseModel):
    """Davetiyeyi kabul etme veya reddetme istek modeli."""

    action: str = Field(..., pattern="^(accept|reject)$", description="Davetiye aksiyonu ('accept' veya 'reject')")
    responseNote: Optional[str] = Field(None, description="Kullanıcı yanıt notu")


class RespondInvitationResponse(BaseModel):
    """Davetiye yanıtlama yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    invitation: InvitationItem = Field(..., description="Güncellenmiş davetiye nesnesi")
    message: str = Field(..., description="İşlem sonucu mesajı")


class UserProfileUpdateRequest(BaseModel):
    """Bireysel kullanıcı profil güncelleme istek modeli."""

    userId: Optional[str] = Field("USR-104928", description="Kullanıcı kimliği")
    fullName: str = Field(..., min_length=2, description="Ad Soyad")
    email: str = Field(..., min_length=3, description="E-posta")
    phoneNumber: Optional[str] = Field(None, description="Telefon numarası")
    location: Optional[str] = Field("Bursa / Türkiye", description="Konum / Şehir")
    bio: Optional[str] = Field(None, description="Biyografi / Uzmanlık")


class UserProfileResponse(BaseModel):
    """Kullanıcı profil yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    userId: str = Field(..., description="Kullanıcı kimliği")
    fullName: str = Field(..., description="Ad Soyad")
    email: str = Field(..., description="E-posta")
    phoneNumber: Optional[str] = Field(None, description="Telefon")
    location: Optional[str] = Field("Bursa / Türkiye", description="Konum")
    bio: Optional[str] = Field(None, description="Biyografi")
    message: str = Field("Profil başarıyla güncellendi.", description="Durum mesajı")


class FacilityUpdateRequest(BaseModel):
    """Kurumsal tesis / ahır / barınak bilgi güncelleme istek modeli."""

    facilityId: Optional[str] = Field("FAC-1042", description="Kurum/Tesis kimliği")
    facilityName: str = Field(..., min_length=2, description="Kurum resmi adı")
    facilityType: str = Field("farm", description="Kurum tipi ('farm', 'municipality', 'veterinary_clinic')")
    province: str = Field("Bursa", description="İl")
    district: str = Field("Nilüfer", description="İlçe")
    taxOrLicenseNumber: Optional[str] = Field(None, description="Vergi veya işletme ruhsat no")
    description: Optional[str] = Field(None, description="İşletme açıklaması")
    isMapVisible: Optional[bool] = Field(None, description="Kurum konumunun haritada görünürlük durumu")


class FacilityMapVisibilityUpdateRequest(BaseModel):
    """Kurum harita görünürlüğü hızlı güncelleme istek modeli."""

    facilityId: Optional[str] = Field(None, description="Kurum/Tesis kimliği")
    isMapVisible: bool = Field(..., description="True ise haritada görünür ve bildirim alıcısı olarak seçilebilir")


class FacilityContactUpdateRequest(BaseModel):
    """Kurumsal adres ve iletişim bilgisi güncelleme istek modeli."""

    facilityId: Optional[str] = Field("FAC-1042", description="Kurum/Tesis kimliği")
    phone: str = Field(..., min_length=5, description="Kurumsal telefon")
    email: str = Field(..., min_length=3, description="Kurumsal e-posta")
    address: str = Field(..., min_length=5, description="Açık adres")
    workingHours: Optional[str] = Field("Hafta içi 08:30 - 17:30", description="Çalışma saatleri")


class FacilityInfoResponse(BaseModel):
    """Kurum ve tesis detay yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    facilityId: str = Field(..., description="Kurum kimliği")
    facilityName: str = Field(..., description="Kurum resmi adı")
    facilityType: str = Field("farm", description="Kurum tipi")
    province: str = Field("Bursa", description="İl")
    district: str = Field("Nilüfer", description="İlçe")
    taxOrLicenseNumber: Optional[str] = Field(None, description="Ruhsat no")
    description: Optional[str] = Field(None, description="Açıklama")
    phone: Optional[str] = Field(None, description="Telefon")
    email: Optional[str] = Field(None, description="E-posta")
    address: Optional[str] = Field(None, description="Açık adres")
    workingHours: Optional[str] = Field("08:30 - 17:30", description="Çalışma saatleri")
    latitude: Optional[float] = Field(None, description="Onaylı harita enlemi")
    longitude: Optional[float] = Field(None, description="Onaylı harita boylamı")
    isMapVisible: bool = Field(True, description="Kurum konumu haritada görünür ve bildirim alabilir mi?")
    hasPendingLocationChange: bool = Field(False, description="Root onayı bekleyen konum değişiklik talebi var mı?")
    pendingLocationRequest: Optional[dict] = Field(None, description="Varsa son/bekleyen konum değişiklik talebi")
    message: str = Field("Kurum bilgileri başarıyla güncellendi.", description="Durum mesajı")


class FacilityLocationChangeRequestCreate(BaseModel):
    """İlk kayıt sonrası kurum konum/adres değişiklik talebi modeli."""

    facilityId: Optional[str] = Field(None, description="Kurum/Tesis kimliği")
    province: str = Field(..., min_length=2, description="Talep edilen il")
    district: str = Field(..., min_length=2, description="Talep edilen ilçe")
    address: str = Field(..., min_length=5, description="Talep edilen açık adres")
    latitude: float = Field(..., ge=-90.0, le=90.0, description="Haritadan seçilen yeni enlem")
    longitude: float = Field(..., ge=-180.0, le=180.0, description="Haritadan seçilen yeni boylam")
    changeReason: Optional[str] = Field("", description="Değişiklik gerekçesi")


class FacilityLocationChangeRequestItem(BaseModel):
    """Kurum konum değişiklik talebi detay modeli."""

    requestId: str
    facilityId: str
    requesterUserId: str
    requesterEmail: str = ""
    facilityName: str
    currentProvince: str = ""
    currentDistrict: str = ""
    currentAddress: str = ""
    currentLatitude: Optional[float] = None
    currentLongitude: Optional[float] = None
    requestedProvince: str
    requestedDistrict: str
    requestedAddress: str
    requestedLatitude: float
    requestedLongitude: float
    changeReason: str = ""
    status: str = "pending_admin_approval"
    adminResponseNote: str = ""
    submittedAt: str
    reviewedAt: Optional[str] = None
    reviewedBy: Optional[str] = None


class FacilityLocationChangeReviewRequest(BaseModel):
    """Root tarafından konum değişikliği onay/ret kararı istek modeli."""

    action: str = Field(..., description="'approve' veya 'reject'")
    adminResponseNote: str = Field(..., min_length=2, description="Root karar notu/gerekçesi")
    adminId: str = Field("admin_master", description="İşlemi yapan Root/Admin kimliği")


class FacilityLocationChangeReviewResponse(BaseModel):
    """Root konum değişikliği değerlendirme yanıt modeli."""

    success: bool
    requestId: str
    facilityId: str
    status: str
    adminResponseNote: str
    reviewedAt: str
    statusMessage: str


class FacilityOperationItem(BaseModel):
    """Tesis operasyon / işlem kaydı modeli."""

    operationId: str = Field(..., description="İşlem kimliği")
    title: str = Field(..., description="İşlem başlığı")
    animalCount: int = Field(1, description="İlgili hayvan sayısı")
    status: str = Field("in_progress", description="Durum ('in_progress', 'scheduled', 'completed')")
    scheduledDate: str = Field(..., description="Tarih veya planlanan zaman")
    responsibleStaff: str = Field("Dr. Mehmet Can", description="Sorumlu personel")


class FacilityOperationsResponse(BaseModel):
    """Tesis aktif işlemler ve sağlık kontrolü liste yanıtı."""

    success: bool = Field(True, description="İşlem başarı durumu")
    activeOperations: List[FacilityOperationItem] = Field(default_factory=list, description="Aktif operasyonlar")
    healthChecks: List[FacilityOperationItem] = Field(default_factory=list, description="Planlanan sağlık kontrolleri")


class ChangePasswordRequest(BaseModel):
    """Şifre değiştirme istek modeli."""

    userId: Optional[str] = Field("USR-104928", description="Kullanıcı kimliği")
    currentPassword: str = Field(..., min_length=4, description="Mevcut şifre")
    newPassword: str = Field(..., min_length=6, description="Yeni şifre")


class ChangePasswordResponse(BaseModel):
    """Şifre değiştirme yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    message: str = Field("Şifreniz başarıyla güncellendi.", description="Durum mesajı")


class NotificationPreferencesRequest(BaseModel):
    """Bildirim tercihleri güncelleme istek modeli."""

    userId: Optional[str] = Field("USR-104928", description="Kullanıcı kimliği")
    smsEnabled: bool = Field(True, description="SMS bildirimleri")
    emailEnabled: bool = Field(True, description="E-posta bildirimleri")
    pushEnabled: bool = Field(True, description="Anlık bildirimler")
    strayAlertsEnabled: bool = Field(True, description="Sokak hayvanı acil ihbar bildirimleri")


class NotificationPreferencesResponse(BaseModel):
    """Bildirim tercihleri yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    smsEnabled: bool = Field(True, description="SMS bildirimleri")
    emailEnabled: bool = Field(True, description="E-posta bildirimleri")
    pushEnabled: bool = Field(True, description="Anlık bildirimler")
    strayAlertsEnabled: bool = Field(True, description="Sokak hayvanı acil ihbar bildirimleri")
    message: str = Field("Bildirim tercihleri kaydedildi.", description="Durum mesajı")


class SupportTicketRequest(BaseModel):
    """Destek talebi oluşturma istek modeli."""

    userId: Optional[str] = Field("USR-104928", description="Kullanıcı kimliği")
    userEmail: Optional[str] = Field("ahmet.yilmaz@email.com", description="İletişim e-postası")
    category: str = Field("general", description="Kategori ('general', 'biometric', 'technical', 'suggestion')")
    subject: str = Field(..., min_length=3, description="Talep konusu")
    message: str = Field(..., min_length=5, description="Talep açıklaması")


class SupportTicketItem(BaseModel):
    """Destek talebi kayıt modeli."""

    ticketId: str = Field(..., description="Talep takip numarası")
    userId: str = Field(..., description="Kullanıcı kimliği")
    userEmail: str = Field(..., description="İletişim e-postası")
    category: str = Field(..., description="Kategori")
    subject: str = Field(..., description="Konu")
    message: str = Field(..., description="Açıklama")
    status: str = Field("open", description="Durum ('open', 'in_progress', 'resolved')")
    createdAt: str = Field(..., description="Oluşturulma zamanı")


class SupportTicketResponse(BaseModel):
    """Destek talebi oluşturma yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    ticket: SupportTicketItem = Field(..., description="Oluşturulan destek kaydı")
    message: str = Field("Destek talebiniz başarıyla alındı. Uzman ekibimiz en kısa sürede dönüş sağlayacaktır.", description="Mesaj")


class FaqItem(BaseModel):
    """Sıkça sorulan soru modeli."""

    id: int = Field(..., description="Soru sıra numarası")
    question: str = Field(..., description="Soru metni")
    answer: str = Field(..., description="Cevap metni")
    category: str = Field("Genel", description="Kategori başlığı")


class FaqListResponse(BaseModel):
    """Sıkça sorulan sorular liste yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    faqs: List[FaqItem] = Field(default_factory=list, description="SSS listesi")


class ReportExportResponse(BaseModel):
    """Rapor dışa aktarma / PDF indirme yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    reportTitle: str = Field(..., description="Rapor başlığı")
    generatedAt: str = Field(..., description="Oluşturulma tarihi")
    region: str = Field("Osmangazi / Bursa", description="Bölge bilgisi")
    totalRegistered: int = Field(..., description="Toplam kayıtlı hayvan sayısı")
    healthyCount: int = Field(..., description="Sağlıklı hayvan sayısı")
    treatmentCount: int = Field(..., description="Tedavi gören hayvan sayısı")
    vaccinatedCount: int = Field(..., description="Aşılanan hayvan sayısı")
    csvContent: Optional[str] = Field(None, description="CSV / veri tablosu içeriği")
    summaryText: str = Field(..., description="Rapor metin özeti")


class FollowAnimalRequest(BaseModel):
    """Hayvan takip isteği modeli."""

    species: Optional[str] = Field(None, description="Tür bilgisi ('cattle', 'dog', 'cat')")
    animalName: Optional[str] = Field(None, description="Takip etiket adı")


class FollowActionResponse(BaseModel):
    """Hayvan takip / takipten çıkma yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    animalId: str = Field(..., description="Hayvan kimliği")
    isFollowing: bool = Field(..., description="Güncel takip durumu")
    message: str = Field(..., description="Durum mesajı")


class FollowedAnimalItem(BaseModel):
    """Takip edilen hayvan özet modeli."""

    followId: str = Field(..., description="Takip kayıt kimliği")
    animalId: str = Field(..., description="Hayvan kimliği")
    species: str = Field("cattle", description="Tür")
    animalName: str = Field("", description="Hayvan adı")
    healthStatus: str = Field("healthy", description="Güncel sağlık/durum")
    vaccinationStatus: str = Field("", description="Aşı durumu")
    notes: str = Field("", description="Güncel notlar")
    province: str = Field("", description="İl")
    district: str = Field("", description="İlçe")
    hasRecentChange: bool = Field(False, description="Son takipten sonra değişiklik olup olmadığı")
    followedAt: str = Field("", description="Takip başlangıç tarihi")


class FollowedAnimalsResponse(BaseModel):
    """Kullanıcının takip ettiği hayvanlar liste yanıtı."""

    success: bool = Field(True, description="İşlem başarı durumu")
    animals: List[FollowedAnimalItem] = Field(default_factory=list, description="Takip edilen hayvanlar")
    totalCount: int = Field(0, description="Toplam takip edilen hayvan sayısı")


class BulkFollowAnimalItem(BaseModel):
    """Toplu takip isteğindeki tekil hayvan öğesi."""

    animalId: str = Field(..., description="Hayvan kimliği")
    species: Optional[str] = Field(None, description="Tür bilgisi ('cattle', 'dog', 'cat')")
    animalName: Optional[str] = Field(None, description="Hayvan etiket adı")


class BulkFollowAnimalsRequest(BaseModel):
    """Birden fazla hayvanı tek istekte takip etme veya bırakma isteği."""

    items: List[BulkFollowAnimalItem] = Field(default_factory=list, description="Hedef hayvan listesi (azami 100)")
    action: str = Field("follow", description="İşlem türü ('follow' veya 'unfollow')")


class BulkFollowAnimalsResponse(BaseModel):
    """Toplu takip işlemi yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    action: str = Field("follow", description="Uygulanan işlem türü")
    processedCount: int = Field(0, description="İşlenen benzersiz hayvan sayısı")
    animalIds: List[str] = Field(default_factory=list, description="İşlenen hayvan kimlikleri")
    message: str = Field("", description="Durum mesajı")


class UserNotificationItem(BaseModel):
    """Profil bildirim öğesi modeli."""

    notificationId: str = Field(..., description="Bildirim kimliği")
    userId: str = Field(..., description="Kullanıcı kimliği")
    category: str = Field(..., description="Bildirim kategorisi ('animal_update', 'report_reply', 'system')")
    title: str = Field(..., description="Bildirim başlığı")
    message: str = Field(..., description="Bildirim açıklaması")
    relatedAnimalId: Optional[str] = Field(None, description="İlgili hayvan kimliği")
    relatedPointId: Optional[str] = Field(None, description="İlgili harita bildirim kimliği")
    isRead: bool = Field(False, description="Okundu durumu")
    createdAt: str = Field("", description="Oluşturulma zamanı")


class UserNotificationsResponse(BaseModel):
    """Kullanıcı profil bildirimleri yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    notifications: List[UserNotificationItem] = Field(default_factory=list, description="Bildirimler")
    unreadCount: int = Field(0, description="Okunmamış bildirim sayısı")


class AddMapPointReplyRequest(BaseModel):
    """Harita bildirimine kurumsal cevap ekleme modeli."""

    replyMessage: str = Field(..., min_length=2, description="Kurumsal yanıt metni")
    statusUpdate: str = Field("", description="İsteğe bağlı durum güncellemesi ('inceleniyor', 'ekip_yonlendirildi', 'cozuldu')")


class MapPointReplyItem(BaseModel):
    """Harita bildirimine yazılmış kurumsal cevap modeli."""

    replyId: str = Field(..., description="Yanıt kimliği")
    pointId: str = Field(..., description="Harita bildirimi kimliği")
    responderUserId: str = Field(..., description="Yanıtı yazan kullanıcı kimliği")
    responderFacilityId: Optional[str] = Field(None, description="Kurum tesis kimliği")
    responderName: str = Field(..., description="Yanıtlayan kurum / yetkili adı")
    responderRole: str = Field(..., description="Yanıtlayan rolü")
    replyMessage: str = Field(..., description="Kurumsal cevap metni")
    statusUpdate: str = Field("", description="Bildirim durum güncellemesi")
    createdAt: str = Field("", description="Yanıt zamanı")


class MapPointRepliesResponse(BaseModel):
    """Tek bir harita bildiriminin kurumsal yanıtları."""

    success: bool = Field(True, description="İşlem başarı durumu")
    replies: List[MapPointReplyItem] = Field(default_factory=list, description="Kurumsal cevaplar")


class MyMapPointWithRepliesItem(BaseModel):
    """Kullanıcının geçmişte yaptığı harita bildirimi ve kurumsal yanıtları."""

    point: MapFocusPoint = Field(..., description="Harita bildirimi")
    replies: List[MapPointReplyItem] = Field(default_factory=list, description="Kurumsal cevaplar")


class MyMapPointsResponse(BaseModel):
    """Kullanıcının haritada oluşturduğu bildirimler ve cevapları."""

    success: bool = Field(True, description="İşlem başarı durumu")
    items: List[MyMapPointWithRepliesItem] = Field(default_factory=list, description="Bildirim ve yanıt listesi")
    totalCount: int = Field(0, description="Toplam bildirim sayısı")


class NearbyAnimalDetailItem(BaseModel):
    """Bölgedeki (5 km içi) kayıtlı hayvan detayı."""

    animalId: str = Field(..., description="Hayvan kimliği")
    species: str = Field("cattle", description="Tür")
    name: str = Field("", description="Hayvan adı")
    breed: str = Field("", description="Irk")
    healthStatus: str = Field("healthy", description="Sağlık durumu")
    vaccinationStatus: str = Field("", description="Aşı durumu")
    notes: str = Field("", description="Notlar")
    province: str = Field("", description="İl")
    district: str = Field("", description="İlçe")
    latitude: Optional[float] = Field(None, description="Enlem")
    longitude: Optional[float] = Field(None, description="Boylam")
    distanceKm: float = Field(0.0, description="Kullanıcıya uzaklık (km)")
    shotCount: int = Field(1, description="Biyometrik şablon sayısı")
    isFollowed: bool = Field(False, description="Kullanıcı tarafından takip edilip edilmediği")
    photoUrls: List[str] = Field(default_factory=list, description="Hayvanın kayıtlı 3 pasaport fotoğraf URL listesi")
    contactName: str = Field("", description="Sahip veya sorumlu kişi/kurum adı")
    contactPhone: str = Field("", description="Sahip veya kurum iletişim telefonu")
    contactEmail: str = Field("", description="Sahip veya kurum e-posta adresi")
    coatColor: str = Field("", description="Tüy/kıl rengi")
    age: str = Field("", description="Yaş bilgisi")
    gender: str = Field("", description="Cinsiyet bilgisi")
    ownerUserId: Optional[str] = Field(None, description="Kayıt sahibi kullanıcı kimliği (sayısal)")
    barnName: str = Field("", description="Kurum/barınak/işletme adı")
    neuteredStatus: str = Field("", description="Kısırlaştırma durumu")
    ownershipType: str = Field("", description="Sahiplik türü")
    microchipOrTag: str = Field("", description="Mikroçip veya küpe numarası")


class NearbyAnimalsResponse(BaseModel):
    """Bölgedeki kayıtlı hayvanlar yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    animals: List[NearbyAnimalDetailItem] = Field(default_factory=list, description="Yakındaki kayıtlı hayvanlar")
    totalCount: int = Field(0, description="Toplam yakın hayvan sayısı")
    radiusKm: float = Field(5.0, description="Kullanılan yarıçap (km)")


class AnimalPublicProfileResponse(BaseModel):
    """Sahibi olmayan kullanıcılar ve misafir taramalar için genişletilmiş salt okunur hayvan kartı."""

    success: bool = Field(True, description="İşlem başarı durumu")
    animalId: str = Field(..., description="Hayvan kimliği")
    species: str = Field("cattle", description="Tür ('cattle', 'dog', 'cat')")
    name: str = Field("", description="Hayvan adı")
    breed: str = Field("", description="Irk bilgisi")
    age: str = Field("", description="Yaş bilgisi")
    gender: str = Field("", description="Cinsiyet bilgisi")
    coatColor: str = Field("", description="Tüy/kıl rengi")
    neuteredStatus: str = Field("", description="Kısırlaştırma durumu")
    ownershipType: str = Field("", description="Sahiplik durumu")
    microchipOrTag: str = Field("", description="Mikroçip veya küpe no")
    healthStatus: str = Field("healthy", description="Güncel sağlık durumu")
    vaccinationStatus: str = Field("", description="Aşı durumu özeti")
    notes: str = Field("", description="Ek açıklama ve notlar")
    province: str = Field("", description="İl")
    district: str = Field("", description="İlçe")
    address: str = Field("", description="Kurum/sahip adresi (varsa)")
    latitude: Optional[float] = Field(None, description="Enlem")
    longitude: Optional[float] = Field(None, description="Boylam")
    photoUrls: List[str] = Field(default_factory=list, description="En fazla 3 kayıtlı hayvan fotoğraf URL'i")
    ownerUserId: Optional[str] = Field(None, description="Sahip kullanıcı sayısal kimliği")
    facilityId: Optional[str] = Field(None, description="Kayıtlı kurum/tesis kimliği")
    barnName: str = Field("", description="Kurum/barınak/çiftlik adı")
    contactName: str = Field("", description="Sahip veya sorumlu adı")
    contactPhone: str = Field("", description="Sahip veya kurum iletişim telefonu")
    contactEmail: str = Field("", description="Sahip veya kurum e-postası")
    shotCount: int = Field(0, description="Biyometrik kayıtlı kare sayısı")
    createdAt: str = Field("", description="İlk kayıt zamanı")
    updatedAt: str = Field("", description="Son güncelleme zamanı")


class AnimalPhotosUploadResponse(BaseModel):
    """Hayvan pasaport fotoğrafı yükleme/senkronizasyon yanıt modeli."""

    success: bool = Field(True, description="İşlem başarı durumu")
    animalId: str = Field(..., description="Hayvan kimliği")
    photoUrls: List[str] = Field(default_factory=list, description="Kaydedilen fotoğraf URL listesi")
    uploadedCount: int = Field(0, description="Yüklenen fotoğraf sayısı")








