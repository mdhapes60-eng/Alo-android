package com.alo.app

import android.content.Context
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import android.os.Environment
import android.util.Base64
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream
import kotlin.concurrent.thread

/** Uploads a generated Android project to an isolated branch and builds its APK with Actions. */
object AloProjectBuild {
    private const val API = "https://api.github.com/repos/mdhapes60-eng/Alo-android"
    private const val BASE_BRANCH = "alo-v8-local-memory-live-studio"
    private const val WORKFLOW = "main.yml"

    fun start(context: Context, project: AloProjectEngine.Project,
              onProgress: (String) -> Unit = {}, callback: (String) -> Unit) {
        thread(name = "alo-project-build") {
            try {
                if (project.kind != "android" && project.kind != "game") {
                    callback("এই প্রজেক্টটি Web project; Studio Preview ও ZIP export ব্যবহার করো।")
                    return@thread
                }
                val token = AloSecrets.get(context, "github_token")
                if (token.isBlank()) throw IllegalStateException("GitHub Token সেটিংসে যোগ করা নেই")
                val branch = "alo-project-" + project.id + "-" + System.currentTimeMillis().toString().takeLast(8)
                val base = request("GET", "$API/git/ref/heads/" + encode(BASE_BRANCH), token)
                    .getJSONObject("object").getString("sha")
                val baseTree = request("GET", "$API/git/commits/$base", token)
                    .getJSONObject("tree").getString("sha")
                onProgress("নতুন isolated GitHub branch-এর source commit প্রস্তুত হচ্ছে।")
                val entries = JSONArray()
                var count = 0
                for (file in project.files) {
                    val rel = file.relativeTo(project.root).invariantSeparatorsPath
                    if (rel == "alo-project.json") continue
                    val content = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                    val blob = request("POST", "$API/git/blobs", token,
                        JSONObject().put("content", content).put("encoding", "base64"))
                    entries.put(JSONObject().put("path", "projects/" + project.id + "/" + rel)
                        .put("mode", "100644").put("type", "blob").put("sha", blob.getString("sha")))
                    count++
                    onProgress("Source ফাইল প্রস্তুত: " + count + "টি।")
                }
                val tree = request("POST", "$API/git/trees", token,
                    JSONObject().put("base_tree", baseTree).put("tree", entries)).getString("sha")
                val marker = "ALO_PROJECT_BUILD:" + project.id
                val parents = JSONArray().put(base)
                val commit = request("POST", "$API/git/commits", token,
                    JSONObject().put("message", marker).put("tree", tree).put("parents", parents)).getString("sha")
                val startedAt = System.currentTimeMillis()
                request("POST", "$API/git/refs", token,
                    JSONObject().put("ref", "refs/heads/$branch").put("sha", commit))
                onProgress("Source একবারে commit হয়েছে; push event দিয়ে Android Gradle Build শুরু হচ্ছে।")
                var runId = 0L
                var runUrl = ""
                var complete = false
                var success = false
                for (attempt in 1..120) {
                    Thread.sleep(5000)
                    val runs = request("GET", "$API/actions/runs?branch=$branch&per_page=10", token)
                    val list = runs.optJSONArray("workflow_runs") ?: continue
                    var selected: JSONObject? = null
                    for (i in 0 until list.length()) {
                        val item = list.optJSONObject(i) ?: continue
                        if (item.optString("event") == "push" &&
                            item.optString("path").endsWith(WORKFLOW) &&
                            item.optString("head_sha") == commit &&
                            item.optJSONObject("head_commit")?.optString("message") == marker &&
                            startedAfter(item.optString("created_at"), startedAt)) {
                            selected = item
                            break
                        }
                    }
                    if (selected == null) continue
                    runId = selected.optLong("id")
                    runUrl = selected.optString("html_url")
                    when (selected.optString("status")) {
                        "queued" -> if (attempt % 4 == 0) onProgress("Build runner queue-তে আছে।")
                        "in_progress" -> if (attempt % 3 == 0) onProgress("Gradle generated Android project compile করছে।")
                        "completed" -> {
                            complete = true
                            success = selected.optString("conclusion") == "success"
                            break
                        }
                    }
                }
                if (!complete) {
                    callback("Build এখনো চলছে বা সময়সীমায় শেষ হয়নি.\nBuild: $runUrl")
                    return@thread
                }
                if (!success) {
                    val logs = fetchFailureLogs(runId, token)
                    callback("BUILD_FAILED_LOGS=" + logs.takeLast(12000) + "\nBuild: " + runUrl)
                    return@thread
                }
                onProgress("Build সফল; APK artifact ডাউনলোড ও যাচাই হচ্ছে।")
                val listing = request("GET", "$API/actions/runs/$runId/artifacts", token)
                val artifacts = listing.optJSONArray("artifacts") ?: throw IllegalStateException("APK artifact পাওয়া যায়নি")
                var archive = ""
                val expected = "Alo-Project-${project.id}"
                for (i in 0 until artifacts.length()) {
                    val item = artifacts.optJSONObject(i) ?: continue
                    if (item.optString("name") == expected && !item.optBoolean("expired")) {
                        archive = item.optString("archive_download_url")
                        break
                    }
                }
                if (archive.isBlank()) throw IllegalStateException("Generated APK artifact নেই")
                val apk = downloadApk(context, archive, token, project.id)
                callback("PROJECT_APK_PATH=" + apk.absolutePath + "\nBuild: $runUrl")
            } catch (e: Exception) {
                callback("Project APK Build-এ সমস্যা: " + (e.message ?: "অজানা ত্রুটি").take(260))
            }
        }
    }


