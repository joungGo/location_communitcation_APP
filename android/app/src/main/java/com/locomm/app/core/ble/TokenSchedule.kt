package com.locomm.app.core.ble

import kotlin.random.Random

/** [startsAt]부터 다음 칸이 시작할 때까지 내보낼 토큰. */
data class TokenSlot(
    val token: BeaconToken,
    val startsAt: Long,
)

/**
 * 감지 한 번 동안 쓸 토큰 순서표. 시각은 모두 `SystemClock.elapsedRealtime()` 기준 밀리초라
 * 사용자가 휴대폰 시계를 바꿔도 흔들리지 않는다.
 */
class TokenSchedule(
    slots: List<TokenSlot>,
    val endsAt: Long,
) {
    private val slots = slots.sortedBy { it.startsAt }

    init {
        require(slots.isNotEmpty()) { "토큰이 하나는 있어야 한다" }
        require(this.slots.last().startsAt < endsAt) { "마지막 토큰이 끝나는 시각보다 늦게 시작한다" }
    }

    /** 아직 시작 전이거나 끝난 뒤면 null. */
    fun tokenAt(now: Long): BeaconToken? = if (now >= endsAt) null else slots.lastOrNull { it.startsAt <= now }?.token

    /** [now] 다음에 토큰이 바뀌는 시각. 더 바뀔 일이 없으면 null. */
    fun nextRotationAfter(now: Long): Long? = slots.firstOrNull { it.startsAt > now }?.startsAt

    companion object {
        const val SLOT_MILLIS = 15 * 60 * 1000L
        const val SLOT_COUNT = 8

        /** 서버 없이 시험할 때 쓰는 무작위 순서표. */
        fun random(
            now: Long,
            random: Random,
            slotCount: Int = SLOT_COUNT,
            slotMillis: Long = SLOT_MILLIS,
        ): TokenSchedule =
            TokenSchedule(
                slots = List(slotCount) { TokenSlot(BeaconToken.random(random), now + it * slotMillis) },
                endsAt = now + slotCount * slotMillis,
            )
    }
}
