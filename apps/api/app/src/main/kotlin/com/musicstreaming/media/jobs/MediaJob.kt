package com.musicstreaming.media.jobs

data class MediaJob(
    val type: String,
    val trackId: String,
    val assetId: String,
    val enqueuedAt: String,
)
