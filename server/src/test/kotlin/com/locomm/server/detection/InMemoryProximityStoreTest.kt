package com.locomm.server.detection

import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InMemoryProximityStoreTest {
    private val store = InMemoryProximityStore()
    private val start = Instant.parse("2026-12-22T03:00:00Z")
    private val a = open("a")
    private val b = open("b")

    private fun at(seconds: Long): Instant = start.plusSeconds(seconds)

    /** 100초짜리 토큰 두 개로 200초 동안 켠다. */
    private fun open(
        name: String,
        userId: UUID = UUID.randomUUID(),
        from: Instant = start,
    ): ActiveSession {
        val tokens =
            List(2) { IssuedToken("$name$it", from.plusSeconds(100L * it), from.plusSeconds(100L * (it + 1))) }
        return ActiveSession(UUID.randomUUID(), userId, tokens, from, from.plusSeconds(200)).also(store::open)
    }

    private fun ActiveSession.hears(
        vararg tokens: String,
        at: Instant,
    ) = store.report(userId, id, tokens.toList(), at)

    @Test
    fun `one side hearing the other is enough for both`() {
        assertTrue(a.hears("b0", at = at(10)))

        assertEquals(setOf(b.userId), store.nearby(a.userId, at(10)))
        assertEquals(setOf(a.userId), store.nearby(b.userId, at(10)))
    }

    @Test
    fun `forgets a pair sixty seconds after it was last heard`() {
        a.hears("b0", at = at(10))
        a.hears(at = at(40))
        b.hears(at = at(40))

        assertEquals(setOf(b.userId), store.nearby(a.userId, at(69)))
        assertEquals(emptySet(), store.nearby(a.userId, at(70)))
    }

    @Test
    fun `turning detection off removes the person at once`() {
        a.hears("b0", at = at(10))
        store.close(b.userId)

        assertEquals(emptySet(), store.nearby(a.userId, at(10)))
        assertFalse(b.hears("a0", at = at(11)))
        // 꺼진 사람의 토큰이 뒤늦게 들려도 다시 나타나지 않는다.
        a.hears("b0", at = at(12))
        assertEquals(emptySet(), store.nearby(a.userId, at(12)))
    }

    @Test
    fun `a phone that stops reporting is gone within a minute`() {
        a.hears("b0", at = at(50))

        assertEquals(setOf(b.userId), store.nearby(a.userId, at(59)))
        assertEquals(emptySet(), store.nearby(a.userId, at(60)))
        assertEquals(listOf(EndedSession(b.id, EndReason.LOST)), store.expire(at(60)))
        assertFalse(b.hears("a0", at = at(61)))
    }

    @Test
    fun `ends at the time limit even while reporting`() {
        a.hears(at = at(59))
        a.hears(at = at(118))
        a.hears(at = at(177))

        assertFalse(a.hears("b1", at = at(200)))
        assertTrue(EndedSession(a.id, EndReason.TIME_LIMIT) in store.expire(at(200)))
    }

    @Test
    fun `ignores unknown tokens, my own token and tokens outside their time`() {
        a.hears("zz", "a0", "b1", at = at(10))
        assertEquals(emptySet(), store.nearby(a.userId, at(10)))

        // 60초 여유 안이면 받는다.
        a.hears("b1", at = at(40))
        assertEquals(setOf(b.userId), store.nearby(a.userId, at(40)))
    }

    @Test
    fun `restarting drops the old session and its tokens`() {
        val again = open("a-new", userId = a.userId, from = at(20))

        assertFalse(a.hears("b0", at = at(21)))
        b.hears("a0", at = at(21))
        assertEquals(emptySet(), store.nearby(b.userId, at(21)))
        assertTrue(again.hears("b0", at = at(22)))
        assertEquals(setOf(a.userId), store.nearby(b.userId, at(22)))
    }
}
