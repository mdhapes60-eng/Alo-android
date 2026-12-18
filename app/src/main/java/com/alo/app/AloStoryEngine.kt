package com.alo.app

/** Story-specific narration and speech segmentation; it does not add a new UI section. */
object AloStoryEngine {
    data class SpeechSegment(val text: String, val marker: String)
    private val markerRegex = Regex("\\[\\[ALO_(WHISPER|DEMON|NARRATOR|LAUGH)]]")

    fun isStoryRequest(text: String): Boolean = Regex(
        "গল্প|কাহিনি|উপন্যাস|story|tell me a tale|ভৌতিক|ভূতের গল্প|রাক্ষসের গল্প",
        RegexOption.IGNORE_CASE
    ).containsMatchIn(text)

    fun instruction(request: String): String {
        val q = request.lowercase()
        val ghost = listOf("ভূত", "ভুত", "ভুতের", "ভৌতিক", "ভয়ংকর", "ভয়ংকর", "হরর", "horror", "ghost").any { q.contains(it) }
        val demon = listOf("রাক্ষস", "দানব", "অসুর", "demon", "monster").any { q.contains(it) }
        val style = when {
            ghost -> """
                এটি একটি অত্যন্ত ভীতিকর, পরিবেশ-নির্ভর ভূতের গল্প। শ্রোতাকে ভয় ধরানোর জন্য ধীরে ধীরে উত্তেজনা বাড়াবে, নিস্তব্ধতা, অদ্ভুত শব্দের বর্ণনা, অন্ধকার, দূরের পায়ের শব্দ ও অপ্রত্যাশিত মোড় ব্যবহার করবে; অকারণে গ্রাফিক বর্ণনা নয়।
                ভয়ংকর মুহূর্ত বা অদৃশ্য উপস্থিতির বর্ণনা [[ALO_WHISPER]] দিয়ে শুরু করবে এবং স্বাভাবিক বর্ণনায় ফেরার আগে [[ALO_NARRATOR]] দেবে। ফিসফিসের বাক্য ছোট, ধীর ও শীতল হবে।
            """.trimIndent()
            demon -> """
                এটি রাক্ষস/দানবকে কেন্দ্র করে ভয়ংকর কল্পকাহিনি। পরিবেশ ও চরিত্রের ভয়, শক্তি ও উপস্থিতি জীবন্তভাবে ফুটিয়ে তুলবে।
                রাক্ষসের সরাসরি সংলাপের আগে [[ALO_DEMON]] এবং সংলাপ শেষে [[ALO_NARRATOR]] ব্যবহার করবে। রাক্ষসের সংলাপ সংক্ষিপ্ত, গভীর ও ভারী শোনানোর মতো হবে।
            """.trimIndent()
            else -> "অনুরোধের বিষয় ও শ্রোতার পছন্দ অনুযায়ী আকর্ষণীয়, আবেগপূর্ণ এবং সম্পূর্ণ গল্প বলবে।"
        }
        return """
            সাধারণ উত্তরের ১–৩ বাক্যের সীমা গল্পের ক্ষেত্রে প্রযোজ্য নয়; এই নির্দেশই অগ্রাধিকার পাবে।
            তুমি একজন দক্ষ বাংলা গল্পকার। ব্যবহারকারী গল্প শুনতে এসেছে—তাকে কোনো প্রশ্ন করবে না, গল্পের মাঝখানে থামবে না, পরের অংশ শুনবে কি না জিজ্ঞেস করবে না এবং অনুমতি চাইবে না।
            লক্ষ্য প্রায় ১০ মিনিটের বর্ণনা; যতটা সম্ভব ২০০০–৩০০০ output token ব্যবহার করে পূর্ণাঙ্গ গল্প লিখবে। শুরু, চরিত্র পরিচয়, ধীরে উত্তেজনা বৃদ্ধি, চূড়ান্ত ঘটনা এবং সন্তোষজনক সমাপ্তি থাকবে। সংক্ষিপ্ত সারাংশ নয়।
            কেবল মুখে বলার উপযোগী স্বাভাবিক বাংলা গদ্য লিখবে; Markdown heading, bullet বা ব্যাখ্যা লিখবে না। শেষটা সম্পূর্ণ করবে।
            $style
            চরিত্র স্বাভাবিকভাবে হাসলে [[ALO_LAUGH]] দিয়ে হাসির অংশ শুরু করবে এবং পরে [[ALO_NARRATOR]] দেবে। কণ্ঠের marker [[ALO_WHISPER]], [[ALO_DEMON]], [[ALO_NARRATOR]], [[ALO_LAUGH]] উচ্চারণ করবে না; এগুলো ভয়েস ডেলিভারির নির্দেশ।
        """.trimIndent()
    }

