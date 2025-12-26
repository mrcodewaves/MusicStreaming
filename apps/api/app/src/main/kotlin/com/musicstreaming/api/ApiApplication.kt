package com.musicstreaming.api

import com.musicstreaming.api.web.TraceIdFilter
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean

@SpringBootApplication(scanBasePackages = ["com.musicstreaming"])
class ApiApplication {
    @Bean fun traceIdFilter(): TraceIdFilter = TraceIdFilter()
}

fun main(args: Array<String>) {
    runApplication<ApiApplication>(*args)
}
