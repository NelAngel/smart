package com.ferefit.libre.module.whitenoise

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class NoiseKind(val title: String, val subtitle: String) {
    WHITE("Ruido blanco", "Máscara uniforme para concentrarse"),
    PINK("Ruido rosa", "Graves suaves, ideal para descansar"),
    BROWN("Ruido marrón", "Rumor profundo y cálido"),
    RAIN("Lluvia", "Lluvia constante con variaciones"),
    OCEAN("Olas", "Oleaje lento y relajante"),
    FAN("Ventilador", "Zumbido constante de fondo"),
}

/**
 * Generador de sonido en tiempo real con AudioTrack. No usa archivos externos
 * ni permisos de red; el audio se sintetiza en el propio teléfono.
 */
class WhiteNoisePlayer {
    private val running = AtomicBoolean(false)
    @Volatile private var worker: Thread? = null
    @Volatile private var currentKind: NoiseKind = NoiseKind.WHITE
    @Volatile private var currentVolume: Float = 0.7f

    fun start(kind: NoiseKind, volume: Float) {
        stop()
        currentKind = kind
        currentVolume = volume.coerceIn(0f, 1f)
        if (!running.compareAndSet(false, true)) return
        worker = Thread({ renderLoop() }, "ferefit-whitenoise").apply {
            isDaemon = true
            start()
        }
    }

    fun update(kind: NoiseKind, volume: Float) {
        currentKind = kind
        currentVolume = volume.coerceIn(0f, 1f)
    }

    fun stop() {
        running.set(false)
        val thread = worker
        worker = null
        if (thread != null && thread !== Thread.currentThread()) {
            runCatching { thread.join(700L) }
        }
    }

    private fun renderLoop() {
        val sampleRate = 44_100
        val bufferSamples = 2048
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(bufferSamples * 2)
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuffer)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: run {
            running.set(false)
            return
        }
        try {
            track.play()
            val buffer = ShortArray(bufferSamples)
            // Estados de filtros para cada tipo de ruido.
            var b0 = 0f; var b1 = 0f; var b2 = 0f; var b3 = 0f
            var b4 = 0f; var b5 = 0f; var b6 = 0f
            var brown = 0f
            var lowPass = 0f
            var oceanPhase = 0.0
            var rainPhase = 0.0
            var fanPhase = 0.0
            val random = Random(System.nanoTime())
            while (running.get()) {
                val kind = currentKind
                val volume = currentVolume
                for (index in buffer.indices) {
                    val white = random.nextFloat() * 2f - 1f
                    val sample: Float = when (kind) {
                        NoiseKind.WHITE -> white * 0.30f
                        NoiseKind.PINK -> {
                            b0 = 0.99886f * b0 + white * 0.0555179f
                            b1 = 0.99332f * b1 + white * 0.0750759f
                            b2 = 0.96900f * b2 + white * 0.1538520f
                            b3 = 0.86650f * b3 + white * 0.3104856f
                            b4 = 0.55000f * b4 + white * 0.5329522f
                            b5 = -0.7616f * b5 - white * 0.0168980f
                            val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362f
                            b6 = white * 0.115926f
                            pink * 0.18f
                        }
                        NoiseKind.BROWN -> {
                            brown = (brown + 0.02f * white) / 1.02f
                            brown * 2.4f
                        }
                        NoiseKind.RAIN -> {
                            lowPass += 0.10f * (white - lowPass)
                            val high = white - lowPass
                            val coarse = if (random.nextFloat() < 0.0025f) {
                                random.nextFloat() * 2f - 1f
                            } else {
                                0f
                            }
                            rainPhase += 2.0 * PI / sampleRate
                            val mod = 0.85f + 0.15f * sin(rainPhase * 1.7).toFloat()
                            (high * 0.22f + lowPass * 0.25f + coarse * 0.35f) * mod
                        }
                        NoiseKind.OCEAN -> {
                            brown = (brown + 0.018f * white) / 1.018f
                            oceanPhase += 2.0 * PI * 0.085 / sampleRate
                            val swell = 0.52f + 0.48f * sin(oceanPhase).toFloat().let { it * it }
                            brown * 2.7f * swell
                        }
                        NoiseKind.FAN -> {
                            lowPass += 0.035f * (white - lowPass)
                            fanPhase += 2.0 * PI * 58.0 / sampleRate
                            lowPass * 3.6f + white * 0.03f + sin(fanPhase).toFloat() * 0.012f
                        }
                    }
                    val scaled = (sample * volume * 0.82f).coerceIn(-0.98f, 0.98f)
                    buffer[index] = (scaled * Short.MAX_VALUE).toInt().toShort()
                }
                val written = track.write(buffer, 0, buffer.size)
                if (written < 0) break
            }
        } catch (_: Exception) {
            // Error de audio: se detiene limpiamente.
        } finally {
            running.set(false)
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.release() }
        }
    }
}
