package com.locomm.server.detection

import com.locomm.server.common.ApiException
import com.locomm.server.common.ErrorCode
import jakarta.annotation.PostConstruct
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import java.util.HexFormat
import java.util.UUID

@Service
class DetectionService(
    private val jdbc: JdbcClient,
    private val proximity: ProximityStore,
    private val clock: Clock,
) {
    private val random = SecureRandom()

    /** 근접 정보는 메모리에만 있어서 서버를 다시 켜면 진행 중이던 감지는 모두 끊긴다. 앱이 다시 켠다. */
    @PostConstruct
    fun closeLeftovers() {
        jdbc
            .sql("update detection_sessions set ended_at = :now, end_reason = 'LOST' where ended_at is null")
            .param("now", now())
            .update()
    }

    @Transactional
    fun start(userId: UUID): ActiveSession {
        // 같은 사람이 동시에 두 번 켜도 차례대로 처리한다.
        jdbc
            .sql("select id from users where id = :userId for update")
            .param("userId", userId)
            .query(UUID::class.java)
            .single()
        end(userId, EndReason.REPLACED)

        val startedAt = clock.instant()
        val session =
            ActiveSession(
                id = UUID.randomUUID(),
                userId = userId,
                tokens =
                    List(TOKEN_COUNT) {
                        val from = startedAt + TOKEN_LIFETIME.multipliedBy(it.toLong())
                        IssuedToken(newToken(), from, from + TOKEN_LIFETIME)
                    },
                startedAt = startedAt,
                endsAt = startedAt + TOKEN_LIFETIME.multipliedBy(TOKEN_COUNT.toLong()),
            )
        jdbc
            .sql("insert into detection_sessions (id, user_id, started_at) values (:id, :userId, :now)")
            .param("id", session.id)
            .param("userId", userId)
            .param("now", startedAt.atOffset(ZoneOffset.UTC))
            .update()
        proximity.open(session)
        return session
    }

    fun report(
        userId: UUID,
        sessionId: UUID,
        tokens: Collection<String>,
    ) {
        if (!proximity.report(userId, sessionId, tokens, clock.instant())) {
            throw ApiException(ErrorCode.DETECTION_NOT_ACTIVE)
        }
    }

    fun stop(userId: UUID) {
        proximity.close(userId)
        end(userId, EndReason.USER)
    }

    @Scheduled(fixedDelayString = "PT10S")
    fun expire() {
        proximity.expire(clock.instant()).forEach {
            jdbc
                .sql(
                    """
                    update detection_sessions set ended_at = :now, end_reason = :reason
                    where id = :id and ended_at is null
                    """,
                ).param("now", now())
                .param("reason", it.reason.name)
                .param("id", it.id)
                .update()
        }
    }

    private fun end(
        userId: UUID,
        reason: EndReason,
    ) {
        jdbc
            .sql(
                """
                update detection_sessions set ended_at = :now, end_reason = :reason
                where user_id = :userId and ended_at is null
                """,
            ).param("now", now())
            .param("reason", reason.name)
            .param("userId", userId)
            .update()
    }

    private fun newToken(): String = HexFormat.of().formatHex(ByteArray(TOKEN_BYTES).also(random::nextBytes))

    private fun now() = clock.instant().atOffset(ZoneOffset.UTC)

    private companion object {
        const val TOKEN_BYTES = 8
        const val TOKEN_COUNT = 8
        val TOKEN_LIFETIME: Duration = Duration.ofMinutes(15)
    }
}
