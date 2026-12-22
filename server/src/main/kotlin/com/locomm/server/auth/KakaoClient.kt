package com.locomm.server.auth

import com.fasterxml.jackson.annotation.JsonProperty
import com.locomm.server.common.ApiException
import com.locomm.server.common.ErrorCode
import com.locomm.server.common.refuseInProduction
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.core.env.Environment
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.body

/** 가입 화면(S04) 기본값으로만 쓰는 정보와 카카오 회원번호. */
data class KakaoUser(
    val id: Long,
    val nickname: String?,
    val photoUrl: String?,
)

interface KakaoClient {
    /** 카카오에 직접 물어 토큰 주인을 확인한다. 앱이 말하는 카카오 ID는 믿지 않는다. */
    fun verify(accessToken: String): KakaoUser
}

@ConfigurationProperties("locomm.kakao")
data class KakaoProperties(
    val appId: Long,
)

/** https://developers.kakao.com/docs/latest/ko/kakaologin/rest-api */
@Component
@ConditionalOnProperty("locomm.kakao.mode", havingValue = "real")
class HttpKakaoClient(
    builder: RestClient.Builder,
    private val properties: KakaoProperties,
) : KakaoClient {
    private val client = builder.baseUrl("https://kapi.kakao.com").build()

    override fun verify(accessToken: String): KakaoUser {
        // 다른 카카오 앱에서 받은 토큰으로 우리 앱에 로그인하는 것을 막는다.
        val token = get<TokenInfo>("/v1/user/access_token_info", accessToken)
        if (token.appId != properties.appId) throw ApiException(ErrorCode.KAKAO_TOKEN_INVALID)

        val me = get<UserInfo>("/v2/user/me?secure_resource=true", accessToken)
        if (me.id != token.id) throw ApiException(ErrorCode.KAKAO_TOKEN_INVALID)
        val profile = me.account?.profile
        return KakaoUser(me.id, profile?.nickname, profile?.photoUrl)
    }

    private inline fun <reified T : Any> get(
        path: String,
        accessToken: String,
    ): T =
        try {
            client
                .get()
                .uri(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
                .retrieve()
                .body<T>()
                ?: throw ApiException(ErrorCode.KAKAO_UNAVAILABLE)
        } catch (e: HttpClientErrorException) {
            val invalid = e.statusCode.value() in setOf(400, 401)
            throw ApiException(if (invalid) ErrorCode.KAKAO_TOKEN_INVALID else ErrorCode.KAKAO_UNAVAILABLE, e)
        } catch (e: RestClientException) {
            throw ApiException(ErrorCode.KAKAO_UNAVAILABLE, e)
        }

    private data class TokenInfo(
        val id: Long,
        @param:JsonProperty("app_id") val appId: Long,
    )

    private data class UserInfo(
        val id: Long,
        @param:JsonProperty("kakao_account") val account: Account?,
    )

    private data class Account(
        val profile: Profile?,
    )

    private data class Profile(
        val nickname: String?,
        @param:JsonProperty("profile_image_url") val photoUrl: String?,
    )
}

/** 개발용. `fake-1` 같은 토큰을 카카오 회원번호 1로 본다. */
@Component
@ConditionalOnProperty("locomm.kakao.mode", havingValue = "fake")
class FakeKakaoClient(
    environment: Environment,
) : KakaoClient {
    init {
        environment.refuseInProduction("가짜 카카오 로그인")
    }

    override fun verify(accessToken: String): KakaoUser {
        val id =
            accessToken.removePrefix("fake-").takeIf { it != accessToken }?.toLongOrNull()
                ?: throw ApiException(ErrorCode.KAKAO_TOKEN_INVALID)
        return KakaoUser(id, "테스트$id", null)
    }
}
