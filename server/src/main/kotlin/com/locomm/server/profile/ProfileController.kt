package com.locomm.server.profile

import com.locomm.server.account.Access
import com.locomm.server.account.Allow
import com.locomm.server.account.Gender
import com.locomm.server.account.OnboardingStep
import com.locomm.server.account.User
import com.locomm.server.account.UserRepository
import com.locomm.server.common.ApiException
import com.locomm.server.common.ErrorCode
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.text.Normalizer
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID

data class Profile(
    val nickname: String,
    val gender: Gender,
    val mbti: String?,
)

data class ProfileUpdate(
    val nickname: String,
    val mbti: String?,
)

@Service
class ProfileService(
    private val jdbc: JdbcClient,
    private val users: UserRepository,
    private val clock: Clock,
) {
    @Transactional
    fun save(
        user: User,
        update: ProfileUpdate,
    ): Profile {
        if (user.onboardingStep < OnboardingStep.PROFILE) throw ApiException(ErrorCode.ONBOARDING_REQUIRED)
        // 성별은 요청으로 받지 않고 본인인증 값을 그대로 쓴다.
        jdbc
            .sql(
                """
                insert into profiles (user_id, nickname, gender, mbti, updated_at)
                select user_id, :nickname, gender, :mbti, :now from identity_verifications where user_id = :userId
                on conflict (user_id) do update
                set nickname = excluded.nickname, mbti = excluded.mbti, updated_at = excluded.updated_at
                """,
            ).param("userId", user.id)
            .param("nickname", validNickname(update.nickname))
            .param("mbti", update.mbti?.let(::validMbti))
            .param("now", clock.instant().atOffset(ZoneOffset.UTC))
            .update()
        users.advance(user.id, OnboardingStep.PROFILE, OnboardingStep.DONE)
        return find(user.id)
    }

    fun find(userId: UUID): Profile =
        jdbc
            .sql("select nickname, gender, mbti from profiles where user_id = :userId")
            .param("userId", userId)
            .query(Profile::class.java)
            .optional()
            .orElseThrow { ApiException(ErrorCode.NOT_FOUND) }

    private fun validNickname(raw: String): String {
        val nickname = Normalizer.normalize(raw, Normalizer.Form.NFC).trim()
        val length = nickname.codePointCount(0, nickname.length)
        // 보이지 않는 글자(\p{C})로 다른 사람과 똑같아 보이는 닉네임을 만들지 못하게 한다.
        if (length !in 2..10 || INVISIBLE.containsMatchIn(nickname)) throw ApiException(ErrorCode.INVALID_REQUEST)
        return nickname
    }

    private fun validMbti(raw: String): String = raw.takeIf(MBTI::matches) ?: throw ApiException(ErrorCode.INVALID_REQUEST)

    private companion object {
        val INVISIBLE = Regex("""\p{C}""")
        val MBTI = Regex("[EI][SN][TF][JP]")
    }
}

@RestController
@RequestMapping("/api/v1/me/profile")
class ProfileController(
    private val profiles: ProfileService,
) {
    @GetMapping
    fun get(user: User): Profile = profiles.find(user.id)

    @PutMapping
    fun put(
        @Allow(Access.ONBOARDING) user: User,
        @RequestBody update: ProfileUpdate,
    ): Profile = profiles.save(user, update)
}
