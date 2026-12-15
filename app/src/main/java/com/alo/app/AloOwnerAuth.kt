package com.alo.app

import java.security.MessageDigest

/** Device-local owner-code verifier. Owner state is persisted by MainActivity. */
object AloOwnerAuth {
    private const val OWNER_CODE_SHA256 = "e0bc60c82713f64ef8a57c0c40d02ce24fd0141d5cc3086259c19b1e62a62bea"

    fun verify(code: String): Boolean {
        val normalized = code.trim()
        if (normalized.length !in 4..32) return false
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        val actual = digest.joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.US_ASCII),
            OWNER_CODE_SHA256.toByteArray(Charsets.US_ASCII)
        )
    }
}
