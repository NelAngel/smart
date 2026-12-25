package com.ferefit.libre.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.data.LocationHelper
import com.ferefit.libre.module.maps.GeoMath
import com.ferefit.libre.module.maps.SavedPlace
import com.ferefit.libre.module.maps.SavedPlacesStore
import com.ferefit.libre.sync.SyncManager
import com.ferefit.libre.ui.SectionTitle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun MapsScreen(
    repo: AppRepository,
    syncManager: SyncManager,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val places = remember { SavedPlacesStore(context) }

    var placeName by remember { mutableStateOf("") }
    var coordinatesInput by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var destination by remember { mutableStateOf<SavedPlace?>(null) }
    var locationStatus by remember { mutableStateOf<String?>(null) }

    val originLat = repo.lastLatitude
    val originLng = repo.lastLongitude

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        if (result.values.any { it } || LocationHelper.hasLocationPermission(context)) {
            scope.launch {
                locationStatus = "Obteniendo ubicación actual..."
                val resolved = LocationHelper.resolveLocation(context)
                if (resolved == null) {
                    locationStatus = "No se pudo obtener la ubicación. Activa el GPS e inténtalo de nuevo."
                } else {
                    repo.updateCoordinates(resolved.latitude, resolved.longitude)
                    repo.applyResolvedLocation(resolved.label)
                    locationStatus = "Origen actualizado: ${resolved.label}"
                }
            }
        } else {
            locationStatus = "Permiso de ubicación denegado"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Mapas y navegación", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Calcula distancia, rumbo y tiempo estimado sin conexión, guarda destinos y envía indicaciones al reloj.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionTitle("Punto de partida")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (originLat != null && originLng != null) {
                    Text(
                        text = repo.locationLabel ?: "Ubicación actual",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "%.5f, %.5f".format(Locale.US, originLat, originLng),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "Sin coordenadas de origen. Usa tu ubicación actual o guárdala en la pestaña Reloj.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = {
                    if (LocationHelper.hasLocationPermission(context)) {
                        scope.launch {
                            locationStatus = "Obteniendo ubicación actual..."
                            val resolved = LocationHelper.resolveLocation(context)
                            if (resolved == null) {
                                locationStatus = "No se pudo obtener la ubicación. Activa el GPS e inténtalo de nuevo."
                            } else {
                                repo.updateCoordinates(resolved.latitude, resolved.longitude)
                                repo.applyResolvedLocation(resolved.label)
                                locationStatus = "Origen actualizado: ${resolved.label}"
                            }
                        }
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    }
                }) {
                    Text("Usar mi ubicación actual")
                }
                locationStatus?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SectionTitle("Destino")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = placeName,
                    onValueChange = { placeName = it },
                    label = { Text("Nombre del lugar") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = coordinatesInput,
                    onValueChange = { coordinatesInput = it },
                    label = { Text("Coordenadas (latitud, longitud)") },
                    placeholder = { Text("40.4168, -3.7038") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val parsed = GeoMath.parseCoordinates(coordinatesInput)
                        if (parsed == null) {
                            status = "Escribe dos coordenadas válidas, por ejemplo 40.4168, -3.7038"
                        } else {
                            val place = SavedPlace(
                                name = placeName.trim().ifEmpty { "Destino" },
                                latitude = parsed.first,
                                longitude = parsed.second,
                            )
                            destination = place
                            places.add(place)
                            status = "Destino guardado"
                        }
                    }) {
                        Text("Guardar destino")
                    }
                    OutlinedButton(
                        onClick = { destination = null },
                        enabled = destination != null,
                    ) {
                        Text("Quitar")
                    }
                }
                status?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (places.places.isNotEmpty()) {
            SectionTitle("Destinos guardados")
            places.places.forEach { place ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { destination = place },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = place.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "%.5f, %.5f".format(Locale.US, place.latitude, place.longitude),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (destination == place) {
                            Text(
                                text = "Seleccionado",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        val dest = destination
        SectionTitle("Navegación")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (originLat == null || originLng == null || dest == null) {
                    Text(
                        text = "Necesitas un punto de partida y un destino seleccionados para calcular la ruta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val distance = GeoMath.distanceMeters(
                        originLat,
                        originLng,
                        dest.latitude,
                        dest.longitude,
                    )
                    val bearing = GeoMath.bearingDegrees(
                        originLat,
                        originLng,
                        dest.latitude,
                        dest.longitude,
                    )
                    val walkingMinutes = ceil(distance / 1.4 / 60.0).toInt().coerceAtLeast(1)
                    Text(text = dest.name, style = MaterialTheme.typography.titleMedium)
                    InfoRow("Distancia", GeoMath.formatDistance(distance))
                    InfoRow(
                        "Rumbo",
                        "%.0f° (%s)".format(Locale.US, bearing, GeoMath.compassLabel(bearing)),
                    )
                    InfoRow("A pie (aprox.)", "$walkingMinutes min")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val text = "${dest.name}: ${GeoMath.formatDistance(distance)} · ${walkingMinutes} min"
                            syncManager.sendNavigationInfo(text, distance.roundToInt())
                            status = syncManager.message
                        }) {
                            Text("Enviar al reloj")
                        }
                        OutlinedButton(onClick = {
                            val uri = Uri.parse(
                                "geo:%.6f,%.6f?q=%.6f,%.6f(%s)".format(
                                    Locale.US,
                                    dest.latitude,
                                    dest.longitude,
                                    dest.latitude,
                                    dest.longitude,
                                    Uri.encode(dest.name),
                                ),
                            )
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            runCatching { context.startActivity(intent) }.onFailure {
                                status = "No hay una app de mapas instalada"
                            }
                        }) {
                            Text("Abrir en mapas")
                        }
                    }
                }
                if (status != null) {
                    Text(
                        text = status ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
