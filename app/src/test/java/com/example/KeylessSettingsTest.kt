package com.example

import com.example.data.GpsSmsParser
import com.example.model.CarActionType
import com.example.model.KeylessSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeylessSettingsTest {

    @Test
    fun resolveSmsPayload_replacesPinPlaceholder() {
        val settings = KeylessSettings(
            securityPin = "4567",
            unlockCommand = "*{PIN}#OPEN#"
        )
        assertEquals("*4567#OPEN#", settings.resolveSmsPayload(CarActionType.UNLOCK))
    }

    @Test
    fun resolveSmsPayload_prefixesPinWhenEnabled() {
        val settings = KeylessSettings(
            securityPin = "9988",
            autoPrefixPin = true,
            engineStartCommand = "START"
        )
        assertEquals("9988START", settings.resolveSmsPayload(CarActionType.ENGINE_START))
    }

    @Test
    fun resolveSmsPayload_stripsPinPlaceholderWhenPinEmpty() {
        val settings = KeylessSettings(
            securityPin = "",
            lockCommand = "{PIN}LOCK"
        )
        assertEquals("LOCK", settings.resolveSmsPayload(CarActionType.LOCK))
    }

    @Test
    fun resolveGpsRequestPayload_respectsPin() {
        val settings = KeylessSettings(
            securityPin = "1234",
            autoPrefixPin = true,
            gpsCommand = "GPS"
        )
        assertEquals("1234GPS", settings.resolveGpsRequestPayload())
    }

    @Test
    fun resolveAntiTheftPayload_respectsPinAndState() {
        val settings = KeylessSettings(
            securityPin = "2468",
            antiTheftEnableCommand = "*{PIN}#ARM#",
            antiTheftDisableCommand = "*{PIN}#DISARM#"
        )
        assertEquals("*2468#ARM#", settings.resolveAntiTheftPayload(enable = true))
        assertEquals("*2468#DISARM#", settings.resolveAntiTheftPayload(enable = false))
    }

    @Test
    fun gpsSmsParser_extractsGoogleMapsUrlAndTelemetry() {
        val sms = "https://maps.google.com/?q=35.6892,51.3890 speed:48km/h bat:92% acc:on"
        val point = GpsSmsParser.parse(sms, "+989121234567")
        assertNotNull(point)
        assertEquals(35.6892, point!!.latitude, 0.0001)
        assertEquals(51.3890, point.longitude, 0.0001)
        assertEquals(48f, point.speedKmh)
        assertEquals(92, point.batteryPercent)
        assertEquals(true, point.accOn)
    }

    @Test
    fun gpsSmsParser_extractsDmsAndPersianDigits() {
        val dmsSms = "موقعیت خودرو: N35°41'21.1\" E51°23'20.4\""
        val dmsPoint = GpsSmsParser.parse(dmsSms, "09121234567")
        assertNotNull(dmsPoint)
        assertEquals(35.68919, dmsPoint!!.latitude, 0.001)
        assertEquals(51.38900, dmsPoint.longitude, 0.001)

        val persianDigitsSms = "Lat: ۳۲.۶۵۳۹ Lon: ۵۱.۶۶۶۰"
        val persianPoint = GpsSmsParser.parse(persianDigitsSms, "09121234567")
        assertNotNull(persianPoint)
        assertEquals(32.6539, persianPoint!!.latitude, 0.0001)
        assertEquals(51.6660, persianPoint.longitude, 0.0001)
    }

    @Test
    fun gpsSmsParser_ignoresNonCoordinateSmsAndMatchesIranianPhones() {
        assertNull(GpsSmsParser.parse("خودرو روشن شد 09121234567", "09121234567"))
        assertTrue(GpsSmsParser.phoneNumbersMatch("09121234567", "+989121234567"))
        assertTrue(GpsSmsParser.phoneNumbersMatch("00989121234567", "9121234567"))
        assertFalse(GpsSmsParser.phoneNumbersMatch("09121234567", "09129999999"))
    }

    @Test
    fun normalizedPortalUrl_normalizesSchemesAndRejectsUnsafeUrls() {
        assertEquals("https://panel.example.com", KeylessSettings(portalUrl = "panel.example.com").normalizedPortalUrl())
        assertEquals("http://192.168.1.50:8080", KeylessSettings(portalUrl = "192.168.1.50:8080").normalizedPortalUrl())
        assertEquals("https://gps.mycar.ir/login", KeylessSettings(portalUrl = "https://gps.mycar.ir/login").normalizedPortalUrl())
        assertEquals("", KeylessSettings(portalUrl = "javascript:alert(1)").normalizedPortalUrl())
        assertEquals("", KeylessSettings(portalUrl = "   ").normalizedPortalUrl())
    }
}
