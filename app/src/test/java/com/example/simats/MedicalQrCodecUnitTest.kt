package com.example.simats

import com.example.simats.data.repository.CaregiverNavSection
import com.example.simats.data.repository.MedicalQrCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicalQrCodecUnitTest {

    private val sampleToken = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

    @Test
    fun buildQrPayloadContainsOnlySchemeAndOpaqueToken() {
        val payload = MedicalQrCodec.buildQrPayload(sampleToken.uppercase())
        assertEquals("safefall://medical?token=$sampleToken", payload)
        assertFalse(payload.contains("@"))
        assertFalse(payload.contains("blood", ignoreCase = true))
        assertFalse(payload.contains("diagnosis", ignoreCase = true))
    }

    @Test
    fun extractTokenParsesValidSchemesAndRejectsMalformedPayloads() {
        assertEquals(sampleToken, MedicalQrCodec.extractTokenFromQrPayload("safefall://medical?token=$sampleToken"))
        assertEquals(sampleToken, MedicalQrCodec.extractTokenFromQrPayload("https://example.org/scan?foo=1&token=$sampleToken&bar=2"))
        assertEquals(sampleToken, MedicalQrCodec.extractTokenFromQrPayload(sampleToken.uppercase()))

        assertNull(MedicalQrCodec.extractTokenFromQrPayload(""))
        assertNull(MedicalQrCodec.extractTokenFromQrPayload("safefall://medical?token=short123"))
        assertNull(MedicalQrCodec.extractTokenFromQrPayload("{\"name\":\"Alice\",\"blood\":\"O+\"}"))
        assertNull(MedicalQrCodec.extractTokenFromQrPayload("safefall://medical?token=' OR 1=1--"))
    }

    @Test
    fun classifyAppointmentStatusMarksPastUpcomingAsMissed() {
        assertEquals("MISSED", MedicalQrCodec.classifyAppointmentStatus("2026-12-01", "UPCOMING", "2026-12-08"))
        assertEquals("UPCOMING", MedicalQrCodec.classifyAppointmentStatus("2026-12-08", "UPCOMING", "2026-12-08"))
        assertEquals("UPCOMING", MedicalQrCodec.classifyAppointmentStatus("2026-12-15", "UPCOMING", "2026-12-08"))
        assertEquals("COMPLETED", MedicalQrCodec.classifyAppointmentStatus("2026-12-01", "COMPLETED", "2026-12-08"))
    }

    @Test
    fun caregiverNavIncludesMedicalScannerSection() {
        assertTrue(CaregiverNavSection.entries.any { it == CaregiverNavSection.MEDICAL_SCANNER })
    }
}
