package com.musicstreaming.worker.media.config

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(WorkerMediaProperties::class)
class WorkerMediaConfiguration
