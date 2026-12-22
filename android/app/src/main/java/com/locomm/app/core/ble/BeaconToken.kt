package com.locomm.app.core.ble

import java.util.UUID
import kotlin.random.Random

/** LoComm 광고를 알아보는 전용 128비트 서비스 UUID. 바꾸면 예전 버전 앱과 서로 못 찾는다. */
val LOCOMM_SERVICE_UUID: UUID = UUID.fromString("6c0c0a11-9b1e-4f57-8d2a-3f1b7e5a4c01")

/** 블루투스로 내보내는 8바이트 임시 토큰. 주인이 누구인지는 서버만 안다. */
@JvmInline
value class BeaconToken private constructor(
    val hex: String,
) {
    fun toBytes(): ByteArray = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    companion object {
        const val SIZE_BYTES = 8

        /** 길이가 다르면 우리 광고가 아니므로 null. */
        fun fromBytes(bytes: ByteArray?): BeaconToken? =
            bytes
                ?.takeIf { it.size == SIZE_BYTES }
                ?.let { BeaconToken(it.joinToString("") { b -> "%02x".format(b) }) }

        fun random(random: Random): BeaconToken = checkNotNull(fromBytes(random.nextBytes(SIZE_BYTES)))
    }
}
