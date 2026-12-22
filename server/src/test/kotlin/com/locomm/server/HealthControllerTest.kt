package com.locomm.server

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.get

class HealthControllerTest : IntegrationTest() {
    @Test
    fun `health returns ok without login`() {
        mockMvc.get("/health").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("ok") }
        }
    }
}
