package com.locomm.server

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicLong

/** 실제 PostgreSQL 컨테이너와 가짜 카카오·본인인증으로 서버 전체를 띄운다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(LocalDatabase::class, TestBeans::class)
abstract class IntegrationTest {
    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var mapper: ObjectMapper

    @Autowired
    lateinit var clock: MutableClock

    @Autowired
    lateinit var jdbc: JdbcClient

    data class Reply(
        val status: Int,
        val body: JsonNode?,
    ) {
        val code: String? get() = body?.get("code")?.asString()

        operator fun get(field: String): JsonNode = checkNotNull(body?.get(field)) { "$field 이(가) 없다: $body" }
    }

    fun call(
        method: String,
        path: String,
        body: Any? = null,
        token: String? = null,
    ): Reply {
        val request =
            MockMvcRequestBuilders.request(
                HttpMethod
                    .valueOf(method),
                "/api/v1$path",
            )
        if (token != null) request.header("Authorization", "Bearer $token")
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body))
        val response = mockMvc.perform(request).andReturn().response
        val text = response.getContentAsString(Charsets.UTF_8)
        return Reply(response.status, text.takeIf { it.isNotEmpty() }?.let(mapper::readTree))
    }

    fun login(kakaoId: Long = nextKakaoId.incrementAndGet()): Reply = call("POST", "/auth/kakao", mapOf("accessToken" to "fake-$kakaoId"))

    val Reply.accessToken: String get() = this["tokens"]["accessToken"].asString()
    val Reply.refreshToken: String get() = this["tokens"]["refreshToken"].asString()

    fun verifyIdentity(
        token: String,
        realName: String = "김민준${nextKakaoId.incrementAndGet()}",
        birthDate: String = "2001-05-14",
        gender: String = "MALE",
    ): Reply {
        val id = call("POST", "/identity/verifications", token = token)["id"].asString()
        val answer = mapOf("realName" to realName, "birthDate" to birthDate, "gender" to gender)
        check(call("POST", "/dev/identity/verifications/$id/answer", answer, token).status == 204)
        return call("POST", "/identity/verifications/$id/complete", token = token)
    }

    fun agreeToTerms(token: String): Reply =
        call("POST", "/terms/agreements", mapOf("agreements" to call("GET", "/terms", token = token).body), token)

    /** 가입을 끝낸 사용자를 만들고 액세스 토큰을 돌려준다. */
    fun signUp(
        nickname: String,
        gender: String = "MALE",
    ): String {
        val token = login().accessToken
        check(verifyIdentity(token, gender = gender).status == 204)
        check(agreeToTerms(token).status == 204)
        check(call("PUT", "/me/profile", mapOf("nickname" to nickname), token).status == 200)
        return token
    }

    private companion object {
        val nextKakaoId = AtomicLong()
    }
}

class MutableClock(
    @Volatile var now: Instant,
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = fixed(now, zone)

    override fun instant(): Instant = now

    fun advance(duration: Duration) {
        now += duration
    }
}

@TestConfiguration(proxyBeanMethods = false)
class LocalDatabase {
    @Bean
    @ServiceConnection
    fun postgres() = PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
}

@TestConfiguration(proxyBeanMethods = false)
class TestBeans {
    @Bean
    @Primary
    fun mutableClock() = MutableClock(Instant.parse("2026-12-22T03:00:00Z"))
}
