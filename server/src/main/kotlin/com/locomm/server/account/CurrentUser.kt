package com.locomm.server.account

import com.locomm.server.common.ApiException
import com.locomm.server.common.ErrorCode
import org.springframework.context.annotation.Configuration
import org.springframework.core.MethodParameter
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import java.util.UUID

enum class Access {
    /** 정지된 사람도 된다. 내 상태 보기, 로그아웃처럼 꼭 필요한 곳에만 쓴다. */
    ANY,

    /** 가입 중인 사람까지 된다. */
    ONBOARDING,

    /** 가입을 마친 사람만 된다. */
    ACTIVE,
}

/** 컨트롤러에서 [User]를 받을 때 누구까지 허용할지. 붙이지 않으면 가장 엄격한 [Access.ACTIVE]다. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Allow(
    val access: Access,
)

/** 액세스 토큰의 주인을 DB에서 다시 읽어, 정지·탈퇴가 토큰 만료를 기다리지 않고 바로 먹게 한다. */
@Component
class CurrentUserResolver(
    private val users: UserRepository,
) : HandlerMethodArgumentResolver {
    override fun supportsParameter(parameter: MethodParameter) = parameter.parameterType == User::class.java

    override fun resolveArgument(
        parameter: MethodParameter,
        mavContainer: ModelAndViewContainer?,
        webRequest: NativeWebRequest,
        binderFactory: WebDataBinderFactory?,
    ): User {
        val id = SecurityContextHolder.getContext().authentication?.name ?: throw ApiException(ErrorCode.UNAUTHORIZED)
        val user = users.find(UUID.fromString(id))
        val access = parameter.getParameterAnnotation(Allow::class.java)?.access ?: Access.ACTIVE
        return when (user?.status) {
            null, UserStatus.WITHDRAWN -> {
                throw ApiException(ErrorCode.UNAUTHORIZED)
            }

            UserStatus.SUSPENDED -> {
                if (access == Access.ANY) user else throw ApiException(ErrorCode.ACCOUNT_SUSPENDED)
            }

            UserStatus.ONBOARDING -> {
                if (access == Access.ACTIVE) throw ApiException(ErrorCode.ONBOARDING_REQUIRED) else user
            }

            UserStatus.ACTIVE -> {
                user
            }
        }
    }
}

@Configuration
class CurrentUserConfig(
    private val resolver: CurrentUserResolver,
) : WebMvcConfigurer {
    override fun addArgumentResolvers(resolvers: MutableList<HandlerMethodArgumentResolver>) {
        resolvers += resolver
    }
}
