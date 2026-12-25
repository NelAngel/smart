package com.ferefit.libre.module.women

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ferefit.libre.protocol.FreeFitProtocol
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import org.json.JSONArray
import org.json.JSONObject

data class CycleSettings(
    val lastPeriodStart: LocalDate? = null,
    val periodLength: Int = 5,
    val cycleLength: Int = 28,
    val deviceReminder: Boolean = false,
    val ovulationReminder: Boolean = false,
)

data class CyclePrediction(
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val ovulationDay: LocalDate,
    val fertileStart: LocalDate,
    val fertileEnd: LocalDate,
)

fun CycleSettings.toProtocolFrame(): ByteArray? {
    val start = lastPeriodStart ?: return null
    return FreeFitProtocol.womenHealthFrame(
        periodLength = periodLength,
        cycleLength = cycleLength,
        year = start.year,
        month = start.monthValue,
        day = start.dayOfMonth,
        deviceNotice = deviceReminder,
        ovulationNotice = ovulationReminder,
    )
}

object CycleCalculator {
    fun predict(settings: CycleSettings, from: LocalDate = LocalDate.now()): CyclePrediction? {
        val start = settings.lastPeriodStart ?: return null
        val cycle = settings.cycleLength.coerceIn(20, 45)
        val period = settings.periodLength.coerceIn(1, 10)
        var nextStart = start
        while (nextStart.isBefore(from)) {
            nextStart = nextStart.plusDays(cycle.toLong())
        }
        val ovulation = nextStart.minusDays(14)
        return CyclePrediction(
            periodStart = nextStart,
            periodEnd = nextStart.plusDays((period - 1).toLong()),
            ovulationDay = ovulation,
            fertileStart = ovulation.minusDays(5),
            fertileEnd = ovulation.plusDays(1),
        )
    }

    fun upcomingCycles(settings: CycleSettings, from: LocalDate = LocalDate.now(), count: Int = 3): List<CyclePrediction> {
        val first = predict(settings, from) ?: return emptyList()
        val cycle = settings.cycleLength.coerceIn(20, 45)
        return (0 until count.coerceAtLeast(0)).map { index ->
            first.copy(
                periodStart = first.periodStart.plusDays(index.toLong() * cycle),
                periodEnd = first.periodEnd.plusDays(index.toLong() * cycle),
                ovulationDay = first.ovulationDay.plusDays(index.toLong() * cycle),
                fertileStart = first.fertileStart.plusDays(index.toLong() * cycle),
                fertileEnd = first.fertileEnd.plusDays(index.toLong() * cycle),
            )
        }
    }

    fun cycleDay(settings: CycleSettings, today: LocalDate = LocalDate.now()): Int? {
        val start = settings.lastPeriodStart ?: return null
        if (today.isBefore(start)) return null
        val cycle = settings.cycleLength.coerceIn(20, 45)
        return (ChronoUnit.DAYS.between(start, today) % cycle).toInt() + 1
    }
}

data class CycleLog(
    val date: String,
    val flow: String,
    val mood: String,
    val symptoms: String,
    val notes: String,
)

class WomenHealthStore(context: Context) {
    private val prefs = context.getSharedPreferences("women_health", Context.MODE_PRIVATE)

    var settings by mutableStateOf(loadSettings())
        private set
    val logs = mutableStateListOf<CycleLog>()

    init {
        loadLogs()
    }

    fun updateSettings(
        lastPeriodStart: LocalDate?,
        periodLength: Int,
        cycleLength: Int,
        deviceReminder: Boolean,
        ovulationReminder: Boolean,
    ) {
        val updated = CycleSettings(
            lastPeriodStart = lastPeriodStart,
            periodLength = periodLength.coerceIn(1, 10),
            cycleLength = cycleLength.coerceIn(20, 45),
            deviceReminder = deviceReminder,
            ovulationReminder = ovulationReminder,
        )
        settings = updated
        prefs.edit()
            .putString("last_period", updated.lastPeriodStart?.toString() ?: "")
            .putInt("period_length", updated.periodLength)
            .putInt("cycle_length", updated.cycleLength)
            .putBoolean("device_reminder", updated.deviceReminder)
            .putBoolean("ovulation_reminder", updated.ovulationReminder)
            .apply()
    }

    fun addLog(log: CycleLog) {
        logs.add(0, log)
        saveLogs()
    }

    fun removeLog(index: Int) {
        if (index !in logs.indices) return
        logs.removeAt(index)
        saveLogs()
    }

    private fun loadSettings(): CycleSettings {
        val startText = prefs.getString("last_period", "") ?: ""
        val start = runCatching { LocalDate.parse(startText) }.getOrNull()
        return CycleSettings(
            lastPeriodStart = start,
            periodLength = prefs.getInt("period_length", 5),
            cycleLength = prefs.getInt("cycle_length", 28),
            deviceReminder = prefs.getBoolean("device_reminder", false),
            ovulationReminder = prefs.getBoolean("ovulation_reminder", false),
        )
    }

    private fun loadLogs() {
        logs.clear()
        val raw = prefs.getString("logs", "[]") ?: "[]"
        runCatching {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                logs.add(
                    CycleLog(
                        date = item.optString("date"),
                        flow = item.optString("flow"),
                        mood = item.optString("mood"),
                        symptoms = item.optString("symptoms"),
                        notes = item.optString("notes"),
                    ),
                )
            }
        }
    }

    private fun saveLogs() {
        val array = JSONArray()
        logs.forEach { log ->
            array.put(
                JSONObject()
                    .put("date", log.date)
                    .put("flow", log.flow)
                    .put("mood", log.mood)
                    .put("symptoms", log.symptoms)
                    .put("notes", log.notes),
            )
        }
        prefs.edit().putString("logs", array.toString()).apply()
    }
}