    private fun fetchFailureLogs(runId: Long, token: String): String {
        return try {
            val jobs = request("GET", "$API/actions/runs/$runId/jobs", token).optJSONArray("jobs") ?: return "Failed job details পাওয়া যায়নি"
            val out = StringBuilder()
            for (i in 0 until jobs.length()) {
                val job = jobs.optJSONObject(i) ?: continue
                if (job.optString("conclusion") != "failure") continue
                val id = job.optLong("id")
                val endpoint = URL("$API/actions/jobs/$id/logs").openConnection() as HttpURLConnection
                endpoint.connectTimeout = 15000
                endpoint.readTimeout = 20000
                endpoint.instanceFollowRedirects = false
                endpoint.setRequestProperty("Authorization", "Bearer $token")
                endpoint.setRequestProperty("Accept", "application/vnd.github+json")
                val code = endpoint.responseCode
                val location = endpoint.getHeaderField("Location")
                endpoint.disconnect()
                if (code !in 300..399 || location.isNullOrBlank()) {
                    out.append("Job ").append(job.optString("name")).append(": logs HTTP ").append(code)
                    continue
                }
                val signed = URL(location).openConnection() as HttpURLConnection
                signed.connectTimeout = 20000
                signed.readTimeout = 60000
                if (signed.responseCode !in 200..299) {
                    out.append("Job logs download HTTP ").append(signed.responseCode)
                    signed.disconnect()
                    continue
                }
                ZipInputStream(signed.inputStream).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (!entry.isDirectory && entry.name.endsWith(".txt", true)) {
                            val logText = String(zip.readBytes(), Charsets.UTF_8)
                            out.append("\n--- ").append(entry.name).append(" ---\n").append(logText.takeLast(9000)).append("\n")
                        }
                        zip.closeEntry()
                    }
                }
                signed.disconnect()
            }
            out.toString().ifBlank { "Gradle logs খালি এসেছে" }
        } catch (e: Exception) { "Build log সংগ্রহ ব্যর্থ: " + (e.message ?: "unknown") }
    }

    private fun downloadApk(context: Context, archive: String, token: String, projectId: String): File {
        val api = URL(archive).openConnection() as HttpURLConnection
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
                if (signed.responseCode !in 200..299) throw IllegalStateException("Artifact download HTTP ${signed.responseCode}")
                signed.inputStream
            }
            else -> throw IllegalStateException("Artifact API HTTP $code")
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        if (!dir.exists()) dir.mkdirs()
        val output = File(dir, "PROJECT-latest.apk")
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
            throw IllegalStateException("ZIP-এর মধ্যে বৈধ project APK পাওয়া যায়নি")
        }
        // Keep the private copy for FileProvider installation and also expose a normal
        // Downloads/ALO copy on Android 10+ so users can find/share the generated APK.
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "ALO-Project-$projectId.apk")
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ALO")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Downloads MediaStore insert failed")
                try {
                    context.contentResolver.openOutputStream(uri)?.use { sink ->
                        output.inputStream().use { input -> input.copyTo(sink) }
                    } ?: throw IllegalStateException("Downloads output stream unavailable")
                    context.contentResolver.update(uri, ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }, null, null)
                    File(output.parentFile, "PUBLIC_DOWNLOAD-$projectId.ok").writeText("saved")
                } catch (e: Exception) {
                    context.contentResolver.delete(uri, null, null)
                    throw e
                }
            } catch (_: Exception) {
                // Private APK remains valid and can still be installed from the app.
            }
        }
        return output
    }

    private fun request(method: String, url: String, token: String, body: JSONObject? = null): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("Authorization", "Bearer $token")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        if (body != null) {
            c.setRequestProperty("Content-Type", "application/json")
            c.doOutput = true
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val code = c.responseCode
        val raw = if (code in 200..299) c.inputStream.bufferedReader().use { it.readText() }
            else c.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        if (code !in 200..299) throw IllegalStateException("GitHub API HTTP $code: " + raw.take(220))
        return if (raw.isBlank()) JSONObject() else JSONObject(raw)
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    private fun encodePath(value: String): String = value.split("/").joinToString("/") { encode(it) }

    private fun startedAfter(value: String, startedAt: Long): Boolean = try {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
        (format.parse(value)?.time ?: 0L) >= startedAt - 15000L
    } catch (_: Exception) { false }
}
