package com.ferefit.libre.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.LocationManager
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object LocationHelper {
    @SuppressLint("MissingPermission")
    fun lastKnownCoordinates(context: Context): Pair<Double, Double>? {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        for (provider in providers) {
            val location = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            if (location != null) return location.latitude to location.longitude
        }
        return null
    }

    suspend fun resolveLabel(context: Context): String? = withContext(Dispatchers.IO) {
        val coordinates = lastKnownCoordinates(context) ?: return@withContext null
        val (latitude, longitude) = coordinates
        val fallback = "%.4f, %.4f".format(Locale.US, latitude, longitude)
        val geocoder = Geocoder(context, Locale.getDefault())
        if (!Geocoder.isPresent()) return@withContext fallback
        val address = runCatching {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
        }.getOrNull()
        address?.bestLabel() ?: fallback
    }

    private fun Address.bestLabel(): String? {
        val city = locality ?: subAdminArea ?: adminArea
        return listOfNotNull(city, countryName)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(", ")
            .takeIf { it.isNotEmpty() }
    }
}
