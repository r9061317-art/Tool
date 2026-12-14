package com.example.crypto

import java.security.MessageDigest

/**
 * Layer 4: Structural DEX/ELF Header Scrambling & Block Permutation Shield.
 *
 * Strips predictable APK ZIP/DEX/ELF structural alignment via keyed chunk permutation
 * and bit-level Feistel rotation before outer encryption, eliminating static signature
 * anchors against reverse engineering tools.
 */
object DexElfShieldLayer {

    private const val CHUNK_SIZE = 4096

    fun scramble(data: ByteArray, keySeed: ByteArray): ByteArray {
        if (data.isEmpty()) return data
        val out = data.copyOf()
        val digest = MessageDigest.getInstance("SHA-256").digest(keySeed)

        // Phase 1: Keyed bit-rotation + byte-lane XOR whitening
        for (i in out.indices) {
            val k = digest[i % digest.size].toInt() and 0xFF
            val rot = ((k and 0x07) % 7) + 1
            val b = (out[i].toInt() and 0xFF) xor k
            val rotated = ((b shl rot) or (b ushr (8 - rot))) and 0xFF
            out[i] = rotated.toByte()
        }

        // Phase 2: Keyed chunk transposition (keeps length invariant, breaks static offsets)
        val chunkCount = out.size / CHUNK_SIZE
        if (chunkCount > 1) {
            val perm = buildPermutation(chunkCount, digest)
            val permuted = out.copyOf()
            for (idx in 0 until chunkCount) {
                val targetIdx = perm[idx]
                System.arraycopy(out, idx * CHUNK_SIZE, permuted, targetIdx * CHUNK_SIZE, CHUNK_SIZE)
            }
            return permuted
        }
        return out
    }

    fun unscramble(data: ByteArray, keySeed: ByteArray): ByteArray {
        if (data.isEmpty()) return data
        val digest = MessageDigest.getInstance("SHA-256").digest(keySeed)

        val unpermuted = data.copyOf()
        val chunkCount = unpermuted.size / CHUNK_SIZE
        if (chunkCount > 1) {
            val perm = buildPermutation(chunkCount, digest)
            for (idx in 0 until chunkCount) {
                val targetIdx = perm[idx]
                System.arraycopy(data, targetIdx * CHUNK_SIZE, unpermuted, idx * CHUNK_SIZE, CHUNK_SIZE)
            }
        }

        for (i in unpermuted.indices) {
            val k = digest[i % digest.size].toInt() and 0xFF
            val rot = ((k and 0x07) % 7) + 1
            val b = unpermuted[i].toInt() and 0xFF
            val unrotated = ((b ushr rot) or (b shl (8 - rot))) and 0xFF
            unpermuted[i] = (unrotated xor k).toByte()
        }
        return unpermuted
    }

    private fun buildPermutation(count: Int, seed: ByteArray): IntArray {
        val perm = IntArray(count) { it }
        var state = ((seed[0].toInt() and 0xFF) shl 24) or
            ((seed[1].toInt() and 0xFF) shl 16) or
            ((seed[2].toInt() and 0xFF) shl 8) or
            (seed[3].toInt() and 0xFF)
        if (state == 0) state = 0x4A3B2C1D
        for (i in count - 1 downTo 1) {
            state = state xor (state shl 13)
            state = state xor (state ushr 17)
            state = state xor (state shl 5)
            val j = (state ushr 1) % (i + 1)
            val tmp = perm[i]
            perm[i] = perm[j]
            perm[j] = tmp
        }
        return perm
    }
}
