package com.zooid.app.ui.components.home

import java.util.Locale
import kotlin.math.abs

private const val FALLBACK_NUMERIC_ID_MIN = 10_000_000L
private const val FALLBACK_NUMERIC_ID_SPAN = 90_000_000L
private val NON_SAFE_AVATAR_KEY_REGEX = Regex("[^a-z0-9_-]+")

/**
 * Kullanıcı kimliğini öneksiz (`#`, `usr_`, `USR-`, `FAC-` olmadan) yalnızca rakamlardan oluşan
 * gösterim dizgesine dönüştürür. Sunucudan eski alfanümerik kimlik gelirse kararlı 8 haneli sayı üretir.
 */
fun FormatPureNumericUserId(rawUserId: String?, fallbackSeed: String = ""): String {
    val cleanedInput = (rawUserId ?: "")
        .trim()
        .removePrefix("#")
        .replace(Regex("^(?i)(usr_|usr-|fac_|fac-)"), "")
        .trim()

    if (cleanedInput.length >= 6 && cleanedInput.all { charItem -> charItem.isDigit() }) {
        return cleanedInput
    }

    val extractedDigits = cleanedInput.filter { charItem -> charItem.isDigit() }
    if (extractedDigits.length >= 6) {
        return extractedDigits
    }

    val seedText = cleanedInput.ifBlank { fallbackSeed.trim().lowercase(Locale.ROOT) }.ifBlank { "10000001" }
    var rollingHash = 17L
    seedText.forEach { character ->
        rollingHash = rollingHash * 31L + character.code.toLong()
    }
    val numericCode = FALLBACK_NUMERIC_ID_MIN + (abs(rollingHash) % FALLBACK_NUMERIC_ID_SPAN)
    return numericCode.toString()
}

/**
 * Hesaba özel yerel avatar dosya yolunu (`avatars/<prefix>_<safeKey>.jpg`) üretir.
 * Misafir modunda diskten hiçbir önceki hesabın görselinin okunmaması için `null` döner.
 */
fun BuildScopedAvatarFileName(
    prefix: String,
    savedUserId: String?,
    savedEmail: String?,
    isGuestMode: Boolean
): String? {
    if (isGuestMode) {
        return null
    }
    val rawKey = savedUserId
        ?.trim()
        ?.takeIf { it.isNotBlank() && !it.equals("FAC-LOCAL", ignoreCase = true) }
        ?: savedEmail?.trim()?.takeIf { it.isNotBlank() }
        ?: return null

    val sanitizedKey = rawKey
        .lowercase(Locale.ROOT)
        .replace(NON_SAFE_AVATAR_KEY_REGEX, "_")
        .trim('_')
        .take(48)
        .ifBlank { return null }

    return "avatars/${prefix}_${sanitizedKey}.jpg"
}
