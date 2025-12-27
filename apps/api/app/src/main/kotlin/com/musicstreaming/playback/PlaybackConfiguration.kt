package com.musicstreaming.playback

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(PlaybackTokenProperties::class)
class PlaybackConfiguration {
    @Bean
    fun playbackTokenService(properties: PlaybackTokenProperties): PlaybackTokenService = PlaybackTokenService(properties)
}
