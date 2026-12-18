package com.alo.app

/** Detects high-impact actions from both the target label and nearby screen context. */
object AloActionSafety {
    private val risky = Regex(
        "send|call|pay|payment|buy|purchase|delete|remove|clear|confirm|transfer|order|trash|submit|publish|post|install|uninstall|upload|share|log.?out|sign.?out|reset|format|grant|allow|permission|পাঠান|পাঠাও|কল|মুছ|ডিলিট|সরাও|পেমেন্ট|ট্রান্সফার|নিশ্চিত|প্রকাশ|পোস্ট|ইনস্টল|আনইনস্টল|আপলোড|শেয়ার|শেয়ার|লগআউট|সাইন আউট|রিসেট|ফরম্যাট|অনুমতি",
        RegexOption.IGNORE_CASE
    )

    fun requiresConfirmation(actionLabel: String, surroundingText: String = ""): Boolean =
        risky.containsMatchIn(actionLabel) || risky.containsMatchIn(surroundingText)

    /** Text entry is allowed only in visible, editable, non-password fields. */
    fun canTypeInto(isEditable: Boolean, isPassword: Boolean, isVisible: Boolean): Boolean =
        isEditable && !isPassword && isVisible

    fun isSensitiveInputLabel(label: String): Boolean = Regex(
        "password|passcode|one.?time.?password|otp|verification code|security code|pin(?: code)?|cvv|cvc|পাসওয়ার্ড|পাসওয়ার্ড|ওটিপি|যাচাইকরণ কোড|ভেরিফিকেশন কোড|নিরাপত্তা কোড|পিন(?: কোড)?",
        RegexOption.IGNORE_CASE
    ).containsMatchIn(label)

    /** A click target must be visible, enabled, and explicitly clickable. */
    fun canClickTarget(isVisible: Boolean, isEnabled: Boolean, isClickable: Boolean): Boolean =
        isVisible && isEnabled && isClickable

    /** Refuse to click when a label resolves to zero or multiple distinct controls. */
    fun hasUniqueClickTarget(matchCount: Int): Boolean = matchCount == 1

    /** Refuse to type when an unfocused screen exposes zero or multiple editable fields. */
    fun hasUniqueEditableTarget(matchCount: Int): Boolean = matchCount == 1

    /** Only explicit positive UI messages count as completion evidence. */
    fun hasExplicitCompletionEvidence(screen: String): Boolean {
        if (screen.isBlank()) return false
        val failure = Regex(
            "failed|failure|error|not sent|not saved|not uploaded|cancelled|canceled|ব্যর্থ|ত্রুটি|হয়নি|হয়নি|বাতিল|অসম্পূর্ণ",
            RegexOption.IGNORE_CASE
        )
        if (failure.containsMatchIn(screen)) return false
        val success = Regex(
            "\\b(success|successfully|completed|complete|sent|posted|uploaded|installed)\\b|\\b(saved|downloaded)\\s+(successfully|to|in)\\b|সফলভাবে|সফল হয়েছে|সফল হয়েছে|সম্পন্ন হয়েছে|সম্পন্ন হয়েছে|সেভ হয়েছে|সেভ হয়েছে|সংরক্ষণ করা হয়েছে|সংরক্ষণ করা হয়েছে|পাঠানো হয়েছে|পাঠানো হয়েছে|আপলোড সম্পন্ন|প্রকাশিত হয়েছে|প্রকাশিত হয়েছে|ইনস্টল সম্পন্ন",
            RegexOption.IGNORE_CASE
        )
        return success.containsMatchIn(screen)
    }
    /** A changed accessibility snapshot is evidence of UI movement, not proof of task completion. */
    fun screenChangeStatus(before: String, after: String): String = when {
        before.isBlank() || after.isBlank() -> "স্ক্রিন পড়া যায়নি—ফলাফল নিশ্চিত নয়"
        before == after -> "স্ক্রিনে দৃশ্যমান পরিবর্তন নেই—ফলাফল নিশ্চিত নয়"
        else -> "স্ক্রিনে পরিবর্তন দেখা গেছে; কাজের ফল আলাদাভাবে যাচাই করতে হবে"
    }
}
