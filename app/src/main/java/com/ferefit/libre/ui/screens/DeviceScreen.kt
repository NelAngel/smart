package com.ferefit.libre.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ferefit.libre.ble.BleManager
import com.ferefit.libre.ble.BlePermissions
import com.ferefit.libre.ble.GattServiceInfo
import com.ferefit.libre.ble.ScannedDevice
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.data.LocationHelper
import com.ferefit.libre.sync.SyncManager
import com.ferefit.libre.ui.SectionTitle
import com.ferefit.libre.ui.SyncStatusCard
import com.ferefit.libre.ui.ToggleRow
import kotlinx.coroutines.launch

@Composable
fun DeviceScreen(
    repo: AppRepository,
    bleManager: BleManager,
    syncManager: SyncManager,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val devices = remember { mutableStateListOf<ScannedDevice>() }
    var status by remember { mutableStateOf("Listo para buscar dispositivos") }
    var scanning by remember { mutableStateOf(false) }
    var services by remember { mutableStateOf<List<GattServiceInfo>>(emptyList()) }
    var locationInput by remember { mutableStateOf(repo.locationLabel ?: "") }
    var locationStatus by remember { mutableStateOf("Configura una ciudad o usa tu ubicación actual") }
    var alarmHour by remember { mutableStateOf("07") }
    var alarmMinute by remember { mutableStateOf("00") }
    var alarmLabel by remember { mutableStateOf("Despertar") }
    var alarmStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repo.locationLabel) {
        val remote = repo.locationLabel ?: ""
        if (locationInput.isBlank() && remote.isNotBlank()) locationInput = remote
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

    fun locationGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun resolveCurrentLocation() {
        if (!locationGranted()) {
            locationStatus = "Permiso de ubicación necesario"
            return
        }
        scope.launch {
            locationStatus = "Obteniendo ubicación..."
            val label = LocationHelper.resolveLabel(context)
            if (label == null) {
                locationStatus = "Activa la ubicación del teléfono e inténtalo de nuevo"
            } else {
                locationInput = label
                repo.setLocation(label)
                locationStatus = "Ubicación guardada: $label"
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

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (repo.connectedAddress != null) "Conectado" else "Sin conexión",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = repo.boundDeviceName ?: "Ningún reloj vinculado",
                    style = MaterialTheme.typography.bodyMedium,
                )
                repo.boundDeviceAddress?.let { address ->
                    Text(
                        text = address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                repo.lastSyncAt?.let { timestamp ->
                    Text(
                        text = "Última sincronización: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(timestamp))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { scanPermissionLauncher.launch(BlePermissions.scanPermissions) },
                        enabled = !scanning,
                    ) {
                        Text("Buscar")
                    }
                    OutlinedButton(
                        onClick = {
                            bleManager.stopScan()
                            scanning = false
                            status = "Escaneo detenido"
                        },
                        enabled = scanning,
                    ) {
                        Text("Detener")
                    }
                    if (repo.connectedAddress != null) {
                        OutlinedButton(onClick = {
                            bleManager.disconnect()
                            services = emptyList()
                            status = "Desconectando..."
                        }) {
                            Text("Desconectar")
                        }
                    }
                    if (repo.boundDeviceAddress != null) {
                        OutlinedButton(onClick = {
                            bleManager.disconnect()
                            repo.unbindDevice()
                            services = emptyList()
                            status = "Dispositivo olvidado"
                        }) {
                            Text("Olvidar")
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
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = repo.locationLabel ?: "Sin ubicación configurada",
                    style = MaterialTheme.typography.bodyMedium,
                )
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
                        if (locationGranted()) {
                            resolveCurrentLocation()
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        }
                    }) {
                        Text("Usar ubicación actual")
                    }
                }
                Text(
                    text = locationStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
