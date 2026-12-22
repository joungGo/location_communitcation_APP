package com.locomm.app.core.ble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.locomm.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * '감지 켜기'를 누른 동안만 도는 포그라운드 서비스. 광고와 스캔을 함께 켜고, 2시간이 지나면 스스로 끝난다.
 * 강제 종료되거나 재부팅되면 다시 살아나지 않는다. 모든 일은 메인 스레드에서 한다.
 */
class DetectionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: Session? = null
    private var endReason = DetectionEndReason.USER

    private val bluetoothReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                    BluetoothAdapter.STATE_ON -> {
                        session?.onBluetoothChanged(on = true)
                    }

                    BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> {
                        session?.onBluetoothChanged(on = false)
                    }
                }
            }
        }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.detection_channel),
                NotificationManager.IMPORTANCE_LOW,
            )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        // 블루투스 방송은 시스템 UID가 아닌 블루투스 앱이 보내므로 EXPORTED 여야 받는다.
        // 시스템만 보낼 수 있는 보호된 방송이라 다른 앱이 흉내 낼 수 없다.
        ContextCompat.registerReceiver(
            this,
            bluetoothReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val config = DetectionRuntime.config
        if (intent?.action == ACTION_STOP || config == null) {
            finish(DetectionEndReason.USER)
            return START_NOT_STICKY
        }
        if (!DetectionRuntime.hasPermissions(this)) {
            finish(DetectionEndReason.PERMISSION_MISSING)
            return START_NOT_STICKY
        }
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(config, bluetoothOn = adapter?.isEnabled == true),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        session?.close()
        session = Session(config, adapter).also { it.open() }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        session?.close()
        session = null
        scope.cancel()
        unregisterReceiver(bluetoothReceiver)
        DetectionRuntime.update(DetectionState.Off(endReason))
        super.onDestroy()
    }

    private fun finish(reason: DetectionEndReason) {
        endReason = reason
        stopSelf()
    }

    private fun notification(
        config: DetectionConfig,
        bluetoothOn: Boolean,
    ): Notification {
        val open =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, config.openActivity).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val stop =
            PendingIntent.getService(
                this,
                0,
                Intent(this, DetectionService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val title = if (bluetoothOn) R.string.detection_on else R.string.detection_bluetooth_off
        return NotificationCompat
            .Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_detection)
            .setContentTitle(getString(title))
            .setContentIntent(open)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.detection_stop), stop)
            .build()
    }

    /** 감지 한 번. 켤 때 만들고 끌 때 버린다. */
    private inner class Session(
        private val config: DetectionConfig,
        private val adapter: BluetoothAdapter?,
    ) {
        private val startedAt = SystemClock.elapsedRealtime()
        private val ticker = DetectionTicker(startedAt, config.schedule)
        private val aggregator = SightingAggregator(config.rssiThreshold)
        private val advertiser =
            adapter?.let {
                BleAdvertiser(it, config.layout) { status ->
                    DetectionRuntime.updateOn { on -> on.copy(advertising = status) }
                }
            }
        private val scanner =
            adapter?.let {
                BleScanner(
                    adapter = it,
                    layout = config.layout,
                    onStatus = { status -> DetectionRuntime.updateOn { on -> on.copy(scanning = status) } },
                    onSighting = ::onSighting,
                )
            }
        private var wakeLock: PowerManager.WakeLock? = null
        private var closed = false

        fun open() {
            val bluetoothOn = adapter?.isEnabled == true
            DetectionRuntime.update(
                DetectionState.On(
                    startedAt = startedAt,
                    endsAt = config.schedule.endsAt,
                    token = config.schedule.tokenAt(startedAt),
                    bluetoothOn = bluetoothOn,
                ),
            )
            if (config.keepCpuAwake) {
                wakeLock =
                    getSystemService(PowerManager::class.java)
                        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LoComm:detection")
                        .apply { acquire(config.schedule.endsAt - startedAt) }
            }
            if (bluetoothOn) startRadio()
            scope.launch {
                while (isActive && !closed) {
                    delay((ticker.nextAt - SystemClock.elapsedRealtime()).coerceAtLeast(MIN_DELAY_MILLIS))
                    tick()
                }
            }
        }

        fun close() {
            if (closed) return
            closed = true
            advertiser?.stop()
            scanner?.stop()
            wakeLock?.takeIf { it.isHeld }?.release()
        }

        fun onBluetoothChanged(on: Boolean) {
            DetectionRuntime.updateOn { it.copy(bluetoothOn = on) }
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, notification(config, bluetoothOn = on))
            if (on) {
                startRadio()
            } else {
                advertiser?.stop()
                scanner?.stop()
            }
        }

        private fun onSighting(sighting: Sighting) {
            aggregator.add(sighting)
            DetectionRuntime.emit(sighting)
            // CPU가 잠들면 delay 가 늦게 깬다. 스캔 결과가 깨워 준 김에 밀린 일을 한다.
            tick()
        }

        private fun tick() {
            if (closed) return
            val now = SystemClock.elapsedRealtime()
            val due = ticker.due(now)
            if (DetectionAction.FINISH in due) {
                close()
                finish(DetectionEndReason.TIME_LIMIT)
                return
            }
            if (DetectionAction.ROTATE_TOKEN in due) rotateToken(now)
            if (DetectionAction.REPORT in due) DetectionRuntime.emit(SightingReport(aggregator.tokensNear(now), now))
            if (DetectionAction.RESTART_SCAN in due && adapter?.isEnabled == true) scanner?.start()
        }

        private fun rotateToken(now: Long) {
            val token = config.schedule.tokenAt(now)
            DetectionRuntime.updateOn { it.copy(token = token) }
            if (token != null && adapter?.isEnabled == true) advertiser?.start(token)
        }

        private fun startRadio() {
            config.schedule.tokenAt(SystemClock.elapsedRealtime())?.let { advertiser?.start(it) }
            scanner?.start()
        }
    }

    companion object {
        private const val CHANNEL_ID = "detection"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "com.locomm.app.action.STOP_DETECTION"
        private const val MIN_DELAY_MILLIS = 100L
    }
}
