package com.ferefit.libre

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ferefit.libre.ble.BleManager
import com.ferefit.libre.ble.BlePermissions
import com.ferefit.libre.ble.GattServiceInfo
import com.ferefit.libre.ble.ScannedDevice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AppScreen()
            }
        }
    }
}

@Composable
private fun AppScreen() {
    val context = LocalContext.current
    val ble = remember { BleManager(context) }
    val devices = remember { mutableStateListOf<ScannedDevice>() }
    var status by remember { mutableStateOf("Listo para buscar dispositivos") }
    var scanning by remember { mutableStateOf(false) }
    var services by remember { mutableStateOf<List<GattServiceInfo>>(emptyList()) }

    fun startScan() {
        devices.clear()
        services = emptyList()
        status = "Buscando dispositivos BLE..."
        scanning = true
        ble.startScan(
            onDevice = { device ->
                val index = devices.indexOfFirst { it.address == device.address }
                if (index >= 0) {
                    devices[index] = device
                } else {
                    devices.add(device)
                }
            },
            onError = {
                scanning = false
                status = it
            },
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "FereFit Libre", style = MaterialTheme.typography.headlineMedium)
        Text(text = status, style = MaterialTheme.typography.bodyMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    permissionLauncher.launch(BlePermissions.scanPermissions)
                },
                enabled = !scanning,
            ) {
                Text("Buscar")
            }
            Button(
                onClick = {
                    ble.stopScan()
                    scanning = false
                    status = "Escaneo detenido"
                },
                enabled = scanning,
            ) {
                Text("Detener")
            }
        }

        Text(
            text = "Dispositivos (${devices.size})",
            style = MaterialTheme.typography.titleMedium,
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(devices, key = { it.address }) { device ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            ble.stopScan()
                            scanning = false
                            services = emptyList()
                            ble.connect(
                                address = device.address,
                                onStatus = { status = it },
                                onServices = { services = it },
                            )
                        },
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = device.name ?: "(sin nombre)")
                        Text(text = "${device.address}  RSSI ${device.rssi}")
                    }
                }
            }
        }

        if (services.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Servicios GATT (${services.size})",
                style = MaterialTheme.typography.titleMedium,
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(services) { service ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(text = service.uuid)
                            service.characteristics.forEach { characteristic ->
                                Text(
                                    text = "  ${characteristic.uuid}  props=${characteristic.properties}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
