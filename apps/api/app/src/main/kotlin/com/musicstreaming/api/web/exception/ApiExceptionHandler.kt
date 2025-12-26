package com.musicstreaming.api.web.exception

import com.musicstreaming.shared.web.ErrorResponse
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.validation.FieldError
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.servlet.NoHandlerFoundException
import org.springframework.web.servlet.resource.NoResourceFoundException
import java.time.Instant

@RestControllerAdvice
class ApiExceptionHandler {
    private val logger = LoggerFactory.getLogger(ApiExceptionHandler::class.java)

    @ExceptionHandler(ApiException::class)
    fun handleApiException(
        ex: ApiException,
        request: HttpServletRequest,
    ): ResponseEntity<ErrorResponse> {
        return ResponseEntity.status(ex.httpStatus).body(
            ErrorResponse(
                code = ex.code,
                message = ex.message,
                traceId = traceId(request),
                details = ex.details,
                retryable = ex.retryable,
                timestamp = Instant.now(),
            ),
        )
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(
        ex: MethodArgumentNotValidException,
        request: HttpServletRequest,
    ): ResponseEntity<ErrorResponse> {
        val fieldErrors =
            ex.bindingResult.allErrors
                .filterIsInstance<FieldError>()
                .associate { it.field to (it.defaultMessage ?: "invalid") }

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            ErrorResponse(
                code = "VALIDATION_ERROR",
                message = "Validation failed.",
                traceId = traceId(request),
                details = mapOf("fieldErrors" to fieldErrors),
                retryable = false,
                timestamp = Instant.now(),
            ),
        )
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleBadJson(
        ex: HttpMessageNotReadableException,
        request: HttpServletRequest,
    ): ResponseEntity<ErrorResponse> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            ErrorResponse(
                code = "MALFORMED_JSON",
                message = "Request body is not valid JSON.",
                traceId = traceId(request),
                details = null,
                retryable = false,
                timestamp = Instant.now(),
            ),
        )
    }

    @ExceptionHandler(
        value = [
            NoResourceFoundException::class,
            NoHandlerFoundException::class,
        ],
    )
    fun handleNotFound(
        ex: Exception,
        request: HttpServletRequest,
    ): ResponseEntity<ErrorResponse> {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
            ErrorResponse(
                code = "NOT_FOUND",
                message = "Resource not found.",
                traceId = traceId(request),
                details = mapOf("path" to request.requestURI, "method" to request.method),
                retryable = false,
                timestamp = Instant.now(),
            ),
        )
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotAllowed(
        ex: HttpRequestMethodNotSupportedException,
        request: HttpServletRequest,
    ): ResponseEntity<ErrorResponse> {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(
            ErrorResponse(
                code = "METHOD_NOT_ALLOWED",
                message = "Method not allowed.",
                traceId = traceId(request),
                details =
                    mapOf(
                        "path" to request.requestURI,
                        "method" to request.method,
                        "allowedMethods" to ex.supportedMethods?.toList(),
                    ),
                retryable = false,
                timestamp = Instant.now(),
            ),
        )
    }

    @ExceptionHandler(Exception::class)
    fun handleGeneric(
        ex: Exception,
        request: HttpServletRequest,
    ): ResponseEntity<ErrorResponse> {
        logger.error("Unhandled exception traceId={}", traceId(request), ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
            ErrorResponse(
                code = "INTERNAL_ERROR",
                message = "An unexpected error occurred.",
                traceId = traceId(request),
                details = null,
                retryable = false,
                timestamp = Instant.now(),
            ),
        )
    }

    private fun traceId(request: HttpServletRequest): String {
        return (request.getAttribute("traceId") as? String)
            ?: MDC.get("traceId")
            ?: "unknown"
    }
}
