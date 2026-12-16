package com.alo.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Crash-resistant, Android-Keystore-encrypted local conversation backup. */
class AloConversationVault(context: Context, profileId: String = "guest") {
    private val safeProfile = profileId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
    private val file = AtomicFile(File(context.filesDir, "alo_conversation_backup_${safeProfile}.json"))
    private val keyAlias = "alo_conversation_vault_${safeProfile}_aes_v1"

    private fun encryptionKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun parseMessages(raw: String): List<Triple<String, String, Long>> {
        val array = JSONArray(raw)
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val role = item.optString("r")
            val text = item.optString("t")
            if (role !in setOf("user", "model", "assistant") || text.isBlank()) null
            else Triple(role, text, item.optLong("at", 0L))
        }
    }

    @Synchronized
    fun save(messages: List<Triple<String, String, Long>>): Boolean {
        var stream: java.io.FileOutputStream? = null
        return try {
            val array = JSONArray()
            messages.takeLast(1000).forEach { (role, text, at) ->
                array.put(JSONObject().put("r", role).put("t", text).put("at", at))
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey())
            val encrypted = cipher.iv + cipher.doFinal(array.toString().toByteArray(Charsets.UTF_8))
            val output = file.startWrite()
            stream = output
            output.write(encrypted)
            output.fd.sync()
            file.finishWrite(output)
            true
        } catch (_: Exception) {
            if (stream != null) file.failWrite(stream)
            false
        }
    }

    @Synchronized
    fun load(): List<Triple<String, String, Long>> {
        if (!file.baseFile.exists()) return emptyList()
        return try {
            val bytes = FileInputStream(file.baseFile).use { it.readBytes() }
            // One-time migration from older plaintext JSON backups; immediately re-save encrypted.
            if (bytes.firstOrNull() == '['.code.toByte()) {
                val legacy = parseMessages(String(bytes, Charsets.UTF_8))
                save(legacy)
                return legacy
            }
            if (bytes.size <= 12) return emptyList()
            val iv = bytes.copyOfRange(0, 12)
            val payload = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey(), GCMParameterSpec(128, iv))
            parseMessages(String(cipher.doFinal(payload), Charsets.UTF_8))
        } catch (_: Exception) { emptyList() }
    }
}
