package com.ferefit.libre.notifications

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.ferefit.libre.protocol.WatchNotificationCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Puente en proceso entre el servicio de escucha de notificaciones y el enlace BLE.
 *
 * La conexión BLE vive en la composición de MainActivity; este objeto permite que
 * WatchNotificationService encole avisos y los envíe cuando el reloj FreeFit está listo.
 */
object WatchLink {
    @Volatile
    private var sender: (suspend (ByteArray) -> Boolean)? = null

    @Volatile
    private var readyProvider: () -> Boolean = { false }

    @Volatile
    private var enabledProvider: () -> Boolean = { false }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<List<ByteArray>>(Channel.UNLIMITED)
    private val queued = java.util.concurrent.atomic.AtomicInteger(0)

    init {
        scope.launch {
            for (frames in queue) {
                try {
                    val send = sender
                    if (send != null && isReady()) {
                        for (frame in frames) {
                            if (!isReady()) break
                            val sent = runCatching { send(frame) }.getOrDefault(false)
                            if (!sent) break
                            delay(100L)
                        }
                    }
                } finally {
                    queued.decrementAndGet()
                }
            }
        }
    }

    fun attach(
        send: suspend (ByteArray) -> Boolean,
        ready: () -> Boolean,
        notificationsEnabled: () -> Boolean,
    ) {
        sender = send
        readyProvider = ready
        enabledProvider = notificationsEnabled
    }

    fun detach() {
        sender = null
        readyProvider = { false }
        enabledProvider = { false }
    }

    fun isReady(): Boolean = sender != null && readyProvider()

    fun forward(packageName: String, title: String, text: String): Boolean {
        if (!isReady() || !enabledProvider()) return false
        val frames = WatchNotificationCodec.frames(packageName, title, text)
        if (frames.isEmpty()) return false
        if (queued.incrementAndGet() > 20) {
            queued.decrementAndGet()
            return false
        }
        val result = queue.trySend(frames)
        if (result.isFailure) queued.decrementAndGet()
        return result.isSuccess
    }

    fun hasNotificationAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
}
