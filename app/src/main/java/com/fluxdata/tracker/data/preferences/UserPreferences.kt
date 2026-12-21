package com.fluxdata.tracker.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fluxdata.tracker.domain.CycleType
import com.fluxdata.tracker.domain.DataUnit
import com.fluxdata.tracker.domain.PlanSettings
import com.fluxdata.tracker.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "fluxdata_prefs")

class UserPreferences(private val context: Context) {

    private object Keys {
        val QUOTA_MB = longPreferencesKey("quota_mb")
        val RENEWAL_DAY = intPreferencesKey("renewal_day")
        val CYCLE_TYPE = stringPreferencesKey("cycle_type")
        val ALERT_50 = booleanPreferencesKey("alert_50")
        val ALERT_80 = booleanPreferencesKey("alert_80")
        val ALERT_100 = booleanPreferencesKey("alert_100")
        val PER_APP_DAILY_MB = longPreferencesKey("per_app_daily_mb")
        val UNIT = stringPreferencesKey("unit")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SPEED_NOTIF = booleanPreferencesKey("speed_notif")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val LAST_COLLECTION_MS = longPreferencesKey("last_collection_ms")
        val LAST_BOOT_TIME_MS = longPreferencesKey("last_boot_time_ms")
    }

    val settingsFlow: Flow<PlanSettings> = context.dataStore.data.map { prefs ->
        PlanSettings(
            quotaMb = prefs[Keys.QUOTA_MB] ?: 10_240L,
            renewalDay = (prefs[Keys.RENEWAL_DAY] ?: 1).coerceIn(1, 28),
            cycleType = runCatching {
                CycleType.valueOf(prefs[Keys.CYCLE_TYPE] ?: CycleType.MONTHLY.name)
            }.getOrDefault(CycleType.MONTHLY),
            alert50Enabled = prefs[Keys.ALERT_50] ?: true,
            alert80Enabled = prefs[Keys.ALERT_80] ?: true,
            alert100Enabled = prefs[Keys.ALERT_100] ?: true,
            perAppDailyAlertMb = prefs[Keys.PER_APP_DAILY_MB] ?: 500L,
            unit = runCatching {
                DataUnit.valueOf(prefs[Keys.UNIT] ?: DataUnit.AUTO.name)
            }.getOrDefault(DataUnit.AUTO),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            speedNotificationEnabled = prefs[Keys.SPEED_NOTIF] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false
        )
    }

    suspend fun getSettings(): PlanSettings = settingsFlow.first()

    suspend fun updateSettings(transform: (PlanSettings) -> PlanSettings) {
        val updated = transform(getSettings())
        context.dataStore.edit { prefs ->
            prefs[Keys.QUOTA_MB] = updated.quotaMb.coerceAtLeast(1L)
            prefs[Keys.RENEWAL_DAY] = updated.renewalDay.coerceIn(1, 28)
            prefs[Keys.CYCLE_TYPE] = updated.cycleType.name
            prefs[Keys.ALERT_50] = updated.alert50Enabled
            prefs[Keys.ALERT_80] = updated.alert80Enabled
            prefs[Keys.ALERT_100] = updated.alert100Enabled
            prefs[Keys.PER_APP_DAILY_MB] = updated.perAppDailyAlertMb.coerceAtLeast(10L)
            prefs[Keys.UNIT] = updated.unit.name
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.SPEED_NOTIF] = updated.speedNotificationEnabled
            prefs[Keys.ONBOARDING_DONE] = updated.onboardingCompleted
        }
    }

    suspend fun getLastCollectionMs(): Long =
        context.dataStore.data.first()[Keys.LAST_COLLECTION_MS] ?: 0L

    suspend fun setLastCollectionMs(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_COLLECTION_MS] = timestampMs }
    }

    suspend fun getLastBootTimeMs(): Long =
        context.dataStore.data.first()[Keys.LAST_BOOT_TIME_MS] ?: 0L

    suspend fun setLastBootTimeMs(bootTimeMs: Long) {
        context.dataStore.edit { it[Keys.LAST_BOOT_TIME_MS] = bootTimeMs }
    }
}
