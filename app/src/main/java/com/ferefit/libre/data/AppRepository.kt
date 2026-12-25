package com.ferefit.libre.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ferefit.libre.protocol.IncomingEvent
import com.ferefit.libre.protocol.MeasurementRecord
import com.ferefit.libre.protocol.StepsRecord
import com.ferefit.libre.protocol.SleepSegment
import java.util.Calendar

class AppRepository(context: Context) {
    private val prefs = context.getSharedPreferences("ferefit_libre", Context.MODE_PRIVATE)

    var onboardingDone by mutableStateOf(prefs.getBoolean("onboarding_done", false))
    var userName by mutableStateOf(prefs.getString("user_name", "") ?: "")
    var age by mutableStateOf(prefs.getInt("age", 0))
    var gender by mutableStateOf(prefs.getString("gender", "Otro") ?: "Otro")
    var heightCm by mutableStateOf(prefs.getInt("height_cm", 0))
    var weightKg by mutableStateOf(prefs.getFloat("weight_kg", 0f))
    var dailyGoalSteps by mutableStateOf(prefs.getInt("goal_steps", 8000))
    var unitMetric by mutableStateOf(prefs.getBoolean("unit_metric", true))

    var boundDeviceName by mutableStateOf(prefs.getString("device_name", null))
    var boundDeviceAddress by mutableStateOf(prefs.getString("device_address", null))
    var connectedAddress by mutableStateOf<String?>(null)
    var batteryPercent by mutableStateOf<Int?>(null)
    var firmwareVersion by mutableStateOf<String?>(null)

    var selectedWatchFace by mutableStateOf(prefs.getString("watch_face", "clasico") ?: "clasico")
    var raiseToWake by mutableStateOf(prefs.getBoolean("raise_to_wake", true))
    var doNotDisturb by mutableStateOf(prefs.getBoolean("dnd", false))
    var antiLost by mutableStateOf(prefs.getBoolean("anti_lost", false))
    var notificationsEnabled by mutableStateOf(prefs.getBoolean("notifications", true))
    var findPhoneVibration by mutableStateOf(prefs.getBoolean("find_phone", true))

    var locationLabel by mutableStateOf(prefs.getString("location_label", null))
    var lastSyncAt by mutableStateOf(prefs.getLong("last_sync_at", 0L).takeIf { it > 0L })

    var steps by mutableStateOf<Int?>(null)
    var calories by mutableStateOf<Int?>(null)
    var heartRate by mutableStateOf<Int?>(null)
    var spo2 by mutableStateOf<Int?>(null)
    var sleepHours by mutableStateOf<Double?>(null)
    var weeklySteps by mutableStateOf<List<Int>>(emptyList())
    var heartRateSeries by mutableStateOf<List<Int>>(emptyList())
    var lastLatitude by mutableStateOf<Double?>(prefs.getString("last_lat", null)?.toDoubleOrNull())
    var lastLongitude by mutableStateOf<Double?>(prefs.getString("last_lng", null)?.toDoubleOrNull())

    val weekLabels = listOf("L", "M", "X", "J", "V", "S", "D")

    val watchFaces = listOf(
        WatchFace("clasico", "Clásico", "Analógico con fecha"),
        WatchFace("deportivo", "Deportivo", "Pasos, ritmo y batería"),
        WatchFace("minimalista", "Minimalista", "Solo hora y minutos"),
        WatchFace("digital", "Digital", "Hora digital y fecha completa"),
        WatchFace("neon", "Neón", "Manecillas luminosas sobre fondo oscuro"),
        WatchFace("aurora", "Aurora", "Degradado azul y verde con hora"),
        WatchFace("cronografo", "Cronógrafo", "Esfera deportiva con subesferas"),
        WatchFace("floral", "Floral", "Decoración suave en tonos cálidos"),
    )

    val workouts = mutableStateListOf<Workout>()
    val alarms = mutableStateListOf<AlarmItem>()

    var localChangeListener: ((String) -> Unit)? = null

