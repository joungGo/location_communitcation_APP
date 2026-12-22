package com.locomm.server.identity

import com.locomm.server.account.OnboardingStep
import com.locomm.server.account.User
import com.locomm.server.account.UserRepository
import com.locomm.server.common.ApiException
import com.locomm.server.common.ErrorCode
import com.locomm.server.common.KOREA
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

data class StartedVerification(
    val id: UUID,
    val provider: String,
    val url: String?,
)

@Service
class IdentityService(
    private val jdbc: JdbcClient,
    private val transaction: TransactionTemplate,
    private val users: UserRepository,
    private val verifier: IdentityVerifier,
    private val crypto: IdentityCrypto,
    private val clock: Clock,
) {
    fun start(user: User): StartedVerification {
        requireIdentityStep(user)
        val id = UUID.randomUUID()
        val url = verifier.start(id)
        jdbc
            .sql("insert into identity_verification_requests (id, user_id, created_at) values (:id, :userId, :now)")
            .param("id", id)
            .param("userId", user.id)
            .param("now", now())
            .update()
        return StartedVerification(id, verifier.provider, url)
    }

    fun complete(
        user: User,
        requestId: UUID,
    ) {
        requireIdentityStep(user)
        val mine =
            jdbc
                .sql("select count(*) from identity_verification_requests where id = :id and user_id = :userId")
                .param("id", requestId)
                .param("userId", user.id)
                .query(Int::class.java)
                .single() == 1
        if (!mine) throw ApiException(ErrorCode.NOT_FOUND)

        val identity = verifier.complete(requestId) ?: throw ApiException(ErrorCode.IDENTITY_NOT_COMPLETED)
        deleteRequests(user.id)
        // 만 19세 미만이면 인증 정보를 저장하지 않고 여기서 끝낸다.
        if (!isAdult(identity.birthDate)) throw ApiException(ErrorCode.UNDERAGE)
        try {
            transaction.executeWithoutResult { save(user.id, identity) }
        } catch (e: DuplicateKeyException) {
            throw ApiException(ErrorCode.ALREADY_REGISTERED, e)
        }
    }

    private fun save(
        userId: UUID,
        identity: VerifiedIdentity,
    ) {
        if (!users.advance(userId, OnboardingStep.IDENTITY, OnboardingStep.TERMS)) {
            throw ApiException(ErrorCode.ONBOARDING_REQUIRED)
        }
        jdbc
            .sql(
                """
                insert into identity_verifications
                    (user_id, provider, ci_hash, real_name_encrypted, birth_date, gender, verified_at)
                values (:userId, :provider, :ciHash, :realName, :birthDate, :gender, :now)
                """,
            ).param("userId", userId)
            .param("provider", verifier.provider)
            .param("ciHash", crypto.hashCi(identity.ci))
            .param("realName", crypto.encryptName(userId, identity.realName))
            .param("birthDate", identity.birthDate)
            .param("gender", identity.gender.name)
            .param("now", now())
            .update()
    }

    private fun deleteRequests(userId: UUID) {
        jdbc
            .sql("delete from identity_verification_requests where user_id = :userId")
            .param("userId", userId)
            .update()
    }

    private fun isAdult(birthDate: LocalDate): Boolean = !birthDate.plusYears(ADULT_AGE).isAfter(LocalDate.now(clock.withZone(KOREA)))

    private fun requireIdentityStep(user: User) {
        if (user.onboardingStep != OnboardingStep.IDENTITY) throw ApiException(ErrorCode.ONBOARDING_REQUIRED)
    }

    private fun now() = clock.instant().atOffset(ZoneOffset.UTC)

    private companion object {
        const val ADULT_AGE = 19L
    }
}
