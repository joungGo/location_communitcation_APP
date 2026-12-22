package com.locomm.server.identity

import com.locomm.server.common.Secrets
import org.springframework.stereotype.Component
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** 실명은 AES-256-GCM으로 암호화하고, CI는 비교만 하면 되므로 되돌릴 수 없는 HMAC으로 바꾼다. */
@Component
class IdentityCrypto(
    secrets: Secrets,
) {
    private val random = SecureRandom()
    private val nameKey = SecretKeySpec(secrets.realNameKey, "AES")
    private val ciKey = SecretKeySpec(secrets.ciHashKey, "HmacSHA256")

    /** 사용자 ID를 함께 묶어, 암호문을 다른 사람 줄로 옮기면 풀리지 않는다. */
    fun encryptName(
        userId: UUID,
        realName: String,
    ): ByteArray {
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        return iv + cipher(Cipher.ENCRYPT_MODE, userId, iv).doFinal(realName.toByteArray())
    }

    fun decryptName(
        userId: UUID,
        encrypted: ByteArray,
    ): String {
        val iv = encrypted.copyOf(IV_BYTES)
        return String(cipher(Cipher.DECRYPT_MODE, userId, iv).doFinal(encrypted, IV_BYTES, encrypted.size - IV_BYTES))
    }

    fun hashCi(ci: String): ByteArray = Mac.getInstance("HmacSHA256").apply { init(ciKey) }.doFinal(ci.toByteArray())

    private fun cipher(
        mode: Int,
        userId: UUID,
        iv: ByteArray,
    ): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, nameKey, GCMParameterSpec(TAG_BITS, iv))
            updateAAD(
                ByteBuffer
                    .allocate(16)
                    .putLong(userId.mostSignificantBits)
                    .putLong(userId.leastSignificantBits)
                    .array(),
            )
        }

    private companion object {
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
