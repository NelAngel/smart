package com.ferefit.libre.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

object BleUuids {
    val FREE_FIT_SERVICE: UUID = UUID.fromString("6e40fc00-b5a3-f393-e0a9-e50e24dcca9e")
    val FREE_FIT_WRITE: UUID = UUID.fromString("6e40fc20-b5a3-f393-e0a9-e50e24dcca9e")
    val FREE_FIT_NOTIFY: UUID = UUID.fromString("6e40fc21-b5a3-f393-e0a9-e50e24dcca9e")
    val JL_SERVICE: UUID = UUID.fromString("0000ae00-0000-1000-8000-00805f9b34fb")
    val JL_WRITE: UUID = UUID.fromString("0000ae01-0000-1000-8000-00805f9b34fb")
    val JL_NOTIFY: UUID = UUID.fromString("0000ae02-0000-1000-8000-00805f9b34fb")
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
}

class BleManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val manager = appContext.getSystemService(BluetoothManager::class.java)
    val adapter = manager?.adapter

    var onData: ((ByteArray) -> Unit)? = null
    var onConnected: ((String, String?) -> Unit)? = null
    var onReady: (() -> Unit)? = null
    var onDisconnected: (() -> Unit)? = null

    var protocolFamily: String? = null
        private set

    var isFreeFitReady: Boolean = false
        private set

    private var scanCallback: ScanCallback? = null
    private var gatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null
    private var pendingWrite: ((Boolean) -> Unit)? = null
    private val writeMutex = Mutex()
    private var notificationEnabled = false
    private var readyNotified = false
    private var connectingName: String? = null
    private var connectedNotified = false

    @SuppressLint("MissingPermission")
    fun startScan(onDevice: (ScannedDevice) -> Unit, onError: (String) -> Unit) {
        val currentAdapter = adapter
        if (currentAdapter == null || !currentAdapter.isEnabled) {
            onError("Bluetooth desactivado")
            return
        }
        val scanner = currentAdapter.bluetoothLeScanner
        if (scanner == null) {
            onError("Escaneo BLE no disponible")
            return
        }
        stopScan()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                mainHandler.post {
                    onDevice(ScannedDevice(device.name, device.address, result.rssi))
                }
            }

            override fun onScanFailed(errorCode: Int) {
                mainHandler.post { onError("Error de escaneo BLE: $errorCode") }
            }
        }
        scanCallback = callback
        scanner.startScan(callback)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val callback = scanCallback ?: return
        scanCallback = null
        adapter?.bluetoothLeScanner?.stopScan(callback)
    }

    @SuppressLint("MissingPermission")
    fun connect(
        address: String,
        deviceName: String?,
        onStatus: (String) -> Unit,
        onServices: (List<GattServiceInfo>) -> Unit,
    ) {
        val currentAdapter = adapter
        if (currentAdapter == null) {
            onStatus("Bluetooth no disponible")
            return
        }
        val device = currentAdapter.getRemoteDevice(address)
        if (gatt != null) {
            disconnect(silent = true)
        }
        connectingName = deviceName
        connectedNotified = false
        onStatus("Conectando a $address...")
        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (g !== gatt) {
                    runCatching { g.close() }
                    return
                }
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        mainHandler.post {
                            if (!connectedNotified) {
                                connectedNotified = true
                                onStatus("Conectado, descubriendo servicios...")
                                onConnected?.invoke(g.device.address, connectingName)
                            }
                        }
                        g.discoverServices()
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        val message = if (status == BluetoothGatt.GATT_SUCCESS) {
                            "Desconectado"
                        } else {
                            "Desconectado (estado $status)"
                        }
                        clearGattState()
                        runCatching { g.close() }
                        mainHandler.post {
                            onStatus(message)
                            onDisconnected?.invoke()
                        }
                    }
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                if (g !== gatt) return
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    mainHandler.post { onStatus("Error descubriendo servicios: $status") }
                    notifyReadyOnce()
                    return
                }
                val services = g.services.map { service ->
                    GattServiceInfo(
                        uuid = service.uuid.toString(),
                        characteristics = service.characteristics.map { characteristic ->
                            GattCharacteristicInfo(
                                uuid = characteristic.uuid.toString(),
                                properties = characteristic.properties,
                            )
                        },
                    )
                }
                mainHandler.post {
                    onServices(services)
                    onStatus("Servicios descubiertos: ${services.size}")
                }

                val freeFitService = g.getService(BleUuids.FREE_FIT_SERVICE)
                val jlService = g.getService(BleUuids.JL_SERVICE)
                when {
                    freeFitService != null -> {
                        protocolFamily = "FreeFit"
                        writeCharacteristic = freeFitService.getCharacteristic(BleUuids.FREE_FIT_WRITE)
                        notifyCharacteristic = freeFitService.getCharacteristic(BleUuids.FREE_FIT_NOTIFY)
                        if (writeCharacteristic == null || notifyCharacteristic == null) {
                            mainHandler.post { onStatus("Servicio FreeFit incompleto") }
                            notifyReadyOnce()
                        } else {
                            enableNotifications(g, notifyCharacteristic!!)
                        }
                    }
                    jlService != null -> {
                        protocolFamily = "JieLi"
                        writeCharacteristic = jlService.getCharacteristic(BleUuids.JL_WRITE)
                        notifyCharacteristic = jlService.getCharacteristic(BleUuids.JL_NOTIFY)
                        mainHandler.post { onStatus("Servicio JieLi detectado") }
                        notifyReadyOnce()
                    }
                    else -> {
                        protocolFamily = null
                        writeCharacteristic = null
                        notifyCharacteristic = null
                        mainHandler.post { onStatus("No se detectó el servicio FreeFit ni JieLi") }
                        notifyReadyOnce()
                    }
                }
            }

            @SuppressLint("MissingPermission")
            private fun enableNotifications(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                val notified = g.setCharacteristicNotification(characteristic, true)
                val descriptor = characteristic.getDescriptor(BleUuids.CCCD)
                if (!notified || descriptor == null) {
                    notificationEnabled = notified && descriptor == null
                    mainHandler.post { onStatus("Notificaciones BLE activadas sin descriptor") }
                    notifyReadyOnce()
                    return
                }
                val enableIndication = (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0
                val value = if (enableIndication) {
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                } else {
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                }
                val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    g.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    descriptor.value = value
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(descriptor)
                }
                if (!started) {
                    notificationEnabled = false
                    mainHandler.post { onStatus("No se pudieron activar las notificaciones") }
                    notifyReadyOnce()
                }
            }

            override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                if (g !== gatt) return
                notificationEnabled = status == BluetoothGatt.GATT_SUCCESS
                mainHandler.post {
                    onStatus(
                        if (notificationEnabled) "Notificaciones BLE activas" else "Error activando notificaciones: $status",
                    )
                }
                notifyReadyOnce()
            }

            override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (g !== gatt) return
                @Suppress("DEPRECATION")
                val value = characteristic.value?.copyOf() ?: return
                mainHandler.post { onData?.invoke(value) }
            }

            override fun onCharacteristicChanged(
                g: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray,
            ) {
                if (g !== gatt) return
                mainHandler.post { onData?.invoke(value.copyOf()) }
            }

            override fun onCharacteristicWrite(
                g: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int,
            ) {
                if (g !== gatt) return
                val callback = pendingWrite
                pendingWrite = null
                mainHandler.post { callback?.invoke(status == BluetoothGatt.GATT_SUCCESS) }
            }
        }
        gatt = device.connectGatt(appContext, false, callback, BluetoothDevice.TRANSPORT_LE)
    }

    private fun notifyReadyOnce() {
        if (readyNotified) return
        readyNotified = true
        isFreeFitReady = protocolFamily == "FreeFit" &&
            writeCharacteristic != null &&
            notifyCharacteristic != null &&
            notificationEnabled
        mainHandler.post {
            onReady?.invoke()
        }
    }

    suspend fun write(bytes: ByteArray): Boolean {
        return withTimeoutOrNull(2500L) {
            writeMutex.withLock {
                val g = gatt
                val characteristic = writeCharacteristic
                if (g == null || characteristic == null || !isFreeFitReady) {
                    return@withLock false
                }
                suspendCancellableCoroutine { continuation ->
                    pendingWrite = { success ->
                        if (continuation.isActive) continuation.resume(success)
                    }
                    continuation.invokeOnCancellation {
                        pendingWrite = null
                    }
                    val writeType = if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) {
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    } else {
                        BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    }
                    val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        g.writeCharacteristic(characteristic, bytes, writeType) == BluetoothStatusCodes.SUCCESS
                    } else {
                        @Suppress("DEPRECATION")
                        characteristic.writeType = writeType
                        @Suppress("DEPRECATION")
                        characteristic.value = bytes
                        @Suppress("DEPRECATION")
                        g.writeCharacteristic(characteristic)
                    }
                    if (!started) {
                        pendingWrite = null
                        if (continuation.isActive) continuation.resume(false)
                    }
                }
            }
        } ?: false
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        disconnect(silent = false)
    }

    @SuppressLint("MissingPermission")
    private fun disconnect(silent: Boolean) {
        val current = gatt ?: return
        clearGattState()
        runCatching { current.disconnect() }
        runCatching { current.close() }
        if (!silent) {
            mainHandler.post {
                onDisconnected?.invoke()
            }
        }
    }

    private fun clearGattState() {
        val callback = pendingWrite
        pendingWrite = null
        callback?.invoke(false)
        gatt = null
        writeCharacteristic = null
        notifyCharacteristic = null
        protocolFamily = null
        isFreeFitReady = false
        notificationEnabled = false
        readyNotified = false
        connectingName = null
        connectedNotified = false
    }
}
