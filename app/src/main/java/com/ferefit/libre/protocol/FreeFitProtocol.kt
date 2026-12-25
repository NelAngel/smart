package com.ferefit.libre.protocol

import com.ferefit.libre.data.AlarmItem
import kotlin.math.roundToInt

data class MeasurementRecord(
    val timestampMillis: Long,
    val heartRate: Int?,
    val bloodOxygen: Int?,
)

data class SleepSegment(
    val startTimeMillis: Long,
    val minutes: Int,
    val type: Int,
)

data class StepsRecord(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int?,
    val steps: Int,
    val calories: Int,
    val distance: Int,
)

sealed interface IncomingEvent {
    data class Battery(val percent: Int) : IncomingEvent
    data class Version(val version: String) : IncomingEvent
    data class MeasurementDetail(val records: List<MeasurementRecord>, val end: Boolean) : IncomingEvent
    data class SleepDetail(val segments: List<SleepSegment>, val end: Boolean) : IncomingEvent
    data class RealtimeHeart(
        val heartRate: Int,
        val bloodOxygen: Int,
        val averageHeartRate: Int,
        val highHeartRate: Int,
        val lowHeartRate: Int,
    ) : IncomingEvent
    data class RealtimeSteps(val steps: Int, val calories: Int, val distance: Int) : IncomingEvent
    data class SportDetail(val record: StepsRecord) : IncomingEvent
    data class TimeSyncAck(val success: Boolean) : IncomingEvent
    data class DeviceInfo(val first: Int, val second: Int) : IncomingEvent
    data class Unknown(val frame: ByteArray) : IncomingEvent
}

object FreeFitProtocol {
    const val COMMAND_TIME_SYNC: Byte = 0x01
    const val COMMAND_USER_INFO: Byte = 0x02
    const val COMMAND_ALARM: Byte = 0x03
    const val COMMAND_LOCATION: Byte = 0x07
    const val COMMAND_UNIT: Byte = 0x11
    const val COMMAND_QUERY_SPORT: Byte = 0x13
    const val COMMAND_QUERY_BATTERY: Byte = 0x14
    const val COMMAND_QUERY_SLEEP: Byte = 0x15
    const val COMMAND_QUERY_MEASURE: Byte = 0x16
    const val COMMAND_QUERY_VERSION: Byte = 0x1F
    const val COMMAND_REALTIME_STEP_SWITCH: Byte = 0x31
    const val COMMAND_REALTIME_MEASURE: Byte = 0x60
    const val COMMAND_MSG_PUSH: Byte = 0x73
    const val COMMAND_NAVI_INFO: Byte = 0xB4.toByte()
    const val COMMAND_PRAYER: Byte = 0xBA.toByte()
    const val COMMAND_INIT_START: Byte = 0x9C.toByte()

    fun initStart(): ByteArray = byteArrayOf(COMMAND_INIT_START, 0)

    fun syncTime(
        nowMillis: Long = System.currentTimeMillis(),
        tzOffsetSeconds: Int = java.util.TimeZone.getDefault().getOffset(nowMillis) / 1000,
        hourFormat: Int = 1,
        languageCode: Int = 0,
    ): ByteArray {
        val epochSeconds = (nowMillis / 1000L).toInt()
        val frame = ByteArray(12)
        frame[0] = COMMAND_TIME_SYNC
        writeIntBE(frame, 1, epochSeconds)
        writeIntBE(frame, 5, tzOffsetSeconds)
        frame[9] = hourFormat.toByte()
        frame[10] = languageCode.toByte()
        frame[11] = if (languageCode == 1) 1 else 0
        return frame
    }

