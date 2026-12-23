package com.zooid.app.data.api

/**
 * API Ağ Sonucu Sarmalayıcısı.
 */
sealed interface NetworkResult<out T> {
    data class Success<out T>(val data: T) : NetworkResult<T>
    data class Error(val statusCode: Int, val errorMessage: String) : NetworkResult<Nothing>
    data class Failure(val exception: Throwable) : NetworkResult<Nothing>
}

/**
 * Saf Kotlin tabanlı (Android SDK ve JVM testlerinden bağımsız), özyinelemeli JSON ayrıştırıcı.
 */
class SimpleJsonParser private constructor(
    private val parsedMap: Map<String, Any?>
) {

    constructor(rawText: String) : this(JsonCodec.ParseObject(rawText))

    fun GetStringOrNull(key: String): String? {
        val rawValue = parsedMap[key] ?: return null
        return when (rawValue) {
            is String -> rawValue
            is Map<*, *>, is List<*> -> JsonCodec.SerializeValue(rawValue)
            else -> rawValue.toString()
        }
    }

    fun GetString(key: String, defaultValue: String = ""): String {
        return GetStringOrNull(key) ?: defaultValue
    }

    fun GetDouble(key: String, defaultValue: Double = 0.0): Double {
        return GetDoubleOrNull(key) ?: defaultValue
    }

    fun GetDoubleOrNull(key: String): Double? {
        val rawValue = parsedMap[key] ?: return null
        return when (rawValue) {
            is Number -> rawValue.toDouble()
            is String -> rawValue.trim().toDoubleOrNull()
            else -> null
        }
    }

    fun GetInt(key: String, defaultValue: Int = 0): Int {
        val rawValue = parsedMap[key] ?: return defaultValue
        return when (rawValue) {
            is Number -> rawValue.toInt()
            is String -> rawValue.trim().toIntOrNull() ?: defaultValue
            else -> defaultValue
        }
    }

    fun GetBoolean(key: String, defaultValue: Boolean = false): Boolean {
        val rawValue = parsedMap[key] ?: return defaultValue
        return when (rawValue) {
            is Boolean -> rawValue
            is String -> rawValue.trim().lowercase().toBooleanStrictOrNull() ?: defaultValue
            else -> defaultValue
        }
    }

    fun GetStringList(key: String): List<String> {
        val rawList = parsedMap[key] as? List<*> ?: return emptyList()
        return rawList.mapNotNull { itemValue -> itemValue?.toString() }
    }

    @Suppress("UNCHECKED_CAST")
    fun GetChildParser(key: String): SimpleJsonParser? {
        val childMap = parsedMap[key] as? Map<String, Any?> ?: return null
        return SimpleJsonParser(childMap)
    }

    @Suppress("UNCHECKED_CAST")
    fun GetChildParserList(key: String): List<SimpleJsonParser> {
        val rawList = parsedMap[key] as? List<*> ?: return emptyList()
        return rawList.mapNotNull { itemValue ->
            (itemValue as? Map<String, Any?>)?.let { childMap -> SimpleJsonParser(childMap) }
        }
    }

    fun GetJsonObject(key: String): String? {
        val childMap = parsedMap[key] as? Map<*, *> ?: return null
        return JsonCodec.SerializeValue(childMap)
    }

    fun GetJsonArrayObjects(key: String): List<String> {
        val rawList = parsedMap[key] as? List<*> ?: return emptyList()
        return rawList.filterIsInstance<Map<*, *>>().map { childMap ->
            JsonCodec.SerializeValue(childMap)
        }
    }
}

/**
 * 1:N Biyometrik Tanıma Yanıtı (FR-08, FR-15).
 */
data class ApiIdentifyResponse(
    val match: String?,
    val score: Double,
    val isKnown: Boolean,
    val species: String,
    val threshold: Double
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiIdentifyResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiIdentifyResponse(
                match = parser.GetStringOrNull("match"),
                score = parser.GetDouble("score", 0.0),
                isKnown = parser.GetBoolean("known", false),
                species = parser.GetString("species", ""),
                threshold = parser.GetDouble("threshold", 0.0)
            )
        }
    }
}

/**
 * 1:1 Biyometrik Doğrulama Yanıtı (FR-07, FR-15).
 */
data class ApiVerifyResponse(
    val isSame: Boolean,
    val score: Double,
    val animalId: String,
    val species: String,
    val threshold: Double
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiVerifyResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiVerifyResponse(
                isSame = parser.GetBoolean("same", false),
                score = parser.GetDouble("score", 0.0),
                animalId = parser.GetString("animalId", ""),
                species = parser.GetString("species", ""),
                threshold = parser.GetDouble("threshold", 0.0)
            )
        }
    }
}

/**
 * Çoklu Kareyle Biyometrik Kayıt Yanıtı (FR-04, FR-15).
 */
data class ApiRegisterResponse(
    val registeredCount: Int,
    val animalId: String,
    val species: String,
    val status: String,
    val rejectionReasons: List<String>,
    val statusMessage: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiRegisterResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiRegisterResponse(
                registeredCount = parser.GetInt("registered", 0),
                animalId = parser.GetString("animalId", ""),
                species = parser.GetString("species", ""),
                status = parser.GetString("status", ""),
                rejectionReasons = parser.GetStringList("rejectionReasons"),
                statusMessage = parser.GetString("statusMessage", "")
            )
        }
    }
}

/**
 * Görüntü Kalite Kontrol Yanıtı (FR-01, FR-15).
 */
data class ApiQualityResponse(
    val isOk: Boolean,
    val reasons: List<String>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiQualityResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiQualityResponse(
                isOk = parser.GetBoolean("ok", false),
                reasons = parser.GetStringList("reasons")
            )
        }
    }
}

/**
 * Kullanıcı Kimlik Doğrulama / Oturum Yanıt Modeli.
 */
data class ApiAuthResponse(
    val success: Boolean,
    val accessToken: String?,
    val userId: String?,
    val email: String?,
    val fullName: String? = null,
    val role: String?,
    val barnName: String?,
    val statusMessage: String,
    val requiresAdminApproval: Boolean = false
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiAuthResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiAuthResponse(
                success = parser.GetBoolean("success", true),
                accessToken = parser.GetStringOrNull("accessToken"),
                userId = parser.GetStringOrNull("userId"),
                email = parser.GetStringOrNull("email"),
                fullName = parser.GetStringOrNull("fullName"),
                role = parser.GetStringOrNull("role") ?: "user",
                barnName = parser.GetStringOrNull("barnName") ?: "",
                statusMessage = parser.GetString("statusMessage", "İşlem tamamlandı."),
                requiresAdminApproval = parser.GetBoolean("requiresAdminApproval", false)
            )
        }
    }
}

/**
 * Kademeli Arama Adım Detayı (Mahalle -> İlçe -> İl -> Ülke).
 */
data class ApiSearchStepDetail(
    val level: String,
    val levelLabel: String,
    val checkedScope: String,
    val isMatched: Boolean,
    val candidatesChecked: Int,
    val bestScore: Double
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiSearchStepDetail {
            return ApiSearchStepDetail(
                level = parser.GetString("level", ""),
                levelLabel = parser.GetString("levelLabel", ""),
                checkedScope = parser.GetString("checkedScope", ""),
                isMatched = parser.GetBoolean("matched", false),
                candidatesChecked = parser.GetInt("candidatesChecked", 0),
                bestScore = parser.GetDouble("bestScore", 0.0)
            )
        }
    }
}

/**
 * Hiyerarşik Sokak Hayvanı Arama Yanıtı.
 */
