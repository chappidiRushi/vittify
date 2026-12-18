package com.reddy.vittify.webcompanion.service

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists user-configured Web Companion port and pairing password locally on Android,
 * encrypting the pairing password with an Android Keystore AES-256-GCM key.
 */
@Singleton
class WebCompanionConfigStore @Inject constructor(
    @param:ApplicationContext context: Context,
) {
    companion object {
        private const val PREFS_NAME = "vittify_web_companion_config"
        private const val KEY_PORT = "last_port"
        private const val KEY_PASSWORD_ENC = "last_password_enc"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "vittify_web_companion_cfg_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getPort(defaultPort: Int = WebCompanionController.DEFAULT_PORT): Int {
        val saved = prefs.getInt(KEY_PORT, defaultPort)
        return if (saved in 1024..65535) saved else defaultPort
    }

    fun savePort(port: Int) {
        if (port !in 1024..65535) return
        prefs.edit().putInt(KEY_PORT, port).apply()
    }

    fun getPassword(): String? {
        val encoded = prefs.getString(KEY_PASSWORD_ENC, null) ?: return null
        return runCatching { decrypt(encoded) }.getOrNull()
    }

    fun savePassword(password: String?) {
        val trimmed = password?.trim()
        if (trimmed.isNullOrEmpty()) {
            prefs.edit().remove(KEY_PASSWORD_ENC).apply()
            return
        }
        val encrypted = runCatching { encrypt(trimmed) }.getOrNull() ?: return
        prefs.edit().putString(KEY_PASSWORD_ENC, encrypted).apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return Base64.getEncoder().encodeToString(combined)
    }

    private fun decrypt(encoded: String): String? {
        val combined = Base64.getDecoder().decode(encoded)
        if (combined.size <= GCM_IV_BYTES) return null
        val iv = combined.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = combined.copyOfRange(GCM_IV_BYTES, combined.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }
}
