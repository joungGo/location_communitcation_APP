package com.locomm.server.nearby

import com.locomm.server.account.Gender
import com.locomm.server.account.User
import com.locomm.server.detection.ProximityStore
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Clock
import java.util.UUID

/** 거리·방향·신호 세기는 넣지 않는다. */
data class NearbyPerson(
    val userId: UUID,
    val nickname: String,
    val gender: Gender,
)

data class NearbyResponse(
    val detecting: Boolean,
    val people: List<NearbyPerson>,
)

@Service
class NearbyService(
    private val jdbc: JdbcClient,
    private val proximity: ProximityStore,
    private val clock: Clock,
) {
    fun nearby(userId: UUID): NearbyResponse {
        val now = clock.instant()
        return NearbyResponse(proximity.isDetecting(userId, now), people(proximity.nearby(userId, now)))
    }

    private fun people(ids: Set<UUID>): List<NearbyPerson> {
        if (ids.isEmpty()) return emptyList()
        // 가까운 순서를 짐작할 수 없게 닉네임 가나다순으로만 준다.
        return jdbc
            .sql(
                """
                select p.user_id, p.nickname, p.gender
                from profiles p join users u on u.id = p.user_id
                where p.user_id in (:ids) and u.status = 'ACTIVE'
                order by p.nickname collate "C", p.user_id
                """,
            ).param("ids", ids)
            .query(NearbyPerson::class.java)
            .list()
            .filterNotNull()
    }
}

@RestController
class NearbyController(
    private val nearby: NearbyService,
) {
    @GetMapping("/api/v1/nearby")
    fun nearby(user: User): NearbyResponse = nearby.nearby(user.id)
}