data class ApiHierarchicalSearchResponse(
    val isMatched: Boolean,
    val matchedLevel: String?,
    val matchedLevelLabel: String?,
    val matchScore: Double,
    val animalId: String?,
    val animalName: String?,
    val species: String,
    val breed: String,
    val province: String,
    val district: String,
    val neighborhood: String,
    val isNeutered: Boolean,
    val vaccinationDate: String,
    val territoryRadiusMeters: Double,
    val municipalityTag: String,
    val notes: String,
    val steps: List<ApiSearchStepDetail>,
    val promptMunicipalReport: Boolean
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiHierarchicalSearchResponse {
            val parser = SimpleJsonParser(jsonString)
            val isMatched = parser.GetBoolean("matched", false)
            val matchedLevel = parser.GetStringOrNull("matchedLevel")
            val matchedLevelLabel = parser.GetStringOrNull("matchedLevelLabel")
            val matchScore = parser.GetDouble("matchScore", 0.0)
            val promptMunicipalReport = parser.GetBoolean("promptMunicipalReport", !isMatched)

            val recordParser = parser.GetChildParser("animalRecord")
            val recordAnimalId = recordParser?.GetStringOrNull("animalId") ?: parser.GetStringOrNull("animalId")
            val recordName = recordParser?.GetStringOrNull("name") ?: parser.GetStringOrNull("name")
            val recordSpecies = recordParser?.GetString("species", "dog") ?: parser.GetString("species", "dog")
            val recordBreed = recordParser?.GetString("breed", "") ?: parser.GetString("breed", "")
            val recordProvince = recordParser?.GetString("province", "") ?: parser.GetString("province", "")
            val recordDistrict = recordParser?.GetString("district", "") ?: parser.GetString("district", "")
            val recordNeighborhood = recordParser?.GetString("neighborhood", "") ?: parser.GetString("neighborhood", "")
            val recordNeutered = recordParser?.GetBoolean("isNeutered", false) ?: parser.GetBoolean("isNeutered", false)
            val recordVaccine = recordParser?.GetString("vaccinationDate", "") ?: parser.GetString("vaccinationDate", "")
            val recordRadius = recordParser?.GetDouble("territoryRadiusMeters", 0.0) ?: parser.GetDouble("territoryRadiusMeters", 0.0)
            val recordTag = recordParser?.GetString("municipalityTag", "") ?: parser.GetString("municipalityTag", "")
            val recordNotes = recordParser?.GetString("notes", "") ?: parser.GetString("notes", "")

            val parsedSteps = parser.GetChildParserList("steps").map { stepParser ->
                ApiSearchStepDetail.FromParser(stepParser)
            }

            return ApiHierarchicalSearchResponse(
                isMatched = isMatched,
                matchedLevel = matchedLevel,
                matchedLevelLabel = matchedLevelLabel,
                matchScore = matchScore,
                animalId = if (isMatched) recordAnimalId else null,
                animalName = if (isMatched) recordName else null,
                species = recordSpecies,
                breed = recordBreed,
                province = recordProvince,
                district = recordDistrict,
                neighborhood = recordNeighborhood,
                isNeutered = recordNeutered,
                vaccinationDate = recordVaccine,
                territoryRadiusMeters = recordRadius,
                municipalityTag = recordTag,
                notes = recordNotes,
                steps = parsedSteps,
                promptMunicipalReport = promptMunicipalReport
            )
        }
    }
}

/**
 * Belediye Resmi Sokak Hayvanı Kayıt / İhbar İstek Modeli.
 */
data class ApiMunicipalReportRequest(
    val species: String,
    val province: String,
    val district: String,
    val neighborhood: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val healthStatus: String = "healthy",
    val notes: String = "",
    val reporterName: String = "",
    val reporterPhone: String = "",
    val localImagePath: String? = null,
    val targetFacilityIds: List<String> = emptyList()
) {
    fun ToJson(): String {
        return JsonCodec.BuildObject(
            "species" to species,
            "province" to province,
            "district" to district,
            "neighborhood" to neighborhood,
            "latitude" to latitude,
            "longitude" to longitude,
            "healthStatus" to healthStatus,
            "notes" to notes,
            "reporterName" to reporterName,
            "reporterPhone" to reporterPhone,
            "targetFacilityIds" to targetFacilityIds
        )
    }
}

/**
 * Belediye Kayıt / İhbar Yanıtı.
 */
data class ApiMunicipalReportResponse(
    val success: Boolean,
    val reportId: String,
    val trackingNumber: String,
    val species: String,
    val targetLocation: String,
    val submittedAt: String,
    val statusMessage: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiMunicipalReportResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiMunicipalReportResponse(
                success = parser.GetBoolean("success", true),
                reportId = parser.GetString("reportId", ""),
                trackingNumber = parser.GetString("trackingNumber", ""),
                species = parser.GetString("species", "dog"),
                targetLocation = parser.GetString("targetLocation", ""),
                submittedAt = parser.GetString("submittedAt", ""),
                statusMessage = parser.GetString("statusMessage", "Belediyeye iletildi.")
            )
        }
    }
}

/**
 * Admin Paneli Dashboard İstatistikleri (GET /admin/stats).
 */
data class ApiAdminStatsResponse(
    val managerApplicationsTotal: Int,
    val managerApplicationsPending: Int,
    val managerApplicationsApproved: Int,
    val managerApplicationsRejected: Int,
    val citizenReportsTotal: Int,
    val citizenReportsPending: Int,
    val citizenReportsDispatched: Int,
    val citizenReportsResolved: Int,
    val locationChangeRequestsTotal: Int = 0,
    val locationChangeRequestsPending: Int = 0,
    val locationChangeRequestsApproved: Int = 0,
    val locationChangeRequestsRejected: Int = 0,
    val rbacStatus: String,
    val auditLogsActive: Boolean,
    val xssSanitization: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiAdminStatsResponse {
            val rootParser = SimpleJsonParser(jsonString)
            val mgrParser = rootParser.GetChildParser("managerApplications") ?: SimpleJsonParser("")
            val reportsParser = rootParser.GetChildParser("citizenReports") ?: SimpleJsonParser("")
            val locReqParser = rootParser.GetChildParser("locationChangeRequests") ?: SimpleJsonParser("")
            val secParser = rootParser.GetChildParser("security") ?: SimpleJsonParser("")

            return ApiAdminStatsResponse(
                managerApplicationsTotal = mgrParser.GetInt("total", 0),
                managerApplicationsPending = mgrParser.GetInt("pending", 0),
                managerApplicationsApproved = mgrParser.GetInt("approved", 0),
                managerApplicationsRejected = mgrParser.GetInt("rejected", 0),
                citizenReportsTotal = reportsParser.GetInt("total", 0),
                citizenReportsPending = reportsParser.GetInt("pending", 0),
                citizenReportsDispatched = reportsParser.GetInt("dispatched", 0),
                citizenReportsResolved = reportsParser.GetInt("resolved", 0),
                locationChangeRequestsTotal = locReqParser.GetInt("total", 0),
                locationChangeRequestsPending = locReqParser.GetInt("pending", 0),
                locationChangeRequestsApproved = locReqParser.GetInt("approved", 0),
                locationChangeRequestsRejected = locReqParser.GetInt("rejected", 0),
                rbacStatus = secParser.GetString("rbacStatus", "enforced"),
                auditLogsActive = secParser.GetBoolean("auditLogsActive", true),
                xssSanitization = secParser.GetString("xssSanitization", "enabled")
            )
        }
    }
}

/**
 * Kurum Konum ve Adres Değişiklik Talebi Modeli (Root Onayı).
 */
