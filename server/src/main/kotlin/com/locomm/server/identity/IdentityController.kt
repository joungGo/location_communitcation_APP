package com.locomm.server.identity

import com.locomm.server.account.Access
import com.locomm.server.account.Allow
import com.locomm.server.account.User
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/identity/verifications")
class IdentityController(
    private val identity: IdentityService,
) {
    @PostMapping
    fun start(
        @Allow(Access.ONBOARDING) user: User,
    ): StartedVerification = identity.start(user)

    @PostMapping("/{id}/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun complete(
        @Allow(Access.ONBOARDING) user: User,
        @PathVariable id: UUID,
    ) = identity.complete(user, id)
}