    fun languageCode(localeLanguage: String): Int = when (localeLanguage.lowercase()) {
        "ar" -> 11
        "bg" -> 40
        "bn" -> 37
        "bs" -> 29
        "cs" -> 24
        "da" -> 32
        "de" -> 5
        "el" -> 22
        "en" -> 0
        "es" -> 2
        "et" -> 38
        "fa" -> 38
        "fi" -> 33
        "fil" -> 26
        "fr" -> 4
        "he", "iw" -> 19
        "hi" -> 18
        "hr" -> 41
        "hu" -> 27
        "id" -> 14
        "it" -> 16
        "ja" -> 6
        "jv" -> 43
        "km" -> 52
        "kk" -> 47
        "ko" -> 9
        "la" -> 46
        "lt" -> 36
        "lv" -> 45
        "mk" -> 50
        "mr" -> 44
        "ms" -> 13
        "my" -> 21
        "nb" -> 34
        "nl" -> 23
        "pl" -> 8
        "pt" -> 3
        "ro" -> 39
        "ru" -> 7
        "sa" -> 49
        "sk" -> 25
        "sl" -> 30
        "sq" -> 51
        "sr" -> 35
        "sv" -> 28
        "sw" -> 48
        "ta" -> 31
        "th" -> 12
        "tr" -> 15
        "uk" -> 17
        "ur" -> 42
        "vi" -> 20
        "zh" -> 1
        else -> 0
    }

    fun setUserInfo(
        age: Int,
        heightCm: Int,
        weightKg: Float,
        stepWidthCm: Int,
        sex: Int,
        stepGoal: Int,
    ): ByteArray {
        val weight = weightKg.roundToInt()
        val frame = ByteArray(12)
        frame[0] = COMMAND_USER_INFO
        frame[1] = 1
        frame[2] = ((weight shr 8) and 0xFF).toByte()
        frame[3] = (weight and 0xFF).toByte()
        frame[4] = age.coerceIn(0, 255).toByte()
        frame[5] = heightCm.coerceIn(0, 255).toByte()
        frame[6] = stepWidthCm.coerceIn(0, 255).toByte()
        frame[7] = sex.toByte()
        writeIntBE(frame, 8, stepGoal)
        return frame
    }

    fun switchUnit(metric: Boolean, temperatureCelsius: Boolean): ByteArray =
        byteArrayOf(
            COMMAND_UNIT,
            if (!metric) 1 else 0,
            if (!temperatureCelsius) 1 else 0,
            0,
            0,
        )

    fun switchAntiLost(enabled: Boolean): ByteArray =
        byteArrayOf(112, if (enabled) 1 else 0)

    fun switchFindBand(enabled: Boolean): ByteArray =
        byteArrayOf(81, if (enabled) 1 else 0)

    fun controlSettings(notDisturb: Boolean, antiLost: Boolean): ByteArray =
        byteArrayOf(
            COMMAND_USER_INFO,
            4,
            if (notDisturb) 1 else 0,
            if (antiLost) 1 else 0,
            0, 0, 35, 89, 0,
            0, 0, 0, 0, 0, 0,
            0, 0, 0, 0, 0,
        )

    fun configDeviceSettings(
        handsUpScreenOn: Boolean,
        notificationsEnabled: Boolean,
    ): ByteArray {
        val frame = ByteArray(22)
        frame[0] = COMMAND_USER_INFO
        frame[1] = 2
        val notification = if (notificationsEnabled) 1 else 0
        // Aplicaciones con aviso permitido: skype, line, llamadas, SMS, WeChat, QQ,
        // KakaoTalk, Facebook, Twitter, WhatsApp, LinkedIn, Instagram y otros.
        for (index in intArrayOf(2, 3, 6, 7, 8, 9, 10, 11, 12, 13, 14, 19, 20)) {
            frame[index] = notification.toByte()
        }
        frame[16] = if (handsUpScreenOn) 1 else 0
        // Zalo = 1, Messenger = 2 en el mismo byte.
        frame[21] = if (notificationsEnabled) 3 else 0
        return frame
    }