data class ApiFacilityLocationChangeRequest(
    val requestId: String,
    val facilityId: String,
    val requesterUserId: String,
    val requesterEmail: String = "",
    val facilityName: String,
    val currentProvince: String = "",
    val currentDistrict: String = "",
    val currentAddress: String = "",
    val currentLatitude: Double? = null,
    val currentLongitude: Double? = null,
    val requestedProvince: String,
    val requestedDistrict: String,
    val requestedAddress: String,
    val requestedLatitude: Double,
    val requestedLongitude: Double,
    val changeReason: String = "",
    val status: String = "pending_admin_approval",
    val adminResponseNote: String = "",
    val submittedAt: String = "",
    val reviewedAt: String? = null,
    val reviewedBy: String? = null
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiFacilityLocationChangeRequest {
            return ApiFacilityLocationChangeRequest(
                requestId = parser.GetString("requestId", ""),
                facilityId = parser.GetString("facilityId", ""),
                requesterUserId = parser.GetString("requesterUserId", ""),
                requesterEmail = parser.GetString("requesterEmail", ""),
                facilityName = parser.GetString("facilityName", ""),
                currentProvince = parser.GetString("currentProvince", ""),
                currentDistrict = parser.GetString("currentDistrict", ""),
                currentAddress = parser.GetString("currentAddress", ""),
                currentLatitude = parser.GetDoubleOrNull("currentLatitude"),
                currentLongitude = parser.GetDoubleOrNull("currentLongitude"),
                requestedProvince = parser.GetString("requestedProvince", ""),
                requestedDistrict = parser.GetString("requestedDistrict", ""),
                requestedAddress = parser.GetString("requestedAddress", ""),
                requestedLatitude = parser.GetDouble("requestedLatitude", 0.0),
                requestedLongitude = parser.GetDouble("requestedLongitude", 0.0),
                changeReason = parser.GetString("changeReason", ""),
                status = parser.GetString("status", "pending_admin_approval"),
                adminResponseNote = parser.GetString("adminResponseNote", ""),
                submittedAt = parser.GetString("submittedAt", ""),
                reviewedAt = parser.GetStringOrNull("reviewedAt"),
                reviewedBy = parser.GetStringOrNull("reviewedBy")
            )
        }
    }
}

data class ApiFacilityLocationChangeRequestsResponse(
    val success: Boolean,
    val total: Int,
    val requests: List<ApiFacilityLocationChangeRequest>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiFacilityLocationChangeRequestsResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiFacilityLocationChangeRequestsResponse(
                success = parser.GetBoolean("success", true),
                total = parser.GetInt("total", 0),
                requests = parser.GetChildParserList("requests").map(ApiFacilityLocationChangeRequest::FromParser)
            )
        }
    }
}

data class ApiFacilityLocationChangeSubmitResponse(
    val success: Boolean,
    val request: ApiFacilityLocationChangeRequest?,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiFacilityLocationChangeSubmitResponse {
            val parser = SimpleJsonParser(jsonString)
            val requestParser = parser.GetChildParser("request")
            return ApiFacilityLocationChangeSubmitResponse(
                success = parser.GetBoolean("success", true),
                request = requestParser?.let(ApiFacilityLocationChangeRequest::FromParser),
                message = parser.GetString("message", "")
            )
        }
    }
}

data class ApiFacilityLocationChangeReviewResponse(
    val success: Boolean,
    val requestId: String,
    val facilityId: String,
    val status: String,
    val adminResponseNote: String,
    val reviewedAt: String,
    val statusMessage: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiFacilityLocationChangeReviewResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiFacilityLocationChangeReviewResponse(
                success = parser.GetBoolean("success", true),
                requestId = parser.GetString("requestId", ""),
                facilityId = parser.GetString("facilityId", ""),
                status = parser.GetString("status", ""),
                adminResponseNote = parser.GetString("adminResponseNote", ""),
                reviewedAt = parser.GetString("reviewedAt", ""),
                statusMessage = parser.GetString("statusMessage", "")
            )
        }
    }
}

/**
 * Yönetici Başvuru Kaydı (Admin).
 */
data class ApiManagerApplicationItem(
    val applicantId: String,
    val userId: String,
    val email: String,
    val fullName: String,
    val managerType: String,
    val managerTypeLabel: String,
    val facilityName: String,
    val taxOrLicenseNumber: String,
    val applicationNotes: String,
    val status: String,
    val adminResponseNote: String,
    val submittedAt: String,
    val reviewedAt: String?,
    val reviewedBy: String?
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiManagerApplicationItem {
            return ApiManagerApplicationItem(
                applicantId = parser.GetString("applicantId", ""),
                userId = parser.GetString("userId", ""),
                email = parser.GetString("email", ""),
                fullName = parser.GetString("fullName", ""),
                managerType = parser.GetString("managerType", "barn_owner"),
                managerTypeLabel = parser.GetString("managerTypeLabel", "Ahır / Çiftlik Sahibi"),
                facilityName = parser.GetString("facilityName", ""),
                taxOrLicenseNumber = parser.GetString("taxOrLicenseNumber", ""),
                applicationNotes = parser.GetString("applicationNotes", ""),
                status = parser.GetString("status", "pending_admin_approval"),
                adminResponseNote = parser.GetString("adminResponseNote", ""),
                submittedAt = parser.GetString("submittedAt", ""),
                reviewedAt = parser.GetStringOrNull("reviewedAt"),
                reviewedBy = parser.GetStringOrNull("reviewedBy")
            )
        }

        fun FromJsonString(jsonString: String): ApiManagerApplicationItem {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Yönetici Başvuruları Listesi Yanıtı.
 */
data class ApiManagerApplicationsListResponse(
    val success: Boolean,
    val total: Int,
    val applications: List<ApiManagerApplicationItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiManagerApplicationsListResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val total = parser.GetInt("total", 0)
            val items = parser.GetChildParserList("applications").map { itemParser ->
                ApiManagerApplicationItem.FromParser(itemParser)
            }
            return ApiManagerApplicationsListResponse(
                success = success,
                total = total,
                applications = items
            )
        }
    }
}

/**
 * Yönetici Başvurusu İnceleme İsteği.
 */
data class ApiManagerReviewRequest(
    val action: String,
    val adminResponseNote: String,
    val adminId: String = "admin_master"
) {
    fun ToJson(): String {
        return JsonCodec.BuildObject(
            "action" to action,
            "adminResponseNote" to adminResponseNote,
            "adminId" to adminId
        )
    }
}

/**
 * Yönetici Başvurusu İnceleme Yanıtı.
 */
data class ApiManagerReviewResponse(
    val success: Boolean,
    val applicantId: String,
    val status: String,
    val assignedRole: String,
    val adminResponseNote: String,
    val reviewedAt: String,
    val statusMessage: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiManagerReviewResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiManagerReviewResponse(
                success = parser.GetBoolean("success", true),
                applicantId = parser.GetString("applicantId", ""),
                status = parser.GetString("status", ""),
                assignedRole = parser.GetString("assignedRole", "farm_manager"),
                adminResponseNote = parser.GetString("adminResponseNote", ""),
                reviewedAt = parser.GetString("reviewedAt", ""),
                statusMessage = parser.GetString("statusMessage", "")
            )
        }
    }
}

/**
 * Vatandaş İhbarına Yapılan Admin Geri Bildirimi.
 */
