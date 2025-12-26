package com.musicstreaming.auth.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.musicstreaming.shared.web.ErrorResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import java.time.Instant

class RestAuthenticationEntryPoint(
    private val objectMapper: ObjectMapper,
) : AuthenticationEntryPoint {
    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authException: AuthenticationException,
    ) {
        val traceId = request.getAttribute("traceId") as? String ?: "unknown"
        val code = (request.getAttribute("authErrorCode") as? String) ?: "UNAUTHORIZED"

        response.status = 401
        response.contentType = "application/json"
        objectMapper.writeValue(
            response.outputStream,
            ErrorResponse(
                code = code,
                message = "Unauthorized.",
                traceId = traceId,
                details = null,
                retryable = false,
                timestamp = Instant.now(),
            ),
        )
    }
}
