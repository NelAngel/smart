package com.ferefit.libre.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class ResolvedLocation(
    val label: String,
    val latitude: Double,
    val longitude: Double,
)

object LocationHelper {
    private const val FRESH_FIX_TIMEOUT_MS = 12_000L

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(context: Context): Boolean {
        val manager = context.getSystemService(LocationManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { manager.isLocationEnabled }.getOrDefault(false)
        } else {
            runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ||
                runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        }
    }

    @SuppressLint("MissingPermission")
    fun lastKnownCoordinates(context: Context): Pair<Double, Double>? {
        if (!hasLocationPermission(context)) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildSet {
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
            addAll(runCatching { manager.getProviders(true) }.getOrDefault(emptyList()))
        }
        val best = providers
            .mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
                    ?.takeIf { it.latitude.isFinite() && it.longitude.isFinite() }
            }
            .maxWithOrNull(
                compareBy<Location> { it.time }
                    .thenBy { -(it.accuracy.takeIf { acc -> acc >= 0f } ?: Float.MAX_VALUE) },
            )
        return best?.let { it.latitude to it.longitude }
    }

    /**
     * Pide una ubicación fresca a GPS/red con un tiempo máximo. Si el teléfono no
     * tiene proveedores activos o no responde, devuelve null para que el llamador
     * use la última ubicación conocida.
     */
    @SuppressLint("MissingPermission")
    suspend fun currentCoordinates(
        context: Context,
        timeoutMillis: Long = FRESH_FIX_TIMEOUT_MS,
    ): Pair<Double, Double>? {
        if (!hasLocationPermission(context) || !isLocationEnabled(context)) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { provider ->
                runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            }
        if (providers.isEmpty()) return null

        val fix = withTimeoutOrNull(timeoutMillis) {
            suspendCancellableCoroutine { continuation ->
                val listeners = mutableListOf<LocationListener>()
                var finished = false
                val signals = mutableListOf<CancellationSignal>()

                fun removeCallbacks() {
                    for (listener in listeners) {
                        runCatching { manager.removeUpdates(listener) }
                    }
                    listeners.clear()
                    for (signal in signals) {
                        runCatching { signal.cancel() }
                    }
                    signals.clear()
                }

                fun finish(location: Location?) {
                    if (finished) return
                    finished = true
                    removeCallbacks()
                    if (continuation.isActive) {
                        continuation.resume(location?.let { it.latitude to it.longitude })
                    }
                }

                continuation.invokeOnCancellation {
                    finished = true
                    removeCallbacks()
                }

                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        var pending = providers.size
                        val executor = context.mainExecutor
                        for (provider in providers) {
                            val signal = CancellationSignal()
                            signals.add(signal)
                            runCatching {
                                manager.getCurrentLocation(provider, signal, executor) { location ->
                                    if (location != null) {
                                        finish(location)
                                    } else {
                                        pending -= 1
                                        if (pending <= 0) finish(null)
                                    }
                                }
                            }.onFailure {
                                pending -= 1
                                if (pending <= 0) finish(null)
                            }
                        }
                    } else {
                        for (provider in providers) {
                            val listener = object : LocationListener {
                                override fun onLocationChanged(location: Location) = finish(location)

                                override fun onProviderEnabled(provider: String) = Unit

                                override fun onProviderDisabled(provider: String) = Unit

                                @Deprecated("Deprecated in Java")
                                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                            }
                            listeners.add(listener)
                            manager.requestLocationUpdates(
                                provider,
                                0L,
                                0f,
                                listener,
                                Looper.getMainLooper(),
                            )
                        }
                    }
                } catch (_: SecurityException) {
                    finish(null)
                } catch (_: Exception) {
                    finish(null)
                }
            }
        }
        if (fix != null) return fix
        return lastKnownCoordinates(context)
    }

    suspend fun resolveLocation(
        context: Context,
        timeoutMillis: Long = FRESH_FIX_TIMEOUT_MS,
    ): ResolvedLocation? {
        val coordinates = currentCoordinates(context, timeoutMillis) ?: return null
        val (latitude, longitude) = coordinates
        val label = labelFor(context, latitude, longitude)
        return ResolvedLocation(label = label, latitude = latitude, longitude = longitude)
    }

    suspend fun resolveLabel(context: Context): String? = resolveLocation(context)?.label

    suspend fun labelFor(context: Context, latitude: Double, longitude: Double): String =
        withContext(Dispatchers.IO) {
            val fallback = "%.4f, %.4f".format(Locale.US, latitude, longitude)
            if (!Geocoder.isPresent()) return@withContext fallback
            val geocoder = Geocoder(context, Locale.getDefault())
            val address = runCatching {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            }.getOrNull()
            address?.bestLabel() ?: fallback
        }

    private fun Address.bestLabel(): String? {
        val locality = (locality ?: subAdminArea ?: adminArea)?.trim()
        val region = adminArea?.trim()
        val country = countryName?.trim()
        return listOfNotNull(
            locality?.takeIf { it.isNotEmpty() },
            region?.takeIf { it.isNotEmpty() && !it.equals(locality, ignoreCase = true) },
            country?.takeIf { it.isNotEmpty() && !it.equals(locality, ignoreCase = true) },
        )
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .joinToString(", ")
            .takeIf { it.isNotEmpty() }
    }
}
