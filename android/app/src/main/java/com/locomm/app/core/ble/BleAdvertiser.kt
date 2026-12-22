package com.locomm.app.core.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.os.ParcelUuid

/** 토큰 하나를 연결 불가 광고로 내보낸다. 기기 이름과 송신 세기는 넣지 않는다. */
@SuppressLint("MissingPermission") // DetectionService 가 시작 전에 권한을 확인한다.
class BleAdvertiser(
    private val adapter: BluetoothAdapter,
    private val layout: BeaconLayout,
    private val onStatus: (RadioStatus) -> Unit,
) {
    private var callback: AdvertiseCallback? = null

    fun start(token: BeaconToken) {
        stop()
        // 블루투스가 꺼져 있거나 광고를 지원하지 않는 기종이면 null 이다.
        val advertiser = adapter.bluetoothLeAdvertiser
        if (advertiser == null) {
            onStatus(RadioStatus.Unsupported)
            return
        }
        val settings =
            AdvertiseSettings
                .Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
                .setConnectable(false)
                .build()
        val uuid = ParcelUuid(LOCOMM_SERVICE_UUID)
        val uuidOnly = dataBuilder().addServiceUuid(uuid).build()
        val withToken = dataBuilder().addServiceData(uuid, token.toBytes()).build()
        val newCallback = StatusCallback()
        callback = newCallback
        when (layout) {
            BeaconLayout.SERVICE_DATA -> advertiser.startAdvertising(settings, withToken, newCallback)
            BeaconLayout.SCAN_RESPONSE -> advertiser.startAdvertising(settings, uuidOnly, withToken, newCallback)
        }
    }

    fun stop() {
        val old = callback ?: return
        callback = null
        adapter.bluetoothLeAdvertiser?.stopAdvertising(old)
        onStatus(RadioStatus.Off)
    }

    private fun dataBuilder() = AdvertiseData.Builder().setIncludeDeviceName(false).setIncludeTxPowerLevel(false)

    private inner class StatusCallback : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            if (callback === this) onStatus(RadioStatus.On)
        }

        override fun onStartFailure(errorCode: Int) {
            if (callback === this) onStatus(RadioStatus.Failed(errorCode))
        }
    }
}