data class ApiAdminReplyItem(
    val replyId: String,
    val adminId: String,
    val message: String,
    val dispatchedUnit: String,
    val timestamp: String
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiAdminReplyItem {
            return ApiAdminReplyItem(
                replyId = parser.GetString("replyId", ""),
                adminId = parser.GetString("adminId", ""),
                message = parser.GetString("message", ""),
                dispatchedUnit = parser.GetString("dispatchedUnit", ""),
                timestamp = parser.GetString("timestamp", "")
            )
        }

        fun FromJsonString(jsonString: String): ApiAdminReplyItem {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Vatandaş Şikayet ve İhbar Detayı (Admin Görünümü).
 */
data class ApiAdminCitizenReportItem(
    val reportId: String,
    val trackingNumber: String,
    val species: String,
    val province: String,
    val district: String,
    val neighborhood: String,
    val latitude: Double,
    val longitude: Double,
    val healthStatus: String,
    val notes: String,
    val reporterName: String,
    val reporterPhone: String,
    val status: String,
    val submittedAt: String,
    val adminReplies: List<ApiAdminReplyItem>
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiAdminCitizenReportItem {
            val replies = parser.GetChildParserList("adminReplies").map { replyParser ->
                ApiAdminReplyItem.FromParser(replyParser)
            }

            return ApiAdminCitizenReportItem(
                reportId = parser.GetString("reportId", ""),
                trackingNumber = parser.GetString("trackingNumber", ""),
                species = parser.GetString("species", "dog"),
                province = parser.GetString("province", ""),
                district = parser.GetString("district", ""),
                neighborhood = parser.GetString("neighborhood", ""),
                latitude = parser.GetDouble("latitude", 0.0),
                longitude = parser.GetDouble("longitude", 0.0),
                healthStatus = parser.GetString("healthStatus", "healthy"),
                notes = parser.GetString("notes", ""),
                reporterName = parser.GetString("reporterName", "Anonim"),
                reporterPhone = parser.GetString("reporterPhone", ""),
                status = parser.GetString("status", "pending_inspection"),
                submittedAt = parser.GetString("submittedAt", ""),
                adminReplies = replies
            )
        }

        fun FromJsonString(jsonString: String): ApiAdminCitizenReportItem {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Vatandaş Şikayet ve İhbarları Listesi Yanıtı.
 */
data class ApiAdminCitizenReportsListResponse(
    val success: Boolean,
    val total: Int,
    val reports: List<ApiAdminCitizenReportItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiAdminCitizenReportsListResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val total = parser.GetInt("total", 0)
            val items = parser.GetChildParserList("reports").map { itemParser ->
                ApiAdminCitizenReportItem.FromParser(itemParser)
            }
            return ApiAdminCitizenReportsListResponse(
                success = success,
                total = total,
                reports = items
            )
        }
    }
}

/**
 * Vatandaş Şikayetine Geri Cevap Verme İsteği.
 */
data class ApiMunicipalReportReplyRequest(
    val newStatus: String,
    val adminReplyMessage: String,
    val dispatchedUnit: String,
    val adminId: String = "admin_master"
) {
    fun ToJson(): String {
        return JsonCodec.BuildObject(
            "newStatus" to newStatus,
            "adminReplyMessage" to adminReplyMessage,
            "dispatchedUnit" to dispatchedUnit,
            "adminId" to adminId
        )
    }
}

/**
 * Vatandaş Şikayetine Geri Cevap Verme Yanıtı.
 */
data class ApiMunicipalReportReplyResponse(
    val success: Boolean,
    val reportId: String,
    val trackingNumber: String,
    val updatedStatus: String,
    val adminReplyMessage: String,
    val dispatchedUnit: String,
    val repliedAt: String,
    val statusMessage: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiMunicipalReportReplyResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiMunicipalReportReplyResponse(
                success = parser.GetBoolean("success", true),
                reportId = parser.GetString("reportId", ""),
                trackingNumber = parser.GetString("trackingNumber", ""),
                updatedStatus = parser.GetString("updatedStatus", "resolved"),
                adminReplyMessage = parser.GetString("adminReplyMessage", ""),
                dispatchedUnit = parser.GetString("dispatchedUnit", ""),
                repliedAt = parser.GetString("repliedAt", ""),
                statusMessage = parser.GetString("statusMessage", "Geri bildirim iletildi.")
            )
        }
    }
}

/**
 * Güvenlik Denetim İzi Kaydı (Audit Log).
 */
data class ApiAuditLogItem(
    val id: Int,
    val actionType: String,
    val animalId: String,
    val species: String,
    val operatorId: String,
    val detailsJson: String,
    val timestamp: String
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiAuditLogItem {
            val detailsString = parser.GetJsonObject("details") ?: parser.GetString("details", "{}")
            return ApiAuditLogItem(
                id = parser.GetInt("logId", parser.GetInt("id", 0)),
                actionType = parser.GetString("actionType", ""),
                animalId = parser.GetString("animalId", ""),
                species = parser.GetString("species", ""),
                operatorId = parser.GetString("operatorId", ""),
                detailsJson = detailsString,
                timestamp = parser.GetString("timestamp", "")
            )
        }

        fun FromJsonString(jsonString: String): ApiAuditLogItem {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Denetim İzi Listesi Yanıtı.
 */
data class ApiAuditLogsResponse(
    val total: Int,
    val logs: List<ApiAuditLogItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiAuditLogsResponse {
            val parser = SimpleJsonParser(jsonString)
            val total = parser.GetInt("total", 0)
            val items = parser.GetChildParserList("logs").map { itemParser ->
                ApiAuditLogItem.FromParser(itemParser)
            }
            return ApiAuditLogsResponse(
                total = total,
                logs = items
            )
        }
    }
}

/**
 * Harita bildirimine bağlanan veya salt okunur paylaşılan kayıtlı hayvan özet modeli.
 */
data class ApiLinkedAnimalSnapshot(
    val animalId: String,
    val species: String = "dog",
    val name: String = "",
    val breed: String = "",
    val age: String = "",
    val gender: String = "",
    val coatColor: String = "",
    val healthStatus: String = "healthy",
    val vaccinationStatus: String = "",
    val notes: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val barnName: String = "",
    val province: String = "",
    val district: String = "",
    val ownerUserId: String? = null,
    val photoUrls: List<String> = emptyList()
) {
    fun ToMap(): Map<String, Any?> = mapOf(
        "animalId" to animalId,
        "species" to species,
        "name" to name,
        "breed" to breed,
        "age" to age,
        "gender" to gender,
        "coatColor" to coatColor,
        "healthStatus" to healthStatus,
        "vaccinationStatus" to vaccinationStatus,
        "notes" to notes,
        "contactName" to contactName,
        "contactPhone" to contactPhone,
        "contactEmail" to contactEmail,
        "barnName" to barnName,
        "province" to province,
        "district" to district,
        "ownerUserId" to ownerUserId,
        "photoUrls" to photoUrls
    )

    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiLinkedAnimalSnapshot {
            return ApiLinkedAnimalSnapshot(
                animalId = parser.GetString("animalId", ""),
                species = parser.GetString("species", "dog"),
                name = parser.GetString("name", ""),
                breed = parser.GetString("breed", ""),
                age = parser.GetString("age", ""),
                gender = parser.GetString("gender", ""),
                coatColor = parser.GetString("coatColor", ""),
                healthStatus = parser.GetString("healthStatus", "healthy"),
                vaccinationStatus = parser.GetString("vaccinationStatus", ""),
                notes = parser.GetString("notes", ""),
                contactName = parser.GetString("contactName", ""),
                contactPhone = parser.GetString("contactPhone", ""),
                contactEmail = parser.GetString("contactEmail", ""),
                barnName = parser.GetString("barnName", ""),
                province = parser.GetString("province", ""),
                district = parser.GetString("district", ""),
                ownerUserId = parser.GetStringOrNull("ownerUserId"),
                photoUrls = parser.GetStringList("photoUrls").take(3)
            )
        }
    }
}

/**
 * Sahibi olmayan kullanıcılar ve misafir taramalar için genişletilmiş salt okunur hayvan kartı yanıtı.
 */
