package com.ferefit.libre.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.sync.SyncManager
import com.ferefit.libre.ui.MetricCard
import com.ferefit.libre.ui.SectionTitle
import com.ferefit.libre.ui.Sparkline
import com.ferefit.libre.ui.SyncStatusCard
import com.ferefit.libre.ui.WeeklyBarChart

@Composable
fun HealthScreen(repo: AppRepository, syncManager: SyncManager) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Salud", style = MaterialTheme.typography.headlineMedium)
        SyncStatusCard(repo = repo, syncManager = syncManager)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(
                title = "Frecuencia cardiaca",
                value = repo.heartRate?.toString() ?: "—",
                unit = "lpm",
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Oxígeno en sangre",
                value = repo.spo2?.toString() ?: "—",
                unit = "%",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(
                title = "Presión arterial",
                value = if (repo.systolic != null && repo.diastolic != null) {
                    "${repo.systolic}/${repo.diastolic}"
                } else {
                    "—"
                },
                unit = "mmHg",
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Temperatura",
                value = repo.temperature?.let { "%.1f".format(it) } ?: "—",
                unit = "°C",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(
                title = "Glucosa",
                value = repo.glucose?.toString() ?: "—",
                unit = "mg/dL",
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Peso",
                value = "%.1f".format(repo.weightKg),
                unit = "kg",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(
                title = "Sueño",
                value = repo.sleepHours?.let { "%.1f".format(it) } ?: "—",
                unit = "horas",
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "Pasos",
                value = repo.steps?.toString() ?: "—",
                unit = "hoy",
                modifier = Modifier.weight(1f),
            )
        }

        SectionTitle("Ritmo cardiaco reciente")
        Card(modifier = Modifier.fillMaxWidth()) {
            if (repo.heartRateSeries.size < 2) {
                Text(
                    text = "Solicita mediciones al reloj para ver tu ritmo cardiaco.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                Sparkline(
                    values = repo.heartRateSeries,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        SectionTitle("Pasos por día")
        Card(modifier = Modifier.fillMaxWidth()) {
            if (repo.weeklySteps.isEmpty()) {
                Text(
                    text = "Todavía no hay historial de pasos.",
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

        Text(
            text = "Los valores mostrados provienen únicamente de las mediciones recibidas del reloj conectado.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
