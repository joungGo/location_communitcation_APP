package com.locomm.server.identity

import com.locomm.server.account.Access
import com.locomm.server.account.Allow
import com.locomm.server.account.Gender
import com.locomm.server.account.User
import com.locomm.server.common.refuseInProduction
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.core.env.Environment
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** 개발용 본인인증. 앱의 '테스트 인증' 화면에서 고른 값을 업체가 준 것처럼 돌려준다. */
@Component
@ConditionalOnProperty("locomm.identity.provider", havingValue = "fake")
class FakeIdentityVerifier(
    environment: Environment,
) : IdentityVerifier {
    private val answers = ConcurrentHashMap<UUID, VerifiedIdentity>()

    init {
        environment.refuseInProduction("가짜 본인인증")
    }

    override val provider = "FAKE"

    override fun start(requestId: UUID): String? = null

    override fun complete(requestId: UUID): VerifiedIdentity? = answers.remove(requestId)

    fun answer(
        requestId: UUID,
        answer: FakeIdentityAnswer,
    ) {
        // 같은 이름·생년월일·성별은 같은 사람으로 보아 '이미 가입함'도 시험할 수 있게 한다.
        val ci = "fake:${answer.realName}:${answer.birthDate}:${answer.gender}"
        answers[requestId] = VerifiedIdentity(answer.realName, answer.birthDate, answer.gender, ci)
    }
}

data class FakeIdentityAnswer(
    @field:NotBlank val realName: String,
    val birthDate: LocalDate,
    val gender: Gender,
)

/** 업체 인증 창을 대신하는 개발용 요청. 가짜 본인인증이 꺼지면 이 주소도 없다. */
@RestController
@ConditionalOnProperty("locomm.identity.provider", havingValue = "fake")
class FakeIdentityController(
    private val verifier: FakeIdentityVerifier,
) {
    @PostMapping("/api/v1/dev/identity/verifications/{id}/answer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun answer(
        @Suppress("unused") @Allow(Access.ONBOARDING) user: User,
        @PathVariable id: UUID,
        @Valid @RequestBody answer: FakeIdentityAnswer,
    ) = verifier.answer(id, answer)
}
