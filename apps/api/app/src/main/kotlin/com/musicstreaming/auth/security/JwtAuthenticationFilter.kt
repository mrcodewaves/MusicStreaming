package com.musicstreaming.auth.security

import com.auth0.jwt.exceptions.JWTVerificationException
import com.musicstreaming.auth.JwtService
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import java.util.UUID

class JwtAuthenticationFilter(
    private val jwtService: JwtService,
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val header = request.getHeader("Authorization") ?: return filterChain.doFilter(request, response)
        if (!header.startsWith("Bearer ")) return filterChain.doFilter(request, response)

        val token = header.removePrefix("Bearer ").trim()
        if (token.isBlank()) return filterChain.doFilter(request, response)

        try {
            val decoded = jwtService.verify(token)
            val userId = UUID.fromString(decoded.subject)
            val sessionIdClaim = decoded.getClaim("sid")?.asString()
            val sessionId = sessionIdClaim?.let { UUID.fromString(it) }

            val principal = UserPrincipal(userId = userId, sessionId = sessionId)
            val authentication =
                UsernamePasswordAuthenticationToken(
                    principal,
                    null,
                    listOf(SimpleGrantedAuthority("ROLE_USER")),
                )
            SecurityContextHolder.getContext().authentication = authentication
        } catch (ex: JWTVerificationException) {
            SecurityContextHolder.clearContext()
            request.setAttribute("authErrorCode", "INVALID_ACCESS_TOKEN")
        } catch (ex: IllegalArgumentException) {
            SecurityContextHolder.clearContext()
            request.setAttribute("authErrorCode", "INVALID_ACCESS_TOKEN")
        }

        filterChain.doFilter(request, response)
    }
}
