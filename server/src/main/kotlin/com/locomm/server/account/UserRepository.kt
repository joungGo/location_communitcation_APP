package com.locomm.server.account

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.time.Clock
import java.util.UUID

enum class UserStatus { ONBOARDING, ACTIVE, SUSPENDED, WITHDRAWN }

enum class OnboardingStep { IDENTITY, TERMS, PROFILE, DONE }

enum class Gender { FEMALE, MALE }

data class User(
    val id: UUID,
    val status: UserStatus,
    val onboardingStep: OnboardingStep,
)

@Repository
class UserRepository(
    private val jdbc: JdbcClient,
    private val clock: Clock,
) {
    fun find(id: UUID): User? =
        jdbc
            .sql("select id, status, onboarding_step from users where id = :id")
            .param("id", id)
            .query(User::class.java)
            .optional()
            .orElse(null)

    /** 처음 보는 카카오 사용자면 '가입 중'으로 만든다. 같은 사람이 동시에 두 번 로그인해도 한 줄이다. */
    fun findOrCreateByKakaoId(kakaoUserId: Long): User =
        jdbc
            .sql(
                """
                insert into users (id, kakao_user_id, status, onboarding_step, created_at)
                values (:id, :kakaoUserId, 'ONBOARDING', 'IDENTITY', :now)
                on conflict (kakao_user_id) do update set kakao_user_id = excluded.kakao_user_id
                returning id, status, onboarding_step
                """,
            ).param("id", UUID.randomUUID())
            .param("kakaoUserId", kakaoUserId)
            .param("now", clock.instant().atOffset(java.time.ZoneOffset.UTC))
            .query(User::class.java)
            .single()

    /** 지금 [from] 단계일 때만 [to]로 넘긴다. 마지막 단계를 마치면 정상 사용자가 된다. */
    fun advance(
        id: UUID,
        from: OnboardingStep,
        to: OnboardingStep,
    ): Boolean =
        jdbc
            .sql(
                """
                update users
                set onboarding_step = :to, status = case when :to = 'DONE' then 'ACTIVE' else status end
                where id = :id and onboarding_step = :from and status = 'ONBOARDING'
                """,
            ).param("id", id)
            .param("from", from.name)
            .param("to", to.name)
            .update() == 1
}
