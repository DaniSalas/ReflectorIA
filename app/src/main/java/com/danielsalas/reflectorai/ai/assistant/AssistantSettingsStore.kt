package com.danielsalas.reflectorai.ai.assistant

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.danielsalas.reflectorai.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.URI
import java.net.URISyntaxException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class AssistantSettings(
    val endpoint: String,
    val model: String,
    val cloudFallbackEnabled: Boolean,
    val hasApiKey: Boolean
)

@Singleton
class AssistantSettingsStore @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun getSettings(): AssistantSettings = AssistantSettings(
        endpoint = preferences.getString(KEY_ENDPOINT, DEFAULT_ENDPOINT).orEmpty(),
        model = preferences.getString(KEY_MODEL, DEFAULT_MODEL).orEmpty(),
        cloudFallbackEnabled = preferences.getBoolean(KEY_CLOUD_ENABLED, false),
        hasApiKey = preferences.contains(KEY_ENCRYPTED_API_KEY)
    )

    fun save(
        endpoint: String,
        model: String,
        apiKey: String,
        cloudFallbackEnabled: Boolean
    ) {
        val normalizedEndpoint = endpoint.trim().trimEnd('/')
        if (cloudFallbackEnabled) {
            require(isSecureEndpoint(normalizedEndpoint)) {
                context.getString(R.string.assistant_invalid_endpoint)
            }
            require(model.isNotBlank()) { context.getString(R.string.assistant_missing_model) }
            require(apiKey.isNotBlank() || preferences.contains(KEY_ENCRYPTED_API_KEY)) {
                context.getString(R.string.assistant_missing_api_key)
            }
        }

        val encryptedApiKey = apiKey.trim().takeIf(String::isNotBlank)?.let(::encryptApiKey)
        val editor = preferences.edit()
            .putString(KEY_ENDPOINT, normalizedEndpoint)
            .putString(KEY_MODEL, model.trim())
            .putBoolean(KEY_CLOUD_ENABLED, cloudFallbackEnabled)
        if (encryptedApiKey != null) {
            editor.putString(KEY_ENCRYPTED_API_KEY, encryptedApiKey)
        }
        if (!editor.commit()) {
            throw IllegalStateException(context.getString(R.string.assistant_settings_failed))
        }

    }

    fun clearApiKey() {
        preferences.edit()
            .remove(KEY_ENCRYPTED_API_KEY)
            .putBoolean(KEY_CLOUD_ENABLED, false)
            .apply()
    }

    fun apiKey(): String? {
        val encoded = preferences.getString(KEY_ENCRYPTED_API_KEY, null) ?: return null
        val encrypted = Base64.decode(encoded, Base64.NO_WRAP)
        require(encrypted.size > GCM_IV_LENGTH_BYTES) {
            context.getString(R.string.assistant_saved_key_corrupt)
        }
        val iv = encrypted.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val ciphertext = encrypted.copyOfRange(GCM_IV_LENGTH_BYTES, encrypted.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun encryptApiKey(apiKey: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val encrypted = cipher.iv + cipher.doFinal(apiKey.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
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

    private fun isSecureEndpoint(endpoint: String): Boolean {
        return try {
            val uri = URI(endpoint)
            uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null &&
                uri.rawQuery == null &&
                uri.fragment == null
        } catch (_: URISyntaxException) {
            false
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "assistant_settings"
        const val KEY_ENDPOINT = "endpoint"
        const val KEY_MODEL = "model"
        const val KEY_CLOUD_ENABLED = "cloud_fallback_enabled"
        const val KEY_ENCRYPTED_API_KEY = "encrypted_api_key"
        const val KEY_ALIAS = "reflector_ai_api_key"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
        const val DEFAULT_ENDPOINT = "https://api.openai.com/v1"
        const val DEFAULT_MODEL = "gpt-4o-mini"
    }
}
