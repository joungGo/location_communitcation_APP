package com.locomm.app.blelab

import com.locomm.app.core.ble.BeaconToken
import com.locomm.app.core.ble.Sighting
import com.locomm.app.core.ble.SightingReport

data class TokenStats(
    val token: BeaconToken,
    val count: Int,
    val lastRssi: Int,
    val lastSeenAt: Long,
)

data class DistanceSample(
    val label: String,
    val rssi: List<Int>,
) {
    fun percentile(percent: Int): Int? =
        rssi.sorted().let { sorted ->
            if (sorted.isEmpty()) null else sorted[(sorted.size - 1) * percent / 100]
        }
}

/**
 * 시험 한 번의 기록. 상대 토큰은 15분마다 바뀌어 같은 사람인지 알 수 없으므로,
 * 끊김은 "어떤 LoComm 신호든 마지막으로 들린 뒤 다시 들릴 때까지"로 잰다. 휴대폰 2대로 시험할 때 맞는 값이다.
 */
data class SignalLog(
    val startedAt: Long,
    val tokens: Map<BeaconToken, TokenStats> = emptyMap(),
    val firstSeenAt: Long? = null,
    val lastSeenAt: Long? = null,
    val longestGapMillis: Long = 0,
    val reportCount: Int = 0,
    val lastReportAt: Long = startedAt,
    val longestReportGapMillis: Long = 0,
    val samples: List<DistanceSample> = emptyList(),
    val sampling: DistanceSample? = null,
) {
    fun plus(sighting: Sighting): SignalLog {
        val previous = tokens[sighting.token]
        val stats = TokenStats(sighting.token, (previous?.count ?: 0) + 1, sighting.rssi, sighting.seenAt)
        return copy(
            tokens = tokens + (sighting.token to stats),
            firstSeenAt = firstSeenAt ?: sighting.seenAt,
            lastSeenAt = sighting.seenAt,
            longestGapMillis = gapAt(sighting.seenAt),
            sampling = sampling?.let { it.copy(rssi = it.rssi + sighting.rssi) },
        )
    }

    fun plus(report: SightingReport): SignalLog =
        copy(
            reportCount = reportCount + 1,
            lastReportAt = report.at,
            longestReportGapMillis = maxOf(longestReportGapMillis, report.at - lastReportAt),
        )

    /** 지금까지의 가장 긴 끊김. 아직 이어지는 끊김도 포함한다. */
    fun gapAt(now: Long): Long = maxOf(longestGapMillis, lastSeenAt?.let { now - it } ?: 0)

    fun startSample(label: String): SignalLog = copy(sampling = DistanceSample(label, emptyList()))

    fun finishSample(): SignalLog = copy(samples = samples + listOfNotNull(sampling), sampling = null)
}
