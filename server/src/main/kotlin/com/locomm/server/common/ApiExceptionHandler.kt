package com.locomm.server.common

import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

/** 모든 오류를 `{"code", "message"}` 모양으로 바꾼다. 요청 본문은 로그에 남기지 않는다. */
@RestControllerAdvice
class ApiExceptionHandler : ResponseEntityExceptionHandler() {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler
    fun handle(e: ApiException): ResponseEntity<ErrorResponse> = respond(e.code)

    @ExceptionHandler
    fun handleUnexpected(e: Exception): ResponseEntity<ErrorResponse> {
        log.error("처리하지 못한 오류", e)
        return respond(ErrorCode.INTERNAL)
    }

    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val code =
            when {
                statusCode.value() == 404 -> ErrorCode.NOT_FOUND
                statusCode.is4xxClientError -> ErrorCode.INVALID_REQUEST
                else -> ErrorCode.INTERNAL
            }
        if (code == ErrorCode.INTERNAL) log.error("처리하지 못한 오류", ex)
        return ResponseEntity.status(statusCode).headers(headers).body(ErrorResponse(code))
    }

    private fun respond(code: ErrorCode) = ResponseEntity.status(code.status).body(ErrorResponse(code))
}
