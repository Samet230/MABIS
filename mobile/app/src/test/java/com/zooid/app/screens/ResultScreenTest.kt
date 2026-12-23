package com.zooid.app.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * ResultScreen durum ve sunum mantığı birim testleri (FR-07, FR-08, FR-15).
 */
class ResultScreenTest {

    @Test
    fun testConfidenceScoreNormalizationAndThresholding() {
        val score = 0.885
        val threshold = 0.0106

        val normalizedScore = (score * 100.0).coerceIn(0.0, 100.0)
        val normalizedThreshold = (threshold * 100.0).coerceIn(0.0, 100.0)
        val isAboveThreshold = score >= threshold

        assertEquals(88.5, normalizedScore, 1e-2)
        assertEquals(1.06, normalizedThreshold, 1e-2)
        assertTrue(isAboveThreshold)

        // Düşük skor / Bilinmeyen hayvan durumu
        val lowScore = 0.005
        assertFalse(lowScore >= threshold)
    }

    @Test
    fun testModeTitleResolution() {
        fun resolveTitle(mode: String): String = when (mode.lowercase(Locale.ROOT)) {
            "identify" -> "1:N Tanıma Sonucu"
            "verify" -> "1:1 Doğrulama Sonucu"
            "register" -> "Kayıt Özeti"
            else -> "Biyometrik Sonuç"
        }

        assertEquals("1:N Tanıma Sonucu", resolveTitle("identify"))
        assertEquals("1:1 Doğrulama Sonucu", resolveTitle("verify"))
        assertEquals("Kayıt Özeti", resolveTitle("register"))
        assertEquals("Biyometrik Sonuç", resolveTitle("unknown_mode"))
    }

    @Test
    fun testSpeciesTranslation() {
        fun translateSpecies(species: String): String = when (species.lowercase(Locale.ROOT)) {
            "cattle" -> "Sığır"
            "dog" -> "Köpek"
            "cat" -> "Kedi"
            else -> species
        }

        assertEquals("Sığır", translateSpecies("cattle"))
        assertEquals("Köpek", translateSpecies("dog"))
        assertEquals("Kedi", translateSpecies("cat"))
        assertEquals("horse", translateSpecies("horse"))
    }

    @Test
    fun testResolveRegistrationRejectionTitleForMixedAnimals() {
        val mixedTitle = ResolveRegistrationRejectionTitle(
            statusMessage = "Kayıt reddedildi: 3. fotoğraf diğer karelerle aynı hayvana ait görünmüyor.",
            rejectionReasons = listOf("Kare #3 diğer fotoğraflarla aynı hayvana ait görünmüyor.")
        )
        assertEquals("Farklı Hayvan Fotoğrafları Tespit Edildi", mixedTitle)

        val allDifferentTitle = ResolveRegistrationRejectionTitle(
            statusMessage = "Kayıt reddedildi: Yüklenen fotoğraflar farklı hayvanlara ait görünüyor.",
            rejectionReasons = emptyList()
        )
        assertEquals("Farklı Hayvan Fotoğrafları Tespit Edildi", allDifferentTitle)

        val blurTitle = ResolveRegistrationRejectionTitle(
            statusMessage = "Kayıt reddedildi: Yalnızca 1/3 kaliteli kare sağlandı.",
            rejectionReasons = listOf("Görüntü bulanık / netlik yetersiz.")
        )
        assertEquals("Biyometrik Kayıt Başarısız", blurTitle)
    }
}