    private val hourlySteps = mutableMapOf<Int, Pair<Int, Int>>()
    private val sleepSegments = mutableMapOf<Long, SleepSegment>()

    fun hasMeasurements(): Boolean =
        steps != null || heartRate != null || spo2 != null || sleepHours != null

    fun completeOnboarding(
        name: String,
        ageValue: Int,
        height: Int,
        weight: Float,
        genderValue: String,
        goal: Int,
    ) {
        userName = name
        age = ageValue
        heightCm = height
        weightKg = weight
        gender = genderValue
        dailyGoalSteps = goal
        onboardingDone = true
        prefs.edit()
            .putBoolean("onboarding_done", true)
            .putString("user_name", name)
            .putInt("age", ageValue)
            .putInt("height_cm", height)
            .putFloat("weight_kg", weight)
            .putString("gender", genderValue)
            .putInt("goal_steps", goal)
            .apply()
        notifyChange("perfil completado")
    }

    fun saveProfile(
        name: String,
        ageValue: Int,
        height: Int,
        weight: Float,
        genderValue: String,
        goal: Int,
        metric: Boolean,
    ) {
        userName = name
        age = ageValue
        heightCm = height
        weightKg = weight
        gender = genderValue
        dailyGoalSteps = goal
        unitMetric = metric
        prefs.edit()
            .putString("user_name", name)
            .putInt("age", ageValue)
            .putInt("height_cm", height)
            .putFloat("weight_kg", weight)
            .putString("gender", genderValue)
            .putInt("goal_steps", goal)
            .putBoolean("unit_metric", metric)
            .apply()
        notifyChange("perfil")
    }

    fun bindDevice(name: String?, address: String) {
        val resolvedName = name?.takeIf { it.isNotBlank() } ?: "Dispositivo $address"
        boundDeviceName = resolvedName
        boundDeviceAddress = address
        prefs.edit()
            .putString("device_name", resolvedName)
            .putString("device_address", address)
            .apply()
    }

    fun connectDevice(address: String, name: String?) {
        bindDevice(name, address)
        connectedAddress = address
    }

    fun disconnectDevice() {
        connectedAddress = null
    }

    fun unbindDevice() {
        boundDeviceName = null
        boundDeviceAddress = null
        connectedAddress = null
        prefs.edit()
            .remove("device_name")
            .remove("device_address")
            .apply()
    }

    fun setLocation(label: String) {
        val clean = label.trim().takeIf { it.isNotEmpty() }
        locationLabel = clean
        prefs.edit().apply {
            if (clean == null) remove("location_label") else putString("location_label", clean)
        }.apply()
        notifyChange("ubicación")
    }

    fun applyResolvedLocation(label: String) {
        val clean = label.trim().takeIf { it.isNotEmpty() } ?: return
        locationLabel = clean
        prefs.edit().putString("location_label", clean).apply()
    }

    fun updateCoordinates(latitude: Double, longitude: Double) {
        if (!latitude.isFinite() || !longitude.isFinite()) return
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return
        lastLatitude = latitude
        lastLongitude = longitude
        prefs.edit()
            .putString("last_lat", latitude.toString())
            .putString("last_lng", longitude.toString())
            .apply()
    }

    fun hasCoordinates(): Boolean = lastLatitude != null && lastLongitude != null

    fun setWatchFace(id: String) {
        selectedWatchFace = id
        prefs.edit().putString("watch_face", id).apply()
        notifyChange("esfera")
    }

    fun updateRaiseToWake(value: Boolean) {
        raiseToWake = value
        prefs.edit().putBoolean("raise_to_wake", value).apply()
        notifyChange("levantar muñeca")
    }

    fun updateDoNotDisturb(value: Boolean) {
        doNotDisturb = value
        prefs.edit().putBoolean("dnd", value).apply()
        notifyChange("no molestar")
    }

    fun updateAntiLost(value: Boolean) {
        antiLost = value
        prefs.edit().putBoolean("anti_lost", value).apply()
        notifyChange("anti-pérdida")
    }

