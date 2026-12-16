package com.alo.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.OkHttpClient
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.concurrent.thread
import java.util.concurrent.atomic.AtomicLong

/**
 * Firebase email/password account and per-user Firestore conversation sync.
 * Passwords are never persisted; API keys and refresh tokens use Android Keystore encryption.
 */
class AloCloudAccount(private val context: Context) {
    companion object {
        const val ADMIN_EMAIL = "mdhapes60@gmail.com"
        private const val AUTH = "https://identitytoolkit.googleapis.com/v1/accounts"
        private const val TOKEN = "https://securetoken.googleapis.com/v1/token"
    }

    data class User(val uid: String, val email: String, val emailVerified: Boolean) {
        val isAdmin: Boolean get() = email.equals(ADMIN_EMAIL, true) && emailVerified
    }

    private val prefs = context.getSharedPreferences("alo", Context.MODE_PRIVATE)
    private val http = OkHttpClient()
    private val syncLock = Any()
    private val syncRevision = AtomicLong(0L)
    private fun apiKey() = AloSecrets.get(context, "firebase_api_key")
    fun isConfigured(): Boolean = apiKey().isNotBlank() && prefs.getString("firebase_project_id", "").orEmpty().matches(Regex("[a-z0-9][a-z0-9-]{4,28}[a-z0-9]"))
    fun configure(key: String, projectId: String) {
        require(key.trim().length >= 20) { "Firebase Web API Key সঠিক নয়" }
        require(projectId.trim().matches(Regex("[a-z0-9][a-z0-9-]{4,28}[a-z0-9]"))) { "Firebase Project ID সঠিক নয়" }
        val previousProject = prefs.getString("firebase_project_id", "").orEmpty()
        if (previousProject.isNotBlank() && previousProject != projectId.trim()) signOut()
        AloSecrets.put(context, "firebase_api_key", key.trim())
        prefs.edit().putString("firebase_project_id", projectId.trim()).apply()
    }

    fun currentUser(): User? {
        val uid = prefs.getString("account_uid", "").orEmpty()
        val email = prefs.getString("account_email", "").orEmpty()
        if (uid.isBlank() || email.isBlank() || AloSecrets.get(context, "firebase_refresh_token").isBlank()) return null
        return User(uid, email, prefs.getBoolean("account_email_verified", false))
    }

    fun isAdmin(): Boolean = currentUser()?.isAdmin == true

    fun signUp(emailInput: String, password: String): User {
        val email = validEmail(emailInput)
        require(password.length >= 6) { "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে" }
        val response = postJson("$AUTH:signUp?key=${apiKey()}", JSONObject()
            .put("email", email).put("password", password).put("returnSecureToken", true))
        saveSession(response)
        sendVerification()
        return currentUser() ?: throw IllegalStateException("নতুন অ্যাকাউন্ট সেভ হয়নি")
    }

    fun signIn(emailInput: String, password: String): User {
        val email = validEmail(emailInput)
        require(password.isNotBlank()) { "পাসওয়ার্ড লিখো" }
        val response = postJson("$AUTH:signInWithPassword?key=${apiKey()}", JSONObject()
            .put("email", email).put("password", password).put("returnSecureToken", true))
        saveSession(response)
        val verified = refreshVerification()
        if (!verified) try { sendVerification() } catch (_: Exception) {}
        return currentUser() ?: throw IllegalStateException("লগইন সেশন তৈরি হয়নি")
    }

    fun sendVerification() {
        val token = validIdToken()
        postJson("$AUTH:sendOobCode?key=${apiKey()}", JSONObject()
            .put("requestType", "VERIFY_EMAIL").put("idToken", token))
    }

    fun sendPasswordReset(emailInput: String) {
        val email = validEmail(emailInput)
        postJson("$AUTH:sendOobCode?key=${apiKey()}", JSONObject()
            .put("requestType", "PASSWORD_RESET").put("email", email))
    }

