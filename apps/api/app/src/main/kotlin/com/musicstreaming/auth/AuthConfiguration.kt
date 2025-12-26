package com.musicstreaming.auth

import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import java.time.Clock
import java.time.Duration

@Configuration
@EnableConfigurationProperties(AuthProperties::class)
class AuthConfiguration {
    private val logger = LoggerFactory.getLogger(AuthConfiguration::class.java)

    @Bean fun clock(): Clock = Clock.systemUTC()

    @Bean fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder(12)

    @Bean
    fun refreshTokenHasher(properties: AuthProperties): RefreshTokenHasher = RefreshTokenHasher(properties.refresh.pepper)

    @Bean
    fun jwtService(
        properties: AuthProperties,
        clock: Clock,
    ): JwtService =
        JwtService(
            issuer = properties.jwt.issuer,
            audience = properties.jwt.audience,
            secret = properties.jwt.secret,
            accessTtlSeconds = properties.jwt.accessTtlSeconds,
            clock = clock,
        )

    @Bean
    fun authService(
        userRepository: com.musicstreaming.identity.ports.UserRepository,
        deviceSessionRepository: com.musicstreaming.identity.ports.DeviceSessionRepository,
        passwordEncoder: PasswordEncoder,
        jwtService: JwtService,
        refreshTokenHasher: RefreshTokenHasher,
        properties: AuthProperties,
        clock: Clock,
    ): AuthService =
        AuthService(
            userRepository = userRepository,
            deviceSessionRepository = deviceSessionRepository,
            passwordEncoder = passwordEncoder,
            jwtService = jwtService,
            refreshTokenHasher = refreshTokenHasher,
            refreshTokenTtl = Duration.ofDays(properties.refresh.ttlDays),
            clock = clock,
        )

    @Bean
    fun authStartupChecks(properties: AuthProperties): ApplicationRunner =
        ApplicationRunner {
            if (properties.jwt.secret == DEFAULT_DEV_SECRET) {
                logger.warn("JWT_SECRET is using the default dev value; do not use this in production.")
            }
            if (properties.refresh.pepper == DEFAULT_DEV_SECRET) {
                logger.warn("REFRESH_TOKEN_PEPPER is using the default dev value; do not use this in production.")
            }
        }

    companion object {
        const val DEFAULT_DEV_SECRET = "dev-insecure-change-me"
    }
}
