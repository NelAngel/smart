package com.ferefit.libre.module.ai

import com.ferefit.libre.protocol.FreeFitProtocol
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class TranslateLanguage(val id: String, val label: String) {
    SPANISH("es", "Español"),
    ENGLISH("en", "Inglés"),
}

data class Phrase(val category: String, val spanish: String, val english: String)

object OfflineTranslator {
    val phrasebook: List<Phrase> = listOf(
        Phrase("Saludos", "Hola", "Hello"),
        Phrase("Saludos", "Buenos días", "Good morning"),
        Phrase("Saludos", "Buenas tardes", "Good afternoon"),
        Phrase("Saludos", "Buenas noches", "Good night"),
        Phrase("Saludos", "¿Cómo estás?", "How are you?"),
        Phrase("Saludos", "Mucho gusto", "Nice to meet you"),
        Phrase("Saludos", "Hasta luego", "See you later"),
        Phrase("Cortesía", "Por favor", "Please"),
        Phrase("Cortesía", "Gracias", "Thank you"),
        Phrase("Cortesía", "De nada", "You're welcome"),
        Phrase("Cortesía", "Perdón", "Sorry"),
        Phrase("Cortesía", "Disculpe", "Excuse me"),
        Phrase("Cortesía", "Sí", "Yes"),
        Phrase("Cortesía", "No", "No"),
        Phrase("Viajes", "¿Dónde está el hotel?", "Where is the hotel?"),
        Phrase("Viajes", "¿Dónde está el baño?", "Where is the bathroom?"),
        Phrase("Viajes", "¿Cuánto cuesta?", "How much does it cost?"),
        Phrase("Viajes", "Quiero un billete", "I want a ticket"),
        Phrase("Viajes", "¿Dónde está la estación?", "Where is the station?"),
        Phrase("Viajes", "¿Dónde está el aeropuerto?", "Where is the airport?"),
        Phrase("Viajes", "Necesito un taxi", "I need a taxi"),
        Phrase("Viajes", "¿Habla español?", "Do you speak Spanish?"),
        Phrase("Viajes", "No entiendo", "I don't understand"),
        Phrase("Viajes", "¿Puede ayudarme?", "Can you help me?"),
        Phrase("Viajes", "¿A qué hora abre?", "What time does it open?"),
        Phrase("Viajes", "¿A qué hora cierra?", "What time does it close?"),
        Phrase("Viajes", "Quiero reservar una habitación", "I want to book a room"),
        Phrase("Comida", "Tengo hambre", "I am hungry"),
        Phrase("Comida", "Tengo sed", "I am thirsty"),
        Phrase("Comida", "La cuenta, por favor", "The bill, please"),
        Phrase("Comida", "Un vaso de agua, por favor", "A glass of water, please"),
        Phrase("Comida", "¿Tiene menú vegetariano?", "Do you have a vegetarian menu?"),
        Phrase("Comida", "Está delicioso", "It is delicious"),
        Phrase("Emergencia", "Ayuda", "Help"),
        Phrase("Emergencia", "Necesito un médico", "I need a doctor"),
        Phrase("Emergencia", "Llame a la policía", "Call the police"),
        Phrase("Emergencia", "Llame a una ambulancia", "Call an ambulance"),
        Phrase("Emergencia", "Me siento mal", "I feel sick"),
        Phrase("Emergencia", "¿Dónde está el hospital?", "Where is the hospital?"),
        Phrase("Números", "Uno", "One"),
        Phrase("Números", "Dos", "Two"),
        Phrase("Números", "Tres", "Three"),
        Phrase("Números", "Cuatro", "Four"),
        Phrase("Números", "Cinco", "Five"),
        Phrase("Números", "Diez", "Ten"),
    )

    private val direct: Map<String, String> = buildMap {
        phrasebook.forEach { phrase ->
            put(normalize(phrase.spanish), phrase.english)
            put(normalize(phrase.english), phrase.spanish)
        }
    }

