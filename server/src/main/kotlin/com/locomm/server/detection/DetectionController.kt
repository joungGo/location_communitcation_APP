package com.locomm.server.detection

import com.locomm.server.account.User
import jakarta.validation.Valid
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Duration
import java.util.UUID

@RestController
@RequestMapping("/api/v1/detection")
class DetectionController(
    private val detection: DetectionService,
) {
    @PostMapping("/sessions")
    fun start(user: User): DetectionSessionResponse = DetectionSessionResponse.of(detection.start(user.id))

    @PostMapping("/sightings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun report(
        user: User,
        @Valid @RequestBody request: SightingsRequest,
    ) = detection.report(user.id, request.sessionId, request.tokens)

    @DeleteMapping("/sessions/current")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun stop(user: User) = detection.stop(user.id)
}

data class SightingsRequest(
    val sessionId: UUID,
    @field:Size(max = 500) val tokens: List<String>,
)

/** 휴대폰 시계가 틀려도 되게 시각 대신 "지금부터 몇 밀리초 뒤"로 준다. */
data class DetectionSessionResponse(
    val sessionId: UUID,
    val endsInMillis: Long,
    val tokens: List<ScheduledToken>,
) {
    data class ScheduledToken(
        val token: String,
        val startsInMillis: Long,
    )

    companion object {
        fun of(session: ActiveSession) =
            DetectionSessionResponse(
                sessionId = session.id,
                endsInMillis = Duration.between(session.startedAt, session.endsAt).toMillis(),
                tokens =
                    session.tokens.map {
                        ScheduledToken(it.value, Duration.between(session.startedAt, it.validFrom).toMillis())
                    },
            )
    }
}
