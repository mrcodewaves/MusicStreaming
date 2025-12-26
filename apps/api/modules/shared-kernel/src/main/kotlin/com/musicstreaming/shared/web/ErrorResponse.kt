package com.musicstreaming.shared.web

import java.time.Instant

data class ErrorResponse(
    val code: String,
    val message: String,
    val traceId: String,
    val details: Map<String, Any?>? = null,
    val retryable: Boolean,
    val timestamp: Instant,
)
