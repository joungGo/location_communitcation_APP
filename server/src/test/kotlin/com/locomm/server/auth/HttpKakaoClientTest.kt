package com.locomm.server.auth

import com.locomm.server.common.ApiException
import com.locomm.server.common.ErrorCode
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import kotlin.test.assertEquals

class HttpKakaoClientTest {
    private val builder = RestClient.builder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val client = HttpKakaoClient(builder, KakaoProperties(appId = 1234))

    private fun tokenInfo(body: String) =
        server
            .expect(requestTo("https://kapi.kakao.com/v1/user/access_token_info"))
            .andExpect(header("Authorization", "Bearer token"))
            .andRespond(withSuccess(body, MediaType.APPLICATION_JSON))

    private fun userInfo(body: String) =
        server
            .expect(requestTo("https://kapi.kakao.com/v2/user/me?secure_resource=true"))
            .andExpect(header("Authorization", "Bearer token"))
            .andRespond(withSuccess(body, MediaType.APPLICATION_JSON))

    @Test
    fun `reads the user when the token belongs to our app`() {
        tokenInfo("""{"id": 7, "expires_in": 7199, "app_id": 1234}""")
        val profile = """{"nickname": "민준", "profile_image_url": "https://img/1.jpg", "is_default_image": false}"""
        userInfo("""{"id": 7, "connected_at": "2026-12-22T00:00:00Z", "kakao_account": {"profile": $profile}}""")

        assertEquals(KakaoUser(7, "민준", "https://img/1.jpg"), client.verify("token"))
    }

    @Test
    fun `works when the user did not share a profile`() {
        tokenInfo("""{"id": 7, "app_id": 1234}""")
        userInfo("""{"id": 7}""")

        assertEquals(KakaoUser(7, null, null), client.verify("token"))
    }

    @Test
    fun `rejects a token issued to another kakao app`() {
        tokenInfo("""{"id": 7, "app_id": 9999}""")

        assertEquals(ErrorCode.KAKAO_TOKEN_INVALID, assertThrows<ApiException> { client.verify("token") }.code)
        server.verify()
    }

    @Test
    fun `tells an invalid token apart from a kakao outage`() {
        val url = "https://kapi.kakao.com/v1/user/access_token_info"
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.UNAUTHORIZED))
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE))

        assertEquals(ErrorCode.KAKAO_TOKEN_INVALID, assertThrows<ApiException> { client.verify("token") }.code)
        assertEquals(ErrorCode.KAKAO_UNAVAILABLE, assertThrows<ApiException> { client.verify("token") }.code)
    }
}