data class ApiAnimalPublicProfile(
    val success: Boolean = true,
    val animalId: String,
    val species: String = "cattle",
    val name: String = "",
    val breed: String = "",
    val age: String = "",
    val gender: String = "",
    val coatColor: String = "",
    val neuteredStatus: String = "",
    val ownershipType: String = "",
    val microchipOrTag: String = "",
    val healthStatus: String = "healthy",
    val vaccinationStatus: String = "",
    val notes: String = "",
    val province: String = "",
    val district: String = "",
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val photoUrls: List<String> = emptyList(),
    val ownerUserId: String? = null,
    val facilityId: String? = null,
    val barnName: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val shotCount: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiAnimalPublicProfile {
            val parser = SimpleJsonParser(jsonString)
            return ApiAnimalPublicProfile(
                success = parser.GetBoolean("success", true),
                animalId = parser.GetString("animalId", ""),
                species = parser.GetString("species", "cattle"),
                name = parser.GetString("name", ""),
                breed = parser.GetString("breed", ""),
                age = parser.GetString("age", ""),
                gender = parser.GetString("gender", ""),
                coatColor = parser.GetString("coatColor", ""),
                neuteredStatus = parser.GetString("neuteredStatus", ""),
                ownershipType = parser.GetString("ownershipType", ""),
                microchipOrTag = parser.GetString("microchipOrTag", ""),
                healthStatus = parser.GetString("healthStatus", "healthy"),
                vaccinationStatus = parser.GetString("vaccinationStatus", ""),
                notes = parser.GetString("notes", ""),
                province = parser.GetString("province", ""),
                district = parser.GetString("district", ""),
                address = parser.GetString("address", ""),
                latitude = parser.GetDoubleOrNull("latitude"),
                longitude = parser.GetDoubleOrNull("longitude"),
                photoUrls = parser.GetStringList("photoUrls").take(3),
                ownerUserId = parser.GetStringOrNull("ownerUserId"),
                facilityId = parser.GetStringOrNull("facilityId"),
                barnName = parser.GetString("barnName", ""),
                contactName = parser.GetString("contactName", ""),
                contactPhone = parser.GetString("contactPhone", ""),
                contactEmail = parser.GetString("contactEmail", ""),
                shotCount = parser.GetInt("shotCount", 0),
                createdAt = parser.GetString("createdAt", ""),
                updatedAt = parser.GetString("updatedAt", "")
            )
        }
    }
}

/**
 * Hayvan pasaport fotoğrafı yükleme yanıtı.
 */
data class ApiAnimalPhotosUploadResponse(
    val success: Boolean = true,
    val animalId: String = "",
    val photoUrls: List<String> = emptyList(),
    val uploadedCount: Int = 0
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiAnimalPhotosUploadResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiAnimalPhotosUploadResponse(
                success = parser.GetBoolean("success", true),
                animalId = parser.GetString("animalId", ""),
                photoUrls = parser.GetStringList("photoUrls").take(3),
                uploadedCount = parser.GetInt("uploadedCount", 0)
            )
        }
    }
}

/**
 * Harita Odak Noktası Modeli (Besleme Noktası, Klinik, Çiftlik vb.).
 */
data class ApiMapFocusPoint(
    val id: String,
    val title: String,
    val pointType: String,
    val latitude: Double,
    val longitude: Double,
    val animalCount: Int,
    val species: String,
    val province: String,
    val district: String,
    val neighborhood: String,
    val status: String,
    val details: String,
    val distanceKm: Double? = null,
    val visibility: String = "public",
    val targetFacilityId: String? = null,
    val targetFacilityIds: List<String> = emptyList(),
    val targetInstitutionName: String? = null,
    val createdByUserId: String? = null,
    val createdAt: String? = null,
    val durationHours: Int? = null,
    val expiresAt: String? = null,
    val isExpired: Boolean = false,
    val tags: List<String> = emptyList(),
    val imageUrl: String? = null,
    val linkedAnimalId: String? = null,
    val linkedAnimalSnapshot: ApiLinkedAnimalSnapshot? = null
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiMapFocusPoint {
            val snapshotParser = parser.GetChildParser("linkedAnimalSnapshot")
            return ApiMapFocusPoint(
                id = parser.GetString("id", ""),
                title = parser.GetString("title", ""),
                pointType = parser.GetString("pointType", "feeding_point"),
                latitude = parser.GetDouble("latitude", 0.0),
                longitude = parser.GetDouble("longitude", 0.0),
                animalCount = parser.GetInt("animalCount", 0),
                species = parser.GetString("species", "dog"),
                province = parser.GetString("province", ""),
                district = parser.GetString("district", ""),
                neighborhood = parser.GetString("neighborhood", ""),
                status = parser.GetString("status", "active"),
                details = parser.GetString("details", ""),
                distanceKm = parser.GetDoubleOrNull("distanceKm"),
                visibility = parser.GetString("visibility", "public"),
                targetFacilityId = parser.GetStringOrNull("targetFacilityId"),
                targetFacilityIds = parser.GetStringList("targetFacilityIds"),
                targetInstitutionName = parser.GetStringOrNull("targetInstitutionName"),
                createdByUserId = parser.GetStringOrNull("createdByUserId"),
                createdAt = parser.GetStringOrNull("createdAt"),
                durationHours = parser.GetDoubleOrNull("durationHours")?.toInt(),
                expiresAt = parser.GetStringOrNull("expiresAt"),
                isExpired = parser.GetBoolean("isExpired", false),
                tags = parser.GetStringList("tags"),
                imageUrl = parser.GetStringOrNull("imageUrl"),
                linkedAnimalId = parser.GetStringOrNull("linkedAnimalId"),
                linkedAnimalSnapshot = snapshotParser?.let(ApiLinkedAnimalSnapshot::FromParser)
            )
        }

        fun FromJsonString(jsonString: String): ApiMapFocusPoint {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Özel bildiri gönderimi için belediye öncelikli önerilen kayıtlı kurum modeli.
 */
data class ApiNearbyInstitutionItem(
    val institutionId: String,
    val name: String,
    val institutionType: String,
    val priorityRank: Int,
    val priorityBadge: String,
    val province: String,
    val district: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double,
    val phone: String? = null,
    val address: String? = null
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiNearbyInstitutionItem {
            return ApiNearbyInstitutionItem(
                institutionId = parser.GetString("institutionId", ""),
                name = parser.GetString("name", ""),
                institutionType = parser.GetString("institutionType", "farm"),
                priorityRank = parser.GetInt("priorityRank", 3),
                priorityBadge = parser.GetString("priorityBadge", "Kurumsal"),
                province = parser.GetString("province", "Belirtilmedi"),
                district = parser.GetString("district", "Merkez"),
                latitude = parser.GetDouble("latitude", 0.0),
                longitude = parser.GetDouble("longitude", 0.0),
                distanceKm = parser.GetDouble("distanceKm", 0.0),
                phone = parser.GetStringOrNull("phone"),
                address = parser.GetStringOrNull("address")
            )
        }
    }
}

/**
 * En Yakın Kayıtlı Kurumlar API Yanıtı.
 */
data class ApiNearbyInstitutionsResponse(
    val success: Boolean,
    val totalCount: Int,
    val institutions: List<ApiNearbyInstitutionItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiNearbyInstitutionsResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val totalCount = parser.GetInt("totalCount", 0)
            val items = parser.GetChildParserList("institutions").map { itemParser ->
                ApiNearbyInstitutionItem.FromParser(itemParser)
            }
            return ApiNearbyInstitutionsResponse(
                success = success,
                totalCount = totalCount,
                institutions = items
            )
        }
    }
}

/**
 * Harita Odak Noktaları Listesi API Yanıtı.
 */
data class ApiMapFocusPointsResponse(
    val success: Boolean,
    val totalCount: Int,
    val points: List<ApiMapFocusPoint>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiMapFocusPointsResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val totalCount = parser.GetInt("totalCount", 0)
            val items = parser.GetChildParserList("points").map { itemParser ->
                ApiMapFocusPoint.FromParser(itemParser)
            }
            return ApiMapFocusPointsResponse(
                success = success,
                totalCount = totalCount,
                points = items
            )
        }
    }
}

/**
 * GPS Koordinatlarından Ters Coğrafi Çözümleme (Reverse Geocode) Yanıtı.
 */
data class ApiReverseGeocodeResponse(
    val success: Boolean,
    val province: String,
    val district: String,
    val neighborhood: String,
    val latitude: Double,
    val longitude: Double,
    val formattedAddress: String,
    val distanceKm: Double
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiReverseGeocodeResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiReverseGeocodeResponse(
                success = parser.GetBoolean("success", true),
                province = parser.GetString("province", ""),
                district = parser.GetString("district", ""),
                neighborhood = parser.GetString("neighborhood", ""),
                latitude = parser.GetDouble("latitude", 0.0),
                longitude = parser.GetDouble("longitude", 0.0),
                formattedAddress = parser.GetString("formattedAddress", ""),
                distanceKm = parser.GetDouble("distanceKm", 0.0)
            )
        }
    }
}

