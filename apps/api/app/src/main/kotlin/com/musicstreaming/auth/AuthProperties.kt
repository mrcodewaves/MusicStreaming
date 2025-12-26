package com.musicstreaming.auth

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "auth")
data class AuthProperties(
    val jwt: Jwt = Jwt(),
    val refresh: Refresh = Refresh(),
) {
    data class Jwt(
        val issuer: String = "musicstreaming",
        val audience: String = "musicstreaming-web",
        val secret: String = AuthConfiguration.DEFAULT_DEV_SECRET,
        val accessTtlSeconds: Long = 900,
    )

    data class Refresh(
        val pepper: String = AuthConfiguration.DEFAULT_DEV_SECRET,
        val ttlDays: Long = 30,
    )
}
