package com.locomm.app.blelab

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import com.locomm.app.core.ble.BeaconLayout
import com.locomm.app.core.ble.DetectionConfig
import com.locomm.app.core.ble.DetectionRuntime
import com.locomm.app.core.ble.TokenSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.security.SecureRandom
import kotlin.random.asKotlinRandom

data class LabSettings(
    val layout: BeaconLayout = BeaconLayout.SERVICE_DATA,
    val keepCpuAwake: Boolean = false,
)

data class LabRun(
    val settings: LabSettings,
    val log: SignalLog,
    val batteryAtStart: Int,
)

/** 시험 기록. 화면이 꺼지거나 닫혀도 이어지게 화면이 아니라 프로세스에 둔다. */
object BleLabRecorder {
    private const val SAMPLE_MILLIS = 20_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableRun = MutableStateFlow<LabRun?>(null)
    val run = mutableRun.asStateFlow()

    init {
        scope.launch { DetectionRuntime.sightings.collect { sighting -> updateLog { it.plus(sighting) } } }
        scope.launch { DetectionRuntime.reports.collect { report -> updateLog { it.plus(report) } } }
    }

    fun start(
        context: Context,
        settings: LabSettings,
    ) {
        val now = SystemClock.elapsedRealtime()
        mutableRun.value = LabRun(settings, SignalLog(startedAt = now), batteryPercent(context))
        DetectionRuntime.start(
            context,
            DetectionConfig(
                schedule = TokenSchedule.random(now, SecureRandom().asKotlinRandom()),
                layout = settings.layout,
                keepCpuAwake = settings.keepCpuAwake,
                openActivity = BleLabActivity::class.java,
            ),
        )
    }

    /** [SAMPLE_MILLIS] 동안 들린 신호 세기를 거리 이름과 함께 남긴다. */
    fun sample(label: String) {
        if (mutableRun.value?.log?.sampling != null) return
        updateLog { it.startSample(label) }
        scope.launch {
            delay(SAMPLE_MILLIS)
            updateLog { it.finishSample() }
        }
    }

    fun batteryPercent(context: Context): Int =
        context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    fun summary(context: Context): String {
        val run = mutableRun.value ?: return "기록 없음"
        val log = run.log
        val now = SystemClock.elapsedRealtime()
        return buildString {
            appendLine("LoComm 블루투스 시험 결과")
            appendLine("기종: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
            appendLine("광고 방식: ${run.settings.layout}, CPU 깨워 두기: ${run.settings.keepCpuAwake}")
            appendLine("시험 시간: ${(now - log.startedAt).asDuration()}")
            appendLine("배터리: ${run.batteryAtStart}% → ${batteryPercent(context)}%")
            appendLine("들린 토큰: ${log.tokens.size}개, 신호 ${log.tokens.values.sumOf { it.count }}번")
            appendLine("첫 신호까지: ${log.firstSeenAt?.let { (it - log.startedAt).asDuration() } ?: "없음"}")
            appendLine("가장 긴 끊김: ${log.gapAt(now).asDuration()}")
            appendLine("30초 보고: ${log.reportCount}번, 가장 긴 간격 ${log.longestReportGapMillis.asDuration()}")
            log.samples.forEach { appendLine(it.describe()) }
        }
    }

    private fun updateLog(change: (SignalLog) -> SignalLog) {
        mutableRun.update { run -> run?.copy(log = change(run.log)) }
    }
}

fun DistanceSample.describe(): String =
    if (rssi.isEmpty()) {
        "$label: 신호 없음"
    } else {
        "$label: 중앙값 ${percentile(50)}dBm, 하위 10% ${percentile(10)}dBm, ${rssi.size}번"
    }

fun Long.asDuration(): String {
    val seconds = this / 1000
    return if (seconds < 60) "${seconds}초" else "${seconds / 60}분 ${seconds % 60}초"
}
