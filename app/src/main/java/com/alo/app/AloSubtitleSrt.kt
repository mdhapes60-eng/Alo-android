package com.alo.app

/** Creates a SubRip sidecar subtitle file from one caption per line. */
internal object AloSubtitleSrt {
    fun build(text: String, firstStartMs: Long, cueDurationMs: Long): String? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty() || lines.size > 500) return null
        if (firstStartMs < 0L || cueDurationMs !in 500L..120_000L) return null
        fun stamp(ms: Long): String {
            val safe = ms.coerceAtLeast(0L)
            val hours = safe / 3_600_000L
            val minutes = (safe % 3_600_000L) / 60_000L
            val seconds = (safe % 60_000L) / 1_000L
            val millis = safe % 1_000L
            return "%02d:%02d:%02d,%03d".format(hours, minutes, seconds, millis)
        }
        return lines.mapIndexed { index, caption ->
            val start = firstStartMs + index.toLong() * cueDurationMs
            val end = start + cueDurationMs
            "${index + 1}\n${stamp(start)} --> ${stamp(end)}\n${caption}"
        }.joinToString("\n\n") + "\n"
    }
}
