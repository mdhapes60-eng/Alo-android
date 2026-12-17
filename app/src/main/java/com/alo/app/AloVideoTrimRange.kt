package com.alo.app

/**
 * Validates user-selected video clipping times before starting a Media3 export.
 * Times are expressed in seconds and returned in milliseconds.
 */
internal object AloVideoTrimRange {
    fun parse(startSeconds: String, endSeconds: String, durationMs: Long?): Pair<Long, Long>? {
        val start = startSeconds.trim().toDoubleOrNull() ?: return null
        val end = endSeconds.trim().toDoubleOrNull() ?: return null
        if (!start.isFinite() || !end.isFinite()) return null
        if (start < 0.0 || end <= start || end > 604800.0) return null
        val startMs = (start * 1000.0).toLong()
        val endMs = (end * 1000.0).toLong()
        if (endMs <= startMs) return null
        if (durationMs != null && (durationMs <= 0L || endMs > durationMs)) return null
        return startMs to endMs
    }
}
