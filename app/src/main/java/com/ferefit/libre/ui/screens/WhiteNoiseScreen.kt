package com.ferefit.libre.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ferefit.libre.module.whitenoise.NoiseKind
import com.ferefit.libre.module.whitenoise.WhiteNoisePlayer
import com.ferefit.libre.ui.SectionTitle
import kotlinx.coroutines.delay

@Composable
fun WhiteNoiseScreen(modifier: Modifier = Modifier) {
    val player = remember { WhiteNoisePlayer() }
    var kind by remember { mutableStateOf(NoiseKind.WHITE) }
    var volume by remember { mutableStateOf(0.7f) }
    var playing by remember { mutableStateOf(false) }
    var timerMinutes by remember { mutableStateOf(0) }
    var remainingSeconds by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(Unit) {
        onDispose { player.stop() }
    }

    LaunchedEffect(playing) {
        while (playing) {
            delay(1000L)
            val current = remainingSeconds
            if (current != null) {
                if (current <= 1) {
                    player.stop()
                    playing = false
                    remainingSeconds = 0
                } else {
                    remainingSeconds = current - 1
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Ruido blanco", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Sonidos sintetizados en el teléfono, sin archivos externos ni conexión.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = {
                        if (playing) {
                            player.stop()
                            playing = false
                            remainingSeconds = null
                        } else {
                            player.start(kind, volume)
                            playing = true
                            remainingSeconds = if (timerMinutes > 0) timerMinutes * 60 else null
                        }
                    }) {
                        Icon(
                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(if (playing) "Pausar" else "Reproducir", modifier = Modifier.padding(start = 6.dp))
                    }
                    Column {
                        Text(text = kind.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (playing) "Reproduciendo" else "Detenido",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                remainingSeconds?.let { seconds ->
                    Text(
                        text = if (seconds > 0) "Se detendrá en ${formatTimer(seconds)}" else "Temporizador finalizado",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(20.dp))
                    Slider(
                        value = volume,
                        onValueChange = {
                            volume = it
                            player.update(kind, it)
                        },
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f),
                    )
                    Text(text = "${(volume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                }
                Text(text = "Temporizador", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 60).forEach { minutes ->
                        FilterChip(
                            selected = timerMinutes == minutes,
                            onClick = {
                                timerMinutes = minutes
                                if (playing) remainingSeconds = if (minutes > 0) minutes * 60 else null
                            },
                            label = { Text(if (minutes == 0) "Sin límite" else "$minutes min") },
                        )
                    }
                }
            }
        }

        SectionTitle("Sonidos")
        NoiseKind.entries.forEach { option ->
            val selected = kind == option
            Card(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilterChip(
                        selected = selected,
                        onClick = {
                            kind = option
                            player.update(option, volume)
                        },
                        label = { Text(option.title) },
                    )
                    Text(
                        text = option.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun formatTimer(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)
