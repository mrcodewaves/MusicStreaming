package com.musicstreaming.api.web

import com.musicstreaming.api.web.exception.ApiExceptionHandler
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@WebMvcTest(controllers = [HealthController::class, RootController::class])
@AutoConfigureMockMvc(addFilters = false)
@Import(ApiExceptionHandler::class)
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

    @Test
    fun `root returns api info`() {
        mockMvc.get("/").andExpect {
            status { isOk() }
            jsonPath("$.name", equalTo("musicstreaming-api"))
            jsonPath("$.version", equalTo("v1"))
            jsonPath("$.healthUrl", equalTo("/api/v1/health"))
        }
    }

    @Test
    fun `unknown path returns not found error`() {
        mockMvc.get("/does-not-exist").andExpect {
            status { isNotFound() }
            jsonPath("$.code", equalTo("NOT_FOUND"))
            jsonPath("$.retryable", equalTo(false))
        }
    }
}
