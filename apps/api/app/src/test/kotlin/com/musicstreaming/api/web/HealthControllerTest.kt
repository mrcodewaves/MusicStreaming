package com.musicstreaming.api.web

import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@WebMvcTest(controllers = [HealthController::class])
class HealthControllerTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `health returns ok`() {
        mockMvc.get("/api/v1/health").andExpect {
            status { isOk() }
            jsonPath("$.status", equalTo("ok"))
        }
    }
}
