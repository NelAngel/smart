package com.ferefit.libre.sync

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ferefit.libre.ble.BleManager
import com.ferefit.libre.data.AppRepository
import com.ferefit.libre.data.ResolvedLocation
import com.ferefit.libre.module.prayer.QiblaCalculator
import com.ferefit.libre.protocol.FreeFitProtocol
import com.ferefit.libre.protocol.IncomingEvent
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SyncPhase {
    Idle,
    Syncing,
    Synced,
    WaitingProtocol,
    Partial,
}

enum class SyncStepStatus {
    Pending,
    Running,
    Done,
    WaitingProtocol,
    Unavailable,
    Failed,
}

enum class SyncOperation(val label: String) {
    TimeDate("Hora y fecha"),
    Profile("Perfil de usuario"),
    Location("Ubicación y zona horaria"),
    Settings("Ajustes y unidades"),
    AntiLost("Alerta anti-pérdida"),
    FindPhone("Vibrar al buscar teléfono"),
    Alarms("Alarmas"),
    WomenHealth("Salud femenina"),
    WatchFace("Esfera"),
    RequestMeasurements("Solicitar mediciones"),
}

data class SyncStep(
    val operation: SyncOperation,
    val label: String = operation.label,
    val status: SyncStepStatus = SyncStepStatus.Pending,
)

interface DeviceTransport {
    val protocolName: String?
    val isReady: Boolean
    suspend fun send(bytes: ByteArray): Boolean
}

class BleDeviceTransport(private val bleManager: BleManager) : DeviceTransport {
    override val protocolName: String?
        get() = bleManager.protocolFamily
    override val isReady: Boolean
        get() = bleManager.isFreeFitReady
    override suspend fun send(bytes: ByteArray): Boolean = bleManager.write(bytes)
}

private data class ExecutionResult(
    val status: SyncStepStatus,
    val message: String? = null,
)

