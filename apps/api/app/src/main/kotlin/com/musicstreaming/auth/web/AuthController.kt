package com.musicstreaming.auth.web

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonProperty
import com.musicstreaming.auth.AuthService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Size
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

data class RegisterRequest(
    @field:Email
    val email: String,
    @field:Size(min = 8, max = 200)
    val password: String,
    @field:Size(max = 200)
    val deviceName: String? = null,
)

data class LoginRequest(
    @field:Email
    val email: String,
    @field:Size(min = 1, max = 200)
    val password: String,
    @field:Size(max = 200)
    val deviceName: String? = null,
)

data class RefreshRequest
    @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
    constructor(
        @param:JsonProperty("refreshToken")
        @field:Size(min = 10, max = 2000)
        val refreshToken: String,
    )

data class LogoutRequest
    @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
    constructor(
        @param:JsonProperty("refreshToken")
        @field:Size(min = 10, max = 2000)
        val refreshToken: String,
    )

data class UserDto(
    val id: String,
    val email: String,
    val createdAt: String,
)

data class AuthResponse(
    val user: UserDto,
    val accessToken: String,
    val accessTokenExpiresInSeconds: Long,
    val refreshToken: String,
)

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val authService: AuthService,
) {
    @PostMapping("/register")
    fun register(
        @Valid @RequestBody body: RegisterRequest,
        request: HttpServletRequest,
    ): AuthResponse {
        val result =
            authService.register(
                email = body.email,
                password = body.password,
                deviceName = body.deviceName,
                userAgent = request.getHeader("User-Agent"),
                ip = clientIp(request),
            )
        return result.toResponse()
    }

    @PostMapping("/login")
    fun login(
        @Valid @RequestBody body: LoginRequest,
        request: HttpServletRequest,
    ): AuthResponse {
        val result =
            authService.login(
                email = body.email,
                password = body.password,
                deviceName = body.deviceName,
                userAgent = request.getHeader("User-Agent"),
                ip = clientIp(request),
            )
        return result.toResponse()
    }

    @PostMapping("/refresh")
    fun refresh(
        @Valid @RequestBody body: RefreshRequest,
    ): AuthResponse {
        val result = authService.refresh(body.refreshToken)
        return result.toResponse()
    }

    @PostMapping("/logout")
    fun logout(
        @Valid @RequestBody body: LogoutRequest,
    ) {
        authService.logout(body.refreshToken)
    }

    private fun AuthService.AuthResult.toResponse(): AuthResponse =
        AuthResponse(
            user =
                UserDto(
                    id = user.id.value.toString(),
                    email = user.email,
                    createdAt = user.createdAt.toString(),
                ),
            accessToken = accessToken,
            accessTokenExpiresInSeconds = accessTokenExpiresInSeconds,
            refreshToken = refreshToken,
        )

    private fun clientIp(request: HttpServletRequest): String? {
        val xff = request.getHeader("X-Forwarded-For")?.trim()
        if (!xff.isNullOrBlank()) {
            return xff.split(",").first().trim()
        }
        return request.remoteAddr
    }
}
