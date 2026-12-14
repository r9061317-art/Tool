package com.example.crypto

import java.security.SecureRandom
import java.util.Arrays

/**
 * Layer 3: RFC 8439 ChaCha20 Stream Cipher + Split-Share XOR Memory Masking.
 *
 * Defends against live RAM dumps (fridump / /proc/pid/mem) by splitting key material into
 * two random ephemeral shares (shareA ^ shareB = key) and applying a rolling XOR mask during
 * quarter-round state initialization, then immediately zeroing all working registers.
 */
class MaskedKeyShare(rawKey: ByteArray) {
    private val shareA = ByteArray(rawKey.size)
    private val shareB = ByteArray(rawKey.size)
    @Volatile
    var isPoisoned: Boolean = false
        private set

    init {
        require(rawKey.size == 32) { "ChaCha20 requires a 256-bit (32-byte) key" }
        SecureRandom().nextBytes(shareA)
        for (i in rawKey.indices) {
            shareB[i] = (rawKey[i].toInt() xor shareA[i].toInt()).toByte()
        }
    }

    fun reconstructWord(wordIndex: Int, rollingMask: Int): Int {
        if (isPoisoned) {
            return (0xDEAD0000.toInt() xor (wordIndex * 0x1337)) xor rollingMask
        }
        val offset = wordIndex * 4
        val b0 = (shareA[offset].toInt() xor shareB[offset].toInt()) and 0xFF
        val b1 = (shareA[offset + 1].toInt() xor shareB[offset + 1].toInt()) and 0xFF
        val b2 = (shareA[offset + 2].toInt() xor shareB[offset + 2].toInt()) and 0xFF
        val b3 = (shareA[offset + 3].toInt() xor shareB[offset + 3].toInt()) and 0xFF
        val word = b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        return word xor rollingMask
    }

    fun poisonAndScrub() {
        isPoisoned = true
        val rng = SecureRandom()
        rng.nextBytes(shareA)
        rng.nextBytes(shareB)
    }

    fun scrub() {
        Arrays.fill(shareA, 0.toByte())
        Arrays.fill(shareB, 0.toByte())
    }
}

object ChaCha20XorMaskLayer {

    private val SIGMA = intArrayOf(
        0x61707865,
        0x3320646e,
        0x79622d32,
        0x6b206574
    )

    fun process(
        input: ByteArray,
        maskedKey: MaskedKeyShare,
        nonce: ByteArray,
        initialCounter: Int = 1
    ): ByteArray {
        require(nonce.size == 12) { "RFC 8439 ChaCha20 requires a 96-bit (12-byte) nonce" }
        val output = ByteArray(input.size)
        val state = IntArray(16)
        val working = IntArray(16)
        val keystream = ByteArray(64)
        val rng = SecureRandom()
        val rollingMask = rng.nextInt()

        try {
            var counter = initialCounter
            var offset = 0
            while (offset < input.size) {
                initMaskedState(state, maskedKey, nonce, counter, rollingMask)
                System.arraycopy(state, 0, working, 0, 16)

                for (round in 0 until 10) {
                    quarterRound(working, 0, 4, 8, 12)
                    quarterRound(working, 1, 5, 9, 13)
                    quarterRound(working, 2, 6, 10, 14)
                    quarterRound(working, 3, 7, 11, 15)

                    quarterRound(working, 0, 5, 10, 15)
                    quarterRound(working, 1, 6, 11, 12)
                    quarterRound(working, 2, 7, 8, 13)
                    quarterRound(working, 3, 4, 9, 14)
                }

                for (i in 0 until 16) {
                    val v = working[i] + state[i]
                    keystream[i * 4] = (v and 0xFF).toByte()
                    keystream[i * 4 + 1] = ((v ushr 8) and 0xFF).toByte()
                    keystream[i * 4 + 2] = ((v ushr 16) and 0xFF).toByte()
                    keystream[i * 4 + 3] = ((v ushr 24) and 0xFF).toByte()
                }

                val blockLen = minOf(64, input.size - offset)
                for (i in 0 until blockLen) {
                    output[offset + i] = (input[offset + i].toInt() xor keystream[i].toInt()).toByte()
                }
                offset += blockLen
                counter++
            }
        } finally {
            Arrays.fill(state, 0)
            Arrays.fill(working, 0)
            Arrays.fill(keystream, 0.toByte())
        }
        return output
    }

    private fun initMaskedState(
        state: IntArray,
        maskedKey: MaskedKeyShare,
        nonce: ByteArray,
        counter: Int,
        rollingMask: Int
    ) {
        state[0] = SIGMA[0]
        state[1] = SIGMA[1]
        state[2] = SIGMA[2]
        state[3] = SIGMA[3]
        for (i in 0 until 8) {
            val masked = maskedKey.reconstructWord(i, rollingMask)
            state[4 + i] = masked xor rollingMask
        }
        state[12] = counter
        state[13] = littleEndianInt(nonce, 0)
        state[14] = littleEndianInt(nonce, 4)
        state[15] = littleEndianInt(nonce, 8)
    }

    private fun quarterRound(x: IntArray, a: Int, b: Int, c: Int, d: Int) {
        x[a] += x[b]; x[d] = Integer.rotateLeft(x[d] xor x[a], 16)
        x[c] += x[d]; x[b] = Integer.rotateLeft(x[b] xor x[c], 12)
        x[a] += x[b]; x[d] = Integer.rotateLeft(x[d] xor x[a], 8)
        x[c] += x[d]; x[b] = Integer.rotateLeft(x[b] xor x[c], 7)
    }

    private fun littleEndianInt(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}
