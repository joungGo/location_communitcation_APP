package com.locomm.app.core.ble

/** 스캔 결과 하나. 신호 세기는 기기 밖으로 내보내지 않는다. */
data class Sighting(
    val token: BeaconToken,
    val rssi: Int,
    val seenAt: Long,
)

/**
 * 스캔 결과를 모아 "최근 [windowMillis] 동안 가까이서 들린 토큰"만 남긴다.
 * 결과에는 신호 세기가 없어서 서버로 새어 나갈 수 없다.
 */
class SightingAggregator(
    private val rssiThreshold: Int = DEFAULT_RSSI_THRESHOLD,
    private val windowMillis: Long = DEFAULT_WINDOW_MILLIS,
) {
    private val lastNearAt = mutableMapOf<BeaconToken, Long>()

    fun add(sighting: Sighting) {
        if (sighting.rssi == RSSI_UNAVAILABLE || sighting.rssi < rssiThreshold) return
        lastNearAt[sighting.token] = maxOf(sighting.seenAt, lastNearAt[sighting.token] ?: Long.MIN_VALUE)
    }

    fun tokensNear(now: Long): Set<BeaconToken> {
        lastNearAt.values.removeAll { now - it > windowMillis }
        return lastNearAt.keys.toSet()
    }

    companion object {
        /** 10m에 맞추기 전의 시작값. 시제품에서 잰 뒤 고친다. */
        const val DEFAULT_RSSI_THRESHOLD = -80
        const val DEFAULT_WINDOW_MILLIS = 30_000L

        /** 안드로이드가 신호 세기를 모를 때 주는 값. */
        private const val RSSI_UNAVAILABLE = 127
    }
}
