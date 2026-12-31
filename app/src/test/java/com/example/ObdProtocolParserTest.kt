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
        assertFalse(ObdProtocolParser.isClearDtcSuccess("7F 04 22"))
        assertFalse(ObdProtocolParser.isClearDtcSuccess("NO DATA"))
    }
}