    private val words: Map<String, String> = buildMap {
        val pairs = listOf(
            "hola" to "hello", "adiós" to "goodbye", "gracias" to "thank you",
            "por" to "for", "favor" to "please", "agua" to "water", "comida" to "food",
            "hotel" to "hotel", "taxi" to "taxi", "baño" to "bathroom", "médico" to "doctor",
            "hospital" to "hospital", "ayuda" to "help", "policía" to "police",
            "ambulancia" to "ambulance", "dónde" to "where", "está" to "is",
            "cuánto" to "how much", "cuesta" to "costs", "quiero" to "I want",
            "necesito" to "I need", "tengo" to "I have", "puede" to "can you",
            "ayudarme" to "help me", "buenos" to "good", "días" to "morning",
            "tardes" to "afternoon", "noches" to "night", "sí" to "yes", "no" to "no",
            "casa" to "house", "coche" to "car", "tren" to "train", "avión" to "plane",
            "calle" to "street", "ciudad" to "city", "playa" to "beach", "tiempo" to "time",
            "hoy" to "today", "mañana" to "tomorrow", "ayer" to "yesterday",
            "uno" to "one", "dos" to "two", "tres" to "three", "cuatro" to "four",
            "cinco" to "five", "seis" to "six", "siete" to "seven", "ocho" to "eight",
            "nueve" to "nine", "diez" to "ten", "rojo" to "red", "azul" to "blue",
            "grande" to "big", "pequeño" to "small", "bueno" to "good", "malo" to "bad",
            "abierto" to "open", "cerrado" to "closed", "izquierda" to "left",
            "derecha" to "right", "recto" to "straight", "cerca" to "near", "lejos" to "far",
            "comer" to "eat", "beber" to "drink", "dormir" to "sleep", "caminar" to "walk",
            "correr" to "run", "familia" to "family", "amigo" to "friend", "amiga" to "friend",
            "café" to "coffee", "té" to "tea", "leche" to "milk", "pan" to "bread",
            "fruta" to "fruit", "verdura" to "vegetable", "carne" to "meat", "pescado" to "fish",
            "dinero" to "money", "tarjeta" to "card", "pasaporte" to "passport",
            "habitación" to "room", "llave" to "key", "puerta" to "door", "ventana" to "window",
            "farmacia" to "pharmacy", "mercado" to "market", "tienda" to "shop",
            "restaurante" to "restaurant", "iglesia" to "church", "museo" to "museum",
            "parque" to "park", "plaza" to "square", "puerto" to "port", "estación" to "station",
            "aeropuerto" to "airport", "billete" to "ticket", "mapa" to "map",
            "tren" to "train", "autobús" to "bus", "metro" to "subway", "barco" to "boat",
            "me" to "me", "tu" to "your", "mi" to "my", "el" to "the", "la" to "the",
            "los" to "the", "las" to "the", "un" to "a", "una" to "a", "y" to "and",
            "de" to "of", "en" to "in", "con" to "with", "sin" to "without", "para" to "for",
            "es" to "is", "son" to "are", "muy" to "very", "más" to "more", "menos" to "less",
        )
        pairs.forEach { (spanish, english) ->
            put("es:$spanish", english)
            put("en:$english", spanish)
        }
    }

    fun translate(text: String, from: TranslateLanguage, to: TranslateLanguage): String {
        if (from == to) return text
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        val key = normalize(trimmed)
        direct[key]?.let { mapped ->
            val trailing = trimmed.takeLastWhile { !it.isLetterOrDigit() }
            return if (trailing.isNotEmpty() && !mapped.endsWith(trailing)) mapped + trailing else mapped
        }
        val sourcePrefix = if (from == TranslateLanguage.SPANISH) "es:" else "en:"
        val tokens = trimmed.split(Regex("\\s+"))
        val translated = tokens.joinToString(" ") { token ->
            val wordKey = sourcePrefix + normalize(token.trim('.', ',', '?', '!', ';', ':', '¿', '¡'))
            val mapped = words[wordKey]
            if (mapped == null) token else preservePunctuation(token, mapped)
        }
        return if (trimmed.first().isUpperCase()) {
            translated.replaceFirstChar { it.uppercase() }
        } else {
            translated
        }
    }

