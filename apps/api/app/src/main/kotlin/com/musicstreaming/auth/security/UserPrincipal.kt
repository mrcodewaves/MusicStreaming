package com.musicstreaming.auth.security

import java.util.UUID

data class UserPrincipal(
    val userId: UUID,
    val sessionId: UUID?,
)
