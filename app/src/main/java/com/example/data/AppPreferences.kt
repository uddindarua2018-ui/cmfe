package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AuthSession
import com.example.model.SupabaseConfigState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "attenddesk_prefs")

class AppPreferences(private val context: Context) {

    companion object {
        const val DEFAULT_SUPABASE_URL = "https://ygibslifmbsrjgavpcpe.supabase.co"
        const val DEFAULT_SUPABASE_KEY = "sb_publishable_Fosd1zj8EEbVxwNslBdBbw_a8YY4-9o"

        private val KEY_SUPABASE_URL = stringPreferencesKey("attenddesk_supabase_url")
        private val KEY_SUPABASE_KEY = stringPreferencesKey("attenddesk_supabase_key")
        private val KEY_REMEMBERED_EMAIL = stringPreferencesKey("contai_marine_remembered_email")
        private val KEY_ACCESS_TOKEN = stringPreferencesKey("auth_access_token")
        private val KEY_REFRESH_TOKEN = stringPreferencesKey("auth_refresh_token")
        private val KEY_USER_ID = stringPreferencesKey("auth_user_id")
        private val KEY_USER_EMAIL = stringPreferencesKey("auth_user_email")
    }

    suspend fun getSupabaseConfig(): SupabaseConfigState {
        val prefs = context.dataStore.data.first()
        val customUrl = prefs[KEY_SUPABASE_URL]?.trim().orEmpty()
        val customKey = prefs[KEY_SUPABASE_KEY]?.trim().orEmpty()
        return if (customUrl.isNotEmpty() && customKey.isNotEmpty()) {
            SupabaseConfigState(url = customUrl.trimEnd('/'), key = customKey, isCustom = true)
        } else {
            SupabaseConfigState(url = DEFAULT_SUPABASE_URL, key = DEFAULT_SUPABASE_KEY, isCustom = false)
        }
    }

    suspend fun updateSupabaseConfig(url: String, key: String): SupabaseConfigState {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanKey = key.trim()
        context.dataStore.edit { prefs ->
            prefs[KEY_SUPABASE_URL] = cleanUrl
            prefs[KEY_SUPABASE_KEY] = cleanKey
        }
        return SupabaseConfigState(url = cleanUrl, key = cleanKey, isCustom = true)
    }

    suspend fun resetSupabaseConfig(): SupabaseConfigState {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_SUPABASE_URL)
            prefs.remove(KEY_SUPABASE_KEY)
        }
        return SupabaseConfigState(url = DEFAULT_SUPABASE_URL, key = DEFAULT_SUPABASE_KEY, isCustom = false)
    }

    suspend fun getRememberedEmail(): String? {
        return context.dataStore.data.map { it[KEY_REMEMBERED_EMAIL] }.first()
    }

    suspend fun setRememberedEmail(email: String?) {
        context.dataStore.edit { prefs ->
            val clean = email?.trim().orEmpty()
            if (clean.isNotEmpty()) {
                prefs[KEY_REMEMBERED_EMAIL] = clean
            } else {
                prefs.remove(KEY_REMEMBERED_EMAIL)
            }
        }
    }

    suspend fun getAuthSession(): AuthSession? {
        val prefs = context.dataStore.data.first()
        val access = prefs[KEY_ACCESS_TOKEN] ?: return null
        val refresh = prefs[KEY_REFRESH_TOKEN] ?: ""
        val userId = prefs[KEY_USER_ID] ?: return null
        val email = prefs[KEY_USER_EMAIL]
        return AuthSession(accessToken = access, refreshToken = refresh, userId = userId, email = email)
    }

    suspend fun saveAuthSession(session: AuthSession) {
        context.dataStore.edit { prefs ->
            prefs[KEY_ACCESS_TOKEN] = session.accessToken
            prefs[KEY_REFRESH_TOKEN] = session.refreshToken
            prefs[KEY_USER_ID] = session.userId
            if (session.email != null) {
                prefs[KEY_USER_EMAIL] = session.email
            }
        }
    }

    suspend fun clearAuthSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_ACCESS_TOKEN)
            prefs.remove(KEY_REFRESH_TOKEN)
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_USER_EMAIL)
        }
    }

    suspend fun getLastCommunitySeenAt(employeeId: String): String? {
        val key = stringPreferencesKey("community_last_seen_$employeeId")
        return context.dataStore.data.map { it[key] }.first()
    }

    suspend fun setLastCommunitySeenAt(employeeId: String, isoTimestamp: String) {
        val key = stringPreferencesKey("community_last_seen_$employeeId")
        context.dataStore.edit { prefs ->
            prefs[key] = isoTimestamp
        }
    }
}