    fun refreshVerification(): Boolean {
        val token = validIdToken()
        val response = postJson("$AUTH:lookup?key=${apiKey()}", JSONObject().put("idToken", token))
        val users = response.optJSONArray("users") ?: JSONArray()
        val user = users.optJSONObject(0) ?: throw IllegalStateException("Firebase account পাওয়া যায়নি")
        val verified = user.optBoolean("emailVerified", false)
        prefs.edit().putBoolean("account_email_verified", verified).apply()
        return verified
    }

    fun signOut() {
        listOf("firebase_id_token", "firebase_refresh_token").forEach { AloSecrets.put(context, it, "") }
        prefs.edit().remove("account_uid").remove("account_email").remove("account_email_verified")
            .remove("account_token_expiry").apply()
    }

    fun syncConversation(messages: List<Triple<String, String, Long>>) {
        if (currentUser()?.emailVerified != true || !isConfigured()) return
        val snapshot = messages.takeLast(1000).map { (role, text, at) ->
            Triple(role, text.take(3000), at)
        }
        val chunks = snapshot.chunked(40)
        val revision = syncRevision.incrementAndGet()
        thread(name = "alo-cloud-chat-sync") {
            synchronized(syncLock) {
                if (revision != syncRevision.get()) return@synchronized
                try {
                val user = currentUser() ?: return@thread
                val project = prefs.getString("firebase_project_id", "").orEmpty()
                val token = validIdToken()
                val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
                    .apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
                chunks.forEachIndexed { index, chunk ->
                    val array = JSONArray()
                    chunk.forEach { (role, text, at) ->
                        array.put(JSONObject().put("r", role).put("t", text).put("at", at))
                    }
                    val document = firestoreDocument(project, user.uid, "chunk_" + index.toString().padStart(4, '0'))
                    patchJson(document, JSONObject().put("fields", JSONObject()
                        .put("chatJson", JSONObject().put("stringValue", array.toString()))
                        .put("updatedAt", JSONObject().put("timestampValue", now))), token)
                }
                val meta = firestoreDocument(project, user.uid, "meta")
                patchJson(meta, JSONObject().put("fields", JSONObject()
                    .put("chunkCount", JSONObject().put("integerValue", chunks.size.toString()))
                    .put("messageCount", JSONObject().put("integerValue", snapshot.size.toString()))
                    .put("updatedAt", JSONObject().put("timestampValue", now))), token)
                prefs.edit().putLong("account_last_sync", System.currentTimeMillis())
                    .putBoolean("account_sync_pending", false).apply()
                } catch (_: Exception) {
                    prefs.edit().putBoolean("account_sync_pending", true).apply()
                }
            }
        }
    }

