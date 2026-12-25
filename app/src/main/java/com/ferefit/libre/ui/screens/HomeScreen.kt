package com.ferefit.libre.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.sync.SyncManager
import com.ferefit.libre.ui.MetricCard
import com.ferefit.libre.ui.SectionTitle
import com.ferefit.libre.ui.SyncStatusCard
import com.ferefit.libre.ui.WeeklyBarChart
import com.ferefit.libre.ui.formatDuration

@Composable
fun HomeScreen(
    repo: AppRepository,
    syncManager: SyncManager,
    onOpenDevice: () -> Unit,
) {
    val stepsToday = repo.steps
    val goal = repo.dailyGoalSteps.coerceAtLeast(1)
    val progress = ((stepsToday ?: 0).toFloat() / goal).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Hola, ${repo.userName.ifBlank { "Usuario" }}",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = if (repo.hasMeasurements()) "Resumen de hoy" else "Aún no hay mediciones sincronizadas",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SyncStatusCard(repo = repo, syncManager = syncManager)

        if (!repo.hasMeasurements()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(text = "Sin datos por ahora", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "La app empieza vacía. Vincula tu reloj y solicita las mediciones para ver aquí tus datos reales.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onOpenDevice) {
                        Text("Ir al reloj")
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(108.dp),
                        strokeWidth = 10.dp,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stepsToday?.toString() ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(text = "pasos", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "Actividad diaria", style = MaterialTheme.typography.titleMedium)
                    Text(text = "Meta: $goal pasos", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Calorías: ${repo.calories?.let { "$it kcal" } ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = if (stepsToday == null) "Sin pasos recibidos" else "${(progress * 100).toInt()}% completado",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(
                title = "Pulso",
                value = repo.heartRate?.toString() ?: "—",
                unit = "lpm",
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Oxígeno",
                value = repo.spo2?.toString() ?: "—",
                unit = "%",
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Sueño",
                value = repo.sleepHours?.let { "%.1f".format(it) } ?: "—",
                unit = "h",
                modifier = Modifier.weight(1f),
            )
        }

        SectionTitle("Pasos de la semana")
        Card(modifier = Modifier.fillMaxWidth()) {
            if (repo.weeklySteps.isEmpty()) {
                Text(
                    text = "Todavía no hay historial semanal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                WeeklyBarChart(
                    values = repo.weeklySteps,
                    labels = repo.weekLabels,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        SectionTitle("Últimos entrenamientos")
        if (repo.workouts.isEmpty()) {
            Text(
                text = "Aún no hay entrenamientos registrados.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            repo.workouts.takeLast(3).reversed().forEach { workout ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(text = workout.type, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = formatDuration(workout.durationSeconds),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(text = "${workout.calories} kcal", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
