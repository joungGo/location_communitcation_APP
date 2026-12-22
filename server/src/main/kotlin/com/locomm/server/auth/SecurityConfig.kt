package com.locomm.server.auth

import com.locomm.server.common.ErrorCode
import com.locomm.server.common.ErrorResponse
import com.locomm.server.common.Secrets
import com.nimbusds.jose.jwk.source.ImmutableSecret
import jakarta.servlet.DispatcherType
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.util.matcher.DispatcherTypeRequestMatcher
import tools.jackson.databind.ObjectMapper
import java.time.Clock
import java.time.Duration
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

@Configuration
class SecurityConfig {
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        entryPoint: AuthenticationEntryPoint,
    ): SecurityFilterChain {
        http {
            // 쿠키를 쓰지 않고 헤더의 토큰만 보므로 CSRF 보호와 세션이 필요 없다.
            csrf { disable() }
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }
            authorizeHttpRequests {
                authorize(DispatcherTypeRequestMatcher(DispatcherType.ERROR), permitAll)
                authorize("/health", permitAll)
                authorize("/api/v1/auth/kakao", permitAll)
                authorize("/api/v1/auth/refresh", permitAll)
                authorize(anyRequest, authenticated)
            }
            oauth2ResourceServer {
                jwt { }
                authenticationEntryPoint = entryPoint
            }
            exceptionHandling { authenticationEntryPoint = entryPoint }
        }
        return http.build()
    }

    @Bean
    fun authenticationEntryPoint(mapper: ObjectMapper) =
        AuthenticationEntryPoint { _, response, _ ->
            response.status = ErrorCode.UNAUTHORIZED.status.value()
            response.contentType = MediaType.APPLICATION_JSON_VALUE
            response.characterEncoding = Charsets.UTF_8.name()
            response.writer.write(mapper.writeValueAsString(ErrorResponse(ErrorCode.UNAUTHORIZED)))
        }

    @Bean
    fun jwtEncoder(secrets: Secrets): JwtEncoder = NimbusJwtEncoder(ImmutableSecret(secrets.jwtKey()))

    @Bean
    fun jwtDecoder(
        secrets: Secrets,
        clock: Clock,
    ): JwtDecoder {
        val decoder = NimbusJwtDecoder.withSecretKey(secrets.jwtKey()).macAlgorithm(MacAlgorithm.HS256).build()
        decoder.setJwtValidator(JwtTimestampValidator(Duration.ofSeconds(30)).apply { setClock(clock) })
        return decoder
    }

    private fun Secrets.jwtKey(): SecretKey = SecretKeySpec(jwt, "HmacSHA256")
}
