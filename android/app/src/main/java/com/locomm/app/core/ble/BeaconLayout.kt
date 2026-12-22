package com.locomm.app.core.ble

/**
 * 토큰을 광고에 싣는 방법. 광고 한 개는 31바이트뿐이라 128비트 UUID 목록(18바이트)과
 * 토큰이 든 서비스 데이터(26바이트)를 함께 넣을 수 없다.
 */
enum class BeaconLayout {
    /** 서비스 데이터만 싣고 서비스 데이터로 거른다. 기본값. */
    SERVICE_DATA,

    /**
     * 광고에는 UUID만, 토큰은 스캔 응답에 싣고 UUID로 거른다.
     * 화면이 꺼졌을 때 서비스 데이터 필터가 안 먹는 기종이 있으면 쓴다.
     */
    SCAN_RESPONSE,
}
