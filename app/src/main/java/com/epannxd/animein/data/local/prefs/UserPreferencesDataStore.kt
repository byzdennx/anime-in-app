package com.epannxd.animein.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.epannxd.animein.data.security.SecurityHelper
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.AppThemeMode
import com.epannxd.animein.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "animein_prefs")

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val securityHelper: SecurityHelper
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACTIVE_SOURCE = stringPreferencesKey("active_source")
        val AUTO_FALLBACK = booleanPreferencesKey("auto_fallback")
        val ADGUARD_ENABLED = booleanPreferencesKey("adguard_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val GUEST_MODE = booleanPreferencesKey("guest_mode")
        val BIRTH_DATE_ENC = stringPreferencesKey("birth_date_enc")
        val VERIFIED_AGE_17 = booleanPreferencesKey("verified_age_17")
        val ADULT_CONTENT_ENABLED = booleanPreferencesKey("adult_content_enabled")
        val ADULT_GATE_UNLOCKED_AT = longPreferencesKey("adult_gate_unlocked_at")
        val ADULT_PIN_HASH_ENC = stringPreferencesKey("adult_pin_hash_enc")
        val PLAYER_FLAG_SECURE = booleanPreferencesKey("player_flag_secure")
        val LAST_SEEN_VERSION_CODE = intPreferencesKey("last_seen_version_code")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val rawBirth = prefs[Keys.BIRTH_DATE_ENC]?.let { securityHelper.decryptString(it) }?.takeIf { it.isNotBlank() }
        val rawPinHash = prefs[Keys.ADULT_PIN_HASH_ENC]?.let { securityHelper.decryptString(it) }?.takeIf { it.isNotBlank() }
        UserPreferences(
            themeMode = AppThemeMode.fromId(prefs[Keys.THEME_MODE]),
            activeSource = AnimeSourceId.fromName(prefs[Keys.ACTIVE_SOURCE]),
            autoFallback = prefs[Keys.AUTO_FALLBACK] ?: true,
            adGuardEnabled = prefs[Keys.ADGUARD_ENABLED] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            guestMode = prefs[Keys.GUEST_MODE] ?: false,
            birthDateIso = rawBirth,
            verifiedAge17 = prefs[Keys.VERIFIED_AGE_17] ?: false,
            adultContentEnabled = prefs[Keys.ADULT_CONTENT_ENABLED] ?: false,
            adultGateUnlockedAtMs = prefs[Keys.ADULT_GATE_UNLOCKED_AT] ?: 0L,
            adultPinHash = rawPinHash,
            playerFlagSecure = prefs[Keys.PLAYER_FLAG_SECURE] ?: false,
            lastSeenVersionCode = prefs[Keys.LAST_SEEN_VERSION_CODE] ?: 0
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setActiveSource(source: AnimeSourceId) {
        context.dataStore.edit { it[Keys.ACTIVE_SOURCE] = source.name }
    }

    suspend fun setAutoFallback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_FALLBACK] = enabled }
    }

    suspend fun setAdGuardEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ADGUARD_ENABLED] = enabled }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GUEST_MODE] = enabled }
    }

    suspend fun saveVerifiedBirthDate(birthDateIso: String, isAge17Plus: Boolean) {
        val encrypted = securityHelper.encryptString(birthDateIso)
        context.dataStore.edit {
            it[Keys.BIRTH_DATE_ENC] = encrypted
            it[Keys.VERIFIED_AGE_17] = isAge17Plus
            if (!isAge17Plus) {
                it[Keys.ADULT_CONTENT_ENABLED] = false
                it[Keys.ADULT_GATE_UNLOCKED_AT] = 0L
                if (it[Keys.ACTIVE_SOURCE] == AnimeSourceId.NEKOPOI.name) {
                    it[Keys.ACTIVE_SOURCE] = AnimeSourceId.SAMEHADAKU.name
                }
            }
        }
    }

    suspend fun setAdultContentEnabled(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.ADULT_CONTENT_ENABLED] = enabled
            it[Keys.ADULT_GATE_UNLOCKED_AT] = if (enabled) System.currentTimeMillis() else 0L
            if (!enabled && it[Keys.ACTIVE_SOURCE] == AnimeSourceId.NEKOPOI.name) {
                it[Keys.ACTIVE_SOURCE] = AnimeSourceId.SAMEHADAKU.name
            }
        }
    }

    suspend fun setAdultPinHash(hash: String?) {
        context.dataStore.edit {
            if (hash.isNullOrBlank()) {
                it.remove(Keys.ADULT_PIN_HASH_ENC)
            } else {
                it[Keys.ADULT_PIN_HASH_ENC] = securityHelper.encryptString(hash)
            }
        }
    }

    suspend fun setPlayerFlagSecure(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PLAYER_FLAG_SECURE] = enabled }
    }

    suspend fun setLastSeenVersionCode(code: Int) {
        context.dataStore.edit { it[Keys.LAST_SEEN_VERSION_CODE] = code }
    }

    suspend fun completeOnboarding() {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = true }
    }
}
