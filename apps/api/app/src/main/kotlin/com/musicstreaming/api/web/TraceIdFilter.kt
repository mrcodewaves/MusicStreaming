package com.musicstreaming.api.web

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.MDC
import org.springframework.web.filter.OncePerRequestFilter
import java.util.UUID

class TraceIdFilter : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val traceId =
            request.getHeader("X-Request-Id")?.trim()?.takeIf { it.isNotEmpty() }
                ?: UUID.randomUUID().toString().replace("-", "")

        request.setAttribute("traceId", traceId)
        MDC.put("traceId", traceId)
        response.setHeader("X-Request-Id", traceId)

        try {
            filterChain.doFilter(request, response)
        } finally {
            MDC.remove("traceId")
        }
    }
}
