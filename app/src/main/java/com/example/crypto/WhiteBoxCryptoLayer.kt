package com.example.crypto

import java.security.MessageDigest

/**
 * Layer 2: White-Box Cryptography (T-Box & Bijective Affine Table Engine).
 *
 * Defends against runtime key extraction (Frida / memory scanning) by baking round keys
 * and bijective input/output encodings into randomized 256-entry substitution tables.
 * The raw derivation key never appears directly in the table entries.
 */
class WhiteBoxCryptoLayer(seedMaterial: ByteArray) {

    private val rounds = 6
    private val forwardTables = Array(rounds) { IntArray(256) }
    private val inverseTables = Array(rounds) { IntArray(256) }
    private val roundMasks = IntArray(rounds)

    init {
        val digest = MessageDigest.getInstance("SHA-512").digest(seedMaterial)
        for (r in 0 until rounds) {
            val perm = IntArray(256) { it }
            var state = ((digest[(r * 4) % digest.size].toInt() and 0xFF) shl 24) or
                ((digest[(r * 4 + 1) % digest.size].toInt() and 0xFF) shl 16) or
                ((digest[(r * 4 + 2) % digest.size].toInt() and 0xFF) shl 8) or
                (digest[(r * 4 + 3) % digest.size].toInt() and 0xFF) xor (0x9E3779B9.toInt() * (r + 1))

            // Deterministic Fisher-Yates bijective S-box construction
            for (i in 255 downTo 1) {
                state = xorshift32(state)
                val j = (state ushr 1) % (i + 1)
                val tmp = perm[i]
                perm[i] = perm[j]
                perm[j] = tmp
            }

            roundMasks[r] = (digest[(32 + r) % digest.size].toInt() and 0xFF) xor (0x5A + r * 19)
            for (x in 0 until 256) {
                val mapped = perm[x] xor roundMasks[r]
                forwardTables[r][x] = mapped
                inverseTables[r][mapped] = x
            }
        }
    }

    /**
     * Applies multi-round White-Box substitution + cross-byte Feistel diffusion.
     * Fully invertible without storing plaintext round keys in memory.
     */
    fun transform(input: ByteArray): ByteArray {
        val out = input.copyOf()
        if (out.isEmpty()) return out
        for (r in 0 until rounds) {
            val table = forwardTables[r]
            var prev = table[r and 0xFF]
            for (i in out.indices) {
                val b = out[i].toInt() and 0xFF
                val mixed = table[(b xor prev) and 0xFF]
                out[i] = mixed.toByte()
                prev = (mixed + (i * 17)) and 0xFF
            }
            // Reverse diffusion pass for full avalanche
            var next = table[(r * 29) and 0xFF]
            for (i in out.indices.reversed()) {
                val b = out[i].toInt() and 0xFF
                val mixed = table[(b xor next) and 0xFF]
                out[i] = mixed.toByte()
                next = (mixed + (i * 31)) and 0xFF
            }
        }
        return out
    }

    fun invert(ciphertext: ByteArray): ByteArray {
        val out = ciphertext.copyOf()
        if (out.isEmpty()) return out
        for (r in (rounds - 1) downTo 0) {
            val fTable = forwardTables[r]
            val iTable = inverseTables[r]

            // Undo reverse diffusion pass
            var next = fTable[(r * 29) and 0xFF]
            for (i in out.indices.reversed()) {
                val enc = out[i].toInt() and 0xFF
                val orig = iTable[enc] xor next
                out[i] = orig.toByte()
                next = (enc + (i * 31)) and 0xFF
            }

            // Undo forward diffusion pass
            var prev = fTable[r and 0xFF]
            for (i in out.indices) {
                val enc = out[i].toInt() and 0xFF
                val orig = iTable[enc] xor prev
                out[i] = orig.toByte()
                prev = (enc + (i * 17)) and 0xFF
            }
        }
        return out
    }

    /**
     * Derives a 32-byte white-box hardened subkey by folding input material through all T-boxes.
     */
    fun deriveWhiteBoxKey(contextTag: ByteArray): ByteArray {
        val expanded = ByteArray(64)
        for (i in expanded.indices) {
            expanded[i] = (contextTag[i % contextTag.size].toInt() xor (i * 13)).toByte()
        }
        val transformed = transform(expanded)
        return MessageDigest.getInstance("SHA-256").digest(transformed)
    }

    private fun xorshift32(x: Int): Int {
        var v = if (x == 0) 0x6D2B79F5 else x
        v = v xor (v shl 13)
        v = v xor (v ushr 17)
        v = v xor (v shl 5)
        return v
    }
}
