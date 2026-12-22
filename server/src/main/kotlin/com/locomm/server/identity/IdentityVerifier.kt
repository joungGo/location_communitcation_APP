package com.locomm.server.identity

import com.locomm.server.account.Gender
import java.time.LocalDate
import java.util.UUID

/** 업체에서 받은 본인인증 결과. [ci]는 사람마다 하나인 연계정보로, 한 사람 한 계정을 지키는 데 쓴다. */
data class VerifiedIdentity(
    val realName: String,
    val birthDate: LocalDate,
    val gender: Gender,
    val ci: String,
)

/** 본인인증 업체 하나. 실제 업체(NICE, KCB 등)가 정해지면 구현체만 더한다. */
interface IdentityVerifier {
    val provider: String

    /** 앱이 열 인증 창 주소. 앱 안에서 처리하면 null. */
    fun start(requestId: UUID): String?

    /** 결과를 업체에서 직접 받는다. 사용자가 아직 마치지 않았으면 null. */
    fun complete(requestId: UUID): VerifiedIdentity?
}
