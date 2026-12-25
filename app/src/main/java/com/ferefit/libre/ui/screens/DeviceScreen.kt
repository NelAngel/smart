package com.ferefit.libre.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ferefit.libre.ble.BleManager
import com.ferefit.libre.ble.BlePermissions
import com.ferefit.libre.ble.GattServiceInfo
import com.ferefit.libre.ble.ScannedDevice
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.data.LocationHelper
import com.ferefit.libre.notifications.WatchLink
import com.ferefit.libre.sync.SyncManager
import com.ferefit.libre.ui.SectionTitle
import com.ferefit.libre.ui.SyncStatusCard
import com.ferefit.libre.ui.ToggleRow
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun DeviceScreen(
    repo: AppRepository,
    bleManager: BleManager,
    syncManager: SyncManager,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val devices = remember { mutableStateListOf<ScannedDevice>() }
    var status by remember { mutableStateOf("Listo para buscar dispositivos") }
    var scanning by remember { mutableStateOf(false) }
    var services by remember { mutableStateOf<List<GattServiceInfo>>(emptyList()) }
    var locationInput by remember { mutableStateOf(repo.locationLabel ?: "") }
    var locationStatus by remember { mutableStateOf("Configura una ciudad o usa tu ubicación actual") }
    var locationServicesEnabled by remember { mutableStateOf(LocationHelper.isLocationEnabled(context)) }
    var notificationAccess by remember { mutableStateOf(WatchLink.hasNotificationAccess(context)) }
    var notificationStatus by remember { mutableStateOf<String?>(null) }
    var alarmHour by remember { mutableStateOf("07") }
    var alarmMinute by remember { mutableStateOf("00") }
    var alarmLabel by remember { mutableStateOf("Despertar") }
    var alarmStatus by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                locationServicesEnabled = LocationHelper.isLocationEnabled(context)
                notificationAccess = WatchLink.hasNotificationAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(repo.locationLabel) {
        val remote = repo.locationLabel ?: ""
        if (locationInput.isBlank() && remote.isNotBlank()) locationInput = remote
    }

    fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            notificationStatus = "No se pudo abrir el ajuste de acceso a notificaciones"
        }
    }

    fun openLocationSettings() {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    fun startScan() {
        devices.clear()
        services = emptyList()
        status = "Buscando dispositivos BLE..."
        scanning = true
        bleManager.startScan(
            onDevice = { device ->
                val index = devices.indexOfFirst { it.address == device.address }
                if (index >= 0) devices[index] = device else devices.add(device)
            },
            onError = {
                scanning = false
                status = it
            },
        )
    }

    val scanPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val denied = result.filterValues { !it }.keys
        if (denied.isEmpty()) {
            startScan()
        } else {
            scanning = false
            status = "Permisos necesarios denegados: ${denied.joinToString()}"
        }
    }

    fun locationGranted(): Boolean = LocationHelper.hasLocationPermission(context)

    fun resolveCurrentLocation() {
        if (!locationGranted()) {
            locationStatus = "Permiso de ubicación necesario"
            return
        }
        locationServicesEnabled = LocationHelper.isLocationEnabled(context)
        if (!locationServicesEnabled) {
            locationStatus = "La ubicación del teléfono está desactivada. Actívala para continuar."
            return
        }
        scope.launch {
            locationStatus = "Obteniendo ubicación..."
            val resolved = LocationHelper.resolveLocation(context)
            if (resolved == null) {
                locationServicesEnabled = LocationHelper.isLocationEnabled(context)
                locationStatus = if (!locationServicesEnabled) {
                    "Activa la ubicación del teléfono e inténtalo de nuevo"
                } else {
                    "No se pudo obtener la ubicación. Comprueba el GPS e inténtalo de nuevo"
                }
            } else {
                locationInput = resolved.label
                repo.updateCoordinates(resolved.latitude, resolved.longitude)
                repo.setLocation(resolved.label)
                locationServicesEnabled = true
                locationStatus = "Ubicación guardada: ${resolved.label} " +
                    "(${String.format(Locale.US, "%.4f", resolved.latitude)}, " +
                    "${String.format(Locale.US, "%.4f", resolved.longitude)})"
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        if (result.values.any { it } || locationGranted()) {
            resolveCurrentLocation()
        } else {
            locationStatus = "Permiso de ubicación denegado"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Dispositivo", style = MaterialTheme.typography.headlineMedium)
        SyncStatusCard(repo = repo, syncManager = syncManager)

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            ),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val connected = repo.connectedAddress != null
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                if (connected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (connected) Icons.Filled.Watch else Icons.Filled.BluetoothSearching,
                            contentDescription = null,
                            tint = if (connected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (connected) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outline),
                            )
                            Text(
                                text = if (connected) "Reloj conectado" else "Sin conexión",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = repo.boundDeviceName ?: "Ningún reloj vinculado",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        repo.boundDeviceAddress?.let { address ->
                            Text(
                                text = address,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                repo.lastSyncAt?.let { timestamp ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Última sincronización: " +
                                java.text.DateFormat.getDateTimeInstance().format(java.util.Date(timestamp)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { scanPermissionLauncher.launch(BlePermissions.scanPermissions) },
                        enabled = !scanning,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Buscar", modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(
                        onClick = {
                            bleManager.stopScan()
                            scanning = false
                            status = "Escaneo detenido"
                        },
                        enabled = scanning,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Detener")
                    }
                }

                if (repo.connectedAddress != null || repo.boundDeviceAddress != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (repo.connectedAddress != null) {
                            OutlinedButton(
                                onClick = {
                                    bleManager.disconnect()
                                    services = emptyList()
                                    status = "Desconectando..."
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Desconectar", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                        if (repo.boundDeviceAddress != null) {
                            OutlinedButton(
                                onClick = {
                                    bleManager.disconnect()
                                    repo.unbindDevice()
                                    services = emptyList()
                                    status = "Dispositivo olvidado"
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Olvidar", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }

                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (devices.isNotEmpty()) {
            SectionTitle("Dispositivos encontrados")
            devices.take(20).forEach { device ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        bleManager.stopScan()
                        scanning = false
                        services = emptyList()
                        bleManager.connect(
                            address = device.address,
                            deviceName = device.name,
                            onStatus = { message -> status = message },
                            onServices = { services = it },
                        )
                    },
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = device.name ?: "(sin nombre)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${device.address}   RSSI ${device.rssi}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (services.isNotEmpty()) {
            SectionTitle("Servicios GATT")
            services.forEach { service ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = service.uuid, style = MaterialTheme.typography.bodySmall)
                        service.characteristics.forEach { characteristic ->
                            Text(
                                text = "  ${characteristic.uuid}  props=${characteristic.properties}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        SectionTitle("Ubicación")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = repo.locationLabel ?: "Sin ubicación configurada",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (!locationServicesEnabled) {
                    Text(
                        text = "La ubicación del teléfono está desactivada. Actívala para obtener una posición actual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = locationInput,
                    onValueChange = { locationInput = it },
                    label = { Text("Ciudad o lugar") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        repo.setLocation(locationInput)
                        locationStatus = if (locationInput.isBlank()) "Ubicación eliminada" else "Ubicación guardada"
                    }) {
                        Text("Guardar")
                    }
                    OutlinedButton(onClick = {
                        locationServicesEnabled = LocationHelper.isLocationEnabled(context)
                        if (!locationGranted()) {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        } else if (!locationServicesEnabled) {
                            locationStatus = "Activa la ubicación del teléfono e inténtalo de nuevo"
                        } else {
                            resolveCurrentLocation()
                        }
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Usar ubicación actual", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                if (repo.lastLatitude != null && repo.lastLongitude != null) {
                    Text(
                        text = "Coordenadas guardadas: ${"%.4f".format(Locale.US, repo.lastLatitude ?: 0.0)}, ${"%.4f".format(Locale.US, repo.lastLongitude ?: 0.0)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!locationServicesEnabled) {
                    OutlinedButton(onClick = { openLocationSettings() }) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Activar ubicación", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                Text(
                    text = locationStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionTitle("Notificaciones al reloj")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = if (notificationAccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (notificationAccess) "Acceso a notificaciones activo" else "Acceso a notificaciones desactivado",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "El reloj recibe los avisos del teléfono cuando el acceso está concedido y el reloj está conectado.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!notificationAccess) {
                    Button(onClick = { openNotificationAccessSettings() }) {
                        Text("Activar acceso a notificaciones")
                    }
                } else {
                    OutlinedButton(onClick = { openNotificationAccessSettings() }) {
                        Text("Gestionar acceso")
                    }
                }
                notificationStatus?.let { statusText ->
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        SectionTitle("Ajustes del reloj")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                ToggleRow(
                    title = "Levantar muñeca",
                    subtitle = "Encender pantalla al levantar la muñeca",
                    checked = repo.raiseToWake,
                    onCheckedChange = { repo.updateRaiseToWake(it) },
                )
                ToggleRow(
                    title = "No molestar",
                    subtitle = "Silenciar avisos en el reloj",
                    checked = repo.doNotDisturb,
                    onCheckedChange = { repo.updateDoNotDisturb(it) },
                )
                ToggleRow(
                    title = "Alerta anti-pérdida",
                    subtitle = "Avisar si el reloj se aleja",
                    checked = repo.antiLost,
                    onCheckedChange = { repo.updateAntiLost(it) },
                )
                ToggleRow(
                    title = "Notificaciones",
                    subtitle = "Reenviar notificaciones al reloj",
                    checked = repo.notificationsEnabled,
                    onCheckedChange = { repo.updateNotificationsEnabled(it) },
                )
                ToggleRow(
                    title = "Vibrar al buscar teléfono",
                    subtitle = "Vibrar cuando el reloj busca el teléfono",
                    checked = repo.findPhoneVibration,
                    onCheckedChange = { repo.updateFindPhoneVibration(it) },
                )
            }
        }

        SectionTitle("Esferas")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repo.watchFaces.forEach { face ->
                FilterChip(
                    selected = repo.selectedWatchFace == face.id,
                    onClick = { repo.setWatchFace(face.id) },
                    label = { Text(face.name) },
                )
            }
        }
        Text(
            text = repo.watchFaces.firstOrNull { it.id == repo.selectedWatchFace }?.description ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionTitle("Alarmas")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (repo.alarms.isEmpty()) {
                    Text(
                        text = "Sin alarmas configuradas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                repo.alarms.forEachIndexed { index, alarm ->
                    ToggleRow(
                        title = "%02d:%02d  %s".format(alarm.hour, alarm.minute, alarm.label),
                        subtitle = "Alarma del reloj",
                        checked = alarm.enabled,
                        onCheckedChange = { repo.toggleAlarm(index, it) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = alarmHour,
                        onValueChange = { alarmHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("Hora") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        value = alarmMinute,
                        onValueChange = { alarmMinute = it.filter(Char::isDigit).take(2) },
                        label = { Text("Minuto") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                OutlinedTextField(
                    value = alarmLabel,
                    onValueChange = { alarmLabel = it },
                    label = { Text("Etiqueta") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Button(onClick = {
                    val hour = alarmHour.toIntOrNull()
                    val minute = alarmMinute.toIntOrNull()
                    if (hour == null || hour !in 0..23 || minute == null || minute !in 0..59) {
                        alarmStatus = "Indica una hora entre 00:00 y 23:59"
                    } else {
                        repo.addAlarm(hour, minute, alarmLabel.ifBlank { "Alarma" })
                        alarmStatus = "Alarma añadida"
                    }
                }) {
                    Text("Añadir alarma")
                }
                alarmStatus?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
