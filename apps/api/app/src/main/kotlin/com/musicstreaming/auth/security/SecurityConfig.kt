package com.musicstreaming.auth.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.musicstreaming.auth.JwtService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter

@Configuration
class SecurityConfig {
    @Bean
    fun jwtAuthenticationFilter(jwtService: JwtService): JwtAuthenticationFilter = JwtAuthenticationFilter(jwtService)

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        jwtAuthenticationFilter: JwtAuthenticationFilter,
        objectMapper: ObjectMapper,
    ): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .httpBasic { it.disable() }
            .formLogin { it.disable() }
            .logout { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .exceptionHandling {
                it.authenticationEntryPoint(RestAuthenticationEntryPoint(objectMapper))
                it.accessDeniedHandler(RestAccessDeniedHandler(objectMapper))
            }.authorizeHttpRequests {
                it.requestMatchers("/", "/api/v1/health", "/api/v1/auth/**").permitAll()
                it.requestMatchers("/api/v1/playback/hls/**").permitAll()
                it.requestMatchers("/api/v1/catalog/**", "/api/v1/media/**").hasRole("USER")
                it.requestMatchers("/api/v1/playback/**").hasRole("USER")
                it.anyRequest().authenticated()
            }.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter::class.java)

        return http.build()
    }
}