    fun updateNotificationsEnabled(value: Boolean) {
        notificationsEnabled = value
        prefs.edit().putBoolean("notifications", value).apply()
        notifyChange("notificaciones")
    }

    fun updateFindPhoneVibration(value: Boolean) {
        findPhoneVibration = value
        prefs.edit().putBoolean("find_phone", value).apply()
        notifyChange("vibrar al buscar teléfono")
    }

    fun toggleAlarm(index: Int, enabled: Boolean) {
        if (index !in alarms.indices) return
        val current = alarms[index]
        alarms[index] = current.copy(enabled = enabled)
        notifyChange("alarma")
    }

    fun addAlarm(hour: Int, minute: Int, label: String) {
        alarms.add(AlarmItem(hour, minute, true, label))
        notifyChange("alarma")
    }

    fun addWorkout(type: String, durationSeconds: Int) {
        val minutes = durationSeconds / 60
        val burned = when (type) {
            "Correr" -> minutes * 9
            "Ciclismo" -> minutes * 7
            else -> minutes * 4
        }
        val nextId = (workouts.maxOfOrNull { it.id } ?: 0) + 1
        workouts.add(
            0,
            Workout(
                id = nextId,
                type = type,
                durationSeconds = durationSeconds,
                calories = burned,
                timestamp = System.currentTimeMillis(),
            ),
        )
        notifyChange("entrenamiento")
    }

    fun markSynced() {
        lastSyncAt = System.currentTimeMillis()
        prefs.edit().putLong("last_sync_at", lastSyncAt ?: 0L).apply()
    }

    fun applyBattery(percent: Int) {
        if (percent in 0..100) batteryPercent = percent
    }

    fun applyFirmware(version: String) {
        firmwareVersion = version
    }

    fun applyMeasurementDetail(records: List<MeasurementRecord>) {
        if (records.isEmpty()) return
        val sorted = records.sortedBy { it.timestampMillis }
        val latest = sorted.last()
        latest.heartRate?.takeIf { it in 1..250 }?.let {
            heartRate = it
            appendHeartRate(it)
        }
        latest.bloodOxygen?.takeIf { it in 50..100 }?.let { spo2 = it }
        markSynced()
    }

    fun applySleepDetail(segments: List<com.ferefit.libre.protocol.SleepSegment>) {
        segments.forEach { segment ->
            sleepSegments[segment.startTimeMillis] = segment
        }
        if (sleepSegments.isEmpty()) return
        val totalMinutes = sleepSegments.values.sumOf { it.minutes }
        sleepHours = totalMinutes / 60.0
    }

    fun applyRealtimeHeart(event: IncomingEvent.RealtimeHeart) {
        if (event.heartRate in 1..250) {
            heartRate = event.heartRate
            appendHeartRate(event.heartRate)
        }
        if (event.bloodOxygen in 50..100) {
            spo2 = event.bloodOxygen
        }
    }

    fun applySteps(stepsValue: Int, caloriesValue: Int) {
        if (stepsValue in 0..1_000_000) {
            steps = stepsValue
        }
        if (caloriesValue in 0..100_000) {
            calories = caloriesValue
        }
    }

    fun applySportDetail(record: StepsRecord) {
        val now = Calendar.getInstance()
        val todayYear = now.get(Calendar.YEAR)
        val todayMonth = now.get(Calendar.MONTH) + 1
        val todayDay = now.get(Calendar.DAY_OF_MONTH)
        if (record.year != todayYear || record.month != todayMonth || record.day != todayDay) return
        if (record.hour == null) {
            steps = record.steps
            calories = record.calories
            return
        }
        hourlySteps[record.hour] = record.steps to record.calories
        steps = hourlySteps.values.sumOf { it.first }
        calories = hourlySteps.values.sumOf { it.second }
    }

    private fun appendHeartRate(value: Int) {
        heartRateSeries = (heartRateSeries + value).takeLast(12)
    }

    private fun notifyChange(reason: String) {
        localChangeListener?.invoke(reason)
    }
}
