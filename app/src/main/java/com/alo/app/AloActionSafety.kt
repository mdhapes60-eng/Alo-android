package com.alo.app

/** Detects high-impact actions from both the target label and nearby screen context. */
object AloActionSafety {
    private val risky = Regex(
        "send|call|pay|payment|buy|purchase|delete|remove|clear|confirm|transfer|order|trash|submit|publish|post|install|uninstall|পাঠান|পাঠাও|কল|মুছ|ডিলিট|সরাও|পেমেন্ট|ট্রান্সফার|নিশ্চিত|প্রকাশ|পোস্ট|ইনস্টল|আনইনস্টল",
        RegexOption.IGNORE_CASE
    )

    fun requiresConfirmation(actionLabel: String, surroundingText: String = ""): Boolean =
        risky.containsMatchIn(actionLabel) || risky.containsMatchIn(surroundingText)
}
