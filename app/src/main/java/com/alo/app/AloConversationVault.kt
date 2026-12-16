package com.alo.app

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream

/** Crash-resistant local conversation backup; separate from future cloud account sync. */
class AloConversationVault(context: Context, profileId: String = "guest") {
    private val safeProfile = profileId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
    private val file = AtomicFile(File(context.filesDir, "alo_conversation_backup_${safeProfile}.json"))
    @Synchronized
    fun save(messages: List<Triple<String, String, Long>>) {
        var stream: java.io.FileOutputStream? = null
        try {
            stream = file.startWrite()
            val array = JSONArray()
            messages.takeLast(1000).forEach { (role, text, at) ->
                array.put(JSONObject().put("r", role).put("t", text).put("at", at))
            }
            stream.write(array.toString().toByteArray(Charsets.UTF_8))
            stream.fd.sync()
            file.finishWrite(stream)
        } catch (e: Exception) {
            if (stream != null) file.failWrite(stream)
        }
    }
    @Synchronized
    fun load(): List<Triple<String, String, Long>> {
        if (!file.baseFile.exists()) return emptyList()
        return try {
            val array = JSONArray(FileInputStream(file.baseFile).bufferedReader(Charsets.UTF_8).use { it.readText() })
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                val role = item.optString("r")
                val text = item.optString("t")
                if (role !in setOf("user", "model", "assistant") || text.isBlank()) null
                else Triple(role, text, item.optLong("at", 0L))
            }
        } catch (e: Exception) { emptyList() }
    }
}
