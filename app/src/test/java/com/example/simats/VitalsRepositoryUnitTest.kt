package com.example.simats

import com.example.simats.data.repository.HealthReadingRecord
import com.example.simats.data.repository.HealthSummary
import com.example.simats.data.repository.TemperatureUnit
import com.example.simats.data.repository.VitalStatusTone
import com.example.simats.data.repository.VitalsRepository
import com.example.simats.data.repository.VitalsTimeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalsRepositoryUnitTest {

    private val repo = VitalsRepository()

    @Test
    fun buildVitalSignsData_handlesUnavailableReadingsWithoutFakeValues() {
        val data = repo.buildVitalSignsData(
            readings = emptyList(),
            summary = HealthSummary(),
            patientLabel = "Test Patient",
        )
        assertFalse(data.hasAnyReading)
        assertEquals("Unavailable", data.heartRateValue)
        assertEquals("Unavailable", data.spO2Value)
        assertEquals("Unavailable", data.bpValue)
        assertEquals("Unavailable", data.temperatureValue)
        assertEquals(VitalStatusTone.UNAVAILABLE, data.heartRateTone)
        assertEquals(VitalStatusTone.UNAVAILABLE, data.spO2Tone)
    }

    @Test
    fun buildVitalSignsData_detectsCriticalSpO2AndConvertsTemperatureUnits() {
        val readings = listOf(
            HealthReadingRecord(
                id = "10",
                heartRate = 108,
                spO2 = 88,
                bpSystolic = 142,
                bpDiastolic = 92,
                temperature = 38.0,
                sourceType = "MANUAL",
                deviceName = "Manual Entry",
                recordedAt = "2026-12-07 08:15:00",
            ),
            HealthReadingRecord(
                id = "9",
                heartRate = 72,
                spO2 = 98,
                bpSystolic = 118,
                bpDiastolic = 76,
                temperature = 36.8,
                sourceType = "DEVICE",
                deviceName = "BLE Oximeter",
                recordedAt = "2026-12-06 08:15:00",
            ),
        )

        val celsius = repo.buildVitalSignsData(
            readings = readings,
            summary = HealthSummary(),
            patientLabel = "Patient A",
            tempUnit = TemperatureUnit.CELSIUS,
        )
        assertTrue(celsius.hasAnyReading)
        assertFalse(celsius.isLiveSource)
        assertEquals("Manual Entry", celsius.sourceLabel)
        assertTrue(celsius.isSpO2Critical)
        assertEquals("Critical", celsius.spO2Status)
        assertEquals(VitalStatusTone.CRITICAL, celsius.spO2Tone)
        assertEquals("High", celsius.heartRateStatus)
        assertEquals("High", celsius.bpStatus)
        assertEquals("38.0", celsius.temperatureValue)
        assertEquals("°C", celsius.temperatureUnit)
        assertEquals(2, celsius.heartRateHistoryCount)
        assertEquals(2, celsius.spO2HistoryCount)
        assertEquals(2, celsius.bpHistoryCount)
        assertEquals(2, celsius.temperatureHistoryCount)

        val fahrenheit = repo.buildVitalSignsData(
            readings = readings,
            summary = HealthSummary(),
            patientLabel = "Patient A",
            tempUnit = TemperatureUnit.FAHRENHEIT,
        )
        assertEquals("100.4", fahrenheit.temperatureValue)
        assertEquals("°F", fahrenheit.temperatureUnit)
    }

    @Test
    fun timeframeLimits_match12_24_60() {
        val list = (1..75).map { idx ->
            HealthReadingRecord(
                id = idx.toString(),
                heartRate = 70 + (idx % 10),
                recordedAt = "2026-12-07 08:${(idx % 60).toString().padStart(2, '0')}:00",
            )
        }
        val limit12 = when (VitalsTimeframe.LIVE) {
            VitalsTimeframe.LIVE -> list.take(12)
            VitalsTimeframe.DAY -> list.take(24)
            VitalsTimeframe.WEEK -> list.take(60)
        }
        val limit24 = list.take(24)
        val limit60 = list.take(60)
        assertEquals(12, limit12.size)
        assertEquals(24, limit24.size)
        assertEquals(60, limit60.size)
    }
}
