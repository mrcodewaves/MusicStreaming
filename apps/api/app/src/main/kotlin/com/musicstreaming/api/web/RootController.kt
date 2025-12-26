package com.musicstreaming.api.web

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

data class ApiInfoResponse(
    val name: String,
    val version: String,
    val healthUrl: String,
)

@RestController
class RootController {
    @GetMapping("/")
    fun root(): ApiInfoResponse =
        ApiInfoResponse(
            name = "musicstreaming-api",
            version = "v1",
            healthUrl = "/api/v1/health",
        )
}

