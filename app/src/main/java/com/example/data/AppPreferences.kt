package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AuthSession
import com.example.model.SupabaseConfigState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "attenddesk_prefs")

class AppPreferences(private val context: Context) {

    companion object {
        const val DEFAULT_SUPABASE_URL = "https://ygibslifmbsrjgavpcpe.supabase.co"
        const val DEFAULT_SUPABASE_KEY = "sb_publishable_Fosd1zj8EEbVxwNslBdBbw_a8YY4-9o"
        private const val KEYSTORE_ALIAS = "attenddesk_cred_key_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"

        private val KEY_SUPABASE_URL = stringPreferencesKey("attenddesk_supabase_url")
        private val KEY_SUPABASE_KEY = stringPreferencesKey("attenddesk_supabase_key")
        private val KEY_REMEMBERED_EMAIL = stringPreferencesKey("contai_marine_remembered_email")
        private val KEY_REMEMBERED_PASSWORD = stringPreferencesKey("contai_marine_remembered_password")
        private val KEY_ACCESS_TOKEN = stringPreferencesKey("auth_access_token")
        private val KEY_REFRESH_TOKEN = stringPreferencesKey("auth_refresh_token")
        private val KEY_USER_ID = stringPreferencesKey("auth_user_id")
        private val KEY_USER_EMAIL = stringPreferencesKey("auth_user_email")
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptSecret(plainText: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$ivB64:$dataB64"
    }

    private fun decryptSecret(payload: String): String? {
        return runCatching {
            val parts = payload.split(":", limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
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

    suspend fun getRememberedPassword(): String? {
        val stored = context.dataStore.data.map { it[KEY_REMEMBERED_PASSWORD] }.first() ?: return null
        return decryptSecret(stored)
    }

    suspend fun setRememberedPassword(password: String?) {
        val encrypted = if (!password.isNullOrEmpty()) {
            runCatching { encryptSecret(password) }.getOrNull()
        } else {
            null
        }
        context.dataStore.edit { prefs ->
            if (encrypted != null) {
                prefs[KEY_REMEMBERED_PASSWORD] = encrypted
            } else {
                prefs.remove(KEY_REMEMBERED_PASSWORD)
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
