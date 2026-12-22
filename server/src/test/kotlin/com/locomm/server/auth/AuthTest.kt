package com.locomm.server.auth

import com.locomm.server.IntegrationTest
import org.junit.jupiter.api.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class AuthTest : IntegrationTest() {
    @Test
    fun `first login creates a user and the next login finds the same one`() {
        val first = login(kakaoId = 900_001)
        val second = login(kakaoId = 900_001)

        assertEquals("ONBOARDING", first["user"]["status"].asString())
        assertEquals("IDENTITY", first["user"]["onboardingStep"].asString())
        assertEquals(first["user"]["id"], second["user"]["id"])
        assertEquals(first["user"], call("GET", "/me", token = first.accessToken).body)
    }

    @Test
    fun `rejects a bad kakao token, a missing token and a forged token with our error shape`() {
        assertEquals("KAKAO_TOKEN_INVALID", call("POST", "/auth/kakao", mapOf("accessToken" to "nope")).code)

        val missing = call("GET", "/me")
        assertEquals(401, missing.status)
        assertEquals("UNAUTHORIZED", missing.code)

        val forged = login().accessToken.dropLast(4) + "AAAA"
        assertEquals("UNAUTHORIZED", call("GET", "/me", token = forged).code)
    }

    @Test
    fun `malformed body is an invalid request`() {
        val reply = call("POST", "/auth/kakao", mapOf("wrong" to 1))

        assertEquals(400, reply.status)
        assertEquals("INVALID_REQUEST", reply.code)
    }

    @Test
    fun `access token expires and refresh gives a new pair`() {
        val login = login()
        clock.advance(Duration.ofMinutes(31))
        assertEquals(401, call("GET", "/me", token = login.accessToken).status)

        val refreshed = call("POST", "/auth/refresh", mapOf("refreshToken" to login.refreshToken))

        assertEquals(200, refreshed.status)
        assertNotEquals(login.refreshToken, refreshed["refreshToken"].asString())
        assertEquals(200, call("GET", "/me", token = refreshed["accessToken"].asString()).status)
    }

    @Test
    fun `reusing a spent refresh token revokes the whole login`() {
        val login = login()
        val next = call("POST", "/auth/refresh", mapOf("refreshToken" to login.refreshToken))["refreshToken"].asString()

        assertEquals(401, call("POST", "/auth/refresh", mapOf("refreshToken" to login.refreshToken)).status)
        assertEquals(401, call("POST", "/auth/refresh", mapOf("refreshToken" to next)).status)
    }

    @Test
    fun `logout ends only that refresh token`() {
        val phone = login(kakaoId = 900_002)
        val tablet = login(kakaoId = 900_002)
        val body = mapOf("refreshToken" to phone.refreshToken)

        assertEquals(204, call("POST", "/auth/logout", body, phone.accessToken).status)
        assertEquals(401, call("POST", "/auth/refresh", body).status)
        assertEquals(200, call("POST", "/auth/refresh", mapOf("refreshToken" to tablet.refreshToken)).status)
    }

    @Test
    fun `refresh token expires after thirty days`() {
        val login = login()
        clock.advance(Duration.ofDays(30))

        assertEquals(401, call("POST", "/auth/refresh", mapOf("refreshToken" to login.refreshToken)).status)
    }
}
