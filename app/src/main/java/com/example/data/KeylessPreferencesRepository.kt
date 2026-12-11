package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.GpsTrackPoint
import com.example.model.KeylessSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.keylessDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "keyless_car_settings"
)

class KeylessPreferencesRepository(private val context: Context) {

    private object Keys {
        val CAR_NAME = stringPreferencesKey("car_name")
        val CAR_PHONE = stringPreferencesKey("car_phone")
        val SECURITY_PIN = stringPreferencesKey("security_pin")
        val AUTO_PREFIX_PIN = booleanPreferencesKey("auto_prefix_pin")
        val DIRECT_SMS_MODE = booleanPreferencesKey("direct_sms_mode")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ANTI_THEFT_ENABLED = booleanPreferencesKey("anti_theft_enabled")
        val PORTAL_URL = stringPreferencesKey("portal_url")
        val CMD_UNLOCK = stringPreferencesKey("cmd_unlock")
        val CMD_LOCK = stringPreferencesKey("cmd_lock")
        val CMD_ENGINE_START = stringPreferencesKey("cmd_engine_start")
        val CMD_ENGINE_STOP = stringPreferencesKey("cmd_engine_stop")
        val CMD_TRUNK = stringPreferencesKey("cmd_trunk")
        val CMD_GPS = stringPreferencesKey("cmd_gps")
        val CMD_ANTI_THEFT_ON = stringPreferencesKey("cmd_anti_theft_on")
        val CMD_ANTI_THEFT_OFF = stringPreferencesKey("cmd_anti_theft_off")
        val TRACK_HISTORY_JSON = stringPreferencesKey("track_history_json")
    }

    val settingsFlow: Flow<KeylessSettings> = context.keylessDataStore.data.map { prefs ->
        val defaults = KeylessSettings()
        KeylessSettings(
            carName = prefs[Keys.CAR_NAME] ?: defaults.carName,
            carPhoneNumber = prefs[Keys.CAR_PHONE] ?: defaults.carPhoneNumber,
            securityPin = prefs[Keys.SECURITY_PIN] ?: defaults.securityPin,
            autoPrefixPin = prefs[Keys.AUTO_PREFIX_PIN] ?: defaults.autoPrefixPin,
            directSmsMode = prefs[Keys.DIRECT_SMS_MODE] ?: defaults.directSmsMode,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: defaults.biometricLockEnabled,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: defaults.onboardingCompleted,
            antiTheftEnabled = prefs[Keys.ANTI_THEFT_ENABLED] ?: defaults.antiTheftEnabled,
            portalUrl = prefs[Keys.PORTAL_URL] ?: defaults.portalUrl,
            unlockCommand = prefs[Keys.CMD_UNLOCK] ?: defaults.unlockCommand,
            lockCommand = prefs[Keys.CMD_LOCK] ?: defaults.lockCommand,
            engineStartCommand = prefs[Keys.CMD_ENGINE_START] ?: defaults.engineStartCommand,
            engineStopCommand = prefs[Keys.CMD_ENGINE_STOP] ?: defaults.engineStopCommand,
            trunkCommand = prefs[Keys.CMD_TRUNK] ?: defaults.trunkCommand,
            gpsCommand = prefs[Keys.CMD_GPS] ?: defaults.gpsCommand,
            antiTheftEnableCommand = prefs[Keys.CMD_ANTI_THEFT_ON] ?: defaults.antiTheftEnableCommand,
            antiTheftDisableCommand = prefs[Keys.CMD_ANTI_THEFT_OFF] ?: defaults.antiTheftDisableCommand
        )
    }

    val trackHistoryFlow: Flow<List<GpsTrackPoint>> = context.keylessDataStore.data.map { prefs ->
        val raw = prefs[Keys.TRACK_HISTORY_JSON] ?: return@map emptyList()
        decodeTrackHistory(raw)
    }

