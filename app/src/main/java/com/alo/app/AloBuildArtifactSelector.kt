package com.alo.app

/** Chooses a signed release when present, otherwise the current debug artifact or legacy name. */
object AloBuildArtifactSelector {
    private val preferredNames = listOf("Alo-V8-Release", "Alo-APK-Debug", "Alo-APK")

    fun preferredArtifactName(availableNames: Set<String>): String? =
        preferredNames.firstOrNull { it in availableNames }
}
