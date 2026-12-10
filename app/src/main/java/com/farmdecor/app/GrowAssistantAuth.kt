package com.farmdecor.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Anonymous installation authentication for Grow Assistant.
 *
 * The installation ID is a random UUID, not a hardware identifier. Bearer and refresh
 * tokens are encrypted with an AES-GCM key held by Android Keystore.
 */
internal class GrowAssistantAuth(
    context: Context,
    private val baseUrl: String,
    private val client: OkHttpClient
) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    @Throws(IOException::class)
    fun accessToken(forceRefresh: Boolean = false): String {
        val current = readTokens()
        if (!forceRefresh && current != null && current.accessExpiresAt > System.currentTimeMillis() + REFRESH_EARLY_MILLIS) {
            return current.accessToken
        }

        if (current?.refreshToken != null) {
            val refreshed = requestTokens("auth/refresh", JSONObject().put("refresh_token", current.refreshToken))
            if (refreshed != null) return refreshed.accessToken
            // A 401 means the refresh token expired or was revoked. Re-register this
            // same anonymous installation; never silently change its installation ID.
            clearTokens()
        }
        return registerInstallation().accessToken
    }

    private fun registerInstallation(): StoredTokens {
        val installationId = readInstallationId()
        return requestTokens("auth/install", JSONObject().put("installation_id", installationId))
            ?: throw GrowAssistantApiException("Farm Decor could not register this app installation.")
    }

    /** Returns null only for an invalid/expired refresh token (HTTP 401). */
    private fun requestTokens(path: String, payload: JSONObject): StoredTokens? {
        val url = baseUrl.trim().trimEnd('/') + "/" + path.trimStart('/')
        if (!url.startsWith("https://")) {
            throw GrowAssistantApiException("Grow Assistant requires a secure HTTPS API address.")
        }
        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code == 401 && path == "auth/refresh") return null
            if (!response.isSuccessful) {
                throw GrowAssistantApiException(errorMessage(raw), response.code)
            }
            val tokens = try {
                JSONObject(raw).getJSONObject("tokens")
            } catch (_: Exception) {
                throw GrowAssistantApiException("Farm Decor returned an invalid authentication response.", response.code)
            }
            val access = tokens.optString("access_token")
            val refresh = tokens.optString("refresh_token")
            val expiresIn = tokens.optLong("expires_in", 0L)
            if (access.isBlank() || refresh.isBlank() || expiresIn <= 0L) {
                throw GrowAssistantApiException("Farm Decor returned incomplete authentication details.", response.code)
            }
            val stored = StoredTokens(
                accessToken = access,
                refreshToken = refresh,
                accessExpiresAt = System.currentTimeMillis() + expiresIn * 1000L
            )
            writeTokens(stored)
            return stored
        }
    }

    private fun errorMessage(raw: String): String {
        return try {
            val root = JSONObject(raw)
            val error = root.opt("error")
            when (error) {
                is JSONObject -> error.optString("message").takeIf { it.isNotBlank() }
                is String -> error.takeIf { it.isNotBlank() }
                else -> null
            } ?: root.optString("message").takeIf { it.isNotBlank() }
                ?: "Farm Decor could not authenticate this request. Please try again."
        } catch (_: Exception) {
            "Farm Decor could not authenticate this request. Please try again."
        }
    }

    private fun readInstallationId(): String {
        val encrypted = preferences.getString(ENCRYPTED_INSTALLATION_ID_KEY, null)
        if (!encrypted.isNullOrBlank()) {
            runCatching { decryptString(encrypted) }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
            // A Keystore key is device-bound. If app data was restored without that key,
            // discard the old installation identity and create a fresh anonymous one.
            preferences.edit().remove(ENCRYPTED_INSTALLATION_ID_KEY).commit()
            clearTokens()
        }
        val id = UUID.randomUUID().toString()
        val encryptedId = encryptString(id)
        check(preferences.edit().putString(ENCRYPTED_INSTALLATION_ID_KEY, encryptedId).commit()) {
            "Farm Decor could not securely save this app installation."
        }
        return id
    }

    private fun encryptString(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val packed = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun decryptString(encoded: String): String {
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > GCM_IV_BYTES)
        val iv = packed.copyOfRange(0, GCM_IV_BYTES)
        val encrypted = packed.copyOfRange(GCM_IV_BYTES, packed.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun readTokens(): StoredTokens? {
        val encoded = preferences.getString(ENCRYPTED_TOKENS_KEY, null) ?: return null
        return try {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            require(packed.size > GCM_IV_BYTES)
            val iv = packed.copyOfRange(0, GCM_IV_BYTES)
            val encrypted = packed.copyOfRange(GCM_IV_BYTES, packed.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val json = JSONObject(String(cipher.doFinal(encrypted), Charsets.UTF_8))
            StoredTokens(
                accessToken = json.getString("access_token"),
                refreshToken = json.getString("refresh_token"),
                accessExpiresAt = json.getLong("access_expires_at")
            )
        } catch (_: Exception) {
            // Covers corrupted preferences and restore-to-another-device cases where
            // the Keystore key was not restored. The installation ID remains usable.
            clearTokens()
            null
        }
    }

    private fun writeTokens(tokens: StoredTokens) {
        val json = JSONObject()
            .put("access_token", tokens.accessToken)
            .put("refresh_token", tokens.refreshToken)
            .put("access_expires_at", tokens.accessExpiresAt)
            .toString()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val packed = cipher.iv + encrypted
        check(
            preferences.edit()
                .putString(ENCRYPTED_TOKENS_KEY, Base64.encodeToString(packed, Base64.NO_WRAP))
                .commit()
        ) { "Farm Decor could not securely save authentication details." }
    }

    private fun clearTokens() {
        preferences.edit().remove(ENCRYPTED_TOKENS_KEY).commit()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private data class StoredTokens(
        val accessToken: String,
        val refreshToken: String,
        val accessExpiresAt: Long
    )

    private companion object {
        const val PREFERENCES = "grow_assistant_auth"
        const val ENCRYPTED_INSTALLATION_ID_KEY = "encrypted_installation_id"
        const val ENCRYPTED_TOKENS_KEY = "encrypted_tokens"
        const val KEY_ALIAS = "farm_decor_grow_auth_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
        const val REFRESH_EARLY_MILLIS = 5 * 60 * 1000L
    }
}
