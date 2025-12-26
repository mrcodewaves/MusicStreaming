package com.musicstreaming.auth

import java.security.MessageDigest

class RefreshTokenHasher(
    private val pepper: String,
) {
    fun hash(refreshToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$pepper:$refreshToken".toByteArray(Charsets.UTF_8))
        return bytes.joinToString(separator = "") { "%02x".format(it) }
    }
}
