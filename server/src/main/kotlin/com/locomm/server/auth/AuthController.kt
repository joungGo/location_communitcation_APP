package com.locomm.server.auth

import com.locomm.server.account.Access
import com.locomm.server.account.Allow
import com.locomm.server.account.User
import com.locomm.server.account.UserRepository
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val kakao: KakaoClient,
    private val users: UserRepository,
    private val tokens: TokenService,
) {
    @PostMapping("/kakao")
    fun login(
        @Valid @RequestBody request: KakaoLoginRequest,
    ): LoginResponse {
        val kakaoUser = kakao.verify(request.accessToken)
        val user = users.findOrCreateByKakaoId(kakaoUser.id)
        return LoginResponse(tokens.issue(user.id), user, kakaoUser.nickname, kakaoUser.photoUrl)
    }

    @PostMapping("/refresh")
    fun refresh(
        @Valid @RequestBody request: RefreshRequest,
    ): TokenPair = tokens.refresh(request.refreshToken)

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(
        @Allow(Access.ANY) user: User,
        @Valid @RequestBody request: RefreshRequest,
    ) = tokens.revoke(user.id, request.refreshToken)
}

data class KakaoLoginRequest(
    @field:NotBlank val accessToken: String,
)

data class RefreshRequest(
    @field:NotBlank val refreshToken: String,
)

/** 카카오 닉네임과 사진은 저장하지 않고 프로필 화면(S04)의 기본값으로만 돌려준다. */
data class LoginResponse(
    val tokens: TokenPair,
    val user: User,
    val kakaoNickname: String?,
    val kakaoPhotoUrl: String?,
)
