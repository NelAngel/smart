package com.ferefit.libre.module.prayer

import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class PrayerMethod(
    val id: String,
    val name: String,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaIntervalMinutes: Int? = null,
    val asrFactor: Double = 1.0,
)

data class PrayerTimes(
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String,
) {
    fun entries(): List<Pair<String, String>> = listOf(
        "Fajr" to fajr,
        "Amanecer" to sunrise,
        "Dhuhr" to dhuhr,
        "Asr" to asr,
        "Maghrib" to maghrib,
        "Isha" to isha,
    )
}

object PrayerCalculator {
    val methods: List<PrayerMethod> = listOf(
        PrayerMethod("MWL", "Liga Mundial Musulmana", -18.0, -17.0),
        PrayerMethod("ISNA", "ISNA (Norteamérica)", -15.0, -15.0),
        PrayerMethod("EGYPT", "Egipto", -19.5, -17.5),
        PrayerMethod("KARACHI", "Karachi", -18.0, -18.0),
        PrayerMethod("UMM_AL_QURA", "Umm al-Qura", -18.5, null, ishaIntervalMinutes = 90),
        PrayerMethod("TURKEY", "Turquía", -18.0, -17.0),
        PrayerMethod("LONDON", "Londres", -15.0, -15.2),
        PrayerMethod("SINGAPORE", "Singapur", -20.0, -18.0),
        PrayerMethod("JAFARI", "Jafari", -16.0, -14.0),
    )

    fun method(id: String): PrayerMethod = methods.firstOrNull { it.id == id } ?: methods.first()

    fun calculate(
        year: Int,
        month: Int,
        day: Int,
        latitude: Double,
        longitude: Double,
        timeZoneOffsetHours: Double,
        method: PrayerMethod,
    ): PrayerTimes {
        require(latitude in -90.0..90.0) { "Latitud fuera de rango" }
        require(longitude in -180.0..180.0) { "Longitud fuera de rango" }
        require(timeZoneOffsetHours in -12.0..14.0) { "Zona horaria fuera de rango" }

        val absLatitude = abs(latitude)
        val sunAngle = when {
            absLatitude > 66.5 -> 5.0
            absLatitude > 60.0 -> (((absLatitude - 60.0) / 6.5) * 4.167) + 0.833
            else -> -0.833
        }

        val jd = julianDay(year, month, day)
        val (declination, equationOfTimeMinutes) = solarParameters(jd)
        val solarNoon = 12.0 + ((timeZoneOffsetHours * 15.0 - longitude) / 15.0) -
            (equationOfTimeMinutes / 60.0)

        val fajr = solarNoon - hourAngle(latitude, declination, method.fajrAngle) / 15.0
        val sunrise = solarNoon - hourAngle(latitude, declination, sunAngle) / 15.0
        val dhuhr = solarNoon
        val asr = solarNoon + hourAngle(
            latitude,
            declination,
            asrAngle(latitude, declination, method.asrFactor),
        ) / 15.0
        val maghrib = solarNoon + hourAngle(latitude, declination, sunAngle) / 15.0
        val isha = if (method.ishaIntervalMinutes != null) {
            maghrib + method.ishaIntervalMinutes / 60.0
        } else {
            solarNoon + hourAngle(latitude, declination, method.ishaAngle ?: -18.0) / 15.0
        }

        return PrayerTimes(
            fajr = formatTime(fajr),
            sunrise = formatTime(sunrise),
            dhuhr = formatTime(dhuhr),
            asr = formatTime(asr),
            maghrib = formatTime(maghrib),
            isha = formatTime(isha),
        )
    }

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        return floor((y + 4716).toDouble()) * 365.25 +
            floor((m + 1) * 30.6001) +
            day +
            (2 - a + floor(a / 4.0)) -
            1524.5
    }

    private fun solarParameters(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val meanLongitude = normalize(280.46 + 0.9856474 * d)
        val meanAnomaly = normalize(357.528 + 0.9856003 * d)
        val eclipticLongitude = normalize(
            meanLongitude + 1.915 * sin(rad(meanAnomaly)) + 0.02 * sin(2.0 * rad(meanAnomaly)),
        )
        val obliquity = 23.439 - 4.0e-7 * d
        val declination = deg(asin(sin(rad(obliquity)) * sin(rad(eclipticLongitude))))
        val rightAscension = deg(
            atan2(
                cos(rad(obliquity)) * sin(rad(eclipticLongitude)),
                cos(rad(eclipticLongitude)),
            ),
        )
        return declination to (4.0 * (meanLongitude - rightAscension))
    }

    private fun hourAngle(latitude: Double, declination: Double, angle: Double): Double {
        val lat = rad(latitude)
        val dec = rad(declination)
        val value = (sin(rad(angle)) - sin(lat) * sin(dec)) / (cos(lat) * cos(dec))
        return when {
            value < -1.0 -> 180.0
            value > 1.0 -> 0.0
            else -> deg(acos(value))
        }
    }

    private fun asrAngle(latitude: Double, declination: Double, factor: Double): Double {
        val angle = deg(
            atan(
                1.0 / (factor + tan(abs(rad(latitude) - rad(declination)))),
            ),
        )
        return angle
    }

    private fun formatTime(hours: Double): String {
        val wrapped = ((hours % 24.0) + 24.0) % 24.0
        val wholeHours = floor(wrapped).toInt()
        val minutes = floor((wrapped - wholeHours) * 60.0).toInt()
        return String.format(Locale.US, "%02d:%02d", wholeHours, minutes)
    }

    private fun rad(degrees: Double): Double = Math.toRadians(degrees)
    private fun deg(radians: Double): Double = Math.toDegrees(radians)
    private fun normalize(degrees: Double): Double = ((degrees % 360.0) + 360.0) % 360.0
}

object QiblaCalculator {
    private const val KAABA_LATITUDE = 21.4225
    private const val KAABA_LONGITUDE = 39.8262

    /** Rumbo inicial desde la posición indicada hacia la Kaaba, en grados 0..359. */
    fun direction(latitude: Double, longitude: Double): Int {
        val kaabaLat = Math.toRadians(KAABA_LATITUDE)
        val kaabaLng = Math.toRadians(KAABA_LONGITUDE)
        val lat = Math.toRadians(latitude)
        val deltaLng = kaabaLng - Math.toRadians(longitude)
        val y = sin(deltaLng) * cos(kaabaLat)
        val x = cos(lat) * sin(kaabaLat) - sin(lat) * cos(kaabaLat) * cos(deltaLng)
        val degrees = Math.toDegrees(atan2(y, x))
        val normalized = ((degrees.toInt() % 360) + 360) % 360
        return normalized
    }
}