// =============================================================================
// DAVETİYE VE KULLANICI ARAMA MODELLERİ (INVITATION & USER SEARCH MODELS)
// =============================================================================

/**
 * Kayıtlı Kullanıcı Arama Sonuç Modeli.
 */
data class ApiUserSearchResult(
    val userId: String,
    val fullName: String,
    val email: String,
    val role: String,
    val accountType: String,
    val location: String,
    val avatarUrl: String?
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiUserSearchResult {
            return ApiUserSearchResult(
                userId = parser.GetString("userId", ""),
                fullName = parser.GetString("fullName", "Kullanıcı"),
                email = parser.GetString("email", ""),
                role = parser.GetString("role", "individual"),
                accountType = parser.GetString("accountType", "individual"),
                location = parser.GetString("location", ""),
                avatarUrl = parser.GetStringOrNull("avatarUrl")
            )
        }

        fun FromJsonString(jsonString: String): ApiUserSearchResult {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Kullanıcı Arama Yanıt Modeli.
 */
data class ApiUserSearchResponse(
    val success: Boolean,
    val totalCount: Int,
    val users: List<ApiUserSearchResult>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiUserSearchResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val totalCount = parser.GetInt("totalCount", 0)
            val items = parser.GetChildParserList("users").map { itemParser ->
                ApiUserSearchResult.FromParser(itemParser)
            }
            return ApiUserSearchResponse(
                success = success,
                totalCount = totalCount,
                users = items
            )
        }
    }
}

/**
 * Kurumsal Hesaptan Gönderilen Davetiye Modeli.
 */
data class ApiInvitationItem(
    val id: String,
    val senderId: String,
    val senderName: String,
    val senderType: String,
    val recipientUserId: String,
    val recipientName: String,
    val title: String,
    val message: String,
    val role: String,
    val status: String, // "pending" | "accepted" | "rejected" | "cancelled"
    val createdAt: String,
    val respondedAt: String?
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiInvitationItem {
            return ApiInvitationItem(
                id = parser.GetString("id", ""),
                senderId = parser.GetString("senderId", ""),
                senderName = parser.GetString("senderName", ""),
                senderType = parser.GetString("senderType", "municipality"),
                recipientUserId = parser.GetString("recipientUserId", ""),
                recipientName = parser.GetString("recipientName", ""),
                title = parser.GetString("title", "Saha Ekibi Daveti"),
                message = parser.GetString("message", ""),
                role = parser.GetString("role", "Saha Ekibi"),
                status = parser.GetString("status", "pending"),
                createdAt = parser.GetString("createdAt", ""),
                respondedAt = parser.GetStringOrNull("respondedAt")
            )
        }

        fun FromJsonString(jsonString: String): ApiInvitationItem {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Davetiye Gönderme Yanıt Modeli.
 */
data class ApiSendInvitationResponse(
    val success: Boolean,
    val invitation: ApiInvitationItem,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiSendInvitationResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val message = parser.GetString("message", "")
            val invitationParser = parser.GetChildParser("invitation") ?: parser
            val invitation = ApiInvitationItem.FromParser(invitationParser)
            return ApiSendInvitationResponse(
                success = success,
                invitation = invitation,
                message = message
            )
        }
    }
}

/**
 * Davetiyeler Listesi Yanıt Modeli (Gelen Kutusu / Giden Kutusu).
 */
data class ApiInvitationsListResponse(
    val success: Boolean,
    val totalCount: Int,
    val invitations: List<ApiInvitationItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiInvitationsListResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val totalCount = parser.GetInt("totalCount", 0)
            val items = parser.GetChildParserList("invitations").map { itemParser ->
                ApiInvitationItem.FromParser(itemParser)
            }
            return ApiInvitationsListResponse(
                success = success,
                totalCount = totalCount,
                invitations = items
            )
        }
    }
}

/**
 * Davetiye Yanıtlama (Kabul/Ret) Yanıt Modeli.
 */
data class ApiRespondInvitationResponse(
    val success: Boolean,
    val invitation: ApiInvitationItem,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiRespondInvitationResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val message = parser.GetString("message", "")
            val invitationParser = parser.GetChildParser("invitation") ?: parser
            val invitation = ApiInvitationItem.FromParser(invitationParser)
            return ApiRespondInvitationResponse(
                success = success,
                invitation = invitation,
                message = message
            )
        }
    }
}

/**
 * Kullanıcı Profil Yanıt Modeli.
 */
data class ApiUserProfileResponse(
    val success: Boolean,
    val userId: String,
    val fullName: String,
    val email: String,
    val phoneNumber: String?,
    val location: String,
    val bio: String?,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiUserProfileResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiUserProfileResponse(
                success = parser.GetBoolean("success", true),
                userId = parser.GetString("userId", ""),
                fullName = parser.GetString("fullName", ""),
                email = parser.GetString("email", ""),
                phoneNumber = parser.GetStringOrNull("phoneNumber"),
                location = parser.GetString("location", ""),
                bio = parser.GetStringOrNull("bio"),
                message = parser.GetString("message", "Profil başarıyla getirildi.")
            )
        }
    }
}

/**
 * Kurumsal Tesis ve Ahır Detay Yanıt Modeli.
 */
data class ApiFacilityInfoResponse(
    val success: Boolean,
    val facilityId: String,
    val facilityName: String,
    val facilityType: String,
    val province: String,
    val district: String,
    val taxOrLicenseNumber: String?,
    val description: String?,
    val phone: String?,
    val email: String?,
    val address: String?,
    val workingHours: String?,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isMapVisible: Boolean = true,
    val hasPendingLocationChange: Boolean = false,
    val pendingLocationRequest: ApiFacilityLocationChangeRequest? = null,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiFacilityInfoResponse {
            val parser = SimpleJsonParser(jsonString)
            val pendingParser = parser.GetChildParser("pendingLocationRequest")
            return ApiFacilityInfoResponse(
                success = parser.GetBoolean("success", true),
                facilityId = parser.GetString("facilityId", ""),
                facilityName = parser.GetString("facilityName", ""),
                facilityType = parser.GetString("facilityType", "farm"),
                province = parser.GetString("province", ""),
                district = parser.GetString("district", ""),
                taxOrLicenseNumber = parser.GetStringOrNull("taxOrLicenseNumber"),
                description = parser.GetStringOrNull("description"),
                phone = parser.GetStringOrNull("phone"),
                email = parser.GetStringOrNull("email"),
                address = parser.GetStringOrNull("address"),
                workingHours = parser.GetStringOrNull("workingHours"),
                latitude = parser.GetDoubleOrNull("latitude"),
                longitude = parser.GetDoubleOrNull("longitude"),
                isMapVisible = parser.GetBoolean("isMapVisible", true),
                hasPendingLocationChange = parser.GetBoolean("hasPendingLocationChange", false),
                pendingLocationRequest = pendingParser?.let(ApiFacilityLocationChangeRequest::FromParser),
                message = parser.GetString("message", "Kurum bilgileri başarıyla getirildi.")
            )
        }
    }
}

/**
 * Tesis Operasyon ve Sağlık Kontrolü Modeli.
 */
