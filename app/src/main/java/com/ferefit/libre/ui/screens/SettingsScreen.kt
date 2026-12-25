package com.ferefit.libre.ui.screens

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
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.sync.SyncManager
import com.ferefit.libre.ui.AppModule
import com.ferefit.libre.ui.SectionTitle
import com.ferefit.libre.ui.SyncStatusCard
import com.ferefit.libre.ui.ToggleRow

@Composable
fun SettingsScreen(
    repo: AppRepository,
    syncManager: SyncManager,
    onOpenModule: (AppModule) -> Unit,
) {
    var name by remember { mutableStateOf(repo.userName) }
    var age by remember { mutableStateOf(repo.age.toString()) }
    var height by remember { mutableStateOf(repo.heightCm.toString()) }
    var weight by remember { mutableStateOf("%.1f".format(repo.weightKg)) }
    var gender by remember { mutableStateOf(repo.gender) }
    var goal by remember { mutableStateOf(repo.dailyGoalSteps.toString()) }
    var metric by remember { mutableStateOf(repo.unitMetric) }
    var saved by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Perfil y ajustes", style = MaterialTheme.typography.headlineMedium)
        SyncStatusCard(repo = repo, syncManager = syncManager)

        SectionTitle("Perfil")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        saved = false
                    },
                    label = { Text("Nombre") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = age,
                    onValueChange = {
                        age = it.filter(Char::isDigit)
                        saved = false
                    },
                    label = { Text("Edad") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = height,
                    onValueChange = {
                        height = it.filter(Char::isDigit)
                        saved = false
                    },
                    label = { Text("Altura (cm)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = weight,
                    onValueChange = {
                        weight = it
                        saved = false
                    },
                    label = { Text("Peso (kg)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Text(text = "Sexo", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Hombre", "Mujer", "Otro").forEach { option ->
                        FilterChip(
                            selected = gender == option,
                            onClick = {
                                gender = option
                                saved = false
                            },
                            label = { Text(option) },
                        )
                    }
                }
                OutlinedTextField(
                    value = goal,
                    onValueChange = {
                        goal = it.filter(Char::isDigit)
                        saved = false
                    },
                    label = { Text("Meta diaria de pasos") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                ToggleRow(
                    title = "Unidades métricas",
                    subtitle = "Kilómetros, kilogramos y grados Celsius",
                    checked = metric,
                    onCheckedChange = {
                        metric = it
                        saved = false
                    },
                )
                Button(onClick = {
                    repo.saveProfile(
                        name = name.ifBlank { "Usuario" },
                        ageValue = age.toIntOrNull() ?: repo.age.coerceAtLeast(1),
                        height = height.toIntOrNull() ?: repo.heightCm.coerceAtLeast(1),
                        weight = weight.toFloatOrNull() ?: repo.weightKg.coerceAtLeast(1f),
                        genderValue = gender,
                        goal = goal.toIntOrNull() ?: repo.dailyGoalSteps,
                        metric = metric,
                    )
                    saved = true
                }) {
                    Text("Guardar perfil")
                }
                if (saved) {
                    Text(
                        text = "Perfil guardado. Se enviará al reloj al estar conectado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        SectionTitle("Módulos")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppModule.entries.forEach { module ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenModule(module) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = module.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = module.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "Abrir ›",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        SectionTitle("Acerca de")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "FereFit Libre", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Versión 0.1.0 · Sin anuncios · Implementación propia compatible con relojes de la app Fere fit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
