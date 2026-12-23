package com.zooid.app.data.api

import com.zooid.app.data.image.ImageProcessingHelpers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * ZooID FastAPI arka ucu için HTTP istemcisi (FR-15, FR-16).
 *
 * Standart HttpURLConnection, Bearer oturum belirteci ve aday sunucu önbelleği ile
 * 1:1 doğrulama, 1:N tanıma, çoklu kare kayıt ve profil/yönetim çağrılarını yürütür.
 */
class ZooIdApiClient(
    val baseUrl: String = DEFAULT_BASE_URL,
    val timeoutMilliseconds: Int = DEFAULT_TIMEOUT_MS
) {

    companion object {
        const val DEFAULT_BASE_URL: String = "http://127.0.0.1:8000"
        const val DEFAULT_TIMEOUT_MS: Int = 20_000
        const val AUTH_READ_TIMEOUT_MS: Int = 6_000
        const val CANDIDATE_CONNECT_TIMEOUT_MS: Int = 850
        private const val LINE_FEED: String = "\r\n"
        private const val BUFFER_SIZE: Int = 4096
        private const val HTTP_OK_START: Int = 200
        private const val HTTP_OK_END: Int = 299

        val CANDIDATE_BASE_URLS: List<String> = listOf(
            "http://127.0.0.1:8000",
            "http://10.93.130.188:8000",
            "http://10.0.2.2:8000",
            "http://10.192.68.219:8000",
            "http://10.61.0.64:8000"
        )

        @Volatile
        private var cachedWorkingBaseUrl: String? = null

        @Volatile
        private var activeAuthToken: String? = null

        @Volatile
        private var activeAdminKey: String? = null

        @Volatile
        private var instance: ZooIdApiClient? = null

        fun GetInstance(): ZooIdApiClient {
            return instance ?: synchronized(this) {
                instance ?: ZooIdApiClient().also { instance = it }
            }
        }

        /**
         * Yalnızca sayılardan oluşan deterministik 8 haneli yerel kullanıcı kimliği üretir.
         */
        fun GenerateNumericFallbackUserId(seedKey: String): String {
            val cleanSeed = seedKey.trim().lowercase()
            if (cleanSeed.isBlank()) return "10000000"
            val rawUnsigned = cleanSeed.hashCode().toUInt().toLong()
            val numericCode = 10_000_000L + (rawUnsigned % 90_000_000L)
            return numericCode.toString()
        }

        fun SetAuthToken(token: String?) {
            val cleanToken = token?.trim()
            activeAuthToken = if (cleanToken.isNullOrBlank() || cleanToken == "local_offline_token") {
                null
            } else {
                cleanToken
            }
        }

        fun GetAuthToken(): String? = activeAuthToken

        fun SetAdminKey(adminKey: String?) {
            val cleanKey = adminKey?.trim()
            activeAdminKey = if (cleanKey.isNullOrBlank()) null else cleanKey
        }

        fun HasAdminCredentials(): Boolean = !activeAdminKey.isNullOrBlank() || !activeAuthToken.isNullOrBlank()

        fun ClearSessionTokens() {
            activeAuthToken = null
            activeAdminKey = null
        }
    }

    private fun GetOrderedCandidateBases(): List<String> {
        if (baseUrl != DEFAULT_BASE_URL && baseUrl != "http://10.0.2.2:8000") {
            return listOf(baseUrl)
        }
        val preferred = cachedWorkingBaseUrl
        return if (!preferred.isNullOrBlank() && CANDIDATE_BASE_URLS.contains(preferred)) {
            listOf(preferred) + CANDIDATE_BASE_URLS.filterNot { candidate -> candidate == preferred }
        } else {
            CANDIDATE_BASE_URLS
        }
    }

    private fun BuildAuthHeaders(extraHeaders: Map<String, String> = emptyMap()): Map<String, String> {
        val mergedHeaders = LinkedHashMap<String, String>(extraHeaders)
        val currentToken = activeAuthToken
        if (!currentToken.isNullOrBlank() && !mergedHeaders.containsKey("Authorization")) {
            mergedHeaders["Authorization"] = "Bearer $currentToken"
        }
        return mergedHeaders
    }

    private fun BuildAdminHeaders(explicitAdminKey: String? = null): Map<String, String> {
        val resolvedKey = explicitAdminKey?.takeIf { it.isNotBlank() } ?: activeAdminKey
        val extra = if (!resolvedKey.isNullOrBlank()) {
            mapOf("X-Admin-Key" to resolvedKey)
        } else {
            emptyMap()
        }
        return BuildAuthHeaders(extra)
    }

    private fun EncodeParam(rawValue: String): String {
        return URLEncoder.encode(rawValue, StandardCharsets.UTF_8.name())
    }

    /**
     * 1:N Biyometrik Kimlik Tespiti (POST /identify).
     */
    suspend fun Identify(
        species: String,
        imageFile: File,
        threshold: Double? = null,
        method: String? = null
    ): NetworkResult<ApiIdentifyResponse> = withContext(Dispatchers.IO) {
        val formFields = mutableMapOf("species" to species)
        if (threshold != null) formFields["threshold"] = threshold.toString()
        if (method != null) formFields["method"] = method

        val fileFields = mapOf("image" to listOf(imageFile))
        when (val result = ExecuteMultipartPost("/identify", formFields, fileFields)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiIdentifyResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * 1:1 Biyometrik Doğrulama (POST /verify).
     */
    suspend fun Verify(
        animalId: String,
        species: String,
        imageFile: File,
        threshold: Double? = null,
        method: String? = null
    ): NetworkResult<ApiVerifyResponse> = withContext(Dispatchers.IO) {
        val formFields = mutableMapOf(
            "animal_id" to animalId,
            "species" to species
        )
        if (threshold != null) formFields["threshold"] = threshold.toString()
        if (method != null) formFields["method"] = method

        val fileFields = mapOf("image" to listOf(imageFile))
        when (val result = ExecuteMultipartPost("/verify", formFields, fileFields)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiVerifyResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Çoklu Kareyle Biyometrik Kayıt (POST /register).
     */
    suspend fun Register(
        animalId: String,
        species: String,
        imageFiles: List<File>,
        method: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        province: String? = null,
        district: String? = null,
        animalName: String? = null,
        breed: String? = null,
        healthStatus: String? = null,
        notes: String? = null,
        contactName: String? = null,
        contactPhone: String? = null,
        contactEmail: String? = null,
        coatColor: String? = null,
        age: String? = null,
        gender: String? = null,
        neuteredStatus: String? = null,
        ownershipType: String? = null,
        microchipOrTag: String? = null,
        barnName: String? = null
    ): NetworkResult<ApiRegisterResponse> = withContext(Dispatchers.IO) {
        val formFields = mutableMapOf(
            "animal_id" to animalId,
            "species" to species
        )
        if (method != null) formFields["method"] = method
        if (latitude != null && longitude != null) {
            formFields["latitude"] = latitude.toString()
            formFields["longitude"] = longitude.toString()
        }
        if (!province.isNullOrBlank()) formFields["province"] = province.trim()
        if (!district.isNullOrBlank()) formFields["district"] = district.trim()
        if (!animalName.isNullOrBlank()) formFields["animal_name"] = animalName.trim()
        if (!breed.isNullOrBlank()) formFields["breed"] = breed.trim()
        if (!healthStatus.isNullOrBlank()) formFields["health_status"] = healthStatus.trim()
        if (!notes.isNullOrBlank()) formFields["notes"] = notes.trim()
        if (!contactName.isNullOrBlank()) formFields["contact_name"] = contactName.trim()
        if (!contactPhone.isNullOrBlank()) formFields["contact_phone"] = contactPhone.trim()
        if (!contactEmail.isNullOrBlank()) formFields["contact_email"] = contactEmail.trim()
        if (!coatColor.isNullOrBlank()) formFields["coat_color"] = coatColor.trim()
        if (!age.isNullOrBlank()) formFields["age"] = age.trim()
        if (!gender.isNullOrBlank()) formFields["gender"] = gender.trim()
        if (!neuteredStatus.isNullOrBlank()) formFields["neutered_status"] = neuteredStatus.trim()
        if (!ownershipType.isNullOrBlank()) formFields["ownership_type"] = ownershipType.trim()
        if (!microchipOrTag.isNullOrBlank()) formFields["microchip_or_tag"] = microchipOrTag.trim()
        if (!barnName.isNullOrBlank()) formFields["barn_name"] = barnName.trim()

        val fileFields = mapOf("images" to imageFiles)
        when (val result = ExecuteMultipartPost("/register", formFields, fileFields)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiRegisterResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Sunucu Tarafı Kalite Denetimi (POST /quality).
     */
    suspend fun CheckQuality(
        imageFile: File,
        species: String = "cattle"
    ): NetworkResult<ApiQualityResponse> = withContext(Dispatchers.IO) {
        val formFields = mapOf("species" to species)
        val fileFields = mapOf("image" to listOf(imageFile))

        when (val result = ExecuteMultipartPost("/quality", formFields, fileFields)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiQualityResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Multipart/form-data POST isteği yürüten temel yardımcı metot.
     */
    private fun ExecuteMultipartPost(
        endpoint: String,
        formFields: Map<String, String>,
        fileFields: Map<String, List<File>>
    ): NetworkResult<String> {
        val boundaryString = "ZooIdBoundary-${UUID.randomUUID()}"
        val targetBases = GetOrderedCandidateBases()
        val authHeaders = BuildAuthHeaders()
        var lastException: Exception? = null
        val preparedFileFields = LinkedHashMap<String, List<File>>(fileFields.size)
        val temporaryUploadFiles = mutableListOf<File>()

        try {
            for ((fileFieldName, fileList) in fileFields) {
                val compressedList = mutableListOf<File>()
                for (sourceFile in fileList) {
                    if (!sourceFile.exists()) continue
                    val compressedResult = ImageProcessingHelpers.CompressImageForUpload(sourceFile)
                    compressedList.add(compressedResult.file)
                    if (compressedResult.isTemporaryCopy) {
                        temporaryUploadFiles.add(compressedResult.file)
                    }
                }
                preparedFileFields[fileFieldName] = compressedList
            }

            for (candidateBase in targetBases) {
                var connection: HttpURLConnection? = null
                try {
                    val sanitizedBase = candidateBase.trimEnd('/')
                    val requestUrl = URL("$sanitizedBase$endpoint")
                    val isSingleAttempt = targetBases.size == 1
                    val connectTimeoutMs = if (isSingleAttempt) timeoutMilliseconds else CANDIDATE_CONNECT_TIMEOUT_MS

                    connection = (requestUrl.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = connectTimeoutMs
                        readTimeout = timeoutMilliseconds
                        doInput = true
                        doOutput = true
                        useCaches = false
                        setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundaryString")
                        setRequestProperty("Accept", "application/json")
                        authHeaders.forEach { (headerKey, headerValue) ->
                            setRequestProperty(headerKey, headerValue)
                        }
                    }

                    DataOutputStream(connection.outputStream).use { outputStream ->
                        for ((fieldName, fieldValue) in formFields) {
                            outputStream.writeBytes("--$boundaryString$LINE_FEED")
                            outputStream.writeBytes("Content-Disposition: form-data; name=\"$fieldName\"$LINE_FEED")
                            outputStream.writeBytes("Content-Type: text/plain; charset=UTF-8$LINE_FEED$LINE_FEED")
                            outputStream.write(fieldValue.toByteArray(StandardCharsets.UTF_8))
                            outputStream.writeBytes(LINE_FEED)
                        }

                        for ((fileFieldName, fileList) in preparedFileFields) {
                            for (file in fileList) {
                                if (!file.exists()) continue
                                outputStream.writeBytes("--$boundaryString$LINE_FEED")
                                outputStream.writeBytes(
                                    "Content-Disposition: form-data; name=\"$fileFieldName\"; filename=\"${file.name}\"$LINE_FEED"
                                )
                                outputStream.writeBytes("Content-Type: image/jpeg$LINE_FEED$LINE_FEED")

                                FileInputStream(file).use { fileInputStream ->
                                    val buffer = ByteArray(BUFFER_SIZE)
                                    var bytesRead: Int
                                    while (fileInputStream.read(buffer).also { bytesRead = it } != -1) {
                                        outputStream.write(buffer, 0, bytesRead)
                                    }
                                }
                                outputStream.writeBytes(LINE_FEED)
                            }
                        }

                        outputStream.writeBytes("--$boundaryString--$LINE_FEED")
                        outputStream.flush()
                    }

                    return ReadHttpResponse(connection, candidateBase)
                } catch (exception: Exception) {
                    lastException = exception
                } finally {
                    connection?.disconnect()
                }
            }

            return NetworkResult.Failure(lastException ?: java.io.IOException("Hiçbir sunucu adresine bağlanılamadı."))
        } finally {
            temporaryUploadFiles.forEach { tempFile ->
                runCatching { tempFile.delete() }
            }
        }
    }

    /**
     * Kullanıcı Kaydı (POST /auth/register).
     */
    suspend fun SignUp(
        email: String,
        password: String,
        fullName: String = "",
        role: String = "user",
        barnName: String = "",
        isManagerApplicant: Boolean = false,
        managerType: String? = null,
        facilityName: String? = null,
        taxOrLicenseNumber: String? = null,
        applicationNotes: String? = null,
        province: String? = null,
        district: String? = null,
        address: String? = null,
        latitude: Double? = null,
        longitude: Double? = null
    ): NetworkResult<ApiAuthResponse> = withContext(Dispatchers.IO) {
        val jsonPayload = JsonCodec.BuildObject(
            "email" to email,
            "password" to password,
            "fullName" to fullName,
            "role" to role,
            "barnName" to barnName,
            "isManagerApplicant" to isManagerApplicant,
            "managerType" to managerType,
            "facilityName" to facilityName,
            "taxOrLicenseNumber" to taxOrLicenseNumber,
            "applicationNotes" to applicationNotes,
            "province" to province,
            "district" to district,
            "address" to address,
            "latitude" to latitude,
            "longitude" to longitude
        )
        when (val result = ExecuteJsonRequestWithHeaders("POST", "/auth/register", jsonPayload, emptyMap(), AUTH_READ_TIMEOUT_MS)) {
            is NetworkResult.Success -> {
                val parsedResult = ParseResult(result.data, ApiAuthResponse::FromJsonString)
                if (parsedResult is NetworkResult.Success && parsedResult.data.success) {
                    SetAuthToken(parsedResult.data.accessToken)
                }
                parsedResult
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Sokak Hayvanı Kademeli Biyometrik Arama (POST /stray/hierarchical-search).
     */
    suspend fun HierarchicalStraySearch(
        species: String,
        province: String,
        district: String,
        neighborhood: String,
        targetAnimalId: String? = null,
        imageFile: File? = null
    ): NetworkResult<ApiHierarchicalSearchResponse> = withContext(Dispatchers.IO) {
        val formFields = mutableMapOf(
            "species" to species,
            "province" to province,
            "district" to district,
            "neighborhood" to neighborhood
        )
        if (targetAnimalId != null) formFields["targetAnimalId"] = targetAnimalId

        val fileFields = if (imageFile != null && imageFile.exists()) {
            mapOf("image" to listOf(imageFile))
        } else {
            emptyMap()
        }

        when (val result = ExecuteMultipartPost("/stray/hierarchical-search", formFields, fileFields)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiHierarchicalSearchResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Belediyeye Resmi Sokak Hayvanı Kayıt / İhbar Formu Gönder (POST /stray/municipal-reports).
     */
    suspend fun SubmitMunicipalReport(
        reportRequest: ApiMunicipalReportRequest
    ): NetworkResult<ApiMunicipalReportResponse> = withContext(Dispatchers.IO) {
        val jsonPayload = reportRequest.ToJson()
        when (val result = ExecuteJsonPost("/stray/municipal-reports", jsonPayload)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiMunicipalReportResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kullanıcı Girişi (POST /auth/login).
     */
    suspend fun SignIn(
        email: String,
        password: String
    ): NetworkResult<ApiAuthResponse> = withContext(Dispatchers.IO) {
        val jsonPayload = JsonCodec.BuildObject(
            "email" to email,
            "password" to password
        )
        when (val result = ExecuteJsonRequestWithHeaders("POST", "/auth/login", jsonPayload, emptyMap(), AUTH_READ_TIMEOUT_MS)) {
            is NetworkResult.Success -> {
                val parsedResult = ParseResult(result.data, ApiAuthResponse::FromJsonString)
                if (parsedResult is NetworkResult.Success && parsedResult.data.success) {
                    SetAuthToken(parsedResult.data.accessToken)
                }
                parsedResult
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Admin Paneli Dashboard İstatistikleri (GET /admin/stats).
     */
    suspend fun GetAdminStats(
        adminApiKey: String? = null
    ): NetworkResult<ApiAdminStatsResponse> = withContext(Dispatchers.IO) {
        val headers = BuildAdminHeaders(adminApiKey)
        when (val result = ExecuteGetWithHeaders("/admin/stats", headers)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiAdminStatsResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Yönetici Başvurularını Listele (GET /admin/manager-applications).
     */
    suspend fun GetManagerApplications(
        statusFilter: String? = null,
        adminApiKey: String? = null
    ): NetworkResult<List<ApiManagerApplicationItem>> = withContext(Dispatchers.IO) {
        val headers = BuildAdminHeaders(adminApiKey)
        val endpoint = if (statusFilter.isNullOrBlank()) {
            "/admin/manager-applications"
        } else {
            "/admin/manager-applications?statusFilter=${EncodeParam(statusFilter)}"
        }
        when (val result = ExecuteGetWithHeaders(endpoint, headers)) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiManagerApplicationsListResponse.FromJsonString(body).applications
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Yönetici Başvurusunu Onayla / Reddet (POST /admin/manager-applications/{applicantId}/review).
     */
    suspend fun ReviewManagerApplication(
        applicantId: String,
        action: String,
        adminResponseNote: String,
        adminId: String = "admin_master",
        adminApiKey: String? = null
    ): NetworkResult<ApiManagerReviewResponse> = withContext(Dispatchers.IO) {
        val headers = BuildAdminHeaders(adminApiKey)
        val req = ApiManagerReviewRequest(action = action, adminResponseNote = adminResponseNote, adminId = adminId)
        val encodedApplicantId = EncodeParam(applicantId)
        when (val result = ExecuteJsonPostWithHeaders("/admin/manager-applications/$encodedApplicantId/review", req.ToJson(), headers)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiManagerReviewResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Vatandaş Şikayet ve İhbarlarını Listele (GET /admin/citizen-reports).
     */
    suspend fun GetAdminCitizenReports(
        statusFilter: String? = null,
        provinceFilter: String? = null,
        districtFilter: String? = null,
        adminApiKey: String? = null
    ): NetworkResult<List<ApiAdminCitizenReportItem>> = withContext(Dispatchers.IO) {
        val headers = BuildAdminHeaders(adminApiKey)
        val queryParams = mutableListOf<String>()
        if (!statusFilter.isNullOrBlank()) queryParams.add("statusFilter=${EncodeParam(statusFilter)}")
        if (!provinceFilter.isNullOrBlank()) queryParams.add("provinceFilter=${EncodeParam(provinceFilter)}")
        if (!districtFilter.isNullOrBlank()) queryParams.add("districtFilter=${EncodeParam(districtFilter)}")
        val endpoint = if (queryParams.isEmpty()) "/admin/citizen-reports" else "/admin/citizen-reports?" + queryParams.joinToString("&")

        when (val result = ExecuteGetWithHeaders(endpoint, headers)) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiAdminCitizenReportsListResponse.FromJsonString(body).reports
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Vatandaş İhbarına Cevap Ver ve Ekip Ata (POST /admin/citizen-reports/{reportId}/reply).
     */
    suspend fun ReplyCitizenReport(
        reportId: String,
        newStatus: String,
        replyMessage: String,
        dispatchedUnit: String,
        adminId: String = "admin_master",
        adminApiKey: String? = null
    ): NetworkResult<ApiMunicipalReportReplyResponse> = withContext(Dispatchers.IO) {
        val headers = BuildAdminHeaders(adminApiKey)
        val req = ApiMunicipalReportReplyRequest(
            newStatus = newStatus,
            adminReplyMessage = replyMessage,
            dispatchedUnit = dispatchedUnit,
            adminId = adminId
        )
        val encodedReportId = EncodeParam(reportId)
        when (val result = ExecuteJsonPostWithHeaders("/admin/citizen-reports/$encodedReportId/reply", req.ToJson(), headers)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiMunicipalReportReplyResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Güvenlik ve Denetim İzi Kayıtlarını Getir (GET /admin/audit-logs).
     */
    suspend fun GetAdminAuditLogs(
        limit: Int = 50,
        adminApiKey: String? = null
    ): NetworkResult<List<ApiAuditLogItem>> = withContext(Dispatchers.IO) {
        val headers = BuildAdminHeaders(adminApiKey)
        when (val result = ExecuteGetWithHeaders("/admin/audit-logs?limit=$limit", headers)) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiAuditLogsResponse.FromJsonString(body).logs
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Harita Odak Noktalarını Getir (GET /map/focus-points).
     */
    suspend fun GetMapFocusPoints(
        species: String? = null,
        province: String? = null,
        district: String? = null,
        pointType: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        radiusKm: Double? = null,
        searchQuery: String? = null,
        visibilityFilter: String? = null,
        tags: String? = null
    ): NetworkResult<List<ApiMapFocusPoint>> = withContext(Dispatchers.IO) {
        val queryParams = mutableListOf<String>()
        if (!species.isNullOrBlank()) queryParams.add("species=${EncodeParam(species)}")
        if (!province.isNullOrBlank()) queryParams.add("province=${EncodeParam(province)}")
        if (!district.isNullOrBlank()) queryParams.add("district=${EncodeParam(district)}")
        if (!pointType.isNullOrBlank()) queryParams.add("pointType=${EncodeParam(pointType)}")
        if (latitude != null && longitude != null) {
            queryParams.add("latitude=$latitude")
            queryParams.add("longitude=$longitude")
        }
        if (radiusKm != null && radiusKm > 0.0) queryParams.add("radiusKm=$radiusKm")
        if (!searchQuery.isNullOrBlank()) queryParams.add("searchQuery=${EncodeParam(searchQuery.trim())}")
        if (!visibilityFilter.isNullOrBlank()) {
            queryParams.add("visibilityFilter=${EncodeParam(visibilityFilter.trim())}")
        }
        if (!tags.isNullOrBlank()) {
            queryParams.add("tags=${EncodeParam(tags.trim())}")
        }

        val queryString = if (queryParams.isNotEmpty()) "?" + queryParams.joinToString("&") else ""
        when (val result = ExecuteGetWithHeaders("/map/focus-points$queryString")) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiMapFocusPointsResponse.FromJsonString(body).points
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Özel bildiri için 10 km çevresindeki en yakın kayıtlı kurumları getirir (Belediye öncelikli).
     */
    suspend fun GetNearbyInstitutions(
        latitude: Double,
        longitude: Double,
        maxDistanceKm: Double = 10.0,
        maxResults: Int = 25
    ): NetworkResult<List<ApiNearbyInstitutionItem>> = withContext(Dispatchers.IO) {
        val requestPath = "/map/nearby-institutions?latitude=$latitude&longitude=$longitude&maxDistanceKm=$maxDistanceKm&maxResults=$maxResults"
        when (val result = ExecuteGetWithHeaders(requestPath)) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiNearbyInstitutionsResponse.FromJsonString(body).institutions
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * GPS Koordinatından Ters Coğrafi Çözümleme (GET /map/reverse-geocode).
     */
    suspend fun GetReverseGeocode(
        latitude: Double,
        longitude: Double
    ): NetworkResult<ApiReverseGeocodeResponse> = withContext(Dispatchers.IO) {
        when (val result = ExecuteGetWithHeaders("/map/reverse-geocode?latitude=$latitude&longitude=$longitude")) {
            is NetworkResult.Success -> ParseResult(result.data, ApiReverseGeocodeResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Yeni Harita Odak Noktası Ekle (POST /map/focus-points).
     */
    suspend fun AddMapFocusPoint(
        title: String,
        pointType: String,
        latitude: Double,
        longitude: Double,
        animalCount: Int,
        species: String,
        province: String,
        district: String,
        neighborhood: String,
        details: String = "",
        visibility: String = "public",
        targetFacilityId: String? = null,
        targetFacilityIds: List<String> = emptyList(),
        targetInstitutionName: String? = null,
        durationHours: Int? = null,
        tags: List<String> = emptyList(),
        imageUrl: String? = null,
        linkedAnimalId: String? = null,
        linkedAnimalSnapshot: ApiLinkedAnimalSnapshot? = null
    ): NetworkResult<String> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "title" to title,
            "pointType" to pointType,
            "latitude" to latitude,
            "longitude" to longitude,
            "animalCount" to animalCount,
            "species" to species,
            "province" to province,
            "district" to district,
            "neighborhood" to neighborhood,
            "details" to details,
            "visibility" to visibility,
            "targetFacilityId" to targetFacilityId,
            "targetFacilityIds" to targetFacilityIds,
            "targetInstitutionName" to targetInstitutionName,
            "durationHours" to durationHours,
            "tags" to tags,
            "imageUrl" to imageUrl,
            "linkedAnimalId" to linkedAnimalId,
            "linkedAnimalSnapshot" to linkedAnimalSnapshot?.ToMap()
        )
        ExecuteJsonPost("/map/focus-points", jsonBody)
    }

    /**
     * Sahip dışı ve misafir taramalar için hayvanın salt okunur genel kartını getirir (GET /animals/{id}/public-profile).
     */
    suspend fun GetAnimalPublicProfile(
        animalId: String,
        species: String? = null
    ): NetworkResult<ApiAnimalPublicProfile> = withContext(Dispatchers.IO) {
        val encodedId = java.net.URLEncoder.encode(animalId.trim(), "UTF-8")
        val querySuffix = if (!species.isNullOrBlank()) {
            "?species=${java.net.URLEncoder.encode(species.trim().lowercase(), "UTF-8")}"
        } else {
            ""
        }
        when (val result = ExecuteGetWithHeaders("/animals/$encodedId/public-profile$querySuffix")) {
            is NetworkResult.Success -> ParseResult(result.data, ApiAnimalPublicProfile::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Hayvanın en fazla 3 pasaport fotoğrafını sunucuya yükler/senkronize eder (POST /animals/{id}/photos).
     */
    suspend fun UploadAnimalPassportPhotos(
        animalId: String,
        imageFiles: List<File>
    ): NetworkResult<ApiAnimalPhotosUploadResponse> = withContext(Dispatchers.IO) {
        val validFiles = imageFiles.filter { fileItem -> fileItem.exists() && fileItem.isFile }.take(3)
        if (validFiles.isEmpty()) {
            return@withContext NetworkResult.Error(400, "Yüklenecek geçerli fotoğraf bulunamadı.")
        }
        val encodedId = java.net.URLEncoder.encode(animalId.trim(), "UTF-8")
        when (
            val result = ExecuteMultipartPost(
                endpoint = "/animals/$encodedId/photos",
                formFields = emptyMap(),
                fileFields = mapOf("images" to validFiles)
            )
        ) {
            is NetworkResult.Success -> ParseResult(result.data, ApiAnimalPhotosUploadResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Harita bildirimi fotoğrafını sunucuya yükler (POST /map/focus-points/upload-image).
     */
    suspend fun UploadMapPointImage(
        imageFile: File
    ): NetworkResult<String> = withContext(Dispatchers.IO) {
        when (
            val result = ExecuteMultipartPost(
                endpoint = "/map/focus-points/upload-image",
                formFields = emptyMap(),
                fileFields = mapOf("image" to listOf(imageFile))
            )
        ) {
            is NetworkResult.Success -> {
                val parser = SimpleJsonParser(result.data)
                val uploadedUrl = parser.GetStringOrNull("imageUrl")
                if (!uploadedUrl.isNullOrBlank()) {
                    NetworkResult.Success(uploadedUrl)
                } else {
                    NetworkResult.Error(500, "Sunucu geçerli bir görsel yolu döndürmedi.")
                }
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Aktif sunucu kök URL'ini göreli medya yoluna (/map/uploads/...) ekler.
     */
    fun ResolveMediaUrl(relativeOrAbsoluteUrl: String): String {
        val trimmedUrl = relativeOrAbsoluteUrl.trim()
        if (trimmedUrl.startsWith("http://") || trimmedUrl.startsWith("https://")) {
            return trimmedUrl
        }
        val effectiveBase = (cachedWorkingBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl).trimEnd('/')
        val cleanPath = if (trimmedUrl.startsWith("/")) trimmedUrl else "/$trimmedUrl"
        return "$effectiveBase$cleanPath"
    }

    /**
     * Hayvan meta verilerini sunucuda günceller (PUT /animals/{animal_id}).
     */
    suspend fun UpdateAnimalMetadata(
        animalId: String,
        newAnimalId: String? = null,
        species: String? = null,
        metadataUpdates: Map<String, Any?>,
        operatorId: String = "system"
    ): NetworkResult<String> = withContext(Dispatchers.IO) {
        val cleanId = animalId.trim()
        if (cleanId.isBlank()) {
            return@withContext NetworkResult.Error(400, "Geçersiz hayvan kimliği.")
        }
        val encodedId = EncodeParam(cleanId)
        val payloadFields = linkedMapOf<String, Any?>(
            "metadataUpdates" to metadataUpdates,
            "operatorId" to operatorId.ifBlank { "system" }
        )
        if (!newAnimalId.isNullOrBlank() && newAnimalId.trim() != cleanId) {
            payloadFields["newAnimalId"] = newAnimalId.trim()
        }
        if (!species.isNullOrBlank()) {
            payloadFields["species"] = species.trim().lowercase()
        }
        val jsonBody = JsonCodec.SerializeValue(payloadFields)
        ExecuteJsonPutWithHeaders("/animals/$encodedId", jsonBody)
    }

    // =========================================================================
    // DAVETİYE VE EKİP YÖNETİMİ UÇ NOKTALARI
    // =========================================================================

    /**
     * Bireysel kullanıcıları kimlik (User ID) veya ad ile arar.
     */
    suspend fun SearchUsers(
        query: String
    ): NetworkResult<List<ApiUserSearchResult>> = withContext(Dispatchers.IO) {
        when (val result = ExecuteGetWithHeaders("/invitations/search-users?query=${EncodeParam(query)}")) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiUserSearchResponse.FromJsonString(body).users
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kurumsal hesaptan bireysel kullanıcıya ekip davetiyesi gönderir.
     */
    suspend fun SendInvitation(
        senderId: String,
        senderName: String,
        senderType: String,
        recipientUserId: String,
        title: String,
        message: String,
        role: String = "Saha Ekibi"
    ): NetworkResult<ApiInvitationItem> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "senderId" to senderId,
            "senderName" to senderName,
            "senderType" to senderType,
            "recipientUserId" to recipientUserId,
            "title" to title,
            "message" to message,
            "role" to role
        )
        when (val result = ExecuteJsonPost("/invitations/send", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiSendInvitationResponse.FromJsonString(body).invitation
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kurumun gönderdiği davetiyeleri listeler.
     */
    suspend fun GetSentInvitations(
        senderId: String? = null
    ): NetworkResult<List<ApiInvitationItem>> = withContext(Dispatchers.IO) {
        val endpoint = if (!senderId.isNullOrBlank()) {
            "/invitations/sent?senderId=${EncodeParam(senderId)}"
        } else {
            "/invitations/sent"
        }
        when (val result = ExecuteGetWithHeaders(endpoint)) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiInvitationsListResponse.FromJsonString(body).invitations
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Bireysel kullanıcının gelen kutusundaki davetiyeleri listeler.
     */
    suspend fun GetInboxInvitations(
        userId: String
    ): NetworkResult<List<ApiInvitationItem>> = withContext(Dispatchers.IO) {
        when (val result = ExecuteGetWithHeaders("/invitations/inbox?userId=${EncodeParam(userId)}")) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiInvitationsListResponse.FromJsonString(body).invitations
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Davetiyeyi kabul eder veya reddeder.
     */
    suspend fun RespondToInvitation(
        invitationId: String,
        action: String,
        responseNote: String? = null
    ): NetworkResult<ApiInvitationItem> = withContext(Dispatchers.IO) {
        val jsonBody = if (responseNote != null) {
            JsonCodec.BuildObject("action" to action, "responseNote" to responseNote)
        } else {
            JsonCodec.BuildObject("action" to action)
        }
        val encodedId = EncodeParam(invitationId)
        when (val result = ExecuteJsonPost("/invitations/$encodedId/respond", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiRespondInvitationResponse.FromJsonString(body).invitation
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kurum tarafından henüz yanıtlanmamış davetiyeyi iptal eder.
     */
    suspend fun CancelInvitation(
        invitationId: String
    ): NetworkResult<ApiInvitationItem> = withContext(Dispatchers.IO) {
        val encodedId = EncodeParam(invitationId)
        when (val result = ExecuteJsonPost("/invitations/$encodedId/cancel", "{}")) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiRespondInvitationResponse.FromJsonString(body).invitation
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kullanıcı profilini getirir (GET /auth/profile).
     */
    suspend fun GetUserProfile(userId: String = ""): NetworkResult<ApiUserProfileResponse> = withContext(Dispatchers.IO) {
        val endpoint = if (userId.isNotBlank()) "/auth/profile?userId=${EncodeParam(userId)}" else "/auth/profile"
        when (val result = ExecuteGetWithHeaders(endpoint)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiUserProfileResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kullanıcı profilini günceller (PUT /auth/profile).
     */
    suspend fun UpdateUserProfile(
        userId: String = "",
        fullName: String,
        email: String,
        phoneNumber: String? = null,
        location: String = "",
        bio: String? = null
    ): NetworkResult<ApiUserProfileResponse> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "userId" to userId.ifBlank { null },
            "fullName" to fullName,
            "email" to email,
            "phoneNumber" to phoneNumber,
            "location" to location.ifBlank { null },
            "bio" to bio
        )
        when (val result = ExecuteJsonPutWithHeaders("/auth/profile", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiUserProfileResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kurum / Tesis bilgilerini getirir (GET /auth/facility).
     */
    suspend fun GetFacilityInfo(facilityId: String = ""): NetworkResult<ApiFacilityInfoResponse> = withContext(Dispatchers.IO) {
        val endpoint = if (facilityId.isNotBlank()) "/auth/facility?facilityId=${EncodeParam(facilityId)}" else "/auth/facility"
        when (val result = ExecuteGetWithHeaders(endpoint)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFacilityInfoResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kurum / Tesis bilgilerini günceller (PUT /auth/facility).
     */
    suspend fun UpdateFacilityInfo(
        facilityId: String = "",
        facilityName: String,
        facilityType: String = "farm",
        province: String = "Bursa",
        district: String = "Nilüfer",
        taxOrLicenseNumber: String? = null,
        description: String? = null,
        isMapVisible: Boolean? = null
    ): NetworkResult<ApiFacilityInfoResponse> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "facilityId" to facilityId.ifBlank { null },
            "facilityName" to facilityName,
            "facilityType" to facilityType,
            "province" to province,
            "district" to district,
            "taxOrLicenseNumber" to taxOrLicenseNumber,
            "description" to description,
            "isMapVisible" to isMapVisible
        )
        when (val result = ExecuteJsonPutWithHeaders("/auth/facility", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFacilityInfoResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kurum konumunun harita görünürlüğünü ve bildirim alıcısı olarak seçilebilirliğini günceller.
     */
    suspend fun UpdateFacilityMapVisibility(
        facilityId: String = "",
        isMapVisible: Boolean
    ): NetworkResult<ApiFacilityInfoResponse> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "facilityId" to facilityId.ifBlank { null },
            "isMapVisible" to isMapVisible
        )
        when (val result = ExecuteJsonPutWithHeaders("/auth/facility/map-visibility", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFacilityInfoResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * İlk kayıt sonrası kurum konum ve adres değişikliğini Root onayına gönderir.
     */
    suspend fun RequestFacilityLocationChange(
        facilityId: String = "",
        province: String,
        district: String,
        address: String,
        latitude: Double,
        longitude: Double,
        changeReason: String = ""
    ): NetworkResult<ApiFacilityLocationChangeSubmitResponse> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "facilityId" to facilityId.ifBlank { null },
            "province" to province,
            "district" to district,
            "address" to address,
            "latitude" to latitude,
            "longitude" to longitude,
            "changeReason" to changeReason
        )
        when (val result = ExecuteJsonPostWithHeaders("/auth/facility/location-change-request", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFacilityLocationChangeSubmitResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Root/Admin için kurum konum değişiklik taleplerini listeler.
     */
    suspend fun GetAdminLocationChangeRequests(
        statusFilter: String? = null,
        adminApiKey: String? = null
    ): NetworkResult<ApiFacilityLocationChangeRequestsResponse> = withContext(Dispatchers.IO) {
        val headers = BuildAdminHeaders(adminApiKey)
        val path = if (!statusFilter.isNullOrBlank()) {
            "/admin/location-change-requests?statusFilter=${EncodeParam(statusFilter)}"
        } else {
            "/admin/location-change-requests"
        }
        when (val result = ExecuteGetWithHeaders(path, headers)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFacilityLocationChangeRequestsResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Root/Admin olarak kurum konum değişiklik talebini onaylar veya reddeder.
     */
    suspend fun ReviewAdminLocationChangeRequest(
        requestId: String,
        action: String,
        adminResponseNote: String,
        adminId: String = "admin_master",
        adminApiKey: String? = null
    ): NetworkResult<ApiFacilityLocationChangeReviewResponse> = withContext(Dispatchers.IO) {
        val headers = BuildAdminHeaders(adminApiKey)
        val jsonBody = JsonCodec.BuildObject(
            "action" to action,
            "adminResponseNote" to adminResponseNote,
            "adminId" to adminId
        )
        val encodedRequestId = EncodeParam(requestId)
        when (val result = ExecuteJsonPostWithHeaders("/admin/location-change-requests/$encodedRequestId/review", jsonBody, headers)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFacilityLocationChangeReviewResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kurum adres ve iletişimini günceller (PUT /auth/facility/contact).
     */
    suspend fun UpdateFacilityContact(
        facilityId: String = "",
        phone: String,
        email: String,
        address: String,
        workingHours: String? = null
    ): NetworkResult<ApiFacilityInfoResponse> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "facilityId" to facilityId.ifBlank { null },
            "phone" to phone,
            "email" to email,
            "address" to address,
            "workingHours" to workingHours
        )
        when (val result = ExecuteJsonPutWithHeaders("/auth/facility/contact", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFacilityInfoResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Tesis aktif operasyon ve sağlık kontrollerini getirir (GET /auth/facility/operations).
     */
    suspend fun GetFacilityOperations(): NetworkResult<ApiFacilityOperationsResponse> = withContext(Dispatchers.IO) {
        when (val result = ExecuteGetWithHeaders("/auth/facility/operations")) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFacilityOperationsResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Şifre değiştirir (PUT /auth/change-password).
     */
    suspend fun ChangePassword(
        userId: String = "",
        currentPassword: String,
        newPassword: String
    ): NetworkResult<ApiChangePasswordResponse> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "userId" to userId.ifBlank { null },
            "currentPassword" to currentPassword,
            "newPassword" to newPassword
        )
        when (val result = ExecuteJsonPutWithHeaders("/auth/change-password", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiChangePasswordResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Bildirim tercihlerini getirir (GET /auth/notification-preferences).
     */
    suspend fun GetNotificationPreferences(
        userId: String = ""
    ): NetworkResult<ApiNotificationPreferencesResponse> = withContext(Dispatchers.IO) {
        val endpoint = if (userId.isNotBlank()) {
            "/auth/notification-preferences?userId=${EncodeParam(userId)}"
        } else {
            "/auth/notification-preferences"
        }
        when (val result = ExecuteGetWithHeaders(endpoint)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiNotificationPreferencesResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Bildirim tercihlerini günceller (PUT /auth/notification-preferences).
     */
    suspend fun UpdateNotificationPreferences(
        userId: String = "",
        smsEnabled: Boolean,
        emailEnabled: Boolean,
        pushEnabled: Boolean,
        strayAlertsEnabled: Boolean
    ): NetworkResult<ApiNotificationPreferencesResponse> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "userId" to userId.ifBlank { null },
            "smsEnabled" to smsEnabled,
            "emailEnabled" to emailEnabled,
            "pushEnabled" to pushEnabled,
            "strayAlertsEnabled" to strayAlertsEnabled
        )
        when (val result = ExecuteJsonPutWithHeaders("/auth/notification-preferences", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiNotificationPreferencesResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Sıkça Sorulan Soruları getirir (GET /support/faqs).
     */
    suspend fun GetFaqs(category: String? = null): NetworkResult<List<ApiFaqItem>> = withContext(Dispatchers.IO) {
        val queryString = if (!category.isNullOrBlank()) "?category=${EncodeParam(category)}" else ""
        when (val result = ExecuteGetWithHeaders("/support/faqs$queryString")) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiFaqListResponse.FromJsonString(body).faqs
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Destek talebi oluşturur (POST /support/ticket).
     */
    suspend fun CreateSupportTicket(
        userId: String = "",
        userEmail: String = "",
        category: String = "general",
        subject: String,
        message: String
    ): NetworkResult<ApiSupportTicketResponse> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "userId" to userId.ifBlank { null },
            "userEmail" to userEmail.ifBlank { null },
            "category" to category,
            "subject" to subject,
            "message" to message
        )
        when (val result = ExecuteJsonPost("/support/ticket", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiSupportTicketResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Resmi rapor verisini dışa aktarır (GET /records/export-report).
     */
    suspend fun ExportReport(region: String = "Osmangazi / Bursa"): NetworkResult<ApiReportExportResponse> = withContext(Dispatchers.IO) {
        when (val result = ExecuteGetWithHeaders("/records/export-report?region=${EncodeParam(region)}")) {
            is NetworkResult.Success -> ParseResult(result.data, ApiReportExportResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    // =========================================================================
    // HAYVAN TAKİP, BİLDİRİMLER, YANITLAR & 5 KM YAKIN KAYITLAR
    // =========================================================================

    /**
     * Hayvanı durum/sağlık takibine alır (POST /animals/{animalId}/follow).
     */
    suspend fun FollowAnimal(
        animalId: String,
        species: String? = null,
        animalName: String? = null
    ): NetworkResult<ApiFollowActionResponse> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "species" to species,
            "animalName" to animalName
        )
        val encodedId = EncodeParam(animalId.trim())
        when (val result = ExecuteJsonPost("/animals/$encodedId/follow", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFollowActionResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Hayvan takibini sonlandırır (DELETE /animals/{animalId}/follow).
     */
    suspend fun UnfollowAnimal(
        animalId: String
    ): NetworkResult<ApiFollowActionResponse> = withContext(Dispatchers.IO) {
        val encodedId = EncodeParam(animalId.trim())
        when (val result = ExecuteDeleteWithHeaders("/animals/$encodedId/follow")) {
            is NetworkResult.Success -> ParseResult(result.data, ApiFollowActionResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Takip edilen hayvanların güncel durum listesini getirir (GET /users/me/followed-animals).
     */
    suspend fun GetFollowedAnimals(): NetworkResult<List<ApiFollowedAnimalItem>> = withContext(Dispatchers.IO) {
        when (val result = ExecuteGetWithHeaders("/users/me/followed-animals")) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiFollowedAnimalsResponse.FromJsonString(body).animals
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Seçilen birden çok hayvanı tek istekte toplu takibe alır veya takipten çıkarır (POST /animals/follow/bulk).
     */
    suspend fun BulkFollowAnimals(
        items: List<ApiBulkFollowAnimalItem>,
        action: String = "follow"
    ): NetworkResult<ApiBulkFollowAnimalsResponse> = withContext(Dispatchers.IO) {
        val serializedItems = items.joinToString(prefix = "[", postfix = "]", separator = ",") { item ->
            JsonCodec.BuildObject(
                "animalId" to item.animalId.trim(),
                "species" to item.species?.trim()?.lowercase(),
                "animalName" to item.animalName?.trim()
            )
        }
        val cleanAction = action.trim().lowercase().ifBlank { "follow" }
        val jsonBody = "{\"items\":$serializedItems,\"action\":\"$cleanAction\"}"
        when (val result = ExecuteJsonPost("/animals/follow/bulk", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiBulkFollowAnimalsResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kullanıcının profil bildirimlerini ve okunmamış sayısını getirir (GET /users/me/notifications).
     */
    suspend fun GetUserNotifications(): NetworkResult<ApiUserNotificationsResponse> = withContext(Dispatchers.IO) {
        when (val result = ExecuteGetWithHeaders("/users/me/notifications")) {
            is NetworkResult.Success -> ParseResult(result.data, ApiUserNotificationsResponse::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Belirli bir profil bildirimini okundu işaretler.
     */
    suspend fun MarkNotificationRead(notificationId: String): NetworkResult<String> = withContext(Dispatchers.IO) {
        ExecuteJsonPost("/users/me/notifications/${EncodeParam(notificationId)}/read", "{}")
    }

    /**
     * Tüm profil bildirimlerini okundu işaretler.
     */
    suspend fun MarkAllNotificationsRead(): NetworkResult<String> = withContext(Dispatchers.IO) {
        ExecuteJsonPost("/users/me/notifications/read-all", "{}")
    }

    /**
     * Kullanıcının geçmişte yaptığı harita bildirimlerini ve kurumsal cevaplarını getirir (GET /map/my-points).
     */
    suspend fun GetMyMapPoints(): NetworkResult<List<ApiMyMapPointItem>> = withContext(Dispatchers.IO) {
        when (val result = ExecuteGetWithHeaders("/map/my-points")) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiMyMapPointsResponse.FromJsonString(body).items
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Tek bir harita bildirimine ait kurumsal cevapları getirir (GET /map/focus-points/{pointId}/replies).
     */
    suspend fun GetMapPointReplies(pointId: String): NetworkResult<List<ApiMapPointReplyItem>> = withContext(Dispatchers.IO) {
        when (val result = ExecuteGetWithHeaders("/map/focus-points/${EncodeParam(pointId)}/replies")) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiMapPointRepliesResponse.FromJsonString(body).replies
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Kurumsal hesabın harita bildirimine resmi cevap eklemesini sağlar (POST /map/focus-points/{pointId}/replies).
     */
    suspend fun AddMapPointReply(
        pointId: String,
        replyMessage: String,
        statusUpdate: String = ""
    ): NetworkResult<ApiMapPointReplyItem> = withContext(Dispatchers.IO) {
        val jsonBody = JsonCodec.BuildObject(
            "replyMessage" to replyMessage,
            "statusUpdate" to statusUpdate
        )
        when (val result = ExecuteJsonPost("/map/focus-points/${EncodeParam(pointId)}/replies", jsonBody)) {
            is NetworkResult.Success -> ParseResult(result.data, ApiMapPointReplyItem::FromJsonString)
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    /**
     * Belirtilen konum ve 5 km yarıçap içindeki kayıtlı hayvanları detaylarıyla getirir (GET /animals/nearby).
     */
    suspend fun GetNearbyAnimals(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 5.0,
        species: String? = null
    ): NetworkResult<List<ApiNearbyAnimalItem>> = withContext(Dispatchers.IO) {
        val speciesQuery = if (!species.isNullOrBlank()) "&species=${EncodeParam(species)}" else ""
        val endpoint = "/animals/nearby?latitude=$latitude&longitude=$longitude&radiusKm=$radiusKm$speciesQuery"
        when (val result = ExecuteGetWithHeaders(endpoint)) {
            is NetworkResult.Success -> ParseResult(result.data) { body ->
                ApiNearbyAnimalsResponse.FromJsonString(body).animals
            }
            is NetworkResult.Error -> result
            is NetworkResult.Failure -> result
        }
    }

    private inline fun <T> ParseResult(rawBody: String, parser: (String) -> T): NetworkResult<T> {
        return try {
            NetworkResult.Success(parser(rawBody))
        } catch (parseException: Exception) {
            NetworkResult.Failure(parseException)
        }
    }

    private fun ReadHttpResponse(connection: HttpURLConnection, candidateBase: String): NetworkResult<String> {
        val responseCode = connection.responseCode
        cachedWorkingBaseUrl = candidateBase
        val inputStream = if (responseCode in HTTP_OK_START..HTTP_OK_END) {
            connection.inputStream
        } else {
            connection.errorStream ?: connection.inputStream
        }

        val responseBody = if (inputStream != null) {
            BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8)).use { reader ->
                reader.readText()
            }
        } else {
            ""
        }

        return if (responseCode in HTTP_OK_START..HTTP_OK_END) {
            NetworkResult.Success(responseBody)
        } else {
            val detailMessage = SimpleJsonParser(responseBody).GetString("detail")
            val errorMessage = if (detailMessage.isNotBlank()) detailMessage else responseBody.ifBlank { "HTTP Hatası: $responseCode" }
            NetworkResult.Error(responseCode, errorMessage)
        }
    }

    /**
     * Standart JSON gövdeli HTTP POST isteği yürütür.
     */
    private fun ExecuteJsonPost(
        endpoint: String,
        jsonBody: String
    ): NetworkResult<String> {
        return ExecuteJsonRequestWithHeaders("POST", endpoint, jsonBody, emptyMap())
    }

    /**
     * Özel başlıklar destekli HTTP GET isteği yürütür.
     */
    private fun ExecuteGetWithHeaders(
        endpoint: String,
        headers: Map<String, String> = emptyMap()
    ): NetworkResult<String> {
        return ExecuteMethodWithoutBody("GET", endpoint, headers)
    }

    /**
     * Özel başlıklar destekli HTTP DELETE isteği yürütür.
     */
    private fun ExecuteDeleteWithHeaders(
        endpoint: String,
        headers: Map<String, String> = emptyMap()
    ): NetworkResult<String> {
        return ExecuteMethodWithoutBody("DELETE", endpoint, headers)
    }

    /**
     * Gövdesiz HTTP GET / DELETE istekleri için ortak çok-adaylı (failover) yürütücü.
     */
    private fun ExecuteMethodWithoutBody(
        method: String,
        endpoint: String,
        headers: Map<String, String> = emptyMap()
    ): NetworkResult<String> {
        val targetBases = GetOrderedCandidateBases()
        val requestHeaders = BuildAuthHeaders(headers)
        var lastException: Exception? = null

        for (candidateBase in targetBases) {
            var connection: HttpURLConnection? = null
            try {
                val sanitizedBase = candidateBase.trimEnd('/')
                val targetUrl = URL("$sanitizedBase$endpoint")
                val isSingleAttempt = targetBases.size == 1
                val connectTimeoutMs = if (isSingleAttempt) timeoutMilliseconds else CANDIDATE_CONNECT_TIMEOUT_MS

                connection = (targetUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = connectTimeoutMs
                    readTimeout = timeoutMilliseconds
                    doInput = true
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                    requestHeaders.forEach { (headerKey, headerValue) ->
                        setRequestProperty(headerKey, headerValue)
                    }
                }
                return ReadHttpResponse(connection, candidateBase)
            } catch (exception: Exception) {
                lastException = exception
            } finally {
                connection?.disconnect()
            }
        }
        return NetworkResult.Failure(lastException ?: java.io.IOException("Hiçbir sunucu adresine bağlanılamadı."))
    }

    /**
     * Özel başlıklar destekli JSON HTTP POST isteği yürütür.
     */
    private fun ExecuteJsonPostWithHeaders(
        endpoint: String,
        jsonBody: String,
        headers: Map<String, String> = emptyMap(),
        readTimeoutMs: Int = timeoutMilliseconds
    ): NetworkResult<String> {
        return ExecuteJsonRequestWithHeaders("POST", endpoint, jsonBody, headers, readTimeoutMs)
    }

    /**
     * Özel başlıklar ve aday sunucu önbelleği destekli JSON HTTP PUT isteği yürütür.
     */
    private fun ExecuteJsonPutWithHeaders(
        endpoint: String,
        jsonBody: String,
        headers: Map<String, String> = emptyMap(),
        readTimeoutMs: Int = timeoutMilliseconds
    ): NetworkResult<String> {
        return ExecuteJsonRequestWithHeaders("PUT", endpoint, jsonBody, headers, readTimeoutMs)
    }

    /**
     * POST ve PUT JSON istekleri için ortak çok-adaylı (failover) HTTP yürütücü.
     */
    private fun ExecuteJsonRequestWithHeaders(
        method: String,
        endpoint: String,
        jsonBody: String,
        headers: Map<String, String> = emptyMap(),
        readTimeoutMs: Int = timeoutMilliseconds
    ): NetworkResult<String> {
        val targetBases = GetOrderedCandidateBases()
        val requestHeaders = BuildAuthHeaders(headers)
        var lastException: Exception? = null

        for (candidateBase in targetBases) {
            var connection: HttpURLConnection? = null
            try {
                val sanitizedBase = candidateBase.trimEnd('/')
                val targetUrl = URL("$sanitizedBase$endpoint")
                val isSingleAttempt = targetBases.size == 1
                val connectTimeoutMs = if (isSingleAttempt) timeoutMilliseconds else CANDIDATE_CONNECT_TIMEOUT_MS

                connection = (targetUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    doOutput = true
                    doInput = true
                    useCaches = false
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                    requestHeaders.forEach { (headerKey, headerValue) ->
                        setRequestProperty(headerKey, headerValue)
                    }
                }

                val outputBytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
                connection.outputStream.use { outputStream ->
                    outputStream.write(outputBytes)
                    outputStream.flush()
                }

                return ReadHttpResponse(connection, candidateBase)
            } catch (exception: Exception) {
                lastException = exception
            } finally {
                connection?.disconnect()
            }
        }
        return NetworkResult.Failure(lastException ?: java.io.IOException("Hiçbir sunucu adresine bağlanılamadı."))
    }
}
