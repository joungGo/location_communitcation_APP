package com.locomm.server.detection

import com.locomm.server.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.time.Duration
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DetectionFlowTest : IntegrationTest() {
    @Autowired
    lateinit var detection: DetectionService

    private inner class Phone(
        nickname: String,
        gender: String = "MALE",
    ) {
        val token = signUp(nickname, gender)
        val userId: UUID = UUID.fromString(call("GET", "/me", token = token)["id"].asString())
        lateinit var session: Reply

        val beacon: String get() = session["tokens"][0]["token"].asString()

        fun turnOn() = apply { session = call("POST", "/detection/sessions", token = token) }

        fun hears(vararg others: Phone): Reply {
            val body = mapOf("sessionId" to session["sessionId"].asString(), "tokens" to others.map { it.beacon })
            return call("POST", "/detection/sightings", body, token)
        }

        fun nearby() = call("GET", "/nearby", token = token)

        fun names() = nearby()["people"].asIterable().map { it["nickname"].asString() }

        fun lastEndReason(): String? =
            jdbc
                .sql("select end_reason from detection_sessions where user_id = :id order by started_at desc limit 1")
                .param("id", userId)
                .query { rs, _ -> rs.getString(1) ?: "OPEN" }
                .single()
    }

    @Test
    fun `session hands out eight tokens covering two hours`() {
        val session = Phone("하나").turnOn().session

        assertEquals(Duration.ofHours(2).toMillis(), session["endsInMillis"].asLong())
        val starts = session["tokens"].asIterable().map { it["startsInMillis"].asLong() }
        assertEquals(List(8) { Duration.ofMinutes(15L * it).toMillis() }, starts)
        assertTrue(session["tokens"].all { it["token"].asString().matches(Regex("[0-9a-f]{16}")) })
    }

    @Test
    fun `two phones see each other and turning off removes one at once`() {
        val me = Phone("나무").turnOn()
        val bada = Phone("바다", gender = "FEMALE").turnOn()
        val gaeul = Phone("가을").turnOn()

        assertEquals(204, me.hears(bada, gaeul).status)

        assertEquals(listOf("가을", "바다"), me.names())
        assertEquals(listOf("나무"), bada.names())
        val fields = me.nearby()["people"][0].propertyNames().toSet()
        assertEquals(setOf("userId", "nickname", "gender"), fields)

        assertEquals(204, call("DELETE", "/detection/sessions/current", token = bada.token).status)
        assertEquals(listOf("가을"), me.names())
        assertFalse(bada.nearby()["detecting"].asBoolean())
        assertEquals("USER", bada.lastEndReason())
    }

    @Test
    fun `suspended people disappear from the list and lose access`() {
        val me = Phone("나무").turnOn()
        val other = Phone("바다").turnOn()
        me.hears(other)
        jdbc.sql("update users set status = 'SUSPENDED' where id = :id").param("id", other.userId).update()

        assertEquals(emptyList(), me.names())
        assertEquals("ACCOUNT_SUSPENDED", other.nearby().code)
        assertEquals("SUSPENDED", call("GET", "/me", token = other.token)["status"].asString())
    }

    @Test
    fun `a silent phone is closed as lost and must start again`() {
        val phone = Phone("나무").turnOn()
        clock.advance(Duration.ofSeconds(61))
        detection.expire()

        assertEquals("DETECTION_NOT_ACTIVE", phone.hears().code)
        assertEquals("LOST", phone.lastEndReason())
        assertEquals(204, phone.turnOn().hears().status)
    }

    @Test
    fun `turning on twice keeps only the newer session`() {
        val phone = Phone("나무").turnOn()
        val old = phone.session["sessionId"].asString()
        clock.advance(Duration.ofSeconds(1))
        phone.turnOn()

        val stale = mapOf("sessionId" to old, "tokens" to emptyList<String>())
        assertEquals("DETECTION_NOT_ACTIVE", call("POST", "/detection/sightings", stale, phone.token).code)
        assertEquals(204, phone.hears().status)
        assertEquals("OPEN", phone.lastEndReason())
    }
}
