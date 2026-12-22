package com.locomm.server.auth

import com.locomm.server.common.ApiException
import com.locomm.server.common.ErrorCode
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID

@ConfigurationProperties("locomm.auth")
data class AuthProperties(
    val accessTokenTtl: Duration,
    val refreshTokenTtl: Duration,
)

data class TokenPair(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long,
)

@Service
class TokenService(
    private val jdbc: JdbcClient,
    private val encoder: JwtEncoder,
    private val properties: AuthProperties,
    private val clock: Clock,
) {
    private val random = SecureRandom()

    fun issue(userId: UUID): TokenPair {
        val now = clock.instant()
        val claims =
            JwtClaimsSet
                .builder()
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now + properties.accessTokenTtl)
                .build()
        val header = JwsHeader.with(MacAlgorithm.HS256).build()
        val accessToken = encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue

        val refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
        jdbc
            .sql(
                """
                insert into refresh_tokens (token_hash, user_id, created_at, expires_at)
                values (:hash, :userId, :now, :expiresAt)
                """,
            ).param("hash", hash(refreshToken))
            .param("userId", userId)
            .param("now", now.atOffset(ZoneOffset.UTC))
            .param("expiresAt", (now + properties.refreshTokenTtl).atOffset(ZoneOffset.UTC))
            .update()
        return TokenPair(accessToken, refreshToken, properties.accessTokenTtl.seconds)
    }

    /**
     * 리프레시 토큰은 한 번만 쓸 수 있다. 이미 쓴 토큰이 다시 오면 훔친 것일 수 있으므로 그 사람의 토큰을 모두 버린다.
     * 예외를 던져도 버린 것이 되돌아가지 않게 트랜잭션으로 묶지 않는다.
     */
    fun refresh(refreshToken: String): TokenPair {
        val now = clock.instant().atOffset(ZoneOffset.UTC)
        val userId =
            jdbc
                .sql(
                    """
                    update refresh_tokens set revoked_at = :now
                    where token_hash = :hash and revoked_at is null and expires_at > :now
                    returning user_id
                    """,
                ).param("hash", hash(refreshToken))
                .param("now", now)
                .query(UUID::class.java)
                .optional()
                .orElse(null)
        if (userId != null) return issue(userId)

        jdbc
            .sql(
                """
                update refresh_tokens set revoked_at = :now
                where revoked_at is null
                  and user_id = (select user_id from refresh_tokens where token_hash = :hash and revoked_at is not null)
                """,
            ).param("hash", hash(refreshToken))
            .param("now", now)
            .update()
        throw ApiException(ErrorCode.UNAUTHORIZED)
    }

    fun revoke(
        userId: UUID,
        refreshToken: String,
    ) {
        // 스스로 로그아웃한 토큰은 지운다. 남겨 두면 나중에 다시 왔을 때 도난으로 잘못 본다.
        jdbc
            .sql("delete from refresh_tokens where token_hash = :hash and user_id = :userId")
            .param("hash", hash(refreshToken))
            .param("userId", userId)
            .update()
    }

    private fun hash(token: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
}
