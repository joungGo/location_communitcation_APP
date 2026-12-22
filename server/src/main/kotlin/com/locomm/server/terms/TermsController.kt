package com.locomm.server.terms

import com.locomm.server.account.Access
import com.locomm.server.account.Allow
import com.locomm.server.account.OnboardingStep
import com.locomm.server.account.User
import com.locomm.server.account.UserRepository
import com.locomm.server.common.ApiException
import com.locomm.server.common.ErrorCode
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Clock
import java.time.ZoneOffset

enum class TermsType { SERVICE, PRIVACY, LOCATION }

data class Terms(
    val type: TermsType,
    val version: String,
)

data class TermsAgreement(
    val agreements: List<Terms>,
)

@ConfigurationProperties("locomm.terms")
data class TermsProperties(
    val required: Map<TermsType, String>,
) {
    val current = required.map { (type, version) -> Terms(type, version) }
}

@Service
class TermsService(
    private val jdbc: JdbcClient,
    private val users: UserRepository,
    private val properties: TermsProperties,
    private val clock: Clock,
) {
    @Transactional
    fun agree(
        user: User,
        agreements: List<Terms>,
    ) {
        if (user.onboardingStep == OnboardingStep.IDENTITY) throw ApiException(ErrorCode.ONBOARDING_REQUIRED)
        // 지금 보여 주는 필수 약관 전부에, 그 버전 그대로 동의해야 한다.
        if (agreements.toSet() != properties.current.toSet()) throw ApiException(ErrorCode.INVALID_REQUEST)
        properties.current.forEach {
            jdbc
                .sql(
                    """
                    insert into terms_agreements (user_id, terms_type, version, agreed_at)
                    values (:userId, :type, :version, :now)
                    on conflict do nothing
                    """,
                ).param("userId", user.id)
                .param("type", it.type.name)
                .param("version", it.version)
                .param("now", clock.instant().atOffset(ZoneOffset.UTC))
                .update()
        }
        users.advance(user.id, OnboardingStep.TERMS, OnboardingStep.PROFILE)
    }
}

@RestController
@RequestMapping("/api/v1/terms")
class TermsController(
    private val terms: TermsService,
    private val properties: TermsProperties,
) {
    @GetMapping
    fun current(): List<Terms> = properties.current

    @PostMapping("/agreements")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun agree(
        @Allow(Access.ONBOARDING) user: User,
        @RequestBody request: TermsAgreement,
    ) = terms.agree(user, request.agreements)
}
