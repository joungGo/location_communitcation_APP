package com.locomm.server.common

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.core.env.Profiles
import java.time.Clock
import java.time.ZoneId
import java.util.Base64

val KOREA: ZoneId = ZoneId.of("Asia/Seoul")

@Configuration
class CommonConfig {
    @Bean
    fun clock(): Clock = Clock.systemUTC()
}

/** base64로 적은 32바이트 비밀 값들. */
@ConfigurationProperties("locomm.secrets")
class Secrets(
    jwt: String,
    realNameKey: String,
    ciHashKey: String,
) {
    val jwt = decode("jwt", jwt)
    val realNameKey = decode("real-name-key", realNameKey)
    val ciHashKey = decode("ci-hash-key", ciHashKey)

    private fun decode(
        name: String,
        value: String,
    ): ByteArray =
        Base64.getDecoder().decode(value).also {
            require(it.size == 32) { "locomm.secrets.$name 은 base64로 적은 32바이트여야 합니다" }
        }
}

/** 가짜 구현이 운영에서 켜지면 서버를 띄우지 않는다. */
fun Environment.refuseInProduction(what: String) {
    check(!acceptsProfiles(Profiles.of("prod"))) { "$what 은(는) 운영(prod)에서 쓸 수 없습니다" }
}