    fun isStoryEnding(text: String): Boolean {
        val tail = text.takeLast(350).lowercase()
        return Regex("গল্পের এখানেই শেষ|এখানেই গল্পের সমাপ্তি|এই ছিল (আজকের )?গল্প|গল্পটি এখানেই শেষ|সমাপ্ত$|শেষ হলো$|শেষ হয়ে গেল$|শেষ হয়ে গেল$").containsMatchIn(tail)
    }

    fun cleanForDisplay(text: String): String = markerRegex.replace(text, " ").replace(Regex("\\s+"), " ").trim()

    fun speechSegments(text: String): List<SpeechSegment> {
        val result = mutableListOf<SpeechSegment>()
        var marker = "NARRATOR"
        var cursor = 0
        markerRegex.findAll(text).forEach { match ->
            if (match.range.first > cursor) {
                val part = text.substring(cursor, match.range.first).trim()
                if (part.isNotBlank()) result.add(SpeechSegment(part, marker))
            }
            marker = match.groupValues[1]
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            val part = text.substring(cursor).trim()
            if (part.isNotBlank()) result.add(SpeechSegment(part, marker))
        }
        if (result.isEmpty() && text.isNotBlank()) result.add(SpeechSegment(cleanForDisplay(text), "NARRATOR"))
        return result
    }

    fun deliveryFor(marker: String): String = when (marker) {
        "WHISPER" -> "Speak in an intimate, very quiet, breathy Bangladeshi Bengali whisper, slower than normal, with chilling suspense and deliberate pauses. Do not shout or read stage directions aloud: "
        "DEMON" -> "Speak this character dialogue in a deep, low-register, resonant, rough and menacing Bangladeshi Bengali voice, controlled and theatrical but intelligible: "
        "LAUGH" -> "Perform a brief natural human chuckle, warm and spontaneous, rather than reading the syllables mechanically: "
        else -> ""
    }

    fun chunks(text: String, maxChars: Int = 520): List<String> {
        val source = text.trim()
        if (source.isEmpty()) return emptyList()
        val sentences = Regex("[^।?!\\n]+[।?!\\n]*").findAll(source).map { it.value.trim() }.filter { it.isNotEmpty() }
        val out = mutableListOf<String>()
        var current = StringBuilder()
        fun flush() { if (current.isNotBlank()) { out.add(current.toString().trim()); current = StringBuilder() } }
        for (sentence in sentences) {
            var rest = sentence
            while (rest.length > maxChars) {
                val lastSpace = rest.lastIndexOf(' ', maxChars)
                val cut = if (lastSpace < maxChars / 2) maxChars else lastSpace
                val piece = rest.substring(0, cut).trim()
                if (piece.isNotBlank()) {
                    if (current.isNotBlank()) flush()
                    out.add(piece)
                }
                rest = rest.substring(cut).trim()
            }
            if (current.length + rest.length + 1 > maxChars) flush()
            if (current.isNotBlank()) current.append(' ')
            current.append(rest)
        }
        flush()
        return out
    }
}
