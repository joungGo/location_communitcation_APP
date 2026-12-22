package com.locomm.server.account

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/me")
class MeController {
    @GetMapping
    fun me(
        @Allow(Access.ANY) user: User,
    ): User = user
}
