package com.musicstreaming.identity

import java.time.Instant
import java.util.UUID

@JvmInline
value class UserId(
    val value: UUID,
)

data class User(
    val id: UserId,
    val email: String,
    val passwordHash: String,
    val createdAt: Instant,
)
