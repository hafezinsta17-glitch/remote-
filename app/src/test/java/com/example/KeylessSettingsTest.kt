package com.example

import com.example.model.CarActionType
import com.example.model.CarManufacturer
import com.example.model.CarVisualRigRegistry
import com.example.model.IranianCarCatalog
import com.example.model.KeylessSettings
import org.junit.Assert.assertEquals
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
    fun iranianCarCatalog_containsAllMajorManufacturers() {
        CarManufacturer.entries.forEach { maker ->
            assertTrue(
                "Expected models for ${maker.name}",
                IranianCarCatalog.byManufacturer(maker).isNotEmpty()
            )
        }
        assertEquals("پژو ۴۰۵", IranianCarCatalog.findById("ikco_peugeot_405").nameFa)
        assertEquals(30, IranianCarCatalog.allModels.size)
        assertEquals(
            IranianCarCatalog.allModels.size,
            IranianCarCatalog.allModels.map { it.id }.distinct().size
        )
        IranianCarCatalog.allModels.forEach { model ->
            assertTrue("Expected valid drawable for ${model.id}", model.drawableRes != 0)
            assertTrue(
                "Expected calibrated CarVisualRig for ${model.id}",
                CarVisualRigRegistry.allIds().contains(model.id)
            )
            val rig = CarVisualRigRegistry.forModel(model.id)
            assertTrue("Invalid pillars for ${model.id}", rig.aPillarX < rig.bPillarX && rig.bPillarX < rig.cPillarX)
            assertTrue("Invalid vertical bounds for ${model.id}", rig.roofY < rig.beltY && rig.beltY < rig.sillY)
        }
    }
}
