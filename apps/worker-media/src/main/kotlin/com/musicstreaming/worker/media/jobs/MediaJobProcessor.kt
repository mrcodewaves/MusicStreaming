package com.musicstreaming.worker.media.jobs

interface MediaJobProcessor {
    fun process(job: MediaJob)
}