class SyncManager(
    private val repo: AppRepository,
    private val transport: DeviceTransport,
    private val scope: CoroutineScope,
    private val locationProvider: (suspend () -> ResolvedLocation?)? = null,
    private val womenHealthProvider: (() -> ByteArray?)? = null,
) {
    var phase by mutableStateOf(SyncPhase.Idle)
        private set
    var message by mutableStateOf("Conecta tu reloj para sincronizar")
        private set
    var pendingChanges by mutableStateOf(0)
        private set
    val steps = mutableStateListOf<SyncStep>()

    private var job: Job? = null
    private var generation = 0

    init {
        repo.localChangeListener = { reason -> onLocalChange(reason) }
    }

    fun onDeviceReady() {
        pendingChanges = 0
        startSync(FULL_OPERATIONS, "reloj conectado")
    }

    fun onDeviceDisconnected() {
        generation += 1
        job?.cancel()
        job = null
        steps.clear()
        phase = SyncPhase.Idle
        message = "Reloj desconectado"
    }

    fun syncNow() {
        if (repo.connectedAddress == null) {
            message = "Conecta el reloj primero"
            return
        }
        pendingChanges = 0
        startSync(FULL_OPERATIONS, "sincronización manual")
    }

    fun requestMeasurementsNow() {
        if (repo.connectedAddress == null) {
            message = "Conecta el reloj primero"
            return
        }
        startSync(listOf(SyncOperation.RequestMeasurements), "solicitud de mediciones")
    }

    fun sendNavigationInfo(text: String, distanceMeters: Int, icon: Int = 0) {
        val frame = FreeFitProtocol.navigationInfo(icon, distanceMeters.coerceAtLeast(0), text)
        if (frame == null) {
            message = "Indica un destino para enviar la navegación"
            return
        }
        if (!transport.isReady) {
            message = "Conecta el reloj para enviar la navegación"
            return
        }
        scope.launch {
            message = if (transport.send(frame)) {
                "Navegación enviada al reloj"
            } else {
                "No se pudo enviar la navegación al reloj"
            }
        }
    }

    fun sendQiblaDirection(degrees: Int) {
        if (!transport.isReady) {
            message = "Conecta el reloj para enviar la qibla"
            return
        }
        val frame = FreeFitProtocol.qiblaDirection(degrees)
        scope.launch {
            message = if (transport.send(frame)) {
                "Qibla enviada al reloj ($degrees°)"
            } else {
                "No se pudo enviar la qibla al reloj"
            }
        }
    }

    fun syncWomenHealthNow() {
        if (repo.connectedAddress == null) {
            message = "Conecta el reloj primero"
            return
        }
        startSync(listOf(SyncOperation.WomenHealth), "salud femenina")
    }

    fun onDeviceData(frame: ByteArray) {
        when (val event = FreeFitProtocol.parse(frame)) {
            is IncomingEvent.Battery -> repo.applyBattery(event.percent)
            is IncomingEvent.Version -> repo.applyFirmware(event.version)
            is IncomingEvent.MeasurementDetail -> repo.applyMeasurementDetail(event.records)
            is IncomingEvent.SleepDetail -> repo.applySleepDetail(event.segments)
            is IncomingEvent.RealtimeHeart -> repo.applyRealtimeHeart(event)
            is IncomingEvent.RealtimeSteps -> repo.applySteps(event.steps, event.calories)
            is IncomingEvent.SportDetail -> repo.applySportDetail(event.record)
            is IncomingEvent.TimeSyncAck -> {
                if (event.success && phase == SyncPhase.Synced) {
                    message = "Hora y fecha confirmadas por el reloj"
                }
            }
            is IncomingEvent.DeviceInfo, is IncomingEvent.Unknown -> Unit
        }
    }

    private fun onLocalChange(reason: String) {
        val operations = operationsFor(reason)
        if (operations.isEmpty()) return
        if (repo.connectedAddress == null) {
            pendingChanges += 1
            message = "Cambio guardado ($reason). Se enviará al reloj al conectarlo."
            return
        }
        startSync(operations, reason)
    }

    private fun operationsFor(reason: String): List<SyncOperation> = when (reason) {
        "perfil", "perfil completado" -> listOf(
            SyncOperation.Profile,
            SyncOperation.Location,
            SyncOperation.Settings,
        )
        "ubicación" -> listOf(SyncOperation.Location)
        "esfera" -> listOf(SyncOperation.WatchFace)
        "anti-pérdida" -> listOf(SyncOperation.AntiLost)
        "vibrar al buscar teléfono" -> listOf(SyncOperation.FindPhone)
        "alarma" -> listOf(SyncOperation.Alarms)
        "entrenamiento" -> emptyList()
        else -> listOf(SyncOperation.Settings)
    }

    private fun startSync(operations: List<SyncOperation>, reason: String) {
        if (operations.isEmpty()) return
        job?.cancel()
        val myGeneration = ++generation
        steps.clear()
        operations.forEach { steps.add(SyncStep(it)) }
        pendingChanges = 0
        phase = SyncPhase.Syncing
        message = "Sincronizando: $reason"
        job = scope.launch {
            var waiting = false
            var incomplete = false
            var completed = 0
            var lastDetail: String? = null
            for ((index, operation) in operations.withIndex()) {
                if (myGeneration != generation) return@launch
                if (index !in steps.indices) continue
                steps[index] = steps[index].copy(status = SyncStepStatus.Running)
                message = "${operation.label}..."
                val result = execute(operation)
                if (myGeneration != generation) return@launch
                steps[index] = steps[index].copy(status = result.status)
                if (result.message != null) lastDetail = result.message
                when (result.status) {
                    SyncStepStatus.WaitingProtocol -> {
                        waiting = true
                        for (rest in index + 1 until steps.size) {
                            steps[rest] = steps[rest].copy(status = SyncStepStatus.WaitingProtocol)
                        }
                        break
                    }
                    SyncStepStatus.Failed, SyncStepStatus.Unavailable -> incomplete = true
                    SyncStepStatus.Done -> completed += 1
                    else -> Unit
                }
            }
            if (myGeneration != generation) return@launch
            phase = when {
                waiting -> SyncPhase.WaitingProtocol
                incomplete -> SyncPhase.Partial
                else -> SyncPhase.Synced
            }
            if (phase == SyncPhase.Synced) {
                if (completed > 0) repo.markSynced()
                message = lastDetail ?: "Reloj sincronizado"
            } else if (phase == SyncPhase.Partial) {
                message = lastDetail ?: "Sincronización parcial: algunos comandos no se enviaron"
            }
        }
    }

    private suspend fun execute(operation: SyncOperation): ExecutionResult {
        if (!transport.isReady) {
            return ExecutionResult(SyncStepStatus.WaitingProtocol, waitingMessage())
        }
        return when (operation) {
            SyncOperation.TimeDate -> syncTimeDate()
            SyncOperation.Profile -> syncProfile()
            SyncOperation.Location -> syncLocation()
            SyncOperation.Settings -> syncSettings()
            SyncOperation.AntiLost -> sendSingle(
                FreeFitProtocol.switchAntiLost(repo.antiLost),
                "Alerta anti-pérdida actualizada",
                "No se pudo enviar la alerta anti-pérdida",
            )
            SyncOperation.FindPhone -> sendSingle(
                FreeFitProtocol.switchFindBand(repo.findPhoneVibration),
                "Vibración al buscar teléfono actualizada",
                "No se pudo enviar la vibración al buscar teléfono",
            )
            SyncOperation.Alarms -> syncAlarms()
            SyncOperation.WomenHealth -> {
                val frame = womenHealthProvider?.invoke()
                if (frame == null) {
                    ExecutionResult(
                        SyncStepStatus.Done,
                        "Salud femenina: sin fecha de inicio configurada",
                    )
                } else {
                    sendSingle(
                        frame,
                        "Salud femenina enviada al reloj",
                        "No se pudo enviar la salud femenina",
                    )
                }
            }
            SyncOperation.WatchFace -> ExecutionResult(
                SyncStepStatus.Unavailable,
                "Cambio de esfera todavía no implementado para este protocolo",
            )
            SyncOperation.RequestMeasurements -> requestMeasurements()
        }
    }

    private fun waitingMessage(): String {
        return when (transport.protocolName) {
            "FreeFit" -> "Servicio FreeFit detectado, pero faltan permisos de notificación o características BLE"
            "JieLi" -> "Reloj JieLi detectado; su protocolo todavía no está implementado"
            null -> "No se detectó el servicio FreeFit del reloj; no se pueden enviar comandos"
            else -> "Protocolo ${transport.protocolName} detectado; todavía no está implementado"
        }
    }

    private suspend fun syncTimeDate(): ExecutionResult {
        val now = System.currentTimeMillis()
        val tzOffset = TimeZone.getDefault().getOffset(now) / 1000
        val frames = listOf(
            FreeFitProtocol.initStart(),
            FreeFitProtocol.syncTime(
                nowMillis = now,
                tzOffsetSeconds = tzOffset,
                hourFormat = 1,
                languageCode = FreeFitProtocol.languageCode(java.util.Locale.getDefault().language),
            ),
        )
        return if (sendFrames(frames)) {
            ExecutionResult(SyncStepStatus.Done)
        } else {
            ExecutionResult(SyncStepStatus.Failed, "No se pudo enviar la hora y fecha")
        }
    }

    private suspend fun syncProfile(): ExecutionResult {
        val sex = when (repo.gender) {
            "Hombre" -> 1
            "Mujer" -> 2
            else -> 0
        }
        val frame = FreeFitProtocol.setUserInfo(
            age = repo.age.coerceAtLeast(1),
            heightCm = repo.heightCm.coerceAtLeast(1),
            weightKg = repo.weightKg.coerceAtLeast(1f),
            stepWidthCm = 60,
            sex = sex,
            stepGoal = repo.dailyGoalSteps.coerceAtLeast(1),
        )
        return if (sendFrames(listOf(frame))) {
            ExecutionResult(SyncStepStatus.Done)
        } else {
            ExecutionResult(SyncStepStatus.Failed, "No se pudo enviar el perfil")
        }
    }

    private suspend fun syncLocation(): ExecutionResult {
        val savedLabel = repo.locationLabel?.trim()?.takeIf { it.isNotEmpty() }
        val resolved = if (savedLabel == null) {
            locationProvider?.invoke()
        } else {
            null
        }
        val target = savedLabel ?: resolved?.label?.trim()?.takeIf { it.isNotEmpty() }
        if (resolved != null) {
            repo.applyResolvedLocation(resolved.label)
            repo.updateCoordinates(resolved.latitude, resolved.longitude)
        }
        if (target == null) {
            return ExecutionResult(
                SyncStepStatus.Done,
                "Zona horaria enviada con la hora; activa la ubicación para enviarla al reloj",
            )
        }
        val frames = ArrayList<ByteArray>()
        frames.addAll(FreeFitProtocol.locationFrames(target))
        val latitude = resolved?.latitude ?: repo.lastLatitude
        val longitude = resolved?.longitude ?: repo.lastLongitude
        if (latitude != null && longitude != null) {
            frames.add(FreeFitProtocol.qiblaDirection(QiblaCalculator.direction(latitude, longitude)))
        }
        return if (frames.isNotEmpty() && sendFrames(frames)) {
            ExecutionResult(SyncStepStatus.Done, "Ubicación enviada: $target")
        } else {
            ExecutionResult(SyncStepStatus.Failed, "No se pudo enviar la ubicación")
        }
    }

    private suspend fun sendSingle(frame: ByteArray, successMessage: String, failureMessage: String): ExecutionResult {
        return if (sendFrames(listOf(frame))) {
            ExecutionResult(SyncStepStatus.Done, successMessage)
        } else {
            ExecutionResult(SyncStepStatus.Failed, failureMessage)
        }
    }

    private suspend fun syncSettings(): ExecutionResult {
        val frames = listOf(
            FreeFitProtocol.switchUnit(
                metric = repo.unitMetric,
                temperatureCelsius = true,
            ),
            FreeFitProtocol.controlSettings(
                notDisturb = repo.doNotDisturb,
                antiLost = repo.antiLost,
            ),
            FreeFitProtocol.configDeviceSettings(
                handsUpScreenOn = repo.raiseToWake,
                notificationsEnabled = repo.notificationsEnabled,
            ),
        )
        return if (sendFrames(frames)) {
            ExecutionResult(SyncStepStatus.Done)
        } else {
            ExecutionResult(SyncStepStatus.Failed, "No se pudieron enviar los ajustes")
        }
    }

    private suspend fun syncAlarms(): ExecutionResult {
        val frame = FreeFitProtocol.encodeAlarms(repo.alarms.toList())
        return if (sendFrames(listOf(frame))) {
            ExecutionResult(SyncStepStatus.Done)
        } else {
            ExecutionResult(SyncStepStatus.Failed, "No se pudieron enviar las alarmas")
        }
    }

    private suspend fun requestMeasurements(): ExecutionResult {
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val frames = listOf(
            FreeFitProtocol.queryBattery(),
            FreeFitProtocol.querySoftwareVersion(),
            FreeFitProtocol.queryMeasureData(year, month, day),
            FreeFitProtocol.querySleepData(year, month, day),
            FreeFitProtocol.querySportData(year, month, day),
            FreeFitProtocol.configRealtimeStepUpload(true),
            FreeFitProtocol.configRealtimeMeasure(0, true),
        )
        return if (sendFrames(frames)) {
            ExecutionResult(SyncStepStatus.Done)
        } else {
            ExecutionResult(SyncStepStatus.Failed, "No se pudieron solicitar las mediciones")
        }
    }

    private suspend fun sendFrames(frames: List<ByteArray>): Boolean {
        for (frame in frames) {
            val sent = transport.send(frame)
            if (!sent) return false
            delay(90)
        }
        return true
    }

    companion object {
        private val FULL_OPERATIONS = listOf(
            SyncOperation.TimeDate,
            SyncOperation.Profile,
            SyncOperation.Location,
            SyncOperation.Settings,
            SyncOperation.FindPhone,
            SyncOperation.Alarms,
            SyncOperation.WomenHealth,
            SyncOperation.RequestMeasurements,
        )
    }
}
