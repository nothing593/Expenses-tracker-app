package com.moneytracker.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

data class AppSettings(
    val currencyCode: String = "INR",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val remindersEnabled: Boolean = true,
    val userName: String = "",
    /** Last month (yyyy-MM) the "stayed under budget" confetti was shown for. */
    val celebratedMonth: String = "",
    /** Read bank SMS to detect payments. Off until you turn it on. */
    val smsDetection: Boolean = false,
    /** Read payment notifications from UPI apps. Off until you turn it on. */
    val upiDetection: Boolean = false,
    /** Whether data from the original app (1.0) has already been brought across. */
    val legacyImported: Boolean = false,
    /** Detected payments are saved straight away (with Undo) instead of asking first. */
    val autoAdd: Boolean = true,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val currency = stringPreferencesKey("currency")
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic_color")
        val reminders = booleanPreferencesKey("reminders")
        val name = stringPreferencesKey("user_name")
        val celebrated = stringPreferencesKey("celebrated_month")
        val sms = booleanPreferencesKey("sms_detection")
        val upi = booleanPreferencesKey("upi_detection")
        val legacy = booleanPreferencesKey("legacy_imported")
        val autoAdd = booleanPreferencesKey("auto_add")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            currencyCode = p[Keys.currency] ?: "INR",
            themeMode = p[Keys.theme]?.let { v -> ThemeMode.entries.firstOrNull { it.name == v } }
                ?: ThemeMode.SYSTEM,
            dynamicColor = p[Keys.dynamic] ?: false,
            remindersEnabled = p[Keys.reminders] ?: true,
            userName = p[Keys.name] ?: "",
            celebratedMonth = p[Keys.celebrated] ?: "",
            smsDetection = p[Keys.sms] ?: false,
            upiDetection = p[Keys.upi] ?: false,
            legacyImported = p[Keys.legacy] ?: false,
            autoAdd = p[Keys.autoAdd] ?: true,
        )
    }

    suspend fun setCurrency(code: String) = context.dataStore.edit { it[Keys.currency] = code }
    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[Keys.theme] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = context.dataStore.edit { it[Keys.dynamic] = enabled }
    suspend fun setReminders(enabled: Boolean) = context.dataStore.edit { it[Keys.reminders] = enabled }
    suspend fun setUserName(name: String) = context.dataStore.edit { it[Keys.name] = name.trim().take(30) }
    suspend fun setSmsDetection(on: Boolean) = context.dataStore.edit { it[Keys.sms] = on }
    suspend fun setAutoAdd(on: Boolean) = context.dataStore.edit { it[Keys.autoAdd] = on }
    suspend fun setLegacyImported() = context.dataStore.edit { it[Keys.legacy] = true }
    suspend fun setUpiDetection(on: Boolean) = context.dataStore.edit { it[Keys.upi] = on }
    suspend fun setCelebrated(month: String) = context.dataStore.edit { it[Keys.celebrated] = month }
}
