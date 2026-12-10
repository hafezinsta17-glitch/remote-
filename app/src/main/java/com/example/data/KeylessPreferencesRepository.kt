package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.KeylessSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.keylessDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "keyless_car_settings"
)

class KeylessPreferencesRepository(private val context: Context) {

    private object Keys {
        val SELECTED_CAR_ID = stringPreferencesKey("selected_car_id")
        val SELECTED_COLOR_ID = stringPreferencesKey("selected_color_id")
        val CAR_NAME = stringPreferencesKey("car_name")
        val CAR_PHONE = stringPreferencesKey("car_phone")
        val SECURITY_PIN = stringPreferencesKey("security_pin")
        val AUTO_PREFIX_PIN = booleanPreferencesKey("auto_prefix_pin")
        val DIRECT_SMS_MODE = booleanPreferencesKey("direct_sms_mode")
        val CMD_UNLOCK = stringPreferencesKey("cmd_unlock")
        val CMD_LOCK = stringPreferencesKey("cmd_lock")
        val CMD_ENGINE_START = stringPreferencesKey("cmd_engine_start")
        val CMD_ENGINE_STOP = stringPreferencesKey("cmd_engine_stop")
        val CMD_FLASHER = stringPreferencesKey("cmd_flasher")
        val CMD_TRUNK = stringPreferencesKey("cmd_trunk")
    }

    val settingsFlow: Flow<KeylessSettings> = context.keylessDataStore.data.map { prefs ->
        val defaults = KeylessSettings()
        KeylessSettings(
            selectedCarId = prefs[Keys.SELECTED_CAR_ID] ?: defaults.selectedCarId,
            selectedColorId = prefs[Keys.SELECTED_COLOR_ID] ?: defaults.selectedColorId,
            carName = prefs[Keys.CAR_NAME] ?: defaults.carName,
            carPhoneNumber = prefs[Keys.CAR_PHONE] ?: defaults.carPhoneNumber,
            securityPin = prefs[Keys.SECURITY_PIN] ?: defaults.securityPin,
            autoPrefixPin = prefs[Keys.AUTO_PREFIX_PIN] ?: defaults.autoPrefixPin,
            directSmsMode = prefs[Keys.DIRECT_SMS_MODE] ?: defaults.directSmsMode,
            unlockCommand = prefs[Keys.CMD_UNLOCK] ?: defaults.unlockCommand,
            lockCommand = prefs[Keys.CMD_LOCK] ?: defaults.lockCommand,
            engineStartCommand = prefs[Keys.CMD_ENGINE_START] ?: defaults.engineStartCommand,
            engineStopCommand = prefs[Keys.CMD_ENGINE_STOP] ?: defaults.engineStopCommand,
            flasherCommand = prefs[Keys.CMD_FLASHER] ?: defaults.flasherCommand,
            trunkCommand = prefs[Keys.CMD_TRUNK] ?: defaults.trunkCommand
        )
    }

    suspend fun saveSettings(settings: KeylessSettings) {
        context.keylessDataStore.edit { prefs ->
            prefs[Keys.SELECTED_CAR_ID] = settings.selectedCarId.ifBlank { "ikco_peugeot_405" }
            prefs[Keys.SELECTED_COLOR_ID] = settings.selectedColorId.ifBlank { "silver" }
            prefs[Keys.CAR_NAME] = settings.carName.ifBlank { "پژو ۴۰۵ SLX ایرانیزه" }
            prefs[Keys.CAR_PHONE] = settings.carPhoneNumber.trim()
            prefs[Keys.SECURITY_PIN] = settings.securityPin.trim()
            prefs[Keys.AUTO_PREFIX_PIN] = settings.autoPrefixPin
            prefs[Keys.DIRECT_SMS_MODE] = settings.directSmsMode
            prefs[Keys.CMD_UNLOCK] = settings.unlockCommand.ifBlank { "UNLOCK" }
            prefs[Keys.CMD_LOCK] = settings.lockCommand.ifBlank { "LOCK" }
            prefs[Keys.CMD_ENGINE_START] = settings.engineStartCommand.ifBlank { "START" }
            prefs[Keys.CMD_ENGINE_STOP] = settings.engineStopCommand.ifBlank { "STOP" }
            prefs[Keys.CMD_FLASHER] = settings.flasherCommand.ifBlank { "FLASH" }
            prefs[Keys.CMD_TRUNK] = settings.trunkCommand.ifBlank { "TRUNK" }
        }
    }

    suspend fun resetDefaults() {
        context.keylessDataStore.edit { prefs ->
            val currentCarId = prefs[Keys.SELECTED_CAR_ID] ?: "ikco_peugeot_405"
            val currentColorId = prefs[Keys.SELECTED_COLOR_ID] ?: "silver"
            val currentPhone = prefs[Keys.CAR_PHONE] ?: ""
            val currentName = prefs[Keys.CAR_NAME] ?: "پژو ۴۰۵ SLX ایرانیزه"
            prefs.clear()
            prefs[Keys.SELECTED_CAR_ID] = currentCarId
            prefs[Keys.SELECTED_COLOR_ID] = currentColorId
            prefs[Keys.CAR_PHONE] = currentPhone
            prefs[Keys.CAR_NAME] = currentName
        }
    }
}
