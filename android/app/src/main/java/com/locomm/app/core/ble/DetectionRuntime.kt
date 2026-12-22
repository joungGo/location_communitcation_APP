package com.locomm.app.core.ble

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface RadioStatus {
    data object Off : RadioStatus

    data object On : RadioStatus

    /** 광고나 스캔을 지원하지 않는 기종, 또는 블루투스가 꺼짐. */
    data object Unsupported : RadioStatus

    /** 안드로이드가 준 오류 번호 (AdvertiseCallback / ScanCallback 상수). */
    data class Failed(
        val code: Int,
    ) : RadioStatus
}

enum class DetectionEndReason { USER, TIME_LIMIT, PERMISSION_MISSING }

sealed interface DetectionState {
    data class Off(
        val reason: DetectionEndReason? = null,
    ) : DetectionState

    data class On(
        val startedAt: Long,
        val endsAt: Long,
        val token: BeaconToken?,
        val bluetoothOn: Boolean,
        val advertising: RadioStatus = RadioStatus.Off,
        val scanning: RadioStatus = RadioStatus.Off,
    ) : DetectionState
}

/** 30초마다 서버에 올릴 내용. 신호 세기는 담지 않는다. */
data class SightingReport(
    val tokens: Set<BeaconToken>,
    val at: Long,
)

data class DetectionConfig(
    val schedule: TokenSchedule,
    val layout: BeaconLayout = BeaconLayout.SERVICE_DATA,
    val rssiThreshold: Int = SightingAggregator.DEFAULT_RSSI_THRESHOLD,
    /** 화면이 꺼져도 30초 보고가 늦지 않게 CPU를 깨워 둔다. WAKE_LOCK 권한이 있어야 한다. */
    val keepCpuAwake: Boolean = false,
    /** 상단 알림을 눌렀을 때 열 화면. */
    val openActivity: Class<out Activity>,
)

/** 감지를 켜고 끄고, [DetectionService]가 알려 주는 상태를 화면에서 보는 창구. */
object DetectionRuntime {
    private val mutableState = MutableStateFlow<DetectionState>(DetectionState.Off())
    private val mutableSightings = eventFlow<Sighting>()
    private val mutableReports = eventFlow<SightingReport>()

    val state = mutableState.asStateFlow()

    /** 기기 안에서만 쓰는 원본 신호. */
    val sightings = mutableSightings.asSharedFlow()
    val reports = mutableReports.asSharedFlow()

    internal var config: DetectionConfig? = null
        private set

    val requiredPermissions =
        listOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT,
        )

    fun hasPermissions(context: Context): Boolean =
        requiredPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

    /** 앱이 화면에 떠 있을 때만 부른다. 안드로이드 12부터 뒤에서는 포그라운드 서비스를 시작할 수 없다. */
    fun start(
        context: Context,
        config: DetectionConfig,
    ) {
        if (!hasPermissions(context)) {
            mutableState.value = DetectionState.Off(DetectionEndReason.PERMISSION_MISSING)
            return
        }
        this.config = config
        ContextCompat.startForegroundService(context, Intent(context, DetectionService::class.java))
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, DetectionService::class.java))
    }

    internal fun update(state: DetectionState) {
        mutableState.value = state
    }

    internal fun updateOn(change: (DetectionState.On) -> DetectionState.On) {
        (mutableState.value as? DetectionState.On)?.let { mutableState.value = change(it) }
    }

    internal fun emit(sighting: Sighting) {
        mutableSightings.tryEmit(sighting)
    }

    internal fun emit(report: SightingReport) {
        mutableReports.tryEmit(report)
    }

    private fun <T> eventFlow() = MutableSharedFlow<T>(extraBufferCapacity = 256, onBufferOverflow = BufferOverflow.DROP_OLDEST)
}
