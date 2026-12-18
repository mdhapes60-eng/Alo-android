package com.alo.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistent task router and staged game-project workflow.
 * It deliberately plans work and records progress; execution is delegated to
 * the existing, permission-gated Android/GitHub/Creator Studio handlers.
 */
class AloUniversalAgent(context: Context) {
    private val prefs = context.getSharedPreferences("alo_universal_agent", Context.MODE_PRIVATE)

    data class IntentRoute(val domain: String, val needsConfirmation: Boolean, val stages: List<String>)

    fun route(request: String): IntentRoute = classify(request)

    fun startGameProject(title: String, brief: String): JSONObject {
        val project = JSONObject()
            .put("id", System.currentTimeMillis().toString())
            .put("title", title.take(100))
            .put("brief", brief.take(3000))
            .put("engine", "Android-first; engine selected after capability and device assessment")
            .put("stage", 0)
            .put("stages", JSONArray(GAME_STAGES))
            .put("status", "planned")
            .put("created_at", System.currentTimeMillis())
        prefs.edit().putString("active_game_project", project.toString()).apply()
        return project
    }

    fun activeGameProject(): JSONObject? = try {
        prefs.getString("active_game_project", null)?.let { JSONObject(it) }
    } catch (_: Exception) { null }

    fun advanceGameProject(note: String = ""): JSONObject? {
        val project = activeGameProject() ?: return null
        val stages = project.optJSONArray("stages") ?: return null
        val next = (project.optInt("stage") + 1).coerceAtMost(stages.length())
        project.put("stage", next)
            .put("status", if (next >= stages.length()) "review" else "in_progress")
            .put("last_update", note.take(1000))
            .put("updated_at", System.currentTimeMillis())
        prefs.edit().putString("active_game_project", project.toString()).apply()
        return project
    }

    fun gameProjectSummary(): String {
        val p = activeGameProject() ?: return "এখনো কোনো গেম প্রজেক্ট শুরু হয়নি।"
        val stages = p.optJSONArray("stages") ?: JSONArray()
        val n = p.optInt("stage")
        val stageName = if (n < stages.length()) stages.optString(n) else "সব ধাপ শেষ—চূড়ান্ত রিভিউ বাকি"
        return "প্রজেক্ট: ${p.optString("title")}\nঅবস্থা: ${p.optString("status")}\nবর্তমান ধাপ: ${n + 1}/${stages.length()} — $stageName\nমূল ধারণা: ${p.optString("brief")}"
    }

    companion object {
        fun classify(request: String): IntentRoute {
            val q = request.lowercase()
            val domain = when {
                listOf("ভিডিও এডিট", "video edit", "trim", "render", "রেন্ডার", "ভিডিও কাট", "clip", "reels", "shorts").any { q.contains(it) } -> "video"
                listOf("creator studio", "স্টুডিও", "ক্যাপশন", "thumbnail", "থাম্বনেইল", "content plan", "কনটেন্ট").any { q.contains(it) } -> "creator"
                listOf("গেম", "game", "3d", "2d", "open world", "মাল্টিপ্লেয়ার", "multiplayer").any { q.contains(it) } -> "deferred_game"
                listOf("কল", "call", "sms", "মেসেজ পাঠ", "whatsapp", "হোয়াটসঅ্যাপ").any { q.contains(it) } -> "communication"
                listOf("ফোন", "খুলে দাও", "open app", "স্ক্রিন", "click", "টাইপ", "scroll", "tap", "অ্যাপ চালু").any { q.contains(it) } -> "device"
                listOf("রিমাইন্ডার", "অ্যালার্ম", "alarm", "routine", "মনে করিয়ে").any { q.contains(it) } -> "routine"
                listOf("apk", "অ্যাপ", "android app", "website", "ওয়েবসাইট", "কোড", "code", "github").any { q.contains(it) } -> "software"
                listOf("গবেষণা", "research", "ডকুমেন্ট", "document", "লিখে দাও", "design", "ডিজাইন").any { q.contains(it) } -> "knowledge"
                else -> "general"
            }
            val sensitive = domain == "communication" || listOf("publish", "পাবলিশ", "পাঠাও", "send", "মুছ", "delete", "কিনে", "purchase").any { q.contains(it) }
            return IntentRoute(domain, sensitive, when (domain) {
                "video" -> listOf("ভিডিও নির্বাচন", "Trim সময় নির্ধারণ", "Media3 Render", "MP4 Export যাচাই")
                "creator" -> listOf("Creator Studio খোলা", "কনটেন্ট প্রস্তুতি", "Export/Share", "ব্যবহারকারীর নিশ্চিতকরণ")
                "software" -> listOf("চাহিদা ও আর্কিটেকচার", "প্রজেক্ট ফাইল ও UI", "মূল ফিচার", "বিল্ড", "পরীক্ষা ও সংশোধন", "রিলিজ প্রস্তুতি")
                else -> listOf("অনুরোধ বোঝা", "অনুমতি ও টুল যাচাই", "কাজ সম্পাদন", "ফলাফল যাচাই")
            })
        }

        val GAME_STAGES = listOf(
            "গেমের ধারণা, মূল লুপ ও সীমা নির্ধারণ",
            "Android ডিভাইস অনুযায়ী ইঞ্জিন, গ্রাফিক্স ও পারফরম্যান্স প্রোফাইল নির্বাচন",
            "মৌলিক চরিত্র, ক্যামেরা, হাঁটা-দৌড় ও কন্ট্রোল",
            "ছোট playable map, collision ও পরিবেশ",
            "NPC, যানবাহন, ইন্টারঅ্যাকশন ও মিশন",
            "UI, inventory, save/load ও audio",
            "অনলাইন/multiplayer architecture ও নিরাপত্তা (আলাদা ধাপ)",
            "low/mid-range Android optimization",
            "প্রতিটি ধাপে build, crash test ও regression test",
            "release candidate, device test ও final approval"
        )
    }
}