    private fun preservePunctuation(original: String, replacement: String): String {
        val leading = original.takeWhile { !it.isLetterOrDigit() }
        val trailing = original.takeLastWhile { !it.isLetterOrDigit() }
        return leading + replacement + trailing
    }

    fun quickPhrases(from: TranslateLanguage, category: String): List<String> =
        phrasebook.filter { it.category == category }.map { if (from == TranslateLanguage.SPANISH) it.spanish else it.english }

    private fun normalize(value: String): String =
        value.lowercase(Locale.getDefault())
            .replace(Regex("[¿¡]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('.', '?', '!')
}

data class AssistantSnapshot(
    val userName: String,
    val steps: Int?,
    val heartRate: Int?,
    val spo2: Int?,
    val batteryPercent: Int?,
    val connected: Boolean,
    val locationLabel: String?,
    val dailyGoalSteps: Int,
    val now: LocalDateTime = LocalDateTime.now(),
)

object LocalAssistant {
    fun respond(query: String, snapshot: AssistantSnapshot): String {
        val text = query.trim().lowercase(Locale.getDefault())
        if (text.isEmpty()) return "Escribe una pregunta. Puedo ayudarte con la hora, tus datos del reloj y frases útiles."
        return when {
            text.contains("hola") || text.contains("buenos") || text.contains("buenas") ->
                "Hola, ${snapshot.userName.ifBlank { "Usuario" }}. ¿En qué puedo ayudarte?"
            text.contains("hora") ->
                "Son las ${snapshot.now.format(DateTimeFormatter.ofPattern("HH:mm"))}."
            text.contains("fecha") || text.contains("día") || text.contains("dia") ->
                "Hoy es ${snapshot.now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es")))}."
            text.contains("paso") || text.contains("meta") || text.contains("actividad") -> {
                val steps = snapshot.steps
                if (steps == null) "Todavía no he recibido pasos del reloj."
                else "Llevas $steps pasos de una meta de ${snapshot.dailyGoalSteps}."
            }
            text.contains("pulso") || text.contains("frecuencia") || text.contains("corazón") || text.contains("corazon") ->
                snapshot.heartRate?.let { "Tu última frecuencia cardiaca es de $it lpm." }
                    ?: "Todavía no he recibido la frecuencia cardiaca del reloj."
            text.contains("oxígeno") || text.contains("oxigeno") || text.contains("spo2") ->
                snapshot.spo2?.let { "Tu última saturación de oxígeno es del $it %." }
                    ?: "Todavía no he recibido el oxígeno en sangre del reloj."
            text.contains("batería") || text.contains("bateria") || text.contains("carga") ->
                snapshot.batteryPercent?.let { "La batería del reloj está al $it %." }
                    ?: "Todavía no he recibido el nivel de batería del reloj."
            text.contains("reloj") || text.contains("conect") ->
                if (snapshot.connected) "El reloj está conectado." else "El reloj no está conectado ahora mismo."
            text.contains("ubicación") || text.contains("ubicacion") || text.contains("dónde") || text.contains("donde") ->
                snapshot.locationLabel?.let { "Tu ubicación guardada es: $it." }
                    ?: "No hay ubicación guardada. Actívala en la pestaña Reloj."
            text.contains("traduc") ->
                "Abre el traductor de esta pantalla para traducir frases sin conexión."
            text.contains("ayuda") || text.contains("qué puedes") || text.contains("que puedes") ->
                "Puedo responder por la hora, la fecha, tus pasos, el pulso, el oxígeno, la batería, la conexión y la ubicación. Para traducir frases usa la pestaña Traductor."
            else -> "No tengo conexión a servicios de IA en la nube. Puedo ayudarte con la hora, la fecha, tus datos del reloj y la ubicación; para traducciones usa la pestaña Traductor."
        }
    }
}
