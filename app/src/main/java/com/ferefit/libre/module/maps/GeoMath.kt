package com.ferefit.libre.module.maps

import java.util.Locale
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /** Distancia ortodrómica en metros entre dos coordenadas. */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaPhi = Math.toRadians(lat2 - lat1)
        val deltaLambda = Math.toRadians(lon2 - lon1)
        val a = sin(deltaPhi / 2) * sin(deltaPhi / 2) +
            cos(phi1) * cos(phi2) * sin(deltaLambda / 2) * sin(deltaLambda / 2)
        val c = 2 * atan2(sqrt(a), sqrt((1 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    /** Rumbo inicial en grados 0..359 desde el primer punto hacia el segundo. */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaLambda = Math.toRadians(lon2 - lon1)
        val y = sin(deltaLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
        return ((Math.toDegrees(atan2(y, x)) % 360.0) + 360.0) % 360.0
    }

    fun formatDistance(meters: Double): String = when {
        meters < 1000.0 -> "${meters.toInt().coerceAtLeast(0)} m"
        else -> String.format(Locale.US, "%.2f km", meters / 1000.0)
    }

    fun compassLabel(degrees: Double): String {
        val labels = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
        val index = (((degrees % 360 + 360) % 360 + 22.5) / 45.0).toInt() % 8
        return labels[index]
    }

    fun parseCoordinates(input: String): Pair<Double, Double>? {
        val parts = input.trim().split(Regex("[,;\\s]+")).filter { it.isNotEmpty() }
        if (parts.size != 2) return null
        val lat = parts[0].replace(",", ".").toDoubleOrNull() ?: return null
        val lng = parts[1].replace(",", ".").toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        return lat to lng
    }
}
