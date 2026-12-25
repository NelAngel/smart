package com.ferefit.libre.ui.screens

import android.speech.tts.TextToSpeech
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.module.ai.AssistantSnapshot
import com.ferefit.libre.module.ai.LocalAssistant
import com.ferefit.libre.module.ai.OfflineTranslator
import com.ferefit.libre.module.ai.TranslateLanguage
import com.ferefit.libre.ui.SectionTitle
import java.time.LocalDateTime
import java.util.Locale

@Composable
fun AiModuleScreen(repo: AppRepository, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var mode by remember { mutableStateOf("Traductor") }

    var fromLanguage by remember { mutableStateOf(TranslateLanguage.SPANISH) }
    var toLanguage by remember { mutableStateOf(TranslateLanguage.ENGLISH) }
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Saludos") }

    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { tts.stop() }
            runCatching { tts.shutdown() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Traducción e IA", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Funciones locales sin conexión. La traducción en la nube y el asistente de voz de la app original dependían de internet, por lo que aquí se ofrecen alternativas sin red.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Traductor", "Asistente").forEach { option ->
                FilterChip(
                    selected = mode == option,
                    onClick = { mode = option },
                    label = { Text(option) },
                )
            }
        }

        if (mode == "Traductor") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(TranslateLanguage.SPANISH, TranslateLanguage.ENGLISH).forEach { language ->
                            FilterChip(
                                selected = fromLanguage == language,
                                onClick = {
                                    if (toLanguage == language) toLanguage = if (language == TranslateLanguage.SPANISH) TranslateLanguage.ENGLISH else TranslateLanguage.SPANISH
                                    fromLanguage = language
                                },
                                label = { Text("Desde ${language.label}") },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(TranslateLanguage.SPANISH, TranslateLanguage.ENGLISH).forEach { language ->
                            FilterChip(
                                selected = toLanguage == language,
                                onClick = {
                                    if (fromLanguage == language) fromLanguage = if (language == TranslateLanguage.SPANISH) TranslateLanguage.ENGLISH else TranslateLanguage.SPANISH
                                    toLanguage = language
                                },
                                label = { Text("Hacia ${language.label}") },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val oldFrom = fromLanguage
                            fromLanguage = toLanguage
                            toLanguage = oldFrom
                            if (output.isNotBlank()) {
                                input = output
                                output = ""
                            }
                        },
                    ) {
                        Text("Intercambiar idiomas")
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = {
                            input = it
                            output = ""
                        },
                        label = { Text("Texto en ${fromLanguage.label}") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            output = OfflineTranslator.translate(input, fromLanguage, toLanguage)
                        }) {
                            Text("Traducir")
                        }
                        OutlinedButton(
                            onClick = {
                                if (output.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(output))
                                }
                            },
                            enabled = output.isNotBlank(),
                        ) {
                            Text("Copiar")
                        }
                        OutlinedButton(
                            onClick = {
                                if (output.isNotBlank()) {
                                    val locale = if (toLanguage == TranslateLanguage.ENGLISH) Locale.US else Locale.forLanguageTag("es-ES")
                                    tts.language = locale
                                    tts.speak(output, TextToSpeech.QUEUE_FLUSH, null, "ferefit-translate")
                                }
                            },
                            enabled = output.isNotBlank() && ttsReady,
                        ) {
                            Text("Escuchar")
                        }
                    }
                    if (output.isNotBlank()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(text = "Resultado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(text = output, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }

            SectionTitle("Frases útiles")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OfflineTranslator.phrasebook.map { it.category }.distinct().forEach { itemCategory ->
                    FilterChip(
                        selected = category == itemCategory,
                        onClick = { category = itemCategory },
                        label = { Text(itemCategory) },
                    )
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OfflineTranslator.phrasebook.filter { it.category == category }.forEach { phrase ->
                        val phraseText = if (fromLanguage == TranslateLanguage.SPANISH) phrase.spanish else phrase.english
                        OutlinedButton(
                            onClick = {
                                input = phraseText
                                output = OfflineTranslator.translate(phraseText, fromLanguage, toLanguage)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (fromLanguage == TranslateLanguage.SPANISH) "${phrase.spanish}  →  ${phrase.english}"
                                else "${phrase.english}  →  ${phrase.spanish}",
                            )
                        }
                    }
                }
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Asistente local",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Pregunta por la hora, la fecha, tus pasos, el pulso, el oxígeno, la batería, el reloj o la ubicación.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "¿Qué hora es?",
                            "¿Cuántos pasos llevo?",
                            "¿Cómo está el reloj?",
                            "¿Dónde estoy?",
                        ).forEach { suggestion ->
                            OutlinedButton(onClick = {
                                question = suggestion
                                answer = askAssistant(suggestion, repo)
                            }) {
                                Text(suggestion)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("Escribe tu pregunta") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                    )
                    Button(
                        onClick = { answer = askAssistant(question, repo) },
                        enabled = question.isNotBlank(),
                    ) {
                        Text("Preguntar")
                    }
                    if (answer.isNotBlank()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = answer,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun askAssistant(question: String, repo: AppRepository): String =
    LocalAssistant.respond(
        query = question,
        snapshot = AssistantSnapshot(
            userName = repo.userName,
            steps = repo.steps,
            heartRate = repo.heartRate,
            spo2 = repo.spo2,
            batteryPercent = repo.batteryPercent,
            connected = repo.connectedAddress != null,
            locationLabel = repo.locationLabel,
            dailyGoalSteps = repo.dailyGoalSteps,
            now = LocalDateTime.now(),
        ),
    )
