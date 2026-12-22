package com.locomm.server.detection

import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** 앱이 [validFrom]부터 [validUntil]까지 블루투스로 내보내는 토큰. */
data class IssuedToken(
    val value: String,
    val validFrom: Instant,
    val validUntil: Instant,
)

data class ActiveSession(
    val id: UUID,
    val userId: UUID,
    val tokens: List<IssuedToken>,
    val startedAt: Instant,
    val endsAt: Instant,
)

enum class EndReason { USER, TIME_LIMIT, LOST, SUSPENDED, REPLACED }

data class EndedSession(
    val id: UUID,
    val reason: EndReason,
)

/**
 * 누가 감지 중이고 누구와 가까이 있는지. DB에 적지 않고 잠깐만 들고 있는다.
 * 서버를 두 대 이상 띄우게 되면 이 인터페이스 뒤를 Redis로 바꾼다.
 */
interface ProximityStore {
    /** 같은 사람의 이전 감지는 버린다. */
    fun open(session: ActiveSession)

    fun close(userId: UUID)

    /** 들은 토큰을 기록한다. 이 감지가 이미 끝났으면 false. */
    fun report(
        userId: UUID,
        sessionId: UUID,
        tokens: Collection<String>,
        now: Instant,
    ): Boolean

    fun isDetecting(
        userId: UUID,
        now: Instant,
    ): Boolean

    /** 지금 가까이 있는 사람. 둘 중 한쪽이라도 감지가 끝났으면 넣지 않는다. */
    fun nearby(
        userId: UUID,
        now: Instant,
    ): Set<UUID>

    /** 시간이 다 됐거나 보고가 끊긴 감지를 버리고 알려 준다. */
    fun expire(now: Instant): List<EndedSession>
}

@Component
class InMemoryProximityStore : ProximityStore {
    private class Entry(
        val session: ActiveSession,
        var lastReportAt: Instant,
    )

    private data class UserPair(
        val low: UUID,
        val high: UUID,
    ) {
        fun other(userId: UUID): UUID? =
            when (userId) {
                low -> high
                high -> low
                else -> null
            }
    }

    private val lock = Any()
    private val sessions = mutableMapOf<UUID, Entry>()
    private val owners = mutableMapOf<String, Pair<UUID, IssuedToken>>()
    private val lastHeardAt = mutableMapOf<UserPair, Instant>()

    override fun open(session: ActiveSession) =
        synchronized(lock) {
            remove(session.userId)
            sessions[session.userId] = Entry(session, session.startedAt)
            session.tokens.forEach { owners[it.value] = session.userId to it }
        }

    override fun close(userId: UUID) = synchronized(lock) { remove(userId) }

    override fun report(
        userId: UUID,
        sessionId: UUID,
        tokens: Collection<String>,
        now: Instant,
    ): Boolean =
        synchronized(lock) {
            val entry = alive(userId, now)?.takeIf { it.session.id == sessionId } ?: return false
            entry.lastReportAt = now
            tokens
                .mapNotNull { owners[it] }
                .filter { (_, token) -> token.isValidAt(now) }
                .map { (owner, _) -> owner }
                .filter { it != userId && alive(it, now) != null }
                .forEach { lastHeardAt[pairOf(userId, it)] = now }
            true
        }

    override fun isDetecting(
        userId: UUID,
        now: Instant,
    ): Boolean = synchronized(lock) { alive(userId, now) != null }

    override fun nearby(
        userId: UUID,
        now: Instant,
    ): Set<UUID> =
        synchronized(lock) {
            if (alive(userId, now) == null) return emptySet()
            lastHeardAt
                .filterValues { it + FORGET_AFTER > now }
                .keys
                .mapNotNull { it.other(userId) }
                .filterTo(mutableSetOf()) { alive(it, now) != null }
        }

    override fun expire(now: Instant): List<EndedSession> =
        synchronized(lock) {
            lastHeardAt.values.removeAll { it + FORGET_AFTER <= now }
            sessions.values
                .filter { alive(it.session.userId, now) == null }
                .map {
                    remove(it.session.userId)
                    val reason = if (now >= it.session.endsAt) EndReason.TIME_LIMIT else EndReason.LOST
                    EndedSession(it.session.id, reason)
                }
        }

    private fun alive(
        userId: UUID,
        now: Instant,
    ): Entry? = sessions[userId]?.takeIf { now < it.session.endsAt && now < it.lastReportAt + FORGET_AFTER }

    private fun remove(userId: UUID) {
        val entry = sessions.remove(userId) ?: return
        entry.session.tokens.forEach { owners.remove(it.value) }
        lastHeardAt.keys.removeAll { it.other(userId) != null }
    }

    /** 앱은 최근 30초에 들은 것을 모아 보내므로 막 바뀐 토큰이 조금 늦게 올 수 있다. */
    private fun IssuedToken.isValidAt(now: Instant) = now >= validFrom - TOKEN_GRACE && now < validUntil + TOKEN_GRACE

    private fun pairOf(
        a: UUID,
        b: UUID,
    ) = if (a < b) UserPair(a, b) else UserPair(b, a)

    private companion object {
        val FORGET_AFTER: Duration = Duration.ofSeconds(60)
        val TOKEN_GRACE: Duration = Duration.ofSeconds(60)
    }
}