data class ApiFacilityOperationItem(
    val operationId: String,
    val title: String,
    val animalCount: Int,
    val status: String,
    val scheduledDate: String,
    val responsibleStaff: String
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiFacilityOperationItem {
            return ApiFacilityOperationItem(
                operationId = parser.GetString("operationId", ""),
                title = parser.GetString("title", "Operasyon"),
                animalCount = parser.GetInt("animalCount", 0),
                status = parser.GetString("status", "in_progress"),
                scheduledDate = parser.GetString("scheduledDate", ""),
                responsibleStaff = parser.GetString("responsibleStaff", "")
            )
        }

        fun FromJsonString(jsonString: String): ApiFacilityOperationItem {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Tesis Operasyonlar ve Sağlık Kontrolleri Listesi Yanıtı.
 */
data class ApiFacilityOperationsResponse(
    val success: Boolean,
    val activeOperations: List<ApiFacilityOperationItem>,
    val healthChecks: List<ApiFacilityOperationItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiFacilityOperationsResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val activeOps = parser.GetChildParserList("activeOperations").map { itemParser ->
                ApiFacilityOperationItem.FromParser(itemParser)
            }
            val checks = parser.GetChildParserList("healthChecks").map { itemParser ->
                ApiFacilityOperationItem.FromParser(itemParser)
            }
            return ApiFacilityOperationsResponse(
                success = success,
                activeOperations = activeOps,
                healthChecks = checks
            )
        }
    }
}

/**
 * Şifre Değiştirme Yanıt Modeli.
 */
data class ApiChangePasswordResponse(
    val success: Boolean,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiChangePasswordResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiChangePasswordResponse(
                success = parser.GetBoolean("success", true),
                message = parser.GetString("message", "Şifre başarıyla güncellendi.")
            )
        }
    }
}

/**
 * Bildirim Tercihleri Yanıt Modeli.
 */
data class ApiNotificationPreferencesResponse(
    val success: Boolean,
    val smsEnabled: Boolean,
    val emailEnabled: Boolean,
    val pushEnabled: Boolean,
    val strayAlertsEnabled: Boolean,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiNotificationPreferencesResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiNotificationPreferencesResponse(
                success = parser.GetBoolean("success", true),
                smsEnabled = parser.GetBoolean("smsEnabled", true),
                emailEnabled = parser.GetBoolean("emailEnabled", true),
                pushEnabled = parser.GetBoolean("pushEnabled", true),
                strayAlertsEnabled = parser.GetBoolean("strayAlertsEnabled", true),
                message = parser.GetString("message", "Bildirim tercihleri getirildi.")
            )
        }
    }
}

/**
 * Sıkça Sorulan Soru Modeli.
 */
data class ApiFaqItem(
    val id: Int,
    val category: String,
    val question: String,
    val answer: String
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiFaqItem {
            return ApiFaqItem(
                id = parser.GetInt("id", 0),
                category = parser.GetString("category", "Genel"),
                question = parser.GetString("question", ""),
                answer = parser.GetString("answer", "")
            )
        }

        fun FromJsonString(jsonString: String): ApiFaqItem {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Sıkça Sorulan Sorular Liste Yanıtı.
 */
data class ApiFaqListResponse(
    val success: Boolean,
    val faqs: List<ApiFaqItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiFaqListResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val faqs = parser.GetChildParserList("faqs").map { itemParser ->
                ApiFaqItem.FromParser(itemParser)
            }
            return ApiFaqListResponse(
                success = success,
                faqs = faqs
            )
        }
    }
}

/**
 * Destek Talebi Kayıt Modeli.
 */
data class ApiSupportTicketItem(
    val ticketId: String,
    val userId: String,
    val userEmail: String,
    val category: String,
    val subject: String,
    val message: String,
    val status: String,
    val createdAt: String
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiSupportTicketItem {
            return ApiSupportTicketItem(
                ticketId = parser.GetString("ticketId", ""),
                userId = parser.GetString("userId", ""),
                userEmail = parser.GetString("userEmail", ""),
                category = parser.GetString("category", "general"),
                subject = parser.GetString("subject", ""),
                message = parser.GetString("message", ""),
                status = parser.GetString("status", "open"),
                createdAt = parser.GetString("createdAt", "")
            )
        }

        fun FromJsonString(jsonString: String): ApiSupportTicketItem {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Destek Talebi Oluşturma Yanıtı.
 */
data class ApiSupportTicketResponse(
    val success: Boolean,
    val ticket: ApiSupportTicketItem?,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiSupportTicketResponse {
            val parser = SimpleJsonParser(jsonString)
            val success = parser.GetBoolean("success", true)
            val message = parser.GetString("message", "")
            val ticketParser = parser.GetChildParser("ticket")
            val ticket = ticketParser?.let { childParser -> ApiSupportTicketItem.FromParser(childParser) }
            return ApiSupportTicketResponse(
                success = success,
                ticket = ticket,
                message = message
            )
        }
    }
}

/**
 * Rapor Dışa Aktarma / PDF İndirme Yanıtı.
 */
data class ApiReportExportResponse(
    val success: Boolean,
    val reportTitle: String,
    val generatedAt: String,
    val region: String,
    val totalRegistered: Int,
    val healthyCount: Int,
    val treatmentCount: Int,
    val vaccinatedCount: Int,
    val csvContent: String?,
    val summaryText: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiReportExportResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiReportExportResponse(
                success = parser.GetBoolean("success", true),
                reportTitle = parser.GetString("reportTitle", "Resmi Rapor"),
                generatedAt = parser.GetString("generatedAt", ""),
                region = parser.GetString("region", ""),
                totalRegistered = parser.GetInt("totalRegistered", 0),
                healthyCount = parser.GetInt("healthyCount", 0),
                treatmentCount = parser.GetInt("treatmentCount", 0),
                vaccinatedCount = parser.GetInt("vaccinatedCount", 0),
                csvContent = parser.GetStringOrNull("csvContent"),
                summaryText = parser.GetString("summaryText", "")
            )
        }
    }
}

/**
 * Hayvan Takip / Takipten Çıkma Yanıt Modeli.
 */
data class ApiFollowActionResponse(
    val success: Boolean,
    val animalId: String,
    val isFollowing: Boolean,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiFollowActionResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiFollowActionResponse(
                success = parser.GetBoolean("success", true),
                animalId = parser.GetString("animalId", ""),
                isFollowing = parser.GetBoolean("isFollowing", false),
                message = parser.GetString("message", "")
            )
        }
    }
}

/**
 * Takip Edilen Hayvan Özet Modeli.
 */
data class ApiFollowedAnimalItem(
    val followId: String,
    val animalId: String,
    val species: String,
    val animalName: String,
    val healthStatus: String,
    val vaccinationStatus: String,
    val notes: String,
    val province: String,
    val district: String,
    val hasRecentChange: Boolean,
    val followedAt: String
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiFollowedAnimalItem {
            return ApiFollowedAnimalItem(
                followId = parser.GetString("followId", ""),
                animalId = parser.GetString("animalId", ""),
                species = parser.GetString("species", "cattle"),
                animalName = parser.GetString("animalName", ""),
                healthStatus = parser.GetString("healthStatus", "healthy"),
                vaccinationStatus = parser.GetString("vaccinationStatus", ""),
                notes = parser.GetString("notes", ""),
                province = parser.GetString("province", ""),
                district = parser.GetString("district", ""),
                hasRecentChange = parser.GetBoolean("hasRecentChange", false),
                followedAt = parser.GetString("followedAt", "")
            )
        }
    }
}

/**
 * Takip Edilen Hayvanlar Liste Yanıtı.
 */
data class ApiFollowedAnimalsResponse(
    val success: Boolean,
    val totalCount: Int,
    val animals: List<ApiFollowedAnimalItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiFollowedAnimalsResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiFollowedAnimalsResponse(
                success = parser.GetBoolean("success", true),
                totalCount = parser.GetInt("totalCount", 0),
                animals = parser.GetChildParserList("animals").map { childParser ->
                    ApiFollowedAnimalItem.FromParser(childParser)
                }
            )
        }
    }
}

/**
 * Toplu hayvan takip isteğindeki tekil öğe.
 */
data class ApiBulkFollowAnimalItem(
    val animalId: String,
    val species: String? = null,
    val animalName: String? = null
)

/**
 * Toplu hayvan takip / takipten çıkma yanıt modeli.
 */
