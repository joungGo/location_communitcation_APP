package com.locomm.app.core.ble

enum class DetectionAction { ROTATE_TOKEN, RESTART_SCAN, REPORT, FINISH }

/**
 * 감지가 켜져 있는 동안 언제 무엇을 할지 정한다. 화면이 꺼지면 타이머가 늦게 깰 수 있어서,
 * 밀린 일은 횟수와 상관없이 한 번만 하고 다음 시각을 지금부터 다시 센다.
 */
class DetectionTicker(
    startedAt: Long,
    private val schedule: TokenSchedule,
    private val reportEveryMillis: Long = REPORT_MILLIS,
    private val restartScanEveryMillis: Long = RESTART_SCAN_MILLIS,
) {
    private var nextRotation = schedule.nextRotationAfter(startedAt)
    private var nextReport = startedAt + reportEveryMillis
    private var nextRestart = startedAt + restartScanEveryMillis

    val nextAt: Long
        get() = listOfNotNull(nextRotation, nextReport, nextRestart, schedule.endsAt).min()

    fun due(now: Long): Set<DetectionAction> {
        if (now >= schedule.endsAt) return setOf(DetectionAction.FINISH)
        return buildSet {
            if (nextRotation?.let { now >= it } == true) {
                add(DetectionAction.ROTATE_TOKEN)
                nextRotation = schedule.nextRotationAfter(now)
            }
            if (now >= nextRestart) {
                add(DetectionAction.RESTART_SCAN)
                nextRestart = now + restartScanEveryMillis
            }
            if (now >= nextReport) {
                add(DetectionAction.REPORT)
                nextReport = now + reportEveryMillis
            }
        }
    }

    companion object {
        const val REPORT_MILLIS = 30_000L

        /**
         * 안드로이드는 오래 켜 둔 스캔을 스스로 약하게 바꾼다(AOSP 기준 30분, 버전마다 다름).
         * 그 전에 껐다 켠다. 30초에 5번 넘게 켜면 막히므로 너무 짧게 잡지 않는다.
         */
        const val RESTART_SCAN_MILLIS = 8 * 60 * 1000L
    }
}
