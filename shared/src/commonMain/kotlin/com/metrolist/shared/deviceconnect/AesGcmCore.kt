package com.metrolist.shared.deviceconnect

/**
 * AES-GCM (NIST SP 800-38D) with a 96-bit IV and a 128-bit tag, built on a plain AES block cipher.
 *
 * iOS has no public AES-GCM C API (the CCCryptorGCM functions are private and App Store Connect
 * rejects apps that use them), so the iOS side supplies AES-ECB from CommonCrypto's public CCCrypt
 * and this object does the counter mode and GHASH. Output layout matches the JVM side:
 * IV || ciphertext || tag.
 *
 * [aesEcb] encrypts its input, a whole number of 16-byte blocks, with the given key in ECB mode.
 */
internal class AesGcmCore(
    private val aesEcb: (key: ByteArray, blocks: ByteArray) -> ByteArray,
) {
    fun encrypt(
        key: ByteArray,
        plaintext: ByteArray,
        associatedData: ByteArray,
        iv: ByteArray,
    ): ByteArray {
        checkKeyAndIv(key, iv)
        val ciphertext = ctr(key, iv, plaintext)
        val tag = tag(key, iv, associatedData, ciphertext)
        return iv + ciphertext + tag
    }

    fun decrypt(
        key: ByteArray,
        data: ByteArray,
        associatedData: ByteArray,
    ): ByteArray {
        require(data.size >= IV_LEN + TAG_LEN) { "ciphertext too short" }
        val iv = data.copyOfRange(0, IV_LEN)
        checkKeyAndIv(key, iv)
        val ciphertext = data.copyOfRange(IV_LEN, data.size - TAG_LEN)
        val expected = tag(key, iv, associatedData, ciphertext)
        var diff = 0
        for (i in 0 until TAG_LEN) diff = diff or (expected[i].toInt() xor data[data.size - TAG_LEN + i].toInt())
        check(diff == 0) { "AES-GCM authentication failed" }
        return ctr(key, iv, ciphertext)
    }

    private fun checkKeyAndIv(
        key: ByteArray,
        iv: ByteArray,
    ) {
        require(key.size == 16 || key.size == 24 || key.size == 32) { "Unsupported AES key size" }
        require(iv.size == IV_LEN) { "Invalid AES-GCM IV size" }
    }

    /** Counter mode starting at inc32(J0) = IV || 00000002. */
    private fun ctr(
        key: ByteArray,
        iv: ByteArray,
        input: ByteArray,
    ): ByteArray {
        if (input.isEmpty()) return ByteArray(0)
        val blocks = (input.size + BLOCK - 1) / BLOCK
        val counters = ByteArray(blocks * BLOCK)
        for (b in 0 until blocks) {
            val off = b * BLOCK
            iv.copyInto(counters, off)
            val counter = b + 2
            counters[off + 12] = (counter ushr 24).toByte()
            counters[off + 13] = (counter ushr 16).toByte()
            counters[off + 14] = (counter ushr 8).toByte()
            counters[off + 15] = counter.toByte()
        }
        val stream = aesEcb(key, counters)
        return ByteArray(input.size) { (input[it].toInt() xor stream[it].toInt()).toByte() }
    }

    /** tag = GHASH_H(A, C) xor E(K, J0), with H = E(K, 0^128) and J0 = IV || 00000001. */
    private fun tag(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        ciphertext: ByteArray,
    ): ByteArray {
        val j0 = ByteArray(BLOCK).also {
            iv.copyInto(it)
            it[15] = 1
        }
        val encrypted = aesEcb(key, ByteArray(BLOCK) + j0)
        val hHi = encrypted.longAt(0)
        val hLo = encrypted.longAt(8)
        var xHi = 0L
        var xLo = 0L

        fun absorb(bytes: ByteArray) {
            var off = 0
            while (off < bytes.size) {
                val block = ByteArray(BLOCK)
                bytes.copyInto(block, 0, off, minOf(off + BLOCK, bytes.size))
                val (hi, lo) = gfMultiply(xHi xor block.longAt(0), xLo xor block.longAt(8), hHi, hLo)
                xHi = hi
                xLo = lo
                off += BLOCK
            }
        }
        absorb(aad)
        absorb(ciphertext)
        val (hi, lo) = gfMultiply(xHi xor (aad.size.toLong() * 8), xLo xor (ciphertext.size.toLong() * 8), hHi, hLo)
        val tag = ByteArray(TAG_LEN)
        tag.putLong(0, hi xor encrypted.longAt(16))
        tag.putLong(8, lo xor encrypted.longAt(24))
        return tag
    }

    private companion object {
        const val BLOCK = 16
        const val IV_LEN = 12
        const val TAG_LEN = 16
        const val R = -0x1f00000000000000L // 0xE1 followed by 120 zero bits

        /** Multiplication in GF(2^128) as defined for GHASH (SP 800-38D, Algorithm 1), without data-dependent branches. */
        fun gfMultiply(
            xHi: Long,
            xLo: Long,
            yHi: Long,
            yLo: Long,
        ): Pair<Long, Long> {
            var zHi = 0L
            var zLo = 0L
            var vHi = yHi
            var vLo = yLo
            for (i in 0 until 128) {
                val bit = if (i < 64) (xHi ushr (63 - i)) and 1L else (xLo ushr (127 - i)) and 1L
                val take = -bit
                zHi = zHi xor (vHi and take)
                zLo = zLo xor (vLo and take)
                val reduce = -(vLo and 1L)
                vLo = (vLo ushr 1) or (vHi shl 63)
                vHi = (vHi ushr 1) xor (R and reduce)
            }
            return zHi to zLo
        }

        fun ByteArray.longAt(off: Int): Long {
            var v = 0L
            for (i in 0 until 8) v = (v shl 8) or (this[off + i].toLong() and 0xff)
            return v
        }

        fun ByteArray.putLong(
            off: Int,
            value: Long,
        ) {
            for (i in 0 until 8) this[off + i] = (value ushr (56 - 8 * i)).toByte()
        }
    }
}
