package com.ferefit.libre.protocol

import com.ferefit.libre.data.AlarmItem
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeFitProtocolTest {
    @Test
    fun syncTimeFrameMatchesObservedLayout() {
        val frame = FreeFitProtocol.syncTime(
            nowMillis = 1_700_000_000_000L,
            tzOffsetSeconds = 3600,
            hourFormat = 1,
            languageCode = 2,
        )
        assertArrayEquals(
            byteArrayOf(
                1,
                0x65, 0x53, 0xF1.toByte(), 0x00,
                0x00, 0x00, 0x0E, 0x10,
                1, 2, 0,
            ),
            frame,
        )
    }

    @Test
    fun profileUnitAndQueryFramesMatchObservedBytes() {
        assertArrayEquals(
            byteArrayOf(
                2, 1,
                0x00, 0x44,
                33,
                175.toByte(),
                60,
                2,
                0x00, 0x00, 0x1F, 0x40,
            ),
            FreeFitProtocol.setUserInfo(
                age = 33,
                heightCm = 175,
                weightKg = 68.4f,
                stepWidthCm = 60,
                sex = 2,
                stepGoal = 8000,
            ),
        )
        assertArrayEquals(byteArrayOf(17, 1, 0, 0, 0), FreeFitProtocol.switchUnit(metric = false, temperatureCelsius = true))
        assertArrayEquals(byteArrayOf(0x14), FreeFitProtocol.queryBattery())
        assertArrayEquals(byteArrayOf(0x1F), FreeFitProtocol.querySoftwareVersion())
        assertArrayEquals(byteArrayOf(0x16, 26, 12, 25), FreeFitProtocol.queryMeasureData(2026, 12, 25))
        assertArrayEquals(byteArrayOf(0x15, 26, 12, 25), FreeFitProtocol.querySleepData(2026, 12, 25))
        assertArrayEquals(byteArrayOf(0x13, 26, 12, 25), FreeFitProtocol.querySportData(2026, 12, 25))
        assertArrayEquals(byteArrayOf(112, 1), FreeFitProtocol.switchAntiLost(enabled = true))
        assertArrayEquals(byteArrayOf(112, 0), FreeFitProtocol.switchAntiLost(enabled = false))
        assertArrayEquals(byteArrayOf(81, 1), FreeFitProtocol.switchFindBand(enabled = true))
        assertArrayEquals(byteArrayOf(49, 1), FreeFitProtocol.configRealtimeStepUpload(enabled = true))
        assertArrayEquals(byteArrayOf(0x60, 0, 1), FreeFitProtocol.configRealtimeMeasure(0, enabled = true))
        assertArrayEquals(
            byteArrayOf(
                2, 4,
                1, 1,
                0, 0, 35, 89, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
            ),
            FreeFitProtocol.controlSettings(notDisturb = true, antiLost = true),
        )
        assertArrayEquals(
            byteArrayOf(
                2, 4,
                0, 0,
                0, 0, 35, 89, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
            ),
            FreeFitProtocol.controlSettings(notDisturb = false, antiLost = false),
        )
        assertArrayEquals(
            byteArrayOf(
                2, 2,
                0, 0, 0, 0,
                1, 1,
                0, 0, 0, 0, 0, 0, 0, 0,
                1,
                0, 0, 0,
                1,
                0,
            ),
            FreeFitProtocol.configDeviceSettings(handsUpScreenOn = true, notificationsEnabled = true),
        )
        val disabledSettings = FreeFitProtocol.configDeviceSettings(
            handsUpScreenOn = false,
            notificationsEnabled = false,
        )
        assertTrue(disabledSettings.all { it == 0.toByte() || it == 2.toByte() })
    }

    @Test
    fun emptyAlarmFrameClearsAlarms() {
        val frame = FreeFitProtocol.encodeAlarms(emptyList())
        assertEquals(19, frame.size)
        assertEquals(2.toByte(), frame[0])
        assertEquals(3.toByte(), frame[1])
        assertEquals(0.toByte(), frame[14])
        assertTrue(frame.filterIndexed { index, _ -> index != 0 && index != 1 }.all { it == 0.toByte() })
    }

    @Test
    fun locationFramesMatchUnicodeChunking() {
        fun payloadFor(text: String): ByteArray {
            val out = ByteArray(text.length * 2)
            text.forEachIndexed { index, character ->
                val code = character.code
                out[index * 2] = (code and 0xFF).toByte()
                out[index * 2 + 1] = ((code shr 8) and 0xFF).toByte()
            }
            return out
        }

        val short = FreeFitProtocol.locationFrames("ab")
        assertEquals(1, short.size)
        assertArrayEquals(
            byteArrayOf(7, 0, -1, -2, 'a'.code.toByte(), 0, 'b'.code.toByte(), 0) + ByteArray(12),
            short[0],
        )

        val text = (0 until 36).joinToString("") { ('a' + it).toString() }
        val payload = payloadFor(text)
        val frames = FreeFitProtocol.locationFrames(text)
        assertEquals(5, frames.size)
        assertArrayEquals(
            byteArrayOf(7, 0, -1, -2) + payload.copyOfRange(0, 16),
            frames[0],
        )
        assertArrayEquals(
            byteArrayOf(7, 1) + payload.copyOfRange(16, 34),
            frames[1],
        )
        assertArrayEquals(
            byteArrayOf(7, 2) + payload.copyOfRange(34, 52),
            frames[2],
        )
        assertArrayEquals(
            byteArrayOf(7, 3) + payload.copyOfRange(52, 70),
            frames[3],
        )
        assertArrayEquals(
            byteArrayOf(7, -1) + payload.copyOfRange(70, 72) + ByteArray(16),
            frames[4],
        )

        val accented = FreeFitProtocol.locationFrames("á")
        assertEquals(1, accented.size)
        assertArrayEquals(
            byteArrayOf(7, 0, -1, -2, 0xE1.toByte(), 0x00) + ByteArray(14),
            accented[0],
        )
        val wide = FreeFitProtocol.locationFrames("中")
        assertEquals(1, wide.size)
        assertArrayEquals(
            byteArrayOf(7, 0, -1, -2, 0x2D, 0x4E) + ByteArray(14),
            wide[0],
        )

        val longLabel = "a".repeat(65)
        val truncated = FreeFitProtocol.locationFrames(longLabel)
        val truncatedPayload = payloadFor("a".repeat(61) + "...")
        assertEquals(8, truncated.size)
        assertArrayEquals(
            byteArrayOf(7, 0, -1, -2) + truncatedPayload.copyOfRange(0, 16),
            truncated[0],
        )
        assertArrayEquals(
            byteArrayOf(7, 1) + truncatedPayload.copyOfRange(16, 34),
            truncated[1],
        )
        assertArrayEquals(
            byteArrayOf(7, 2) + truncatedPayload.copyOfRange(34, 52),
            truncated[2],
        )
        assertArrayEquals(
            byteArrayOf(7, 3) + truncatedPayload.copyOfRange(52, 70),
            truncated[3],
        )
        assertArrayEquals(
            byteArrayOf(7, 4) + truncatedPayload.copyOfRange(70, 88),
            truncated[4],
        )
        assertArrayEquals(
            byteArrayOf(7, 5) + truncatedPayload.copyOfRange(88, 106),
            truncated[5],
        )
        assertArrayEquals(
            byteArrayOf(7, 6) + truncatedPayload.copyOfRange(106, 124),
            truncated[6],
        )
        assertArrayEquals(
            byteArrayOf(7, -1) + truncatedPayload.copyOfRange(124, 128) + ByteArray(14),
            truncated[7],
        )
    }

    @Test
    fun alarmFrameMatchesFiveAlarmLayout() {
        val alarms = listOf(
            AlarmItem(7, 0, true, "A"),
            AlarmItem(8, 15, false, "B"),
            AlarmItem(9, 30, true, "C"),
            AlarmItem(10, 45, true, "D"),
            AlarmItem(11, 59, false, "E"),
        )
        val frame = FreeFitProtocol.encodeAlarms(alarms)
        assertEquals(23, frame.size)
        assertEquals(2.toByte(), frame[0])
        assertEquals(3.toByte(), frame[1])
        assertEquals(1.toByte(), frame[2])
        assertEquals(7.toByte(), frame[3])
        assertEquals(0.toByte(), frame[4])
        assertEquals(0x7F.toByte(), frame[5])
        assertEquals(0.toByte(), frame[6])
        assertEquals(8.toByte(), frame[7])
        assertEquals(15.toByte(), frame[8])
        assertEquals(0x7F.toByte(), frame[9])
        assertEquals(5.toByte(), frame[14])
        assertEquals(1.toByte(), frame[15])
        assertEquals(10.toByte(), frame[16])
        assertEquals(45.toByte(), frame[17])
        assertEquals(0x7F.toByte(), frame[18])
        assertEquals(0.toByte(), frame[19])
        assertEquals(11.toByte(), frame[20])
        assertEquals(59.toByte(), frame[21])
        assertEquals(0x7F.toByte(), frame[22])
    }

    @Test
    fun incomingFramesDecodeObservedEvents() {
        val measurement = byteArrayOf(
            -106, 0x11, 0x22,
            0x00, 0x00, 0x00, 0x64,
            72, 120, 80, 98,
            0x00, 0x00, 0x00, 0xC8.toByte(),
            68, 118, 79, 97,
        )
        val detail = FreeFitProtocol.parse(measurement) as IncomingEvent.MeasurementDetail
        assertFalse(detail.end)
        assertEquals(2, detail.records.size)
        assertEquals(100_000L, detail.records[0].timestampMillis)
        assertEquals(72, detail.records[0].heartRate)
        assertEquals(120, detail.records[0].highBloodPressure)
        assertEquals(80, detail.records[0].lowBloodPressure)
        assertEquals(98, detail.records[0].bloodOxygen)
        assertEquals(200_000L, detail.records[1].timestampMillis)
        assertEquals(68, detail.records[1].heartRate)

        val sleep = byteArrayOf(
            -107, 0x01, 0x02,
            0x00, 0x00, 0x00, 0x64,
            45, 1,
            0x00, 0x00, 0x00, 0xC8.toByte(),
            30, 2,
        )
        val sleepDetail = FreeFitProtocol.parse(sleep) as IncomingEvent.SleepDetail
        assertEquals(2, sleepDetail.segments.size)
        assertEquals(100_000L, sleepDetail.segments[0].startTimeMillis)
        assertEquals(45, sleepDetail.segments[0].minutes)
        assertEquals(30, sleepDetail.segments[1].minutes)

        val heart = byteArrayOf(-31, 75, 118, 76, 97, 70, 140.toByte(), 55, 92)
        val realtime = FreeFitProtocol.parse(heart) as IncomingEvent.RealtimeHeart
        assertEquals(75, realtime.heartRate)
        assertEquals(118, realtime.highBloodPressure)
        assertEquals(76, realtime.lowBloodPressure)
        assertEquals(97, realtime.bloodOxygen)
        assertEquals(70, realtime.averageHeartRate)
        assertEquals(140, realtime.highHeartRate)
        assertEquals(55, realtime.lowHeartRate)
        assertEquals(92, realtime.bloodSugar)
        assertEquals(49, (FreeFitProtocol.parse(byteArrayOf((-108).toByte(), 49)) as IncomingEvent.Battery).percent)
        assertTrue((FreeFitProtocol.parse(byteArrayOf(-127, 0)) as IncomingEvent.TimeSyncAck).success)
    }
}
