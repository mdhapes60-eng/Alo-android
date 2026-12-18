package com.alo.app

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Offline ALO account system for private testing.
 * Owner identity is a fixed app credential; normal accounts are stored locally per device.
 * There is no Firebase, cloud database, email verification, or account sync in this mode.
 */
class AloCloudAccount(private val context: Context) {
    companion object {
        const val ADMIN_EMAIL = "mdhapes60@gmail.com"
        private const val ACCOUNTS_KEY = "alo_local_accounts"
        private const val ITERATIONS = 120_000
        private const val KEY_BITS = 256
        // PBKDF2 verifier for the app-only Owner password supplied by the owner.
        // The plaintext password is deliberately not stored in the source.
        private const val OWNER_SALT_HEX = "a1c8f29d73e6405bb19e0a7c2d4f8613"
        private const val OWNER_HASH_HEX = "41fd2ff1f64aa1408cbd6be3757c09ec0dafe8f67e023719d989738e0c192bb0"
    }

    data class User(val uid: String, val email: String, val emailVerified: Boolean) {
        val isAdmin: Boolean get() = email.equals(ADMIN_EMAIL, true) && emailVerified
    }

    private val prefs = context.getSharedPreferences("alo", Context.MODE_PRIVATE)

    // Local-only mode: no Firebase/API-key setup is required.
    fun isConfigured(): Boolean = true
    fun configure(key: String, projectId: String = "") {
        throw IllegalStateException("ALO এখন Local Account ব্যবহার করছে; Firebase Setup প্রয়োজন নেই।")
    }

    fun currentUser(): User? {
        if (!prefs.getBoolean("account_local_session", false)) return null
        val uid = prefs.getString("account_uid", "").orEmpty()
        val email = prefs.getString("account_email", "").orEmpty()
        if (uid.isBlank() || email.isBlank()) return null
        val normalized = email.lowercase(Locale.US)
        if (normalized == ADMIN_EMAIL) {
            if (!prefs.getBoolean("account_owner_session", false)) return null
            return User(uid, normalized, true)
        }
        val record = loadAccounts().optJSONObject(normalized) ?: return null
        if (record.optString("uid") != uid) return null
        return User(uid, normalized, true)
    }

    fun isAdmin(): Boolean = currentUser()?.isAdmin == true

    @Synchronized
    fun signUp(emailInput: String, password: String): User {
        val email = validEmail(emailInput)
        require(!email.equals(ADMIN_EMAIL, true)) { "এই Gmail Owner account-এর জন্য সংরক্ষিত। Login করো।" }
        require(password.length >= 6) { "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে" }
        val accounts = loadAccounts()
        require(!accounts.has(email)) { "এই Gmail দিয়ে account আছে। Login করো।" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derive(password, salt)
        val uid = UUID.randomUUID().toString()
        accounts.put(email, JSONObject()
            .put("uid", uid)
            .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .put("hash", Base64.encodeToString(hash, Base64.NO_WRAP)))
        saveAccounts(accounts)
        saveSession(uid, email, false)
        return currentUser() ?: throw IllegalStateException("নতুন account সেভ হয়নি")
    }

    @Synchronized
    fun signIn(emailInput: String, password: String): User {
        val email = validEmail(emailInput)
        require(password.isNotBlank()) { "পাসওয়ার্ড লিখো" }
        if (email.equals(ADMIN_EMAIL, true)) {
            val actual = derive(password, hexBytes(OWNER_SALT_HEX))
            val expected = hexBytes(OWNER_HASH_HEX)
            require(MessageDigest.isEqual(actual, expected)) { "Gmail অথবা Password সঠিক নয়।" }
            saveSession("alo-owner", ADMIN_EMAIL, true)
            return currentUser() ?: throw IllegalStateException("Owner login session তৈরি হয়নি")
        }

        val record = loadAccounts().optJSONObject(email)
            ?: throw IllegalStateException("এই Gmail দিয়ে account পাওয়া যায়নি। Create Account করো।")
        val salt = Base64.decode(record.getString("salt"), Base64.NO_WRAP)
        val expected = Base64.decode(record.getString("hash"), Base64.NO_WRAP)
        val actual = derive(password, salt)
        require(MessageDigest.isEqual(actual, expected)) { "Gmail অথবা Password সঠিক নয়।" }
        saveSession(record.getString("uid"), email, false)
        return currentUser() ?: throw IllegalStateException("User login session তৈরি হয়নি")
    }

    fun signOut() {
        prefs.edit()
            .remove("account_uid")
            .remove("account_email")
            .remove("account_email_verified")
            .remove("account_local_session")
            .remove("account_owner_session")
            .remove("account_token_expiry")
            .apply()
        // Clear obsolete Firebase tokens from older private builds.
        AloSecrets.put(context, "firebase_id_token", "")
        AloSecrets.put(context, "firebase_refresh_token", "")
    }

    // Compatibility helpers for older UI call sites. No email verification is used offline.
    fun sendVerification() = Unit
    fun refreshVerification(): Boolean = true
    fun sendPasswordReset(emailInput: String) {
        throw IllegalStateException("Offline account-এ Email Password Reset নেই।")
    }

    private fun saveSession(uid: String, email: String, owner: Boolean) {
        prefs.edit()
            .putString("account_uid", uid)
            .putString("account_email", email)
            .putBoolean("account_email_verified", true)
            .putBoolean("account_local_session", true)
            .putBoolean("account_owner_session", owner)
            .apply()
    }

    private fun loadAccounts(): JSONObject {
        val raw = AloSecrets.get(context, ACCOUNTS_KEY)
        return try { if (raw.isBlank()) JSONObject() else JSONObject(raw) } catch (_: Exception) { JSONObject() }
    }

    private fun saveAccounts(accounts: JSONObject) {
        AloSecrets.put(context, ACCOUNTS_KEY, accounts.toString())
    }

    private fun derive(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun validEmail(value: String): String {
        val email = value.trim().lowercase(Locale.US)
        require(email.endsWith("@gmail.com") && android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            "সঠিক Gmail address লিখো"
        }
        return email
    }

    private fun hexBytes(value: String): ByteArray =
        value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
