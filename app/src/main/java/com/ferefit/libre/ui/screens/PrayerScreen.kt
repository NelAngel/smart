package com.ferefit.libre.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.module.prayer.PrayerCalculator
import com.ferefit.libre.module.prayer.QiblaCalculator
import com.ferefit.libre.module.prayer.QuranSamples
import com.ferefit.libre.sync.SyncManager
import com.ferefit.libre.ui.SectionTitle
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone

@Composable
fun PrayerScreen(
    repo: AppRepository,
    syncManager: SyncManager,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val zoneOffsetHours = remember {
        TimeZone.getDefault().getOffset(System.currentTimeMillis()).toDouble() / 3_600_000.0
    }
    var methodId by remember { mutableStateOf("MWL") }
    var surahNumber by remember { mutableIntStateOf(QuranSamples.surahs.first().number) }
    var tasbihCount by remember { mutableIntStateOf(0) }
    var tasbihTarget by remember { mutableIntStateOf(33) }
    val latitude = repo.lastLatitude
    val longitude = repo.lastLongitude

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Oración y Corán", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Horarios calculados sin conexión según el método elegido, brújula de qibla, suras breves y contador de tasbih.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (latitude == null || longitude == null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "Falta la ubicación", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Guarda tu ubicación actual en la pestaña Reloj para calcular los horarios de oración y la dirección de la qibla.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            SectionTitle("Horarios de oración")
            Text(
                text = "Hoy, ${today.dayOfMonth}/${today.monthValue}/${today.year} · " +
                    "%.4f, %.4f".format(Locale.US, latitude, longitude) +
                    " · UTC%+.1f".format(Locale.US, zoneOffsetHours),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrayerCalculator.methods.forEach { method ->
                    FilterChip(
                        selected = methodId == method.id,
                        onClick = { methodId = method.id },
                        label = { Text(method.name) },
                    )
                }
            }
            val times = PrayerCalculator.calculate(
                year = today.year,
                month = today.monthValue,
                day = today.dayOfMonth,
                latitude = latitude,
                longitude = longitude,
                timeZoneOffsetHours = zoneOffsetHours,
                method = PrayerCalculator.method(methodId),
            )
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    times.entries().forEach { (label, time) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(text = label, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = time,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            SectionTitle("Qibla")
            val qibla = QiblaCalculator.direction(latitude, longitude)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Dirección hacia la Kaaba: $qibla° desde el norte",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Calculada con las coordenadas guardadas. Orienta el reloj o el teléfono usando el norte como referencia.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { syncManager.sendQiblaDirection(qibla) }) {
                        Text("Enviar qibla al reloj")
                    }
                    Text(
                        text = syncManager.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SectionTitle("Corán (suras breves)")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuranSamples.surahs.forEach { surah ->
                FilterChip(
                    selected = surahNumber == surah.number,
                    onClick = { surahNumber = surah.number },
                    label = { Text("${surah.number}. ${surah.name}") },
                )
            }
        }
        val selectedSurah = QuranSamples.surahs.firstOrNull { it.number == surahNumber }
        if (selectedSurah != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${selectedSurah.number}. ${selectedSurah.name} · ${selectedSurah.arabicName}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    selectedSurah.verses.forEachIndexed { index, (arabic, spanish) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = arabic,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "${index + 1}. $spanish",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        SectionTitle("Tasbih")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(33, 99, 100).forEach { target ->
                        FilterChip(
                            selected = tasbihTarget == target,
                            onClick = {
                                tasbihTarget = target
                                tasbihCount = 0
                            },
                            label = { Text("$target") },
                        )
                    }
                }
                Text(
                    text = tasbihCount.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (tasbihCount >= tasbihTarget) "Meta completada" else "Meta: $tasbihTarget",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { tasbihCount += 1 }) {
                        Text("Contar")
                    }
                    OutlinedButton(onClick = { tasbihCount = 0 }) {
                        Text("Reiniciar")
                    }
                }
            }
        }
    }
}