    fun notificationFrames(flag: Int, message: String): List<ByteArray> {
        if (message.isEmpty()) return emptyList()
        val bytes = message.toByteArray(Charsets.UTF_8)
        val chunkSize = 17
        val fullChunks = bytes.size / chunkSize
        val remainder = bytes.size % chunkSize
        val frames = ArrayList<ByteArray>(fullChunks + 1)
        for (chunkIndex in 0..fullChunks) {
            val size = if (chunkIndex < fullChunks) chunkSize else remainder
            val frame = ByteArray(3 + size)
            frame[0] = COMMAND_MSG_PUSH
            frame[1] = chunkIndex.toByte()
            frame[2] = flag.toByte()
            if (size > 0) {
                System.arraycopy(bytes, chunkIndex * chunkSize, frame, 3, size)
            }
            frames.add(frame)
        }
        return frames
    }

    fun qiblaDirection(degrees: Int): ByteArray {
        val angle = ((degrees % 360) + 360) % 360
        return byteArrayOf(
            COMMAND_PRAYER,
            0,
            (angle and 0xFF).toByte(),
            ((angle shr 8) and 0xFF).toByte(),
        )
    }

    fun womenHealthFrame(
        periodLength: Int,
        cycleLength: Int,
        year: Int,
        month: Int,
        day: Int,
        deviceNotice: Boolean,
        ovulationNotice: Boolean,
    ): ByteArray {
        val frame = ByteArray(20)
        frame[0] = 9
        frame[1] = periodLength.coerceIn(1, 10).toByte()
        frame[2] = cycleLength.coerceIn(20, 45).toByte()
        frame[3] = ((year shr 8) and 0xFF).toByte()
        frame[4] = (year and 0xFF).toByte()
        frame[5] = month.toByte()
        frame[6] = day.toByte()
        frame[7] = 1
        frame[8] = 1
        frame[9] = 1
        frame[10] = 1
        frame[11] = if (deviceNotice) 1 else 0
        frame[12] = if (ovulationNotice) 1 else 0
        return frame
    }

