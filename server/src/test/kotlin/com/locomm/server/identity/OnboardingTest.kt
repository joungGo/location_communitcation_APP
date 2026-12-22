package com.locomm.server.identity

import com.locomm.server.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.mock.env.MockEnvironment
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class OnboardingTest : IntegrationTest() {
    @Autowired
    lateinit var crypto: IdentityCrypto

    private fun step(token: String) = call("GET", "/me", token = token)["onboardingStep"].asString()

    @Test
    fun `walks through every step and ends as an active user`() {
        val token = login().accessToken
        assertEquals(204, verifyIdentity(token, gender = "FEMALE").status)
        assertEquals("TERMS", step(token))
        assertEquals(204, agreeToTerms(token).status)
        assertEquals("PROFILE", step(token))

        val saved = call("PUT", "/me/profile", mapOf("nickname" to " 바람 ", "mbti" to "INFP"), token)

        assertEquals("바람", saved["nickname"].asString())
        assertEquals("FEMALE", saved["gender"].asString())
        assertEquals("ACTIVE", call("GET", "/me", token = token)["status"].asString())
        assertEquals(saved.body, call("GET", "/me/profile", token = token).body)
    }

    @Test
    fun `steps cannot be skipped`() {
        val token = login().accessToken

        assertEquals("ONBOARDING_REQUIRED", agreeToTerms(token).code)
        assertEquals("ONBOARDING_REQUIRED", call("PUT", "/me/profile", mapOf("nickname" to "바람"), token).code)
        assertEquals("ONBOARDING_REQUIRED", call("POST", "/detection/sessions", token = token).code)
    }

    @Test
    fun `the day before the nineteenth birthday in Korea is underage and nothing is stored`() {
        // 한국 시간으로 12월 23일 0시 직전. UTC 날짜로 세면 하루가 어긋난다.
        clock.now = Instant.parse("2026-12-22T14:59:59Z")
        val token = login().accessToken
        val userId = UUID.fromString(call("GET", "/me", token = token)["id"].asString())

        val reply = verifyIdentity(token, birthDate = "2007-12-23")

        assertEquals("UNDERAGE", reply.code)
        assertEquals("IDENTITY", step(token))
        listOf("identity_verifications", "identity_verification_requests").forEach {
            val rows =
                jdbc
                    .sql("select count(*) from $it where user_id = :id")
                    .param("id", userId)
                    .query(Int::class.java)
                    .single()
            assertEquals(0, rows, it)
        }

        clock.now = Instant.parse("2026-12-22T15:00:00Z")
        assertEquals(204, verifyIdentity(token, birthDate = "2007-12-23").status)
    }

    @Test
    fun `one person cannot open a second account`() {
        assertEquals(204, verifyIdentity(login().accessToken, realName = "한사람").status)

        val second = login().accessToken
        assertEquals("ALREADY_REGISTERED", verifyIdentity(second, realName = "한사람").code)
        assertEquals("IDENTITY", step(second))
    }

    @Test
    fun `verification must be finished by the person who started it`() {
        val owner = login().accessToken
        val id = call("POST", "/identity/verifications", token = owner)["id"].asString()

        assertEquals(
            "IDENTITY_NOT_COMPLETED",
            call("POST", "/identity/verifications/$id/complete", token = owner).code,
        )
        assertEquals(
            "NOT_FOUND",
            call("POST", "/identity/verifications/$id/complete", token = login().accessToken).code,
        )
    }

    @Test
    fun `real name is stored encrypted and only opens for its owner`() {
        val token = login().accessToken
        verifyIdentity(token, realName = "홍길동")
        val userId = UUID.fromString(call("GET", "/me", token = token)["id"].asString())
        val stored =
            jdbc
                .sql("select real_name_encrypted from identity_verifications where user_id = :id")
                .param("id", userId)
                .query(ByteArray::class.java)
                .single()

        assertFalse(String(stored).contains("홍길동"))
        assertEquals("홍길동", crypto.decryptName(userId, stored))
        assertFailsWith<javax.crypto.AEADBadTagException> { crypto.decryptName(UUID.randomUUID(), stored) }
    }

    @Test
    fun `terms must match the current required versions`() {
        val token = login().accessToken
        verifyIdentity(token)
        val old =
            listOf(mapOf("type" to "SERVICE", "version" to "0"), mapOf("type" to "PRIVACY", "version" to "1"))

        assertEquals("INVALID_REQUEST", call("POST", "/terms/agreements", mapOf("agreements" to old), token).code)
        val partial = mapOf("agreements" to old.drop(1))
        assertEquals("INVALID_REQUEST", call("POST", "/terms/agreements", partial, token).code)
        assertEquals("TERMS", step(token))
    }

    @Test
    fun `rejects bad nicknames and mbti`() {
        val token = signUp("바람")

        listOf("가", "열한글자가넘는닉네임이다", "바\u200B람", "   ").forEach {
            assertEquals("INVALID_REQUEST", call("PUT", "/me/profile", mapOf("nickname" to it), token).code, it)
        }
        val badMbti = mapOf("nickname" to "바람", "mbti" to "ABCD")
        assertEquals("INVALID_REQUEST", call("PUT", "/me/profile", badMbti, token).code)
    }

    @Test
    fun `fake identity refuses to start in production`() {
        val production = MockEnvironment().apply { setActiveProfiles("prod", "local") }

        assertFailsWith<IllegalStateException> { FakeIdentityVerifier(production) }
    }
}
