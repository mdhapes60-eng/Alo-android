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


/** Guards the final MP4 copy so partial files are never reported as successful exports. */
internal object AloVideoExportProgress {
    fun percent(bytesCopied: Long, totalBytes: Long): Int {
        if (totalBytes <= 0L) return 0
        return ((bytesCopied.coerceIn(0L, totalBytes) * 100L) / totalBytes).toInt()
    }

    fun isComplete(cancelled: Boolean, bytesCopied: Long, totalBytes: Long): Boolean =
        !cancelled && totalBytes > 0L && bytesCopied == totalBytes
}