    fun navigationInfo(
        icon: Int,
        distanceMeters: Int,
        text: String,
        maxTextBytes: Int = 127,
    ): ByteArray? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        val bytes = FreeFitCodec.truncateUtf8(clean, maxTextBytes).toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return null
        val frame = ByteArray(bytes.size + 5)
        frame[0] = COMMAND_NAVI_INFO
        frame[1] = icon.toByte()
        frame[2] = ((distanceMeters shr 8) and 0xFF).toByte()
        frame[3] = (distanceMeters and 0xFF).toByte()
        frame[4] = bytes.size.toByte()
        System.arraycopy(bytes, 0, frame, 5, bytes.size)
        return frame
    }

    fun queryBattery(): ByteArray = byteArrayOf(COMMAND_QUERY_BATTERY)

    fun querySoftwareVersion(): ByteArray = byteArrayOf(COMMAND_QUERY_VERSION)

    fun queryMeasureData(year: Int, month: Int, day: Int): ByteArray =
        byteArrayOf(COMMAND_QUERY_MEASURE, (year - 2000).toByte(), month.toByte(), day.toByte())

    fun querySleepData(year: Int, month: Int, day: Int): ByteArray =
        byteArrayOf(COMMAND_QUERY_SLEEP, (year - 2000).toByte(), month.toByte(), day.toByte())

    fun querySportData(year: Int, month: Int, day: Int): ByteArray =
        byteArrayOf(COMMAND_QUERY_SPORT, (year - 2000).toByte(), month.toByte(), day.toByte())

    fun configRealtimeStepUpload(enabled: Boolean): ByteArray =
        byteArrayOf(COMMAND_REALTIME_STEP_SWITCH, if (enabled) 1 else 0)

    fun configRealtimeMeasure(type: Byte, enabled: Boolean): ByteArray =
        byteArrayOf(COMMAND_REALTIME_MEASURE, type, if (enabled) 1 else 0)

    fun encodeAlarms(alarms: List<AlarmItem>): ByteArray {
        val frame = ByteArray(if (alarms.size >= 5) 23 else 19)
        frame[0] = COMMAND_USER_INFO
        frame[1] = COMMAND_ALARM
        val count = alarms.size.coerceAtMost(5)
        for (index in 0 until count.coerceAtMost(3)) {
            writeAlarm(frame, 2 + index * 4, alarms[index])
        }
        frame[14] = count.toByte()
        if (count >= 4) {
            writeAlarm(frame, 15, alarms[3])
        }
        if (count >= 5) {
            writeAlarm(frame, 19, alarms[4])
        }
        return frame
    }

    fun locationFrames(label: String): List<ByteArray> {
        if (label.isEmpty()) return emptyList()
        val text = if (label.length > 64) label.substring(0, 61) + "..." else label
        val payload = ArrayList<Byte>()
        for (character in text) {
            val code = character.code
            payload.add((code and 0xFF).toByte())
            payload.add(((code shr 8) and 0xFF).toByte())
        }
        if (payload.isEmpty()) return emptyList()
        val frames = ArrayList<ByteArray>()
        var index = 0
        var sequence = 0
        var position = 0
        val frame = ByteArray(20)
        while (index < payload.size) {
            if (position == 0 && index == 0) {
                frame[0] = COMMAND_LOCATION
                frame[1] = 0
                frame[2] = -1
                frame[3] = -2
                frame[4] = payload[index]
                position = 5
                index += 1
            } else if (position == 0) {
                frame[0] = COMMAND_LOCATION
                frame[1] = if (payload.size - index > 18) sequence.toByte() else -1
                frame[2] = payload[index]
                position = 3
                index += 1
            } else {
                frame[position] = payload[index]
                val last = index == payload.size - 1
                if (position == 19 || last) {
                    frames.add(frame.copyOf())
                    frame.fill(0)
                    sequence += 1
                    position = 0
                } else {
                    position += 1
                }
                index += 1
            }
        }
        return frames
    }

    fun parse(frame: ByteArray): IncomingEvent {
        if (frame.isEmpty()) return IncomingEvent.Unknown(frame)
        return when (frame[0]) {
            (-108).toByte() -> {
                if (frame.size >= 2) IncomingEvent.Battery(frame[1].toInt() and 0xFF)
                else IncomingEvent.Unknown(frame)
            }
            (-97).toByte() -> parseVersion(frame)
            (-106).toByte() -> parseMeasurementDetail(frame)
            (-107).toByte() -> parseSleepDetail(frame)
            (-31).toByte() -> parseRealtimeHeart(frame)
            (-77).toByte(), (-78).toByte() -> parseRealtimeSteps(frame)
            (-109).toByte() -> parseSportDetail(frame)
            (-127).toByte() -> IncomingEvent.TimeSyncAck(frame.size > 1 && frame[1].toInt() == 0)
            (-126).toByte() -> {
                if (frame.size >= 3) {
                    IncomingEvent.DeviceInfo(frame[1].toInt() and 0xFF, frame[2].toInt() and 0xFF)
                } else {
                    IncomingEvent.Unknown(frame)
                }
            }
            else -> IncomingEvent.Unknown(frame)
        }
    }

    private fun parseVersion(frame: ByteArray): IncomingEvent {
        if (frame.size < 14) return IncomingEvent.Unknown(frame)
        val major = frame[12].toInt() and 0xFF
        val minor = frame[13].toInt() and 0xFF
        val version = if (frame.size > 14) {
            "$major.$minor.${frame[14].toInt() and 0xFF}"
        } else {
            "$major.$minor"
        }
        return IncomingEvent.Version(version)
    }

    private fun parseMeasurementDetail(frame: ByteArray): IncomingEvent {
        if (frame.size < 19) return IncomingEvent.Unknown(frame)
        if (frame[1].toInt() == -1 && frame[2].toInt() == -1) {
            return IncomingEvent.MeasurementDetail(emptyList(), end = true)
        }
        val first = MeasurementRecord(
            timestampMillis = readIntBE(frame, 3).toLong() * 1000L,
            heartRate = frame[7].toInt() and 0xFF,
            bloodOxygen = frame[10].toInt() and 0xFF,
        )
        val second = MeasurementRecord(
            timestampMillis = readIntBE(frame, 11).toLong() * 1000L,
            heartRate = frame[15].toInt() and 0xFF,
            bloodOxygen = frame[18].toInt() and 0xFF,
        )
        return IncomingEvent.MeasurementDetail(listOf(first, second).filter { it.timestampMillis > 0L }, end = false)
    }

    private fun parseSleepDetail(frame: ByteArray): IncomingEvent {
        if (frame.size < 15) return IncomingEvent.Unknown(frame)
        if (frame[1].toInt() == -1 && frame[2].toInt() == -1) {
            return IncomingEvent.SleepDetail(emptyList(), end = true)
        }
        val first = SleepSegment(
            startTimeMillis = readIntBE(frame, 3).toLong() * 1000L,
            minutes = frame[7].toInt() and 0xFF,
            type = frame[8].toInt() and 0xFF,
        )
        val second = SleepSegment(
            startTimeMillis = readIntBE(frame, 9).toLong() * 1000L,
            minutes = frame[13].toInt() and 0xFF,
            type = frame[14].toInt() and 0xFF,
        )
        return IncomingEvent.SleepDetail(listOf(first, second).filter { it.startTimeMillis > 0L }, end = false)
    }

    private fun parseRealtimeHeart(frame: ByteArray): IncomingEvent {
        if (frame.size < 8) return IncomingEvent.Unknown(frame)
        return IncomingEvent.RealtimeHeart(
            heartRate = frame[1].toInt() and 0xFF,
            bloodOxygen = frame[4].toInt() and 0xFF,
            averageHeartRate = frame[5].toInt() and 0xFF,
            highHeartRate = frame[6].toInt() and 0xFF,
            lowHeartRate = frame[7].toInt() and 0xFF,
        )
    }

    private fun parseRealtimeSteps(frame: ByteArray): IncomingEvent {
        if (frame.size < 12 || frame[1].toInt() != 1) return IncomingEvent.Unknown(frame)
        return IncomingEvent.RealtimeSteps(
            steps = readIntBE(frame, 2),
            calories = readShortBE(frame, 6),
            distance = readIntBE(frame, 8),
        )
    }

    private fun parseSportDetail(frame: ByteArray): IncomingEvent {
        if (frame.size < 15) return IncomingEvent.Unknown(frame)
        val hourRaw = frame[4].toInt() and 0xFF
        return IncomingEvent.SportDetail(
            StepsRecord(
                year = (frame[1].toInt() and 0xFF) + 2000,
                month = frame[2].toInt() and 0xFF,
                day = frame[3].toInt() and 0xFF,
                hour = if (hourRaw == 0xFF) null else hourRaw,
                steps = readIntBE(frame, 5),
                calories = readShortBE(frame, 9),
                distance = readIntBE(frame, 11),
            ),
        )
    }

    private fun writeAlarm(frame: ByteArray, offset: Int, alarm: AlarmItem) {
        frame[offset] = if (alarm.enabled) 1 else 0
        frame[offset + 1] = alarm.hour.toByte()
        frame[offset + 2] = alarm.minute.toByte()
        frame[offset + 3] = 0x7F
    }

    private fun writeIntBE(target: ByteArray, offset: Int, value: Int) {
        target[offset] = ((value shr 24) and 0xFF).toByte()
        target[offset + 1] = ((value shr 16) and 0xFF).toByte()
        target[offset + 2] = ((value shr 8) and 0xFF).toByte()
        target[offset + 3] = (value and 0xFF).toByte()
    }

    private fun readIntBE(source: ByteArray, offset: Int): Int {
        return ((source[offset].toInt() and 0xFF) shl 24) or
            ((source[offset + 1].toInt() and 0xFF) shl 16) or
            ((source[offset + 2].toInt() and 0xFF) shl 8) or
            (source[offset + 3].toInt() and 0xFF)
    }

    private fun readShortBE(source: ByteArray, offset: Int): Int {
        return ((source[offset].toInt() and 0xFF) shl 8) or (source[offset + 1].toInt() and 0xFF)
    }
}
