package com.namhs.cashnote.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject

/**
 * 앱 잠금 PIN의 해시 (#150). PIN 원문은 저장하지 않는다.
 *
 * @property algorithm 해시 방식. 나중에 방식을 바꿔도 예전 해시를 확인할 수 있게 함께 저장한다
 * @property iterations 반복 횟수. 같은 이유로 함께 저장한다
 */
class PinHash(
    val hash: ByteArray,
    val salt: ByteArray,
    val iterations: Int,
    val algorithm: String = PinHasher.ALGORITHM
)

/**
 * PIN을 PBKDF2(HMAC-SHA256)와 무작위 salt로 해시하고 확인한다.
 *
 * 4자리 PIN은 1만 가지뿐이라 저장 파일이 밖으로 새면 해시로도 오래 막지 못한다.
 * 해시는 원문을 남기지 않기 위한 것이고, 실제 방어는 앱 전용 저장소와 틀린 횟수 제한이다.
 * 같은 PIN이라도 salt가 달라 저장값이 매번 다르다.
 */
class PinHasher internal constructor(private val iterations: Int) {
    @Inject
    constructor() : this(DEFAULT_ITERATIONS)

    private val random = SecureRandom()

    fun hash(pin: String): PinHash {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        return PinHash(derive(pin, salt, iterations), salt, iterations)
    }

    /** 저장된 해시와 같은지. 비교는 상수 시간으로 해 어디서 달라졌는지 시간으로 알 수 없게 한다 */
    fun verify(pin: String, stored: PinHash): Boolean {
        if (stored.algorithm != ALGORITHM || stored.iterations <= 0) return false
        val candidate = derive(pin, stored.salt, stored.iterations)
        return MessageDigest.isEqual(candidate, stored.hash)
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        /** API 26부터 기본 제공된다 */
        const val ALGORITHM = "PBKDF2WithHmacSHA256"

        // 앱을 열 때마다 확인하므로 S8에서도 기다림이 거의 없게 한다(120,000회는 S8에서 약 1.4초였다).
        // 4자리 PIN은 반복을 늘려도 밖에서 대입하면 금방 풀려 보호가 거의 늘지 않는다.
        // 예전 횟수로 저장된 해시는 함께 저장한 횟수로 확인한다
        const val DEFAULT_ITERATIONS = 20_000
        private const val SALT_BYTES = 16
        private const val HASH_BITS = 256
    }
}
