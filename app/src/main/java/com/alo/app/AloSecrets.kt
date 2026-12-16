package com.alo.app

import android.content.Context
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Small Android-Keystore-backed secret store for API tokens. */
object AloSecrets {
    private const val STORE = "alo_secure_secrets"
    private const val KEY_ALIAS = "alo_secure_secrets_aes_v1"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        val spec = android.security.keystore.KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun put(context: Context, name: String, value: String) {
        val prefs = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        context.getSharedPreferences("alo", Context.MODE_PRIVATE).edit().remove(name).apply()
        if (value.isBlank()) {
            prefs.edit().remove(name).apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(name, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    fun get(context: Context, name: String): String {
        val prefs = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        val encoded = prefs.getString(name, null)
        if (encoded != null) {
            return try {
                val bytes = Base64.decode(encoded, Base64.NO_WRAP)
                if (bytes.size <= 12) return ""
                val iv = bytes.copyOfRange(0, 12)
                val payload = bytes.copyOfRange(12, bytes.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
                String(cipher.doFinal(payload), Charsets.UTF_8)
            } catch (_: Exception) { "" }
        }
        // One-time migration from older plaintext API-key preferences.
        val legacy = context.getSharedPreferences("alo", Context.MODE_PRIVATE).getString(name, null).orEmpty()
        if (legacy.isBlank()) return ""
        return try {
            put(context, name, legacy)
            legacy
        } catch (_: Exception) { "" }
    }
}
