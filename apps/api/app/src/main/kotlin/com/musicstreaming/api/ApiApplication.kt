package com.musicstreaming.api

import com.musicstreaming.api.web.TraceIdFilter
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration
import org.springframework.boot.runApplication
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.core.Ordered

@SpringBootApplication(
    scanBasePackages = ["com.musicstreaming"],
    exclude = [UserDetailsServiceAutoConfiguration::class],
)
class ApiApplication {
    @Bean
    fun traceIdFilterRegistration(): FilterRegistrationBean<TraceIdFilter> =
        FilterRegistrationBean(TraceIdFilter()).apply {
            order = Ordered.HIGHEST_PRECEDENCE
        }
}

fun main(args: Array<String>) {
    runApplication<ApiApplication>(*args)
}
