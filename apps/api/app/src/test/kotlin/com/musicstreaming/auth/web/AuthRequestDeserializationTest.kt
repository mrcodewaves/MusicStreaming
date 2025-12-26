package com.musicstreaming.auth.web

import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class AuthRequestDeserializationTest {
    private val objectMapper = ObjectMapper().findAndRegisterModules()

    @Test
    fun `refresh request deserializes from object`() {
        val request =
            objectMapper.readValue(
                """{"refreshToken":"abcabcabcabc"}""",
                RefreshRequest::class.java,
            )

        assertThat(request.refreshToken).isEqualTo("abcabcabcabc")
    }

    @Test
    fun `logout request deserializes from object`() {
        val request =
            objectMapper.readValue(
                """{"refreshToken":"abcabcabcabc"}""",
                LogoutRequest::class.java,
            )

        assertThat(request.refreshToken).isEqualTo("abcabcabcabc")
    }
}