    suspend fun saveSettings(settings: KeylessSettings) {
        context.keylessDataStore.edit { prefs ->
            prefs[Keys.CAR_NAME] = settings.carName.ifBlank { "پژو ۴۰۵ SLX ایرانیزه" }
            prefs[Keys.CAR_PHONE] = settings.carPhoneNumber.trim()
            prefs[Keys.SECURITY_PIN] = settings.securityPin.trim()
            prefs[Keys.AUTO_PREFIX_PIN] = settings.autoPrefixPin
            prefs[Keys.DIRECT_SMS_MODE] = settings.directSmsMode
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = settings.biometricLockEnabled
            prefs[Keys.ONBOARDING_COMPLETED] = settings.onboardingCompleted
            prefs[Keys.ANTI_THEFT_ENABLED] = settings.antiTheftEnabled
            prefs[Keys.PORTAL_URL] = settings.portalUrl.trim()
            prefs[Keys.CMD_UNLOCK] = settings.unlockCommand.ifBlank { "UNLOCK" }
            prefs[Keys.CMD_LOCK] = settings.lockCommand.ifBlank { "LOCK" }
            prefs[Keys.CMD_ENGINE_START] = settings.engineStartCommand.ifBlank { "START" }
            prefs[Keys.CMD_ENGINE_STOP] = settings.engineStopCommand.ifBlank { "STOP" }
            prefs[Keys.CMD_TRUNK] = settings.trunkCommand.ifBlank { "TRUNK" }
            prefs[Keys.CMD_GPS] = settings.gpsCommand.ifBlank { "GPS" }
            prefs[Keys.CMD_ANTI_THEFT_ON] = settings.antiTheftEnableCommand.ifBlank { "ARM" }
            prefs[Keys.CMD_ANTI_THEFT_OFF] = settings.antiTheftDisableCommand.ifBlank { "DISARM" }
        }
    }

    suspend fun setAntiTheftEnabled(enabled: Boolean) {
        context.keylessDataStore.edit { prefs ->
            prefs[Keys.ANTI_THEFT_ENABLED] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean = true) {
        context.keylessDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun saveTrackHistory(points: List<GpsTrackPoint>) {
        context.keylessDataStore.edit { prefs ->
            prefs[Keys.TRACK_HISTORY_JSON] = encodeTrackHistory(points.take(50))
        }
    }

    suspend fun resetDefaults() {
        context.keylessDataStore.edit { prefs ->
            val currentPhone = prefs[Keys.CAR_PHONE] ?: ""
            val currentName = prefs[Keys.CAR_NAME] ?: "پژو ۴۰۵ SLX ایرانیزه"
            val currentBiometric = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false
            val currentOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false
            val currentAntiTheft = prefs[Keys.ANTI_THEFT_ENABLED] ?: false
            val currentPortalUrl = prefs[Keys.PORTAL_URL] ?: ""
            val currentTrackHistory = prefs[Keys.TRACK_HISTORY_JSON]
            prefs.clear()
            prefs[Keys.CAR_PHONE] = currentPhone
            prefs[Keys.CAR_NAME] = currentName
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = currentBiometric
            prefs[Keys.ONBOARDING_COMPLETED] = currentOnboarding
            prefs[Keys.ANTI_THEFT_ENABLED] = currentAntiTheft
            prefs[Keys.PORTAL_URL] = currentPortalUrl
            if (currentTrackHistory != null) {
                prefs[Keys.TRACK_HISTORY_JSON] = currentTrackHistory
            }
        }
    }

    private fun encodeTrackHistory(points: List<GpsTrackPoint>): String {
        val array = JSONArray()
        points.forEach { p ->
            val obj = JSONObject().apply {
                put("id", p.id)
                put("lat", p.latitude)
                put("lon", p.longitude)
                if (p.speedKmh != null) put("speed", p.speedKmh.toDouble())
                if (p.batteryPercent != null) put("bat", p.batteryPercent)
                if (p.accOn != null) put("acc", p.accOn)
                put("phone", p.senderPhone)
                put("raw", p.rawMessage)
                put("ts", p.timestampMillis)
                put("time", p.formattedTime)
                put("src", p.sourceLabel)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeTrackHistory(json: String): List<GpsTrackPoint> {
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        GpsTrackPoint(
                            id = obj.optLong("id", System.nanoTime() + i),
                            latitude = obj.getDouble("lat"),
                            longitude = obj.getDouble("lon"),
                            speedKmh = if (obj.has("speed")) obj.getDouble("speed").toFloat() else null,
                            batteryPercent = if (obj.has("bat")) obj.getInt("bat") else null,
                            accOn = if (obj.has("acc")) obj.getBoolean("acc") else null,
                            senderPhone = obj.optString("phone", ""),
                            rawMessage = obj.optString("raw", ""),
                            timestampMillis = obj.optLong("ts", 0L),
                            formattedTime = obj.optString("time", ""),
                            sourceLabel = obj.optString("src", "پیامک خودرو")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
