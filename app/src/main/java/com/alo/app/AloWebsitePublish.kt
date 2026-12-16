package com.alo.app

import android.content.Context
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.io.File
import kotlin.concurrent.thread

/** Publishes a generated static website to the free GitHub Pages sub-path of the public ALO repository. */
object AloWebsitePublish {
    private const val API = "https://api.github.com/repos/mdhapes60-eng/Alo-android"
    private const val OWNER = "mdhapes60-eng"
    private const val REPO = "Alo-android"
    private const val BRANCH = "gh-pages"
    private const val SOURCE_BRANCH = "alo-v8-local-memory-live-studio"
    private val http = OkHttpClient()

    fun start(context: Context, project: AloProjectEngine.Project,
              onProgress: (String) -> Unit = {}, callback: (String) -> Unit) {
        thread(name = "alo-pages-publish") {
            try {
                if (project.kind != "website") throw IllegalArgumentException("শুধু Website project Publish করা যাবে")
                if (project.files.none { it.relativeTo(project.root).invariantSeparatorsPath.equals("index.html", true) }) {
                    throw IllegalStateException("Website-এ root index.html নেই। আগে Website Creator-কে index.html তৈরি করতে বলো।")
                }
                val token = AloSecrets.get(context, "github_token")
                if (token.isBlank()) throw IllegalStateException("GitHub Token Settings-এ যোগ করা নেই")
                onProgress("Website source ও ফাইলগুলো যাচাই হচ্ছে…")
                val ref = try {
                    request("GET", "$API/git/ref/heads/$BRANCH", token)
                } catch (e: Exception) {
                    val source = request("GET", "$API/git/ref/heads/" + enc(SOURCE_BRANCH), token)
                    val sha = source.getJSONObject("object").getString("sha")
                    request("POST", "$API/git/refs", token, JSONObject()
                        .put("ref", "refs/heads/$BRANCH").put("sha", sha))
                    request("GET", "$API/git/ref/heads/$BRANCH", token)
                }
                val parent = ref.getJSONObject("object").getString("sha")
                val parentTree = request("GET", "$API/git/commits/$parent", token)
                    .getJSONObject("tree").getString("sha")
                val entries = JSONArray()
                var count = 0
                project.files.forEach { file ->
                    val relative = file.relativeTo(project.root).invariantSeparatorsPath
                    if (relative == "alo-project.json") return@forEach
                    if (relative.startsWith("/") || relative.split("/").any { it == ".." }) {
                        throw SecurityException("Website file path নিরাপদ নয়: $relative")
                    }
                    val blob = request("POST", "$API/git/blobs", token, JSONObject()
                        .put("content", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
                        .put("encoding", "base64"))
                    entries.put(JSONObject().put("path", "sites/${project.id}/$relative")
                        .put("mode", "100644").put("type", "blob").put("sha", blob.getString("sha")))
                    count++
                    onProgress("Website file upload প্রস্তুত: ${count}টি")
                }
                if (count == 0) throw IllegalStateException("Publish করার মতো Website file নেই")
                val tree = request("POST", "$API/git/trees", token,
                    JSONObject().put("base_tree", parentTree).put("tree", entries)).getString("sha")
                val commit = request("POST", "$API/git/commits", token, JSONObject()
                    .put("message", "ALO_WEBSITE_PUBLISH:${project.id}")
                    .put("tree", tree).put("parents", JSONArray().put(parent))).getString("sha")
                request("PATCH", "$API/git/refs/heads/$BRANCH", token,
                    JSONObject().put("sha", commit).put("force", false))
                onProgress("Website source GitHub Pages branch-এ Publish হয়েছে; Free Hosting চালু/যাচাই হচ্ছে…")
                var pages = try { request("GET", "$API/pages", token) } catch (_: Exception) {
                    request("POST", "$API/pages", token, JSONObject()
                        .put("source", JSONObject().put("branch", BRANCH).put("path", "/"))
                        .put("build_type", "legacy"))
                }
                var baseUrl = pages.optString("html_url")
                if (baseUrl.isBlank()) baseUrl = "https://$OWNER.github.io/$REPO/"
                var built = false
                for (attempt in 1..18) {
                    try {
                        val status = request("GET", "$API/pages/builds/latest", token)
                        val state = status.optString("status")
                        val builtCommit = status.optString("commit")
                        if (state == "built" && (builtCommit.isBlank() || builtCommit == commit)) { built = true; break }
                        if (state == "errored" && (builtCommit.isBlank() || builtCommit == commit))
                            throw IllegalStateException("GitHub Pages build failed: " + status.optString("error", "unknown"))
                    } catch (e: Exception) {
                        if ((e.message ?: "").contains("build failed", true)) throw e
                    }
                    Thread.sleep(5000)
                    if (attempt % 3 == 0) onProgress("GitHub Pages deploy status পরীক্ষা হচ্ছে…")
                }
                val site = baseUrl.trimEnd('/') + "/sites/${project.id}/"
                var publiclyVerified = false
                if (built) {
                    try {
                        val check = URL(site).openConnection() as HttpURLConnection
                        check.requestMethod = "GET"
                        check.connectTimeout = 12000
                        check.readTimeout = 12000
                        check.instanceFollowRedirects = true
                        check.setRequestProperty("Cache-Control", "no-cache")
                        val code = check.responseCode
                        val html = if (code in 200..299) check.inputStream.bufferedReader().use { it.readText().take(12000) } else ""
                        publiclyVerified = code in 200..299 && Regex("<html\\b|<!doctype\\s+html", RegexOption.IGNORE_CASE).containsMatchIn(html)
                        check.disconnect()
                    } catch (_: Exception) { publiclyVerified = false }
                }
                callback("WEBSITE_URL=$site\nPAGES_STATUS=${if (built && publiclyVerified) "built" else "deploying"}")
            } catch (e: Exception) {
                callback("WEBSITE_PUBLISH_FAILED=" + (e.message ?: "অজানা Publish error").take(900))
            }
        }
    }

    private fun request(method: String, url: String, token: String, body: JSONObject? = null): JSONObject {
        if (method == "PATCH") {
            val request = Request.Builder().url(url)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .patch((body ?: JSONObject()).toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw IllegalStateException("GitHub API HTTP ${response.code}: " + raw.take(240))
                return if (raw.isBlank()) JSONObject() else JSONObject(raw)
            }
        }
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 25000
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        if (body != null) {
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val code = connection.responseCode
        val raw = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        if (code !in 200..299) throw IllegalStateException("GitHub API HTTP $code: " + raw.take(240))
        return if (raw.isBlank()) JSONObject() else JSONObject(raw)
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
