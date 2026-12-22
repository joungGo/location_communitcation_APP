package com.locomm.app.core.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.ParcelUuid
import java.util.concurrent.TimeUnit

/** LoComm 광고만 골라 듣는다. 필터가 없으면 화면이 꺼질 때 스캔이 멈추므로 꼭 넣는다. */
@SuppressLint("MissingPermission") // DetectionService 가 시작 전에 권한을 확인한다.
class BleScanner(
    private val adapter: BluetoothAdapter,
    private val layout: BeaconLayout,
    private val onStatus: (RadioStatus) -> Unit,
    private val onSighting: (Sighting) -> Unit,
) {
    private val serviceUuid = ParcelUuid(LOCOMM_SERVICE_UUID)
    private var callback: ScanCallback? = null

    fun start() {
        stop()
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            onStatus(RadioStatus.Unsupported)
            return
        }
        val filter =
            when (layout) {
                // 빈 데이터는 "이 UUID의 서비스 데이터라면 내용은 무엇이든"이라는 뜻이다.
                BeaconLayout.SERVICE_DATA -> ScanFilter.Builder().setServiceData(serviceUuid, ByteArray(0)).build()

                BeaconLayout.SCAN_RESPONSE -> ScanFilter.Builder().setServiceUuid(serviceUuid).build()
            }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build()
        val newCallback = TokenCallback()
        callback = newCallback
        scanner.startScan(listOf(filter), settings, newCallback)
        // 성공을 알려 주는 콜백은 없다. 실패하면 onScanFailed 가 덮어쓴다.
        onStatus(RadioStatus.On)
    }

    fun stop() {
        val old = callback ?: return
        callback = null
        adapter.bluetoothLeScanner?.stopScan(old)
        onStatus(RadioStatus.Off)
    }

    private inner class TokenCallback : ScanCallback() {
        override fun onScanResult(
            callbackType: Int,
            result: ScanResult,
        ) {
            if (callback !== this) return
            val token = BeaconToken.fromBytes(result.scanRecord?.getServiceData(serviceUuid)) ?: return
            onSighting(Sighting(token, result.rssi, TimeUnit.NANOSECONDS.toMillis(result.timestampNanos)))
        }

        override fun onBatchScanResults(results: List<ScanResult>) {
            results.forEach { onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
        }

        override fun onScanFailed(errorCode: Int) {
            if (callback === this) onStatus(RadioStatus.Failed(errorCode))
        }
    }
}
