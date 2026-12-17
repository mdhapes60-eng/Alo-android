package com.alo.app

/** Detects high-impact actions from both the target label and nearby screen context. */
object AloActionSafety {
    private val risky = Regex(
        "send|call|pay|payment|buy|purchase|delete|remove|clear|confirm|transfer|order|trash|submit|publish|post|install|uninstall|পাঠান|পাঠাও|কল|মুছ|ডিলিট|সরাও|পেমেন্ট|ট্রান্সফার|নিশ্চিত|প্রকাশ|পোস্ট|ইনস্টল|আনইনস্টল",
        RegexOption.IGNORE_CASE
    )

    fun requiresConfirmation(actionLabel: String, surroundingText: String = ""): Boolean =
        risky.containsMatchIn(actionLabel) || risky.containsMatchIn(surroundingText)

    /** Text entry is allowed only in visible, editable, non-password fields. */
    fun canTypeInto(isEditable: Boolean, isPassword: Boolean, isVisible: Boolean): Boolean =
        isEditable && !isPassword && isVisible

    fun isSensitiveInputLabel(label: String): Boolean = Regex(
        "password|passcode|one.?time.?password|otp|verification code|security code|pin code|cvv|cvc|পাসওয়ার্ড|পাসওয়ার্ড|ওটিপি|যাচাইকরণ কোড|পিন কোড",
        RegexOption.IGNORE_CASE
    ).containsMatchIn(label)

    /** A click target must be visible, enabled, and explicitly clickable. */
    fun canClickTarget(isVisible: Boolean, isEnabled: Boolean, isClickable: Boolean): Boolean =
        isVisible && isEnabled && isClickable

    /** Refuse to click when a label resolves to zero or multiple distinct controls. */
    fun hasUniqueClickTarget(matchCount: Int): Boolean = matchCount == 1

    /** Refuse to type when an unfocused screen exposes zero or multiple editable fields. */
    fun hasUniqueEditableTarget(matchCount: Int): Boolean = matchCount == 1

    /** A changed accessibility snapshot is evidence of UI movement, not proof of task completion. */
    fun screenChangeStatus(before: String, after: String): String = when {
        before.isBlank() || after.isBlank() -> "স্ক্রিন পড়া যায়নি—ফলাফল নিশ্চিত নয়"
        before == after -> "স্ক্রিনে দৃশ্যমান পরিবর্তন নেই—ফলাফল নিশ্চিত নয়"
        else -> "স্ক্রিনে পরিবর্তন দেখা গেছে; কাজের ফল আলাদাভাবে যাচাই করতে হবে"
    }
}