data class ApiBulkFollowAnimalsResponse(
    val success: Boolean,
    val action: String,
    val processedCount: Int,
    val animalIds: List<String>,
    val message: String
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiBulkFollowAnimalsResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiBulkFollowAnimalsResponse(
                success = parser.GetBoolean("success", true),
                action = parser.GetString("action", "follow"),
                processedCount = parser.GetInt("processedCount", 0),
                animalIds = parser.GetStringList("animalIds"),
                message = parser.GetString("message", "")
            )
        }
    }
}

/**
 * Kullanıcı Profil Bildirimi Modeli.
 */
data class ApiUserNotificationItem(
    val notificationId: String,
    val userId: String,
    val category: String,
    val title: String,
    val message: String,
    val relatedAnimalId: String?,
    val relatedPointId: String?,
    val isRead: Boolean,
    val createdAt: String
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiUserNotificationItem {
            return ApiUserNotificationItem(
                notificationId = parser.GetString("notificationId", ""),
                userId = parser.GetString("userId", ""),
                category = parser.GetString("category", "system"),
                title = parser.GetString("title", ""),
                message = parser.GetString("message", ""),
                relatedAnimalId = parser.GetStringOrNull("relatedAnimalId"),
                relatedPointId = parser.GetStringOrNull("relatedPointId"),
                isRead = parser.GetBoolean("isRead", false),
                createdAt = parser.GetString("createdAt", "")
            )
        }
    }
}

/**
 * Kullanıcı Profil Bildirimleri Liste Yanıtı.
 */
data class ApiUserNotificationsResponse(
    val success: Boolean,
    val unreadCount: Int,
    val notifications: List<ApiUserNotificationItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiUserNotificationsResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiUserNotificationsResponse(
                success = parser.GetBoolean("success", true),
                unreadCount = parser.GetInt("unreadCount", 0),
                notifications = parser.GetChildParserList("notifications").map { childParser ->
                    ApiUserNotificationItem.FromParser(childParser)
                }
            )
        }
    }
}

/**
 * Harita Bildirimine Yazılmış Kurumsal Cevap Modeli.
 */
data class ApiMapPointReplyItem(
    val replyId: String,
    val pointId: String,
    val responderUserId: String,
    val responderFacilityId: String?,
    val responderName: String,
    val responderRole: String,
    val replyMessage: String,
    val statusUpdate: String,
    val createdAt: String
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiMapPointReplyItem {
            return ApiMapPointReplyItem(
                replyId = parser.GetString("replyId", ""),
                pointId = parser.GetString("pointId", ""),
                responderUserId = parser.GetString("responderUserId", ""),
                responderFacilityId = parser.GetStringOrNull("responderFacilityId"),
                responderName = parser.GetString("responderName", "Kurumsal Yetkili"),
                responderRole = parser.GetString("responderRole", "municipality"),
                replyMessage = parser.GetString("replyMessage", ""),
                statusUpdate = parser.GetString("statusUpdate", ""),
                createdAt = parser.GetString("createdAt", "")
            )
        }

        fun FromJsonString(jsonString: String): ApiMapPointReplyItem {
            return FromParser(SimpleJsonParser(jsonString))
        }
    }
}

/**
 * Tek Bir Harita Noktasının Kurumsal Yanıt Listesi.
 */
data class ApiMapPointRepliesResponse(
    val success: Boolean,
    val replies: List<ApiMapPointReplyItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiMapPointRepliesResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiMapPointRepliesResponse(
                success = parser.GetBoolean("success", true),
                replies = parser.GetChildParserList("replies").map { childParser ->
                    ApiMapPointReplyItem.FromParser(childParser)
                }
            )
        }
    }
}

/**
 * Kullanıcının Yaptığı Harita Bildirimi ve Kurumsal Cevapları.
 */
data class ApiMyMapPointItem(
    val point: ApiMapFocusPoint,
    val replies: List<ApiMapPointReplyItem>
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiMyMapPointItem {
            val pointParser = parser.GetChildParser("point") ?: SimpleJsonParser("{}")
            val repliesList = parser.GetChildParserList("replies").map { replyParser ->
                ApiMapPointReplyItem.FromParser(replyParser)
            }
            return ApiMyMapPointItem(
                point = ApiMapFocusPoint.FromParser(pointParser),
                replies = repliesList
            )
        }
    }
}

/**
 * Kullanıcının Yaptığı Bildirimler API Yanıtı.
 */
data class ApiMyMapPointsResponse(
    val success: Boolean,
    val totalCount: Int,
    val items: List<ApiMyMapPointItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiMyMapPointsResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiMyMapPointsResponse(
                success = parser.GetBoolean("success", true),
                totalCount = parser.GetInt("totalCount", 0),
                items = parser.GetChildParserList("items").map { childParser ->
                    ApiMyMapPointItem.FromParser(childParser)
                }
            )
        }
    }
}

/**
 * 5 km Bölgedeki Kayıtlı Hayvan Detay Modeli.
 */
data class ApiNearbyAnimalItem(
    val animalId: String,
    val species: String,
    val name: String,
    val breed: String,
    val healthStatus: String,
    val vaccinationStatus: String,
    val notes: String,
    val province: String,
    val district: String,
    val latitude: Double?,
    val longitude: Double?,
    val distanceKm: Double,
    val shotCount: Int,
    val isFollowed: Boolean,
    val photoUrls: List<String> = emptyList(),
    val contactName: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val coatColor: String = "",
    val age: String = "",
    val gender: String = "",
    val ownerUserId: String? = null,
    val barnName: String = "",
    val neuteredStatus: String = "",
    val ownershipType: String = "",
    val microchipOrTag: String = ""
) {
    companion object {
        fun FromParser(parser: SimpleJsonParser): ApiNearbyAnimalItem {
            return ApiNearbyAnimalItem(
                animalId = parser.GetString("animalId", ""),
                species = parser.GetString("species", "cattle"),
                name = parser.GetString("name", ""),
                breed = parser.GetString("breed", ""),
                healthStatus = parser.GetString("healthStatus", "healthy"),
                vaccinationStatus = parser.GetString("vaccinationStatus", ""),
                notes = parser.GetString("notes", ""),
                province = parser.GetString("province", ""),
                district = parser.GetString("district", ""),
                latitude = parser.GetDoubleOrNull("latitude"),
                longitude = parser.GetDoubleOrNull("longitude"),
                distanceKm = parser.GetDouble("distanceKm", 0.0),
                shotCount = parser.GetInt("shotCount", 1),
                isFollowed = parser.GetBoolean("isFollowed", false),
                photoUrls = parser.GetStringList("photoUrls").take(3),
                contactName = parser.GetString("contactName", ""),
                contactPhone = parser.GetString("contactPhone", ""),
                contactEmail = parser.GetString("contactEmail", ""),
                coatColor = parser.GetString("coatColor", ""),
                age = parser.GetString("age", ""),
                gender = parser.GetString("gender", ""),
                ownerUserId = parser.GetStringOrNull("ownerUserId"),
                barnName = parser.GetString("barnName", ""),
                neuteredStatus = parser.GetString("neuteredStatus", ""),
                ownershipType = parser.GetString("ownershipType", ""),
                microchipOrTag = parser.GetString("microchipOrTag", "")
            )
        }
    }
}

/**
 * Bölgedeki Kayıtlı Hayvanlar API Yanıtı.
 */
data class ApiNearbyAnimalsResponse(
    val success: Boolean,
    val totalCount: Int,
    val radiusKm: Double,
    val animals: List<ApiNearbyAnimalItem>
) {
    companion object {
        fun FromJsonString(jsonString: String): ApiNearbyAnimalsResponse {
            val parser = SimpleJsonParser(jsonString)
            return ApiNearbyAnimalsResponse(
                success = parser.GetBoolean("success", true),
                totalCount = parser.GetInt("totalCount", 0),
                radiusKm = parser.GetDouble("radiusKm", 5.0),
                animals = parser.GetChildParserList("animals").map { childParser ->
                    ApiNearbyAnimalItem.FromParser(childParser)
                }
            )
        }
    }
}
