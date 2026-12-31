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
        assertTrue(ObdProtocolParser.isValidKwp2101Frame(movingBytes, "I4A11120----KH-H43M-1-12"))
        val movingParams = ObdProtocolParser.decodeKwp2101Parameters(movingBytes).associateBy { it.key }
        assertEquals(13.1f, movingParams["vbat"]!!.value, 0.01f)
        assertEquals(com.example.model.KwpConfidence.VERIFIED, movingParams["vbat"]!!.confidence)
        assertEquals(1991f, movingParams["rpm"]!!.value, 0.01f)
        assertEquals(1050f, movingParams["target_idle_rpm"]!!.value, 0.01f)
        assertEquals(29f, movingParams["speed"]!!.value, 0.01f)
        assertEquals(77f, movingParams["coolant"]!!.value, 0.01f) // d[5]=135 -> 135-58=77°C
        assertEquals(28f, movingParams["iat"]!!.value, 0.01f)
        assertEquals(38.4f, movingParams["map"]!!.value, 0.05f) // d[10]=80 -> 38.4 kPa
        assertNull(movingParams["airflow"]) // No MAF sensor on SSAT H43M
        assertEquals(17f, movingParams["tps_deg"]!!.value, 0.01f)
        assertEquals(18.9f, movingParams["tps"]!!.value, 0.1f)
        assertEquals(com.example.model.KwpConfidence.VERIFIED, movingParams["tps"]!!.confidence)
        assertEquals(3.704f, movingParams["inj_c1"]!!.value, 0.005f)
        assertEquals(3.640f, movingParams["inj_c2"]!!.value, 0.005f)
        assertEquals(3.676f, movingParams["inj_c3"]!!.value, 0.005f)
        assertEquals(3.676f, movingParams["inj_c4"]!!.value, 0.005f)
        assertEquals(3.948f, movingParams["inj_ref"]!!.value, 0.005f)
        assertEquals("روشن", movingParams["engine_running"]!!.formattedValue)
        assertEquals("زیر گاز", movingParams["engine_mode"]!!.formattedValue)
        assertEquals(101f, movingParams["load_raw"]!!.value, 0.01f)
        assertEquals(787f, movingParams["ref_mv"]!!.value, 0.01f)

        // Real stationary idle frame (14:34:34, ATRV=13.2V)
        val idleFrame = "80 F1 11 5C 61 01 84 BD 49 AA 68 92 15 00 00 16 46 4C 01 B2 0F 02 " +
            "12 79 00 75 03 5F 03 FF 00 2A 00 00 00 A4 A4 A4 A4 E6 02 E6 02 E5 02 E5 02 " +
            "28 03 51 00 01 1F 10 42 0E 78 00 A7 EB DE 00 5A 1C 36 F8 14 EE 12 00 00 00 " +
            "00 9A 09 00 12 04 23 03 00 69 07 04 00 00 00 00 00 00 00 00 01 00 01 81 1D"
        val idleBytes = ObdProtocolParser.parseKwp2101Payload(idleFrame)!!
        assertTrue(ObdProtocolParser.isValidKwp2101Frame(idleBytes, "I4A11120----KH-H43M-1-12"))
        val idleReadings = ObdProtocolParser.decodeKwp2101Readings(idleBytes)
        assertEquals(13.2f, idleReadings[SsatParamId.BATTERY_VOLTAGE]!!.value, 0.01f)
        assertEquals(885f, idleReadings[SsatParamId.RPM]!!.value, 0.01f)
        assertEquals(0f, idleReadings[SsatParamId.VEHICLE_SPEED]!!.value, 0.01f)
        assertEquals(88f, idleReadings[SsatParamId.COOLANT_TEMP]!!.value, 0.01f) // d[5]=146 -> 88°C
        assertEquals(33f, idleReadings[SsatParamId.IAT]!!.value, 0.01f)
        assertEquals(33.6f, idleReadings[SsatParamId.MAP]!!.value, 0.05f) // d[10]=70 -> 33.6 kPa
        assertEquals(0f, idleReadings[SsatParamId.TPS]!!.value, 0.01f)
        assertNull(idleReadings[SsatParamId.MAF]) // Must never emit MAF

        val summary = ObdProtocolParser.formatKwp2101Summary(idleBytes)
        assertTrue(summary.contains("13.2V"))
        assertTrue(summary.contains("885rpm"))
        assertTrue(summary.contains("88°C"))
        assertTrue(summary.contains("MAP~33.6kPa"))
        assertTrue(summary.contains("TPS=0°(0.0%)"))
        assertTrue(summary.contains("INJ[2.97,2.97,2.96,2.96]ms"))
        assertFalse(summary.contains("MAF"))

        // Real 3000 RPM hold frame (15:21:06, ATRV=12.8V)
        val rev3kFrame = "80 F1 11 5C 61 01 80 BD 42 B1 57 9F 26 0F 76 16 36 B6 03 3D 0C D1 " +
            "0F 78 00 58 0B 52 03 FF 00 95 00 00 00 50 50 50 50 31 02 33 02 32 02 35 02 " +
            "6B 02 4D 00 01 81 17 A5 19 64 00 BF ED D2 00 66 58 00 00 14 EE 5D 00 00 1B " +
            "06 60 08 01 5D 08 2C 03 00 69 07 04 00 00 39 00 00 00 00 00 01 00 01 81 00"
        val rev3kBytes = ObdProtocolParser.parseKwp2101Payload(rev3kFrame)!!
        assertTrue(ObdProtocolParser.isValidKwp2101Frame(rev3kBytes, "I4A11120----KH-H43M-1-12"))
        val rev3kParams = ObdProtocolParser.decodeKwp2101Parameters(rev3kBytes).associateBy { it.key }
        assertEquals(2904f, rev3kParams["rpm"]!!.value, 0.01f)
        assertEquals(850f, rev3kParams["target_idle_rpm"]!!.value, 0.01f)
        assertEquals(101f, rev3kParams["coolant"]!!.value, 0.01f) // d[5]=159 -> 101°C
        assertEquals(25.9f, rev3kParams["map"]!!.value, 0.05f) // d[10]=54 -> 25.9 kPa
        assertEquals(15f, rev3kParams["tps_deg"]!!.value, 0.01f)
        assertEquals(16.7f, rev3kParams["tps"]!!.value, 0.1f)
        assertEquals(2.244f, rev3kParams["inj_c1"]!!.value, 0.005f)
        assertEquals(2.252f, rev3kParams["inj_c2"]!!.value, 0.005f)
        assertEquals(2.248f, rev3kParams["inj_c3"]!!.value, 0.005f)
        assertEquals(2.260f, rev3kParams["inj_c4"]!!.value, 0.005f)
        assertEquals(2.476f, rev3kParams["inj_ref"]!!.value, 0.005f)
        assertEquals("زیر گاز", rev3kParams["engine_mode"]!!.formattedValue)

        // Real final idle frame (15:21:50, ATRV=12.8V)
        val idleEndFrame = "80 F1 11 5C 61 01 80 BD 42 B1 5B 9C 16 00 4C 16 4D 67 01 1C 11 E7 " +
            "13 78 00 5D 03 52 03 FF 00 19 00 00 00 A7 A7 A7 A7 F1 02 EB 02 ED 02 F8 02 " +
            "2B 03 52 00 01 E6 02 49 01 63 00 BF ED E5 00 27 1F E8 FC 14 EE 14 00 00 00 " +
            "00 60 08 01 14 04 45 03 00 69 07 04 00 00 3F 00 00 00 00 00 01 00 01 81 00"
        val idleEndBytes = ObdProtocolParser.parseKwp2101Payload(idleEndFrame)!!
        val idleEndParams = ObdProtocolParser.decodeKwp2101Parameters(idleEndBytes).associateBy { it.key }
        assertEquals(861f, idleEndParams["rpm"]!!.value, 0.01f)
        assertEquals(98f, idleEndParams["coolant"]!!.value, 0.01f) // d[5]=156 -> 98°C
        assertEquals(37.0f, idleEndParams["map"]!!.value, 0.05f) // d[10]=77 -> 37.0 kPa
        assertEquals(0f, idleEndParams["tps_deg"]!!.value, 0.01f)
        assertEquals(3.012f, idleEndParams["inj_c1"]!!.value, 0.005f)
        assertEquals(2.988f, idleEndParams["inj_c2"]!!.value, 0.005f)
        assertEquals(2.996f, idleEndParams["inj_c3"]!!.value, 0.005f)
        assertEquals(3.040f, idleEndParams["inj_c4"]!!.value, 0.005f)
        assertEquals("درجا", idleEndParams["engine_mode"]!!.formattedValue)

        // Truncated/empty inputs must never crash
        assertTrue(ObdProtocolParser.decodeKwp2101Parameters(emptyList()).isEmpty())
        assertEquals(1, ObdProtocolParser.decodeKwp2101Parameters(listOf(0x84)).size)
    }

    @Test
    fun decodeKwp2101Parameters_decodesEngineOffCompressedFrame() {
        // Real Engine-OFF 79B payload from 15:25:00 (ATRV=12.3V, d[1]=0x3D, 0x14 0xEE shifted to d[48..49])
        val offHex = "7A 3D 40 B3 5C 9B 16 00 00 16 D3 00 00 2F 2D 00 00 78 00 00 00 52 03 FF 00 54 " +
            "00 00 00 B0 B0 B0 B0 00 00 00 00 00 6E 00 BF ED 00 00 DA 87 B2 11 14 EE 79 00 00 00 " +
            "00 9A 09 00 79 01 7A 03 00 69 07 04 00 00 00 00 00 00 00 00 00 00 01 81 65"
        val offBytes = offHex.split(" ").map { it.toInt(16) }
        assertEquals(79, offBytes.size)
        assertTrue(ObdProtocolParser.isValidKwp2101Frame(offBytes, "I4A11120----KH-H43M-1-12"))

        // Corrupt trailer on Engine-OFF frame must be rejected
        val badOff = offBytes.toMutableList().also { it[64] = 0x00 }
        assertFalse(ObdProtocolParser.isValidKwp2101Frame(badOff, "I4A11120----KH-H43M-1-12"))

        val params = ObdProtocolParser.decodeKwp2101Parameters(offBytes).associateBy { it.key }
        assertEquals(12.2f, params["vbat"]!!.value, 0.01f)
        assertEquals("خاموش", params["engine_running"]!!.formattedValue)
        assertEquals(0f, params["rpm"]!!.value, 0.01f)
        assertEquals(850f, params["target_idle_rpm"]!!.value, 0.01f)
        assertEquals(0f, params["speed"]!!.value, 0.01f)
        assertEquals(97f, params["coolant"]!!.value, 0.01f) // d[5]=155 -> 97°C
        assertEquals(24f, params["iat"]!!.value, 0.01f)     // d[2]=64 -> 24°C
        assertEquals(101.3f, params["map"]!!.value, 0.05f)  // d[10]=211 -> ~101.3 kPa barometric
        assertEquals(0f, params["tps_deg"]!!.value, 0.01f)
        assertEquals(0f, params["tps"]!!.value, 0.01f)
        // Must report 0.00 ms for all 4 injectors & inj_ref (never read shifted 0xEDBF!)
        assertEquals("0.00", params["inj_c1"]!!.formattedValue)
        assertEquals("0.00", params["inj_c2"]!!.formattedValue)
        assertEquals("0.00", params["inj_c3"]!!.formattedValue)
        assertEquals("0.00", params["inj_c4"]!!.formattedValue)
        assertEquals("0.00", params["inj_ref"]!!.formattedValue)
        assertEquals("موتور خاموش", params["engine_mode"]!!.formattedValue)
        assertEquals(0f, params["warm_flag"]!!.value, 0.01f)
        assertEquals(121f, params["load_raw"]!!.value, 0.01f)
        assertEquals(890f, params["ref_mv"]!!.value, 0.01f) // anchor+12..13 = 0x037A = 890 mV

        val readings = ObdProtocolParser.decodeKwp2101Readings(offBytes)
        assertEquals(0f, readings[SsatParamId.RPM]!!.value, 0.01f)
        assertEquals(101.3f, readings[SsatParamId.MAP]!!.value, 0.05f)
        assertEquals(0f, readings[SsatParamId.TPS]!!.value, 0.01f)
        assertNull(readings[SsatParamId.MAF])

        val summary = ObdProtocolParser.formatKwp2101Summary(offBytes)
        assertTrue(summary.contains("OFF"))
        assertTrue(summary.contains("MAP~101.3kPa"))
        assertTrue(summary.contains("TPS=0°(0.0%)"))
        assertTrue(summary.contains("INJ[0.00,0.00,0.00,0.00]ms"))
    }

    @Test
    fun decodeKwp2101Parameters_decodesThrottleSweep81bFrame() {
        // Real 81B Engine-OFF throttle sweep frame (15:28:20, d[6]=68, d[7]=46°, d[9]=22, anchor at 52)
        val hex81 = "7A 3D 3B B7 5C 9B 44 2E 00 16 D3 00 00 3D 2D 00 00 78 00 00 00 52 03 FF 00 57 " +
            "00 00 00 B0 B0 B0 B0 00 00 00 00 00 00 00 00 00 6E 00 BF ED 00 00 E0 86 C4 11 14 EE " +
            "78 00 00 00 00 9A 09 00 78 01 7A 03 00 69 07 04 00 00 00 00 00 00 00 00 00 00 01"
        val bytes81 = hex81.split(" ").map { it.toInt(16) }
        assertEquals(81, bytes81.size)
        assertTrue(ObdProtocolParser.isValidKwp2101Frame(bytes81, "I4A11120----KH-H43M-1-12"))

        val pMid = ObdProtocolParser.decodeKwp2101Parameters(bytes81).associateBy { it.key }
        assertEquals(46f, pMid["tps_deg"]!!.value, 0.01f)
        assertEquals(51.1f, pMid["tps"]!!.value, 0.1f)
        assertEquals("0.00", pMid["inj_c1"]!!.formattedValue)
        assertEquals(890f, pMid["ref_mv"]!!.value, 0.01f)
        assertEquals("TPS=46°(51.1%)", ObdProtocolParser.formatKwp2101Summary(bytes81).split(" | ").find { it.startsWith("TPS=") })

        // Verify WOT point from #13..#16 (d[6]=112, d[7]=90 -> 90° / 100.0%)
        val wotBytes = bytes81.toMutableList().also { it[6] = 112; it[7] = 90 }
        val pWot = ObdProtocolParser.decodeKwp2101Parameters(wotBytes).associateBy { it.key }
        assertEquals(90f, pWot["tps_deg"]!!.value, 0.01f)
        assertEquals(100.0f, pWot["tps"]!!.value, 0.05f)
        assertEquals(100.0f, ObdProtocolParser.decodeKwp2101Readings(wotBytes)[SsatParamId.TPS]!!.value, 0.05f)
    }

    @Test
    fun formatKwpChangingBytesReport_identifiesOnlyVariableBytesAndSkipsShiftedFrames() {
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

        // Full 90-byte H43M frame filtering test: shifted frame must be rejected
        val good1 = ObdProtocolParser.parseKwp2101Payload(
            "80 F1 11 5C 61 01 80 BD 42 B1 5B 9C 16 00 4C 16 4D 67 01 1C 11 E7 " +
                "13 78 00 5D 03 52 03 FF 00 19 00 00 00 A7 A7 A7 A7 F1 02 EB 02 ED 02 F8 02 " +
                "2B 03 52 00 01 E6 02 49 01 63 00 BF ED E5 00 27 1F E8 FC 14 EE 14 00 00 00 " +
                "00 60 08 01 14 04 45 03 00 69 07 04 00 00 3F 00 00 00 00 00 01 00 01 81 00"
        )!!
        val good2 = good1.toMutableList().also { it[0] = 131; it[10] = 78 }
        val shifted = good1.toMutableList().also { it[60] = 0x00; it[61] = 0x45 }
        assertTrue(ObdProtocolParser.isValidKwp2101Frame(good1, "I4A11120----KH-H43M-1-12"))
        assertFalse(ObdProtocolParser.isValidKwp2101Frame(shifted, "I4A11120----KH-H43M-1-12"))

        val report = ObdProtocolParser.formatKwpChangingBytesReport(
            ecuId = "I4A11120----KH-H43M-1-12",
            history = listOf(
                com.example.model.Kwp2101HistoryEntry(1, "15:21:49", 12.8f, good1),
                com.example.model.Kwp2101HistoryEntry(2, "15:21:50", 13.0f, shifted),
                com.example.model.Kwp2101HistoryEntry(3, "15:21:51", 13.1f, good2)
            )
        )
        assertTrue(report.contains("ECU: I4A11120----KH-H43M-1-12"))
        assertTrue(report.contains("Frames: 2 (skipped 1 shifted)"))
        assertTrue(report.contains("d[00]: 128..131"))
        assertTrue(report.contains("d[10]:  77.. 78"))
        assertFalse(report.contains("d[60]:"))
        assertFalse(report.contains("d[61]:"))
    }
}
