package com.locomm.server.common

import org.springframework.http.HttpStatus

enum class ErrorCode(
    val status: HttpStatus,
    val message: String,
) {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않아요."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."),
    KAKAO_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "카카오 로그인을 확인하지 못했어요."),
    KAKAO_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "카카오에 연결하지 못했어요. 잠시 뒤 다시 해 주세요."),
    ACCOUNT_SUSPENDED(HttpStatus.FORBIDDEN, "이용이 정지된 계정이에요."),
    ONBOARDING_REQUIRED(HttpStatus.CONFLICT, "가입 단계를 먼저 마쳐 주세요."),
    IDENTITY_NOT_COMPLETED(HttpStatus.CONFLICT, "본인인증이 아직 끝나지 않았어요."),
    UNDERAGE(HttpStatus.FORBIDDEN, "만 19세 이상만 쓸 수 있어요."),
    ALREADY_REGISTERED(HttpStatus.CONFLICT, "이미 가입한 계정이 있어요."),
    DETECTION_NOT_ACTIVE(HttpStatus.CONFLICT, "감지가 꺼져 있어요."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요."),
    INTERNAL(HttpStatus.INTERNAL_SERVER_ERROR, "문제가 생겼어요. 잠시 뒤 다시 해 주세요."),
}

class ApiException(
    val code: ErrorCode,
    cause: Throwable? = null,
) : RuntimeException(code.name, cause)

data class ErrorResponse(
    val code: String,
    val message: String,
) {
    constructor(code: ErrorCode) : this(code.name, code.message)
}
