package com.alo.app

/** ALO app downloads only a persistently signed release; never install a CI debug fallback. */
object AloBuildArtifactSelector {
    fun preferredArtifactName(availableNames: Set<String>): String? =
        "Alo-V8-Release".takeIf { it in availableNames }
}
