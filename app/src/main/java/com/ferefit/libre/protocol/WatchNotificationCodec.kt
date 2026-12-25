package com.ferefit.libre.protocol

/**
 * Codificación de notificaciones del teléfono para el reloj.
 *
 * El flujo observado en la app original es:
 * 1. `NotificationMonitor` recibe la notificación y elige un código de app.
 * 2. Construye `titulo[:23 bytes] + ":" + texto[:240 bytes]`.
 * 3. `FreeFitDevice.sendMessage(flag, mensaje)` divide el UTF-8 en bloques de
 *    17 bytes y envía `[0x73][índice][flag][datos]` por cada bloque.
 */
object WatchNotificationCodec {
    const val TITLE_MAX_BYTES = 23
    const val TEXT_MAX_BYTES = 240
    const val CHUNK_SIZE = 17

    fun flagForPackage(packageName: String): Int = when (packageName) {
        "com.whatsapp" -> 5
        "com.tencent.mm" -> 2
        "com.android.mms",
        "com.hihonor.mms",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.messaging",
        "com.motorola.messaging",
        "com.oneplus.mms",
        -> 1
        "com.twitter.android" -> 7
        "com.tencent.mobileqq" -> 3
        "com.facebook.katana" -> 6
        "com.alibaba.android.rimet" -> 4
        else -> 8
    }

    fun formatMessage(title: String, text: String): String? {
        val cleanTitle = clean(title)
        val cleanText = clean(text)
        if (cleanTitle.isEmpty() || cleanText.isEmpty()) return null
        return FreeFitCodec.truncateUtf8(cleanTitle, TITLE_MAX_BYTES) +
            ":" +
            FreeFitCodec.truncateUtf8(cleanText, TEXT_MAX_BYTES)
    }

    fun frames(packageName: String, title: String, text: String): List<ByteArray> {
        val message = formatMessage(title, text) ?: return emptyList()
        return FreeFitProtocol.notificationFrames(flagForPackage(packageName), message)
    }

    private fun clean(value: String): String =
        value.replace('\u2005', ' ').replace('\u00A0', ' ').replace('\n', ' ').trim()
}
