package com.musicstreaming.worker.media

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class WorkerMediaApplication

fun main(args: Array<String>) {
    runApplication<WorkerMediaApplication>(*args)
}
