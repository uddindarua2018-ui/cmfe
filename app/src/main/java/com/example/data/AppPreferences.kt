package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import com.example.model.AuthSession
import com.example.model.SupabaseConfigState

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSupabaseConfig(): SupabaseConfigState {
        val customUrl = prefs.getString(KEY_SUPABASE_URL, null)?.trim()?.trimEnd('/') ?: ""
        val customKey = prefs.getString(KEY_SUPABASE_KEY, null)?.trim() ?: ""
        return if (customUrl.isNotEmpty() && customKey.isNotEmpty()) {
            SupabaseConfigState(url = customUrl, key = customKey, isCustom = true)
        } else {
            SupabaseConfigState(url = DEFAULT_SUPABASE_URL, key = DEFAULT_SUPABASE_KEY, isCustom = false)
        }
    }

    fun setSupabaseConfig(url: String, key: String) {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanKey = key.trim()
        prefs.edit().apply {
            if (cleanUrl.isEmpty() || cleanKey.isEmpty()) {
                remove(KEY_SUPABASE_URL)
                remove(KEY_SUPABASE_KEY)
            } else {
                putString(KEY_SUPABASE_URL, cleanUrl)
                putString(KEY_SUPABASE_KEY, cleanKey)
            }
        }.apply()
    }

    fun resetSupabaseConfig() {
        prefs.edit().remove(KEY_SUPABASE_URL).remove(KEY_SUPABASE_KEY).apply()
    }

    fun getRememberedEmail(): String = prefs.getString(KEY_REMEMBERED_EMAIL, null) ?: ""

    fun setRememberedEmail(email: String) {
        val trimmed = email.trim()
        prefs.edit().apply {
            if (trimmed.isNotEmpty()) putString(KEY_REMEMBERED_EMAIL, trimmed)
            else remove(KEY_REMEMBERED_EMAIL)
        }.apply()
    }

    fun getRememberedPassword(): String {
        val raw = prefs.getString(KEY_REMEMBERED_PASSWORD, null) ?: return ""
        return runCatching {
            String(Base64.decode(raw, Base64.NO_WRAP), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun setRememberedPassword(password: String) {
        prefs.edit().apply {
            if (password.isNotEmpty()) {
                val encoded = Base64.encodeToString(password.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                putString(KEY_REMEMBERED_PASSWORD, encoded)
            } else {
                remove(KEY_REMEMBERED_PASSWORD)
            }
        }.apply()
    }

    fun getAuthSession(): AuthSession? {
        val accessToken = prefs.getString(KEY_ACCESS_TOKEN, null)
        val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)
        val userId = prefs.getString(KEY_USER_ID, null)
        if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank() || userId.isNullOrBlank()) {
            return null
        }
        return AuthSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            userId = userId,
            email = prefs.getString(KEY_USER_EMAIL, null)
        )
    }

    fun setAuthSession(session: AuthSession?) {
        prefs.edit().apply {
            if (session == null) {
                remove(KEY_ACCESS_TOKEN)
                remove(KEY_REFRESH_TOKEN)
                remove(KEY_USER_ID)
                remove(KEY_USER_EMAIL)
            } else {
                putString(KEY_ACCESS_TOKEN, session.accessToken)
                putString(KEY_REFRESH_TOKEN, session.refreshToken)
                putString(KEY_USER_ID, session.userId)
                if (!session.email.isNullOrBlank()) {
                    putString(KEY_USER_EMAIL, session.email)
                } else {
                    remove(KEY_USER_EMAIL)
                }
            }
        }.apply()
    }

    fun getCommunityLastSeenAt(employeeId: String): String? {
        if (employeeId.isBlank()) return null
        return prefs.getString("$KEY_COMMUNITY_LAST_SEEN_PREFIX$employeeId", null)
    }

    fun setCommunityLastSeenAt(employeeId: String, isoTimestamp: String) {
        if (employeeId.isBlank()) return
        prefs.edit().putString("$KEY_COMMUNITY_LAST_SEEN_PREFIX$employeeId", isoTimestamp).apply()
    }

    fun isChristmasThemeEnabled(): Boolean =
        prefs.getBoolean(KEY_CHRISTMAS_THEME, true)

    fun setChristmasThemeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CHRISTMAS_THEME, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "cmfe_prefs"
        const val DEFAULT_SUPABASE_URL = "https://ygibslifmbsrjgavpcpe.supabase.co"
        const val DEFAULT_SUPABASE_KEY = "sb_publishable_Fosd1zj8EEbVxwNslBdBbw_a8YY4-9o"

        private const val KEY_SUPABASE_URL = "attenddesk_supabase_url"
        private const val KEY_SUPABASE_KEY = "attenddesk_supabase_key"
        private const val KEY_REMEMBERED_EMAIL = "contai_marine_remembered_email"
        private const val KEY_REMEMBERED_PASSWORD = "contai_marine_remembered_password"
        private const val KEY_ACCESS_TOKEN = "auth_access_token"
        private const val KEY_REFRESH_TOKEN = "auth_refresh_token"
        private const val KEY_USER_ID = "auth_user_id"
        private const val KEY_USER_EMAIL = "auth_user_email"
        private const val KEY_COMMUNITY_LAST_SEEN_PREFIX = "community_last_seen_"
        private const val KEY_CHRISTMAS_THEME = "cmfe_christmas_theme_enabled"
    }
}
