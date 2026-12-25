package com.ferefit.libre.module

import com.ferefit.libre.module.ai.AssistantSnapshot
import com.ferefit.libre.module.ai.LocalAssistant
import com.ferefit.libre.module.ai.OfflineTranslator
import com.ferefit.libre.module.ai.TranslateLanguage
import com.ferefit.libre.module.maps.GeoMath
import com.ferefit.libre.module.prayer.PrayerCalculator
import com.ferefit.libre.module.prayer.QiblaCalculator
import com.ferefit.libre.module.women.CycleCalculator
import com.ferefit.libre.module.women.CycleSettings
import com.ferefit.libre.protocol.WatchNotificationCodec
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleLogicTest {
    @Test
    fun notificationCodecFormatsAndMapsPackages() {
        assertEquals(5, WatchNotificationCodec.flagForPackage("com.whatsapp"))
        assertEquals(2, WatchNotificationCodec.flagForPackage("com.tencent.mm"))
        assertEquals(1, WatchNotificationCodec.flagForPackage("com.android.mms"))
        assertEquals(7, WatchNotificationCodec.flagForPackage("com.twitter.android"))
        assertEquals(3, WatchNotificationCodec.flagForPackage("com.tencent.mobileqq"))
        assertEquals(6, WatchNotificationCodec.flagForPackage("com.facebook.katana"))
        assertEquals(4, WatchNotificationCodec.flagForPackage("com.alibaba.android.rimet"))
        assertEquals(8, WatchNotificationCodec.flagForPackage("com.ejemplo.app"))

        assertEquals(
            "Aviso:Hola mundo",
            WatchNotificationCodec.formatMessage(" Aviso ", "Hola\u2005mundo\n"),
        )
        assertNull(WatchNotificationCodec.formatMessage("", "texto"))
        assertNull(WatchNotificationCodec.formatMessage("título", "   "))
        assertTrue(WatchNotificationCodec.frames("com.whatsapp", "", "texto").isEmpty())

        val frames = WatchNotificationCodec.frames("com.whatsapp", "Aviso", "Hola")
        assertEquals(1, frames.size)
        assertEquals(0x73.toByte(), frames[0][0])
        assertEquals(5.toByte(), frames[0][2])
        assertEquals("Aviso:Hola", frames[0].copyOfRange(3, frames[0].size).toString(Charsets.UTF_8))
    }

    @Test
    fun prayerTimesAreOrderedAndPlausible() {
        val method = PrayerCalculator.method("MWL")
        val times = PrayerCalculator.calculate(
            year = 2026,
            month = 3,
            day = 20,
            latitude = 0.0,
            longitude = 0.0,
            timeZoneOffsetHours = 0.0,
            method = method,
        )
        fun minutes(value: String): Int {
            val (h, m) = value.split(":").map { it.toInt() }
            return h * 60 + m
        }
        val ordered = listOf(times.fajr, times.sunrise, times.dhuhr, times.asr, times.maghrib, times.isha)
        ordered.forEach { assertTrue(Regex("\\d{2}:\\d{2}").matches(it)) }
        ordered.zipWithNext().forEach { (first, second) ->
            assertTrue("$first debe ser anterior a $second", minutes(first) < minutes(second))
        }
        val dhuhr = minutes(times.dhuhr)
        assertTrue("Dhuhr inesperado: ${times.dhuhr}", dhuhr in 12 * 60..12 * 60 + 20)
        assertTrue(PrayerCalculator.method("UMM_AL_QURA").ishaIntervalMinutes == 90)
    }

    @Test
    fun qiblaBearingPointsTowardsMecca() {
        // Desde Madrid la qibla mira aproximadamente al este-sureste.
        val madrid = QiblaCalculator.direction(40.4168, -3.7038)
        assertTrue("Madrid: $madrid", madrid in 95..110)
        // Desde Londres, algo más al sureste.
        val london = QiblaCalculator.direction(51.5074, -0.1278)
        assertTrue("Londres: $london", london in 115..125)
        val normalized = Math.floorMod(0, 360)
        assertEquals(0, normalized)
    }

    @Test
    fun geoMathComputesDistanceBearingAndParsesCoordinates() {
        val distance = GeoMath.distanceMeters(40.4168, -3.7038, 41.3874, 2.1686)
        assertTrue("Distancia Madrid-Barcelona: $distance", abs(distance - 505_000.0) < 8_000.0)
        val bearing = GeoMath.bearingDegrees(40.4168, -3.7038, 41.3874, 2.1686)
        assertTrue("Rumbo: $bearing", bearing in 70.0..85.0)
        assertEquals("N", GeoMath.compassLabel(0.0))
        assertEquals("E", GeoMath.compassLabel(90.0))
        assertEquals("SO", GeoMath.compassLabel(225.0))
        assertEquals(40.4168 to -3.7038, GeoMath.parseCoordinates("40.4168, -3.7038"))
        assertNull(GeoMath.parseCoordinates("95, 0"))
        assertNull(GeoMath.parseCoordinates("solo texto"))
    }

    @Test
    fun cyclePredictionAndLogsMath() {
        val settings = CycleSettings(
            lastPeriodStart = LocalDate.of(2026, 1, 1),
            periodLength = 5,
            cycleLength = 28,
        )
        val prediction = CycleCalculator.predict(settings, LocalDate.of(2026, 1, 10))!!
        assertEquals(LocalDate.of(2026, 1, 29), prediction.periodStart)
        assertEquals(LocalDate.of(2026, 2, 2), prediction.periodEnd)
        assertEquals(LocalDate.of(2026, 1, 15), prediction.ovulationDay)
        assertEquals(LocalDate.of(2026, 1, 10), prediction.fertileStart)
        assertEquals(LocalDate.of(2026, 1, 16), prediction.fertileEnd)
        assertEquals(10, CycleCalculator.cycleDay(settings, LocalDate.of(2026, 1, 10)))

        val sameDay = CycleCalculator.predict(settings, LocalDate.of(2026, 1, 29))!!
        assertEquals(LocalDate.of(2026, 1, 29), sameDay.periodStart)
        val upcoming = CycleCalculator.upcomingCycles(settings, LocalDate.of(2026, 1, 10), 3)
        assertEquals(
            listOf(LocalDate.of(2026, 1, 29), LocalDate.of(2026, 2, 26), LocalDate.of(2026, 3, 26)),
            upcoming.map { it.periodStart },
        )
        assertNull(CycleCalculator.predict(CycleSettings(), LocalDate.of(2026, 1, 10)))
    }

    @Test
    fun offlineTranslatorAndAssistantAnswerLocally() {
        assertEquals(
            "Hello",
            OfflineTranslator.translate("Hola", TranslateLanguage.SPANISH, TranslateLanguage.ENGLISH),
        )
        assertEquals(
            "Buenos días",
            OfflineTranslator.translate("Good morning", TranslateLanguage.ENGLISH, TranslateLanguage.SPANISH),
        )
        assertEquals(
            "Hello friend",
            OfflineTranslator.translate("Hola amigo", TranslateLanguage.SPANISH, TranslateLanguage.ENGLISH),
        )
        assertEquals(
            "Gracias!",
            OfflineTranslator.translate("Thank you!", TranslateLanguage.ENGLISH, TranslateLanguage.SPANISH),
        )

        val snapshot = AssistantSnapshot(
            userName = "Ana",
            steps = 5000,
            heartRate = 72,
            spo2 = 98,
            batteryPercent = 80,
            connected = true,
            locationLabel = "Madrid",
            dailyGoalSteps = 8000,
            now = LocalDateTime.of(2026, 12, 25, 10, 30),
        )
        assertTrue(LocalAssistant.respond("¿Qué hora es?", snapshot).contains("10:30"))
        assertTrue(LocalAssistant.respond("¿Cuántos pasos llevo?", snapshot).contains("5000"))
        assertTrue(LocalAssistant.respond("¿Cuál es mi pulso?", snapshot).contains("72"))
        assertTrue(LocalAssistant.respond("¿Dónde estoy?", snapshot).contains("Madrid"))
    }
}
