package com.ferefit.libre.ui.screens

import android.app.DatePickerDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ferefit.libre.module.women.CycleCalculator
import com.ferefit.libre.module.women.CycleLog
import com.ferefit.libre.module.women.WomenHealthStore
import com.ferefit.libre.ui.SectionTitle
import com.ferefit.libre.ui.ToggleRow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WomenHealthScreen(
    modifier: Modifier = Modifier,
    onSettingsSaved: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { WomenHealthStore(context) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es")) }

    var startText by remember { mutableStateOf(store.settings.lastPeriodStart?.toString() ?: "") }
    var periodLength by remember { mutableStateOf(store.settings.periodLength.toString()) }
    var cycleLength by remember { mutableStateOf(store.settings.cycleLength.toString()) }
    var deviceReminder by remember { mutableStateOf(store.settings.deviceReminder) }
    var ovulationReminder by remember { mutableStateOf(store.settings.ovulationReminder) }
    var settingsStatus by remember { mutableStateOf<String?>(null) }

    var logDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var logFlow by remember { mutableStateOf("Ligero") }
    var logMood by remember { mutableStateOf("Bien") }
    var logSymptoms by remember { mutableStateOf("") }
    var logNotes by remember { mutableStateOf("") }
    var logStatus by remember { mutableStateOf<String?>(null) }

    fun openDatePicker(current: LocalDate) {
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                startText = LocalDate.of(year, month + 1, dayOfMonth).toString()
                settingsStatus = null
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth,
        ).show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Salud femenina", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Registro local del ciclo menstrual, predicciones y síntomas. Los datos se guardan solo en este teléfono.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionTitle("Configuración del ciclo")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = {
                        startText = it
                        settingsStatus = null
                    },
                    label = { Text("Inicio de la última regla (AAAA-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        openDatePicker(
                            runCatching { LocalDate.parse(startText.trim()) }.getOrNull() ?: LocalDate.now(),
                        )
                    }) {
                        Text("Elegir fecha")
                    }
                    OutlinedButton(onClick = {
                        startText = LocalDate.now().toString()
                        settingsStatus = null
                    }) {
                        Text("Hoy")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = periodLength,
                        onValueChange = { periodLength = it.filter(Char::isDigit).take(2) },
                        label = { Text("Duración regla (días)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        value = cycleLength,
                        onValueChange = { cycleLength = it.filter(Char::isDigit).take(2) },
                        label = { Text("Ciclo (días)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                ToggleRow(
                    title = "Recordatorio en el reloj",
                    subtitle = "Aviso del periodo y la ovulación cuando el reloj lo permita",
                    checked = deviceReminder,
                    onCheckedChange = {
                        deviceReminder = it
                        settingsStatus = null
                    },
                )
                ToggleRow(
                    title = "Recordatorio de ovulación",
                    subtitle = "Mostrar también la ventana fértil",
                    checked = ovulationReminder,
                    onCheckedChange = {
                        ovulationReminder = it
                        settingsStatus = null
                    },
                )
                Button(onClick = {
                    val parsed = if (startText.isBlank()) null else runCatching { LocalDate.parse(startText.trim()) }.getOrNull()
                    if (startText.isNotBlank() && parsed == null) {
                        settingsStatus = "Usa el formato AAAA-MM-DD para la fecha."
                    } else {
                        val period = periodLength.toIntOrNull()?.coerceIn(1, 10) ?: 5
                        val cycle = cycleLength.toIntOrNull()?.coerceIn(20, 45) ?: 28
                        periodLength = period.toString()
                        cycleLength = cycle.toString()
                        store.updateSettings(
                            lastPeriodStart = parsed,
                            periodLength = period,
                            cycleLength = cycle,
                            deviceReminder = deviceReminder,
                            ovulationReminder = ovulationReminder,
                        )
                        settingsStatus = if (parsed == null) "Fecha vacía: las predicciones se ocultarán." else "Configuración guardada."
                        onSettingsSaved()
                    }
                }) {
                    Text("Guardar configuración")
                }
                settingsStatus?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        val prediction = CycleCalculator.predict(store.settings, LocalDate.now())
        val cycleDay = CycleCalculator.cycleDay(store.settings, LocalDate.now())
        SectionTitle("Predicciones")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (prediction == null) {
                    Text(
                        text = "Añade la fecha de inicio de tu última regla para calcular el próximo periodo y la ventana fértil.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    cycleDay?.let {
                        Text(text = "Día del ciclo: $it", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Próximo periodo: ${prediction.periodStart.format(dateFormatter)} – ${prediction.periodEnd.format(dateFormatter)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Ovulación estimada: ${prediction.ovulationDay.format(dateFormatter)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Ventana fértil: ${prediction.fertileStart.format(dateFormatter)} – ${prediction.fertileEnd.format(dateFormatter)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val upcoming = CycleCalculator.upcomingCycles(store.settings, LocalDate.now(), 3)
                    if (upcoming.isNotEmpty()) {
                        Text(
                            text = "Próximos ciclos: " + upcoming.joinToString(" · ") { it.periodStart.format(dateFormatter) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = "Estimación orientativa; no sustituye el consejo médico.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionTitle("Registro diario")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = logDate,
                    onValueChange = { logDate = it },
                    label = { Text("Fecha (AAAA-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Text(text = "Flujo", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Ninguno", "Ligero", "Medio", "Abundante").forEach { option ->
                        FilterChip(
                            selected = logFlow == option,
                            onClick = { logFlow = option },
                            label = { Text(option) },
                        )
                    }
                }
                Text(text = "Estado de ánimo", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Bien", "Feliz", "Triste", "Irritable", "Cansada").forEach { option ->
                        FilterChip(
                            selected = logMood == option,
                            onClick = { logMood = option },
                            label = { Text(option) },
                        )
                    }
                }
                OutlinedTextField(
                    value = logSymptoms,
                    onValueChange = { logSymptoms = it },
                    label = { Text("Síntomas") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = logNotes,
                    onValueChange = { logNotes = it },
                    label = { Text("Notas") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Button(onClick = {
                    val date = runCatching { LocalDate.parse(logDate.trim()) }.getOrNull()
                    if (date == null) {
                        logStatus = "Usa el formato AAAA-MM-DD para la fecha."
                    } else {
                        store.addLog(
                            CycleLog(
                                date = date.toString(),
                                flow = logFlow,
                                mood = logMood,
                                symptoms = logSymptoms.trim(),
                                notes = logNotes.trim(),
                            ),
                        )
                        logSymptoms = ""
                        logNotes = ""
                        logStatus = "Registro añadido."
                    }
                }) {
                    Text("Añadir registro")
                }
                logStatus?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        SectionTitle("Historial")
        if (store.logs.isEmpty()) {
            Text(
                text = "Aún no hay registros.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            store.logs.forEachIndexed { index, log ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = log.date, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Flujo: ${log.flow} · Ánimo: ${log.mood}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (log.symptoms.isNotBlank()) {
                                Text(text = "Síntomas: ${log.symptoms}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (log.notes.isNotBlank()) {
                                Text(text = log.notes, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        OutlinedButton(onClick = { store.removeLog(index) }) {
                            Text("Eliminar")
                        }
                    }
                }
            }
        }
    }
}
