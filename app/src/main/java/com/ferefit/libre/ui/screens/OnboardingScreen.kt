package com.ferefit.libre.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ferefit.libre.ble.BlePermissions
import com.ferefit.libre.data.AppRepository

@Composable
fun OnboardingScreen(repo: AppRepository) {
    var name by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("8000") }
    var gender by remember { mutableStateOf("Otro") }
    var permissionsStatus by remember { mutableStateOf("Permisos pendientes") }
    var error by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val denied = result.filterValues { !it }.keys
        permissionsStatus = if (denied.isEmpty()) {
            "Permisos concedidos"
        } else {
            "Permisos denegados: ${denied.joinToString()}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "FereFit Libre", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Configura tu perfil y concede los permisos para conectar el reloj, sincronizar hora, fecha, ubicación y recibir tus mediciones.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "Perfil", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = age,
                    onValueChange = { age = it.filter(Char::isDigit) },
                    label = { Text("Edad") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = height,
                        onValueChange = { height = it.filter(Char::isDigit) },
                        label = { Text("Altura (cm)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it },
                        label = { Text("Peso (kg)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                Text(text = "Sexo", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Hombre", "Mujer", "Otro").forEach { option ->
                        FilterChip(
                            selected = gender == option,
                            onClick = { gender = option },
                            label = { Text(option) },
                        )
                    }
                }
                OutlinedTextField(
                    value = goal,
                    onValueChange = { goal = it.filter(Char::isDigit) },
                    label = { Text("Meta diaria de pasos") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "Permisos", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Bluetooth, ubicación, notificaciones y actividad física. Se usan solo para conectar tu reloj y sincronizar datos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = {
                    val permissions = buildList {
                        addAll(BlePermissions.scanPermissions)
                        addAll(BlePermissions.notificationPermissions)
                        add(android.Manifest.permission.ACCESS_FINE_LOCATION)
                        add(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                        add(android.Manifest.permission.ACTIVITY_RECOGNITION)
                    }.distinct().toTypedArray()
                    permissionLauncher.launch(permissions)
                }) {
                    Text("Conceder permisos")
                }
                Text(
                    text = permissionsStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        error?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val ageValue = age.toIntOrNull()
                val heightValue = height.toIntOrNull()
                val weightValue = weight.toFloatOrNull()
                val goalValue = goal.toIntOrNull() ?: 8000
                when {
                    name.isBlank() -> error = "Escribe tu nombre"
                    ageValue == null || ageValue <= 0 -> error = "Indica una edad válida"
                    heightValue == null || heightValue <= 0 -> error = "Indica una altura válida"
                    weightValue == null || weightValue <= 0f -> error = "Indica un peso válido"
                    else -> repo.completeOnboarding(name, ageValue, heightValue, weightValue, gender, goalValue)
                }
            },
        ) {
            Text("Comenzar")
        }
    }
}
