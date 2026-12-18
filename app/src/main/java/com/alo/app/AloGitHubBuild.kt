package com.alo.app

import android.content.Context
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.concurrent.thread

/** Dispatches and monitors the ALO Android APK GitHub Actions workflow. */
object AloGitHubBuild {
    private const val API = "https://api.github.com/repos/mdhapes60-eng/Alo-android"
    private const val WORKFLOW = "main.yml"

    fun start(context: Context, branch: String, onProgress: (String) -> Unit = {}, callback: (String) -> Unit) {
        thread(name = "alo-github-build") {
            try {
                val token = AloSecrets.get(context, "github_token")
                if (token.isBlank()) {
                    callback("GitHub Token দেওয়া নেই। Settings থেকে Token যোগ করো।")
                    return@thread
                }
                val startedAt = System.currentTimeMillis()
                val dispatch = URL("$API/actions/workflows/$WORKFLOW/dispatches").openConnection() as HttpURLConnection
                dispatch.requestMethod = "POST"
                dispatch.connectTimeout = 12000
                dispatch.readTimeout = 12000
                dispatch.setRequestProperty("Authorization", "Bearer $token")
                dispatch.setRequestProperty("Accept", "application/vnd.github+json")
                dispatch.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                dispatch.setRequestProperty("Content-Type", "application/json")
                dispatch.doOutput = true
                dispatch.outputStream.use {
                    it.write(JSONObject().put("ref", branch).toString().toByteArray(Charsets.UTF_8))
                }
                val dispatchCode = dispatch.responseCode
                dispatch.disconnect()
                if (dispatchCode != 204) {
                    callback("GitHub Build চালু করা যায়নি (HTTP $dispatchCode)। Token-এর Actions: Read and write permission ও Repository access পরীক্ষা করো।")
                    return@thread
                }

                onProgress("GitHub workflow গ্রহণ করেছে; build runner-এর অপেক্ষা।")
                var runUrl = ""
                var runId = 0L
                var completed = false
                var success = false
                for (attempt in 1..120) {
                    Thread.sleep(5000)
                    val runs = request("$API/actions/runs?branch=$branch&per_page=10", token)
                    val list = runs.optJSONArray("workflow_runs") ?: continue
                    var selected: JSONObject? = null
                    for (i in 0 until list.length()) {
                        val item = list.optJSONObject(i) ?: continue
                        if (item.optString("event") == "workflow_dispatch" &&
                            item.optString("path").endsWith(WORKFLOW) &&
                            runStartedAfter(item.optString("created_at"), startedAt)) {
                            selected = item
                            break
                        }
                    }
                    if (selected == null) {
                        if (attempt % 4 == 0) onProgress("Build run খুঁজছি; GitHub workflow queue পরীক্ষা চলছে।")
                        continue
                    }
                    runUrl = selected.optString("html_url", runUrl)
                    runId = selected.optLong("id", runId)
                    val runStatus = selected.optString("status")
                    if (runStatus == "queued" || runStatus == "in_progress") {
                        if (attempt % 4 == 0) onProgress(if (runStatus == "queued") "Build runner queue-তে আছে।" else "Gradle দিয়ে Android APK compile হচ্ছে।")
                    }
                    if (runStatus == "completed") {
                        completed = true
                        success = selected.optString("conclusion") == "success"
                        break
                    }
                }
                val result = when {
                    completed && success -> {
                        try {
                            onProgress("Build সফল। এখন APK artifact ডাউনলোড ও যাচাই করছি।")
                            val apk = downloadApk(context, runId, token)
                            "✅ APK Build সফল। APK ফোনে সেভ হয়েছে।\nAPK_PATH=" + apk.absolutePath
                        } catch (e: Exception) {
                            "⚠️ APK Build সফল হয়েছে, কিন্তু অ্যাপের ভেতরে APK নামানো যায়নি: " + (e.message ?: "download error").take(180) + "\nBuild: $runUrl"
                        }
                    }
                    completed -> "❌ GitHub Actions Build ব্যর্থ হয়েছে। Error দেখতে: $runUrl"
                    runUrl.isNotBlank() -> "Build এখনো চলছে। অগ্রগতি দেখতে: $runUrl"
                    else -> "Build dispatch হয়েছে, কিন্তু Run-এর অবস্থা পাওয়া যায়নি। GitHub Actions দেখো: https://github.com/mdhapes60-eng/Alo-android/actions"
                }
                callback(result)
            } catch (e: Exception) {
                callback("GitHub Build-এ সমস্যা: " + (e.message ?: "নেটওয়ার্ক বা Token ত্রুটি").take(220))
            }
        }
    }

    private fun downloadApk(context: Context, runId: Long, token: String): File {
        if (runId <= 0L) throw Exception("Workflow run ID পাওয়া যায়নি")
        val listing = request("$API/actions/runs/$runId/artifacts", token)
        val artifacts = listing.optJSONArray("artifacts") ?: throw Exception("Build artifact পাওয়া যায়নি")
        val available = (0 until artifacts.length()).mapNotNull { artifacts.optJSONObject(it) }
            .filter { !it.optBoolean("expired") }
        val selectedName = AloBuildArtifactSelector.preferredArtifactName(
            available.map { it.optString("name") }.toSet()
        )
        val selected = available.firstOrNull { it.optString("name") == selectedName }
        val downloadUrl = selected?.optString("archive_download_url").orEmpty()
        if (downloadUrl.isBlank()) throw Exception("ALO APK artifact নেই বা মেয়াদ শেষ")
        val api = URL(downloadUrl).openConnection() as HttpURLConnection
        api.requestMethod = "GET"
        api.connectTimeout = 20000
        api.readTimeout = 60000
        api.instanceFollowRedirects = false
        api.setRequestProperty("Authorization", "Bearer $token")
        api.setRequestProperty("Accept", "application/vnd.github+json")
        val code = api.responseCode
        val location = api.getHeaderField("Location")
        val source = when {
            code in 200..299 -> api.inputStream
            code in 300..399 && !location.isNullOrBlank() -> {
                api.disconnect()
                val signed = URL(location).openConnection() as HttpURLConnection
                signed.connectTimeout = 20000
                signed.readTimeout = 60000
                if (signed.responseCode !in 200..299) throw Exception("Artifact download HTTP " + signed.responseCode)
                signed.inputStream
            }
            else -> {
                val message = try { api.errorStream?.bufferedReader()?.use { it.readText() } } catch (_: Exception) { null }
                api.disconnect()
                throw Exception("Artifact API HTTP $code " + (message ?: ""))
            }
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        if (!dir.exists()) dir.mkdirs()
        val output = File(dir, "ALO-latest.apk")
        var found = false
        ZipInputStream(source).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name.endsWith(".apk", true)) {
                    FileOutputStream(output).use { out -> zip.copyTo(out) }
                    found = true
                    break
                }
                zip.closeEntry()
            }
        }
        if (!found || !output.exists() || output.length() < 100_000L) {
            output.delete()
            throw Exception("ZIP-এর মধ্যে বৈধ APK পাওয়া যায়নি")
        }
        return output
    }

    private fun request(url: String, token: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "GET"
        c.connectTimeout = 12000
        c.readTimeout = 12000
        c.setRequestProperty("Authorization", "Bearer $token")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
        c.disconnect()
        if (code !in 200..299) throw Exception("GitHub API HTTP $code: " + body.take(160))
        return JSONObject(body)
    }

    private fun runStartedAfter(value: String, startedAt: Long): Boolean {
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val parsed = format.parse(value)?.time ?: return false
            parsed >= startedAt - 15000L
        } catch (_: Exception) {
            true
        }
    }
}
