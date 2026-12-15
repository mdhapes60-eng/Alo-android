package com.alo.app

import android.content.Context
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

    fun start(context: Context, branch: String, callback: (String) -> Unit) {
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

                var runUrl = ""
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
                    if (selected == null) continue
                    runUrl = selected.optString("html_url", runUrl)
                    if (selected.optString("status") == "completed") {
                        completed = true
                        success = selected.optString("conclusion") == "success"
                        break
                    }
                }
                callback(
                    when {
                        completed && success -> "✅ GitHub Actions APK Build সফল হয়েছে। Artifact ডাউনলোড করতে এই Build পেজ খোলো: $runUrl"
                        completed -> "❌ GitHub Actions Build ব্যর্থ হয়েছে। Error দেখতে: $runUrl"
                        runUrl.isNotBlank() -> "Build এখনো চলছে। অগ্রগতি দেখতে: $runUrl"
                        else -> "Build dispatch হয়েছে, কিন্তু Run-এর অবস্থা পাওয়া যায়নি। GitHub Actions দেখো: https://github.com/mdhapes60-eng/Alo-android/actions"
                    }
                )
            } catch (e: Exception) {
                callback("GitHub Build-এ সমস্যা: " + (e.message ?: "নেটওয়ার্ক বা Token ত্রুটি").take(220))
            }
        }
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
