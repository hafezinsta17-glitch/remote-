package com.example

import com.example.model.CarActionType
import com.example.model.KeylessSettings
import org.junit.Assert.assertEquals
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
}
