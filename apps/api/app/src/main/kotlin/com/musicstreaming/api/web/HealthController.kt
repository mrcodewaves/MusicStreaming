package com.musicstreaming.api.web

import com.musicstreaming.shared.web.HealthResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1")
class HealthController {
    @GetMapping("/health")
    fun health(): HealthResponse = HealthResponse(status = "ok")
}
