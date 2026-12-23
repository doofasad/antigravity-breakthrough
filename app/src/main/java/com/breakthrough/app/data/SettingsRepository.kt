package com.breakthrough.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.breakthrough.app.domain.FocusMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "breakthrough_prefs")

data class BreakthroughSettings(
    val activeMode: FocusMode = FocusMode.NORMAL,
    val modeEndsAtMs: Long? = null,
    val vipRuleEnabled: Boolean = true,
    val repeatCallEnabled: Boolean = true,
    val repeatCallCount: Int = 2,
    val repeatCallWindowMinutes: Int = 3,
    val keywordRuleEnabled: Boolean = true,
    val digestEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_MODE = stringPreferencesKey("active_mode")
        val MODE_ENDS_AT_MS = longPreferencesKey("mode_ends_at_ms")
        val VIP_RULE_ENABLED = booleanPreferencesKey("vip_rule_enabled")
        val REPEAT_CALL_ENABLED = booleanPreferencesKey("repeat_call_enabled")
        val REPEAT_CALL_COUNT = intPreferencesKey("repeat_call_count")
        val REPEAT_CALL_WINDOW_MIN = intPreferencesKey("repeat_call_window_min")
        val KEYWORD_RULE_ENABLED = booleanPreferencesKey("keyword_rule_enabled")
        val DIGEST_ENABLED = booleanPreferencesKey("digest_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val settingsFlow: Flow<BreakthroughSettings> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.ACTIVE_MODE] ?: FocusMode.NORMAL.name
        val mode = runCatching { FocusMode.valueOf(modeName) }.getOrDefault(FocusMode.NORMAL)
        val endsAt = prefs[Keys.MODE_ENDS_AT_MS]?.takeIf { it > 0L }
        BreakthroughSettings(
            activeMode = mode,
            modeEndsAtMs = endsAt,
            vipRuleEnabled = prefs[Keys.VIP_RULE_ENABLED] ?: true,
            repeatCallEnabled = prefs[Keys.REPEAT_CALL_ENABLED] ?: true,
            repeatCallCount = prefs[Keys.REPEAT_CALL_COUNT] ?: 2,
            repeatCallWindowMinutes = prefs[Keys.REPEAT_CALL_WINDOW_MIN] ?: 3,
            keywordRuleEnabled = prefs[Keys.KEYWORD_RULE_ENABLED] ?: true,
            digestEnabled = prefs[Keys.DIGEST_ENABLED] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun getCurrentSettings(): BreakthroughSettings = settingsFlow.first()

    suspend fun setActiveMode(mode: FocusMode, endsAtMs: Long?) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_MODE] = mode.name
            if (endsAtMs != null && endsAtMs > 0L) {
                prefs[Keys.MODE_ENDS_AT_MS] = endsAtMs
            } else {
                prefs.remove(Keys.MODE_ENDS_AT_MS)
            }
        }
    }

    suspend fun setVipRuleEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIP_RULE_ENABLED] = enabled }
    }

    suspend fun setRepeatCallEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REPEAT_CALL_ENABLED] = enabled }
    }

    suspend fun setRepeatCallParams(count: Int, windowMinutes: Int) {
        context.dataStore.edit {
            it[Keys.REPEAT_CALL_COUNT] = count.coerceIn(2, 5)
            it[Keys.REPEAT_CALL_WINDOW_MIN] = windowMinutes.coerceIn(1, 15)
        }
    }

    suspend fun setKeywordRuleEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEYWORD_RULE_ENABLED] = enabled }
    }

    suspend fun setDigestEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DIGEST_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }
}
