package com.musicstreaming.auth.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.identity.UserId
import com.musicstreaming.identity.ports.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

data class MeResponse(
    val user: UserDto,
)

@RestController
@RequestMapping("/api/v1")
class MeController(
    private val userRepository: UserRepository,
) {
    @GetMapping("/me")
    fun me(
        @AuthenticationPrincipal principal: UserPrincipal,
    ): MeResponse {
        val user =
            userRepository.findById(UserId(principal.userId))
                ?: throw ApiException(
                    httpStatus = HttpStatus.NOT_FOUND,
                    code = "USER_NOT_FOUND",
                    message = "User not found.",
                    retryable = false,
                )

        return MeResponse(
            user =
                UserDto(
                    id = user.id.value.toString(),
                    email = user.email,
                    createdAt = user.createdAt.toString(),
                ),
        )
    }
}
