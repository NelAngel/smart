package com.ferefit.libre.ui.screens

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.ui.SectionTitle
import kotlin.math.cos
import kotlin.math.sin

private data class FacePalette(val name: String, val primary: Color, val secondary: Color)

private val facePalettes = listOf(
    FacePalette("Índigo", Color(0xFF5C6BC0), Color(0xFFFFC857)),
    FacePalette("Esmeralda", Color(0xFF26A69A), Color(0xFFFFE082)),
    FacePalette("Coral", Color(0xFFFF7043), Color(0xFFFFF3E0)),
    FacePalette("Rosa", Color(0xFFEC407A), Color(0xFFFFF59D)),
    FacePalette("Hielo", Color(0xFF4DD0E1), Color(0xFFFFFFFF)),
    FacePalette("Cobre", Color(0xFFD98555), Color(0xFFFFE0B2)),
)

@Composable
fun WatchFaceStoreScreen(
    repo: AppRepository,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("watch_face_store", Context.MODE_PRIVATE) }
    var refresh by remember { mutableStateOf(0) }

    fun paletteFor(faceId: String): FacePalette {
        val index = prefs.getInt("accent_$faceId", 0).coerceIn(facePalettes.indices)
        return facePalettes[index]
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Tienda de esferas", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Catálogo local con vista previa y colores personalizables. La esfera activa se guarda en la app; el envío de la esfera al reloj sigue pendiente del protocolo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val refreshKey = refresh
        repo.watchFaces.forEach { face ->
            val palette = paletteFor(face.id)
            val selected = repo.selectedWatchFace == face.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { repo.setWatchFace(face.id) },
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(108.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            WatchFacePreview(
                                faceId = face.id,
                                palette = palette,
                                selected = selected,
                                modifier = Modifier.size(108.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = face.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = face.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (selected) {
                                Text(
                                    text = "Esfera activa",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Text(text = "Color de acento", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        facePalettes.forEachIndexed { index, option ->
                            FilterChip(
                                selected = palette.name == option.name,
                                onClick = {
                                    prefs.edit().putInt("accent_${face.id}", index).apply()
                                    refresh = refreshKey + 1
                                },
                                label = { Text(option.name) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchFacePreview(
    faceId: String,
    palette: FacePalette,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val background = Color(0xFF11131A)
    val surface = Color(0xFF1E2230)
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = surface, radius = radius, center = center)
        drawCircle(
            color = if (selected) palette.primary else Color(0xFF3A3F52),
            radius = radius - 2f,
            center = center,
            style = Stroke(width = 6f),
        )

        val tickCount = if (faceId == "minimalista") 4 else 12
        for (index in 0 until tickCount) {
            val angle = Math.toRadians(index * 360.0 / tickCount - 90.0)
            val inner = radius * (if (index % 3 == 0) 0.78f else 0.84f)
            val outer = radius * 0.92f
            drawLine(
                color = Color(0xFFB9C0D4),
                start = Offset(
                    center.x + (cos(angle) * inner).toFloat(),
                    center.y + (sin(angle) * inner).toFloat(),
                ),
                end = Offset(
                    center.x + (cos(angle) * outer).toFloat(),
                    center.y + (sin(angle) * outer).toFloat(),
                ),
                strokeWidth = if (index % 3 == 0) 5f else 2.5f,
                cap = StrokeCap.Round,
            )
        }

        // Manecillas fijas a las 10:10 para la vista previa.
        fun hand(angleDegrees: Double, length: Float, width: Float, color: Color) {
            val angle = Math.toRadians(angleDegrees - 90.0)
            drawLine(
                color = color,
                start = center,
                end = Offset(
                    center.x + (cos(angle) * radius * length).toFloat(),
                    center.y + (sin(angle) * radius * length).toFloat(),
                ),
                strokeWidth = width,
                cap = StrokeCap.Round,
            )
        }
        hand(305.0, 0.52f, 8f, palette.secondary)
        hand(60.0, 0.72f, 6f, palette.primary)
        hand(180.0, 0.30f, 4f, Color(0xFFFF5252))

        if (faceId == "cronografo" || faceId == "deportivo") {
            drawCircle(
                color = palette.primary.copy(alpha = 0.8f),
                radius = radius * 0.16f,
                center = Offset(center.x, center.y + radius * 0.42f),
                style = Stroke(width = 4f),
            )
        }
        if (faceId == "neon" || faceId == "aurora") {
            drawCircle(
                color = palette.primary.copy(alpha = 0.35f),
                radius = radius * 0.55f,
                center = center,
                style = Stroke(width = 10f),
            )
        }
        if (faceId == "digital" || faceId == "deportivo") {
            drawLine(
                color = palette.secondary,
                start = Offset(center.x - radius * 0.28f, center.y + radius * 0.36f),
                end = Offset(center.x + radius * 0.28f, center.y + radius * 0.36f),
                strokeWidth = 7f,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(color = palette.primary, radius = radius * 0.06f, center = center)
    }
}
