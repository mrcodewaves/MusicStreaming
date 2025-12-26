package com.musicstreaming.auth.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.musicstreaming.shared.web.ErrorResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.web.access.AccessDeniedHandler
import java.time.Instant

class RestAccessDeniedHandler(
    private val objectMapper: ObjectMapper,
) : AccessDeniedHandler {
    override fun handle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        accessDeniedException: AccessDeniedException,
    ) {
        val traceId = request.getAttribute("traceId") as? String ?: "unknown"
        response.status = 403
        response.contentType = "application/json"
        objectMapper.writeValue(
            response.outputStream,
            ErrorResponse(
                code = "FORBIDDEN",
                message = "Forbidden.",
                traceId = traceId,
                details = null,
                retryable = false,
                timestamp = Instant.now(),
            ),
        )
    }
}