    fun downloadConversation(): List<Triple<String, String, Long>> {
        val user = currentUser() ?: return emptyList()
        if (!user.emailVerified || !isConfigured()) return emptyList()
        val project = prefs.getString("firebase_project_id", "").orEmpty()
        val token = validIdToken()
        val meta = try {
            getJson(firestoreDocument(project, user.uid, "meta"), token)
        } catch (e: Exception) {
            if ((e.message ?: "").contains("NOT_FOUND", true) || (e.message ?: "").contains("404")) return emptyList()
            throw e
        }
        val fields = meta.optJSONObject("fields") ?: return emptyList()
        val chunkCount = fields.optJSONObject("chunkCount")?.optString("integerValue")?.toIntOrNull()?.coerceIn(0, 25) ?: 0
        val result = mutableListOf<Triple<String, String, Long>>()
        for (index in 0 until chunkCount) {
            val name = "chunk_" + index.toString().padStart(4, '0')
            val chunk = getJson(firestoreDocument(project, user.uid, name), token)
            val raw = chunk.optJSONObject("fields")?.optJSONObject("chatJson")?.optString("stringValue").orEmpty()
            if (raw.isBlank()) continue
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val role = item.optString("r")
                val text = item.optString("t")
                if (role in setOf("user", "model", "assistant") && text.isNotBlank())
                    result.add(Triple(role, text, item.optLong("at")))
            }
        }
        return result.takeLast(1000)
    }

    private fun saveSession(response: JSONObject) {
        val idToken = response.getString("idToken")
        val refresh = response.getString("refreshToken")
        val uid = response.getString("localId")
        val email = response.optString("email")
        val expires = response.optString("expiresIn", "3600").toLongOrNull() ?: 3600L
        AloSecrets.put(context, "firebase_id_token", idToken)
        AloSecrets.put(context, "firebase_refresh_token", refresh)
        prefs.edit().putString("account_uid", uid).putString("account_email", email)
            .putBoolean("account_email_verified", false)
            .putLong("account_token_expiry", System.currentTimeMillis() + expires * 1000L - 60_000L)
            .apply()
    }

    @Synchronized
    private fun validIdToken(): String {
        val current = AloSecrets.get(context, "firebase_id_token")
        if (current.isNotBlank() && prefs.getLong("account_token_expiry", 0L) > System.currentTimeMillis()) return current
        val refresh = AloSecrets.get(context, "firebase_refresh_token")
        if (refresh.isBlank()) throw IllegalStateException("আবার Gmail দিয়ে লগইন করো")
        val connection = URL("$TOKEN?key=${apiKey()}").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 12000
        connection.readTimeout = 15000
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        connection.doOutput = true
        val body = "grant_type=refresh_token&refresh_token=" + enc(refresh)
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val raw = (if (code in 200..299) connection.inputStream else connection.errorStream)
            .bufferedReader().use { it.readText() }
        connection.disconnect()
        if (code !in 200..299) throw IllegalStateException(firebaseError(raw))
        val result = JSONObject(raw)
        val id = result.getString("id_token")
        val nextRefresh = result.optString("refresh_token", refresh)
        val seconds = result.optString("expires_in", "3600").toLongOrNull() ?: 3600L
        AloSecrets.put(context, "firebase_id_token", id)
        AloSecrets.put(context, "firebase_refresh_token", nextRefresh)
        prefs.edit().putLong("account_token_expiry", System.currentTimeMillis() + seconds * 1000L - 60_000L).apply()
        return id
    }

    private fun firestoreDocument(project: String, uid: String, document: String): String =
        "https://firestore.googleapis.com/v1/projects/$project/databases/(default)/documents/aloUsers/$uid/conversations/$document"

    private fun validEmail(value: String): String {
        val email = value.trim().lowercase(Locale.US)
        require(android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) { "সঠিক Gmail / Email address লিখো" }
        return email
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun postJson(url: String, body: JSONObject): JSONObject = request("POST", url, null, body)
    private fun patchJson(url: String, body: JSONObject, token: String): JSONObject {
        val request = Request.Builder().url(url)
            .header("Authorization", "Bearer $token")
            .patch(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException(firebaseError(raw))
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }
    private fun getJson(url: String, token: String): JSONObject = request("GET", url, token, null)

    private fun request(method: String, url: String, token: String?, body: JSONObject?): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("Accept", "application/json")
        if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val code = connection.responseCode
        val raw = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        if (code !in 200..299) throw IllegalStateException(firebaseError(raw))
        return if (raw.isBlank()) JSONObject() else JSONObject(raw)
    }

    private fun firebaseError(raw: String): String {
        val message = try { JSONObject(raw).getJSONObject("error").optString("message") } catch (_: Exception) { "" }
        return when {
            message.contains("EMAIL_EXISTS") -> "এই Email দিয়ে আগে থেকেই অ্যাকাউন্ট আছে। লগইন করো।"
            message.contains("INVALID_PASSWORD") || message.contains("INVALID_LOGIN_CREDENTIALS") -> "Email অথবা Password সঠিক নয়।"
            message.contains("EMAIL_NOT_FOUND") -> "এই Email দিয়ে অ্যাকাউন্ট পাওয়া যায়নি।"
            message.contains("WEAK_PASSWORD") -> "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"
            message.contains("INVALID_EMAIL") -> "Email address সঠিক নয়।"
            message.contains("API_KEY") -> "Firebase Web API Key সঠিক নয়।"
            message.contains("OPERATION_NOT_ALLOWED") -> "Firebase Console-এ Email/Password sign-in চালু করো।"
            message.isNotBlank() -> message
            else -> "Cloud Account request ব্যর্থ হয়েছে। ইন্টারনেট ও Firebase Setup পরীক্ষা করো।"
        }
    }
}
