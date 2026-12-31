package com.example

import com.example.data.ObdProtocolParser
import com.example.data.SsatDtcDictionary
import com.example.model.DtcSeverity
import com.example.model.ParamHealth
import com.example.model.SsatParamId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdProtocolParserTest {

    @Test
    fun parseRpm_standardResponse_returnsExpectedValueAndNormalHealth() {
        // 0x1AF8 = 6904 -> 6904 / 4 = 1726 rpm
        val reading = ObdProtocolParser.parseSsatParameter(SsatParamId.RPM, "41 0C 1A F8\r>")
        assertNotNull(reading)
        assertEquals(1726f, reading!!.value, 0.01f)
        assertEquals("1726", reading.formattedValue)
        assertEquals(ParamHealth.NORMAL, reading.health)
    }

    @Test
    fun parseCoolantTemp_normalAndOverheat() {
        // 0x7A = 122 -> 122 - 40 = 82 C (Normal)
        val normal = ObdProtocolParser.parseSsatParameter(SsatParamId.COOLANT_TEMP, "41057A")
        assertNotNull(normal)
        assertEquals(82f, normal!!.value, 0.01f)
        assertEquals(ParamHealth.NORMAL, normal.health)

        // 0x93 = 147 -> 147 - 40 = 107 C (Critical >= 105)
        val hot = ObdProtocolParser.parseSsatParameter(SsatParamId.COOLANT_TEMP, "SEARCHING...\r41 05 93\r>")
        assertNotNull(hot)
        assertEquals(107f, hot!!.value, 0.01f)
        assertEquals(ParamHealth.CRITICAL, hot.health)
    }

    @Test
    fun parseMapTpsIgnitionO2Stft() {
        // MAP: 0x23 = 35 kPa
        val map = ObdProtocolParser.parseSsatParameter(SsatParamId.MAP, "41 0B 23")
        assertEquals(35f, map!!.value, 0.01f)

        // TPS: 0x26 = 38 -> 38 * 100 / 255 = 14.9019...%
        val tps = ObdProtocolParser.parseSsatParameter(SsatParamId.TPS, "41 11 26")
        assertEquals(14.9f, tps!!.value, 0.05f)
        assertEquals("14.9", tps.formattedValue)

        // Ignition advance: 0x94 = 148 -> 148 / 2 - 64 = 10.0 deg
        val ign = ObdProtocolParser.parseSsatParameter(SsatParamId.IGNITION_ADVANCE, "41 0E 94")
        assertEquals(10.0f, ign!!.value, 0.01f)

        // O2 Sensor: 0x96 = 150 -> 150 / 200 = 0.75 V
        val o2 = ObdProtocolParser.parseSsatParameter(SsatParamId.O2_SENSOR, "41 14 96 00")
        assertEquals(0.75f, o2!!.value, 0.005f)
        assertEquals("0.75", o2.formattedValue)

        // STFT: 0x80 = 128 -> 0.0%
        val stft = ObdProtocolParser.parseSsatParameter(SsatParamId.STFT, "41 06 80")
        assertEquals(0.0f, stft!!.value, 0.01f)
    }

    @Test
    fun parseBatteryVoltage_atrvResponses() {
        val charging = ObdProtocolParser.parseSsatParameter(SsatParamId.BATTERY_VOLTAGE, "13.8V\r>")
        assertNotNull(charging)
        assertEquals(13.8f, charging!!.value, 0.01f)
        assertEquals("13.8", charging.formattedValue)
        assertEquals(ParamHealth.NORMAL, charging.health)

        val low = ObdProtocolParser.parseSsatParameter(SsatParamId.BATTERY_VOLTAGE, "11.2V")
        assertNotNull(low)
        assertEquals(ParamHealth.CRITICAL, low!!.health)

        assertNull(ObdProtocolParser.parseVoltage("NO DATA"))
    }

    @Test
    fun parseMilStatus_decodesLampAndCount() {
        // 0x83 = 1000_0011 -> MIL ON, 3 DTCs
        val onStatus = ObdProtocolParser.parseMilStatus("41 01 83 07 65 00")
        assertNotNull(onStatus)
        assertTrue(onStatus!!.checkEngineOn)
        assertEquals(3, onStatus.dtcCount)

        // 0x00 -> MIL OFF, 0 DTCs
        val offStatus = ObdProtocolParser.parseMilStatus("41 01 00 00 00 00")
        assertNotNull(offStatus)
        assertFalse(offStatus!!.checkEngineOn)
        assertEquals(0, offStatus.dtcCount)
    }

    @Test
    fun parseDtcResponse_decodesKwpAndCanFormats() {
        // KWP Mode 03: P0115 (0115) and P0300 (0300), padded with 0000
        val active = ObdProtocolParser.parseDtcResponse("43 01 15 03 00 00 00", isPending = false)
        assertEquals(2, active.size)
        assertEquals("P0115", active[0].code)
        assertFalse(active[0].isPending)
        assertEquals(DtcSeverity.CRITICAL, active[0].severity)
        assertEquals("P0300", active[1].code)

        // CAN ISO-15765 Mode 07 with count prefix (02 codes): P0108 (0108), P0505 (0505)
        val pending = ObdProtocolParser.parseDtcResponse("47 02 01 08 05 05", isPending = true)
        assertEquals(2, pending.size)
        assertEquals("P0108", pending[0].code)
        assertTrue(pending[0].isPending)
        assertEquals("P0505", pending[1].code)
        assertTrue(pending[1].isPending)
    }

    @Test
    fun errorResponses_handledSafely() {
        assertTrue(ObdProtocolParser.isErrorResponse("NO DATA"))
        assertTrue(ObdProtocolParser.isErrorResponse("UNABLE TO CONNECT"))
        assertTrue(ObdProtocolParser.isErrorResponse("?"))
        assertTrue(ObdProtocolParser.isErrorResponse(""))
        assertFalse(ObdProtocolParser.isErrorResponse("41 0C 0F A0"))

        assertNull(ObdProtocolParser.parseSsatParameter(SsatParamId.RPM, "NO DATA"))
        assertTrue(ObdProtocolParser.parseDtcResponse("BUS INIT: ...ERROR", isPending = false).isEmpty())
    }

    @Test
    fun dtcDictionary_returnsKnownAndFallbackDescriptions() {
        val known = SsatDtcDictionary.describe("p0105", isPending = false)
        assertEquals("P0105", known.code)
        assertTrue(known.titleFa.contains("MAP"))
        assertEquals(DtcSeverity.CRITICAL, known.severity)

        val unknown = SsatDtcDictionary.describe("U0100", isPending = true)
        assertEquals("U0100", unknown.code)
        assertTrue(unknown.descriptionFa.contains("شبکه"))
        assertEquals(DtcSeverity.INFO, unknown.severity)
    }

    @Test
    fun parseDtcResponse_preservesC03xxChassisCodes() {
        // 0x4301 decodes to C0301 (must not be dropped as a bogus header)
        val codes = ObdProtocolParser.parseDtcResponse("43 43 01 00 00", isPending = false)
        assertEquals(1, codes.size)
        assertEquals("C0301", codes[0].code)
    }

    @Test
    fun parseKwpDtcResponse_decodes58And57Formats() {
        // 58 <count=02> <P0115 status=0x60 stored> <P0300 status=0x20 pending>
        val resp58 = ObdProtocolParser.parseKwpDtcResponse("58 02 01 15 60 03 00 20")
        assertEquals(2, resp58.size)
        assertEquals("P0115", resp58[0].code)
        assertFalse(resp58[0].isPending)
        assertEquals("P0300", resp58[1].code)
        assertTrue(resp58[1].isPending)

        // 58 with 0 faults
        assertTrue(ObdProtocolParser.parseKwpDtcResponse("58 00").isEmpty())

        // 57 <count=02> <P0105> <P0505>
        val resp57 = ObdProtocolParser.parseKwpDtcResponse("57 02 01 05 05 05")
        assertEquals(2, resp57.size)
        assertEquals("P0105", resp57[0].code)
        assertFalse(resp57[0].isPending)
        assertEquals("P0505", resp57[1].code)
        assertFalse(resp57[1].isPending)
    }

    @Test
    fun parseSupportedPids_decodesObdBitmask() {
        // 41 00 BE 1F A8 13 -> includes PIDs 01,03,04,05,06,07,0C,0D,0E,0F,10,11,13,15,1C,1F,20
        val pids = ObdProtocolParser.parseSupportedPids("41 00 BE 1F A8 13", basePid = 0x00)
        assertTrue(pids.contains(0x01))
        assertTrue(pids.contains(0x05))
        assertTrue(pids.contains(0x0C))
        assertTrue(pids.contains(0x0D))
        assertTrue(pids.contains(0x11))
        assertTrue(pids.contains(0x20))
        assertFalse(pids.contains(0x02))
        assertFalse(pids.contains(0x0A))
    }

    @Test
    fun negativeResponses_detectedAndDescribed() {
        assertTrue(ObdProtocolParser.isNegativeResponse("7F 01 11"))
        assertTrue(ObdProtocolParser.isErrorResponse("7F 01 11"))
        val desc11 = ObdProtocolParser.describeNegativeResponse("7F 01 11")
        assertNotNull(desc11)
        assertTrue(desc11!!.contains("7F 01 11"))

        assertTrue(ObdProtocolParser.isNegativeResponse("7F 03 22"))
        val desc22 = ObdProtocolParser.describeNegativeResponse("7F 03 22")
        assertNotNull(desc22)
        assertTrue(desc22!!.contains("7F 03 22"))

        assertTrue(ObdProtocolParser.isNegativeResponse("7F 01 78"))
        val desc78 = ObdProtocolParser.describeNegativeResponse("7F 01 78")
        assertNotNull(desc78)
        assertTrue(desc78!!.contains("7F 01 78"))

        // ResponsePending preface followed by positive RPM reply should NOT be treated as error
        assertFalse(ObdProtocolParser.isNegativeResponse("7F 01 78 41 0C 1A F8"))
        assertEquals("410C1AF8", ObdProtocolParser.normalizeHex("7F 01 78 41 0C 1A F8"))
        val rpm = ObdProtocolParser.parseSsatParameter(SsatParamId.RPM, "7F 01 78 41 0C 1A F8")
        assertNotNull(rpm)
        assertEquals(1726f, rpm!!.value, 0.01f)
    }

    @Test
    fun isClearDtcSuccess_acceptsObdAndKwpPositiveReplies() {
        assertTrue(ObdProtocolParser.isClearDtcSuccess("44"))
        assertTrue(ObdProtocolParser.isClearDtcSuccess("54"))
        assertTrue(ObdProtocolParser.isClearDtcSuccess("81 F1 11 54 12"))
        assertFalse(ObdProtocolParser.isClearDtcSuccess("7F 04 22"))
        assertFalse(ObdProtocolParser.isClearDtcSuccess("83 F1 11 7F 14 22 00"))
        assertFalse(ObdProtocolParser.isClearDtcSuccess("NO DATA"))
    }

    @Test
    fun realSsatH43mFrames_parsedAccurately() {
        // Real StartDiagnosticSession response from user's SSAT H43M
        val startSess = "82 F1 11 50 81 55"
        assertEquals("5081", ObdProtocolParser.stripKwpFrame(startSess))
        assertTrue(ObdProtocolParser.isPositiveStartSession(startSess))
        assertTrue(ObdProtocolParser.isPositiveEcuResponse(startSess))

        // Real ReadDTCByStatus response from user's SSAT H43M -> P1661
        val dtcFrame = "85 F1 11 58 01 16 61 E1 38"
        assertEquals("58011661E1", ObdProtocolParser.stripKwpFrame(dtcFrame))
        val dtcs = ObdProtocolParser.parseKwpDtcResponse(dtcFrame)
        assertEquals(1, dtcs.size)
        assertEquals("P1661", dtcs[0].code)
        assertFalse(dtcs[0].isPending)
        assertEquals(DtcSeverity.CRITICAL, dtcs[0].severity)
        assertTrue(dtcs[0].titleFa.contains("SSAT"))

        // Real 1A80 ECU Identification response from user's SSAT H43M
        val idFrame = "80 F1 11 73 5A 80 FF FF FF FF FF FF FF FF FF FF FF FF FF FF " +
            "49 34 41 31 31 31 32 30 2D 2D 2D 2D 4B 48 2D 48 34 33 4D 2D 31 2D 31 32 " +
            "FF FF FF FF FF FF FF FF FF FF FF FF 4C 00 0A 00 4C 20 09 00 " +
            "FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF FF"
        assertEquals("I4A11120----KH-H43M-1-12", ObdProtocolParser.extractKwpEcuId(idFrame))

        // Real 90-byte 2101 live data frame from user's SSAT H43M (0x5C = 92 bytes: 61 01 + 90 data bytes)
        val liveFrame = "80 F1 11 5C 61 01 83 BD 44 AF 7A 87 25 11 9D 15 50 51 04 BD 11 35 " +
            "1A 79 1D C7 07 1A 04 FF 00 82 00 00 00 4F 4F 4F 4F 9E 03 8E 03 97 03 97 03 " +
            "DB 03 4C 00 01 04 08 E3 FE 68 00 DE E4 BF 00 F2 66 00 00 14 EE 65 00 00 5F " +
            "53 9B 00 00 65 08 13 03 00 0B 07 04 00 02 00 00 00 00 00 00 01 00 01 81 EE"
        val bytes = ObdProtocolParser.parseKwp2101Payload(liveFrame)
        assertNotNull(bytes)
        assertEquals(90, bytes!!.size)
        assertEquals(0x83, bytes[0])
        assertEquals(0xBD, bytes[1])
        assertEquals(0x44, bytes[2])
        assertEquals(0x81, bytes.last())

        // Status text prefixes must never inject stray 'A'-'F' nibbles before KWP2000 header
        assertTrue(ObdProtocolParser.isPositiveStartSession("BUS INIT: ... OK 82 F1 11 50 81 55"))
        assertTrue(ObdProtocolParser.isPositiveStartSession("BUS INIT:OK\r\n82 F1 11 50 81 55"))
        assertTrue(ObdProtocolParser.isPositiveStartSession("SEARCHING\r\n82 F1 11 50 81 55"))
        assertEquals("58011661E1", ObdProtocolParser.stripKwpFrame("BUS INIT: ... OK 85 F1 11 58 01 16 61 E1 38"))
    }

    @Test
    fun decodeKwp2101Parameters_decodesMovingAndIdleRealCaptures() {
        // Real moving frame (13:52:16, ATRV=13.1V)
        val movingFrame = "80 F1 11 5C 61 01 83 BD 44 AF 7A 87 25 11 9D 15 50 51 04 BD 11 35 " +
            "1A 79 1D C7 07 1A 04 FF 00 82 00 00 00 4F 4F 4F 4F 9E 03 8E 03 97 03 97 03 " +
            "DB 03 4C 00 01 04 08 E3 FE 68 00 DE E4 BF 00 F2 66 00 00 14 EE 65 00 00 5F " +
            "53 9B 00 00 65 08 13 03 00 0B 07 04 00 02 00 00 00 00 00 00 01 00 01 81 EE"
        val movingBytes = ObdProtocolParser.parseKwp2101Payload(movingFrame)!!
        val movingParams = ObdProtocolParser.decodeKwp2101Parameters(movingBytes).associateBy { it.key }
        assertEquals(13.1f, movingParams["vbat"]!!.value, 0.01f)
        assertEquals(com.example.model.KwpConfidence.VERIFIED, movingParams["vbat"]!!.confidence)
        assertEquals(1991f, movingParams["rpm"]!!.value, 0.01f)
        assertEquals(1050f, movingParams["target_idle_rpm"]!!.value, 0.01f)
        assertEquals(29f, movingParams["speed"]!!.value, 0.01f)
        assertEquals(82f, movingParams["coolant"]!!.value, 0.01f)
        assertEquals(28f, movingParams["iat"]!!.value, 0.01f)
        assertEquals(11.05f, movingParams["airflow"]!!.value, 0.01f)
        assertEquals(4.541f, movingParams["inj_pw"]!!.value, 0.002f)
        assertEquals(101f, movingParams["load_raw"]!!.value, 0.01f)
        assertEquals(787f, movingParams["ref_mv"]!!.value, 0.01f)
        assertEquals(918.5f, movingParams["cyl_avg"]!!.value, 0.5f)

        // Real stationary idle frame (14:34:34, ATRV=13.2V)
        val idleFrame = "80 F1 11 5C 61 01 84 BD 49 AA 68 92 15 00 00 16 46 4C 01 B2 0F 02 " +
            "12 79 00 75 03 5F 03 FF 00 2A 00 00 00 A4 A4 A4 A4 E6 02 E6 02 E5 02 E5 02 " +
            "28 03 51 00 01 1F 10 42 0E 78 00 A7 EB DE 00 5A 1C 36 F8 14 EE 12 00 00 00 " +
            "00 9A 09 00 12 04 23 03 00 69 07 04 00 00 00 00 00 00 00 00 01 00 01 81 1D"
        val idleBytes = ObdProtocolParser.parseKwp2101Payload(idleFrame)!!
        val idleReadings = ObdProtocolParser.decodeKwp2101Readings(idleBytes)
        assertEquals(13.2f, idleReadings[SsatParamId.BATTERY_VOLTAGE]!!.value, 0.01f)
        assertEquals(885f, idleReadings[SsatParamId.RPM]!!.value, 0.01f)
        assertEquals(0f, idleReadings[SsatParamId.VEHICLE_SPEED]!!.value, 0.01f)
        assertEquals(64f, idleReadings[SsatParamId.COOLANT_TEMP]!!.value, 0.01f)
        assertEquals(33f, idleReadings[SsatParamId.IAT]!!.value, 0.01f)
        assertEquals(3.32f, idleReadings[SsatParamId.MAF]!!.value, 0.01f)

        val summary = ObdProtocolParser.formatKwp2101Summary(idleBytes)
        assertTrue(summary.contains("13.2V"))
        assertTrue(summary.contains("885rpm"))
        assertTrue(summary.contains("64°C"))

        // Truncated/empty inputs must never crash
        assertTrue(ObdProtocolParser.decodeKwp2101Parameters(emptyList()).isEmpty())
        assertEquals(1, ObdProtocolParser.decodeKwp2101Parameters(listOf(0x84)).size)
    }

    @Test
    fun formatKwpChangingBytesReport_identifiesOnlyVariableBytes() {
        val f1 = com.example.model.Kwp2101HistoryEntry(
            pollCount = 1,
            timestamp = "14:34:34",
            batteryVoltageAtrv = 13.2f,
            bytes = listOf(132, 189, 73, 170, 104, 146, 21, 0, 0, 22, 70, 76, 1)
        )
        val f2 = com.example.model.Kwp2101HistoryEntry(
            pollCount = 2,
            timestamp = "14:35:08",
            batteryVoltageAtrv = 13.1f,
            bytes = listOf(133, 189, 71, 173, 103, 147, 21, 0, 0, 22, 71, 74, 1)
        )
        val changed = ObdProtocolParser.getKwpChangingIndices(listOf(f1, f2))
        assertTrue(changed.containsAll(listOf(0, 2, 3, 4, 5, 10, 11)))
        assertFalse(changed.contains(1)) // constant 189 (0xBD)
        assertFalse(changed.contains(6)) // constant 21

        val report = ObdProtocolParser.formatKwpChangingBytesReport("I4A11120----KH-H43M-1-12", listOf(f1, f2))
        assertTrue(report.contains("ECU: I4A11120----KH-H43M-1-12"))
        assertTrue(report.contains("d[00]: 132..133"))
        assertTrue(report.contains("LE16[02..03]:"))
        assertTrue(report.contains("ATRV=13.2V"))
        assertTrue(report.contains("[Latest full 2101 hex (13B)]"))
        assertFalse(report.contains("d[01]:"))
    }
}
