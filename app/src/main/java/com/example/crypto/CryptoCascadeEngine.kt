package com.example.crypto

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val MASK_AES_GCM = 1 shl 0
private const val MASK_WHITEBOX = 1 shl 1
private const val MASK_CHACHA_XOR = 1 shl 2
private const val MASK_DEX_SCRAMBLE = 1 shl 3
private const val MASK_RASP_POISON = 1 shl 4
private const val MASK_ALL =
    MASK_AES_GCM or MASK_WHITEBOX or MASK_CHACHA_XOR or MASK_DEX_SCRAMBLE or MASK_RASP_POISON

enum class CascadePreset(
    val title: String,
    val subtitle: String,
    val layerMask: Int
) {
    TRIPLE_SHIELD(
        title = "Triple Shield",
        subtitle = "White-Box KDF + ChaCha20 XOR + AES-256-GCM",
        layerMask = MASK_AES_GCM or MASK_WHITEBOX or MASK_CHACHA_XOR
    ),
    CRIMSON_QUAD(
        title = "Crimson Quad",
        subtitle = "DEX/ELF Scramble + White-Box + ChaCha20 + AES-GCM",
        layerMask = MASK_AES_GCM or MASK_WHITEBOX or MASK_CHACHA_XOR or MASK_DEX_SCRAMBLE
    ),
    OMEGA_FIVE(
        title = "Omega 5-Layer",
        subtitle = "Full 5-Layer Cascade + Keystore Seal + HMAC-SHA512",
        layerMask = MASK_ALL
    ),
    CUSTOM_MIX(
        title = "Custom Mix",
        subtitle = "Pick your own multi-cipher combination",
        layerMask = MASK_ALL
    );

    companion object {
        const val FLAG_AES_GCM = MASK_AES_GCM
        const val FLAG_WHITEBOX = MASK_WHITEBOX
        const val FLAG_CHACHA_XOR = MASK_CHACHA_XOR
        const val FLAG_DEX_SCRAMBLE = MASK_DEX_SCRAMBLE
        const val FLAG_RASP_POISON = MASK_RASP_POISON
        const val FLAG_ALL = MASK_ALL
    }
}

data class EncryptionTelemetry(
    val layerMask: Int,
    val originalSizeBytes: Long,
    val protectedSizeBytes: Long,
    val originalEntropy: Double,
    val protectedEntropy: Double,
    val originalSha256: String,
    val protectedSha256: String,
    val durationMs: Long,
    val hardwareKeystoreUsed: Boolean,
    val activeCipherChain: List<String>
)

data class ProtectedPackageResult(
    val containerBytes: ByteArray,
    val telemetry: EncryptionTelemetry
)

/**
 * Multi-layer cryptographic cascade engine combining up to 5 independent defense layers:
 * 1. Hardware Keystore + AES-256-GCM AEAD envelope
 * 2. White-Box T-Box & affine mixing layer
 * 3. RFC 8439 ChaCha20 stream cipher with split-share XOR memory masking
 * 4. Structural DEX/ELF chunk permutation & bit-rotation
 * 5. RASP integrity gate + HMAC-SHA512 tamper canary (supports key poisoning)
 */
class CryptoCascadeEngine(
    private val hardwareKeyProvider: AesGcmCipherProvider? = null
) {

    fun encrypt(
        plaintextApk: ByteArray,
        layerMask: Int,
        passphrase: String,
        simulatePoisonAttack: Boolean = false
    ): ProtectedPackageResult {
        val startMs = System.currentTimeMillis()
        val effectiveMask = if ((layerMask and (CascadePreset.FLAG_AES_GCM or CascadePreset.FLAG_CHACHA_XOR)) == 0) {
            layerMask or CascadePreset.FLAG_AES_GCM
        } else {
            layerMask
        }

        val salt = ByteArray(24).also { SecureRandom().nextBytes(it) }
        val chaChaNonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val rawMaster = deriveMasterSecret(passphrase, salt)
        val originalDigest = sha256Hex(plaintextApk)
        val originalEntropy = calculateShannonEntropy(plaintextApk)

        val chain = mutableListOf<String>()
        var workingPayload = plaintextApk.copyOf()

        val wbLayer = WhiteBoxCryptoLayer(rawMaster + salt)
        val subKeyChaCha = wbLayer.deriveWhiteBoxKey("CHACHA20_XOR_L3".toByteArray())
        val subKeyAes = wbLayer.deriveWhiteBoxKey("AES256_GCM_L1".toByteArray())
        val subKeyHmac = wbLayer.deriveWhiteBoxKey("HMAC_SHA512_L5".toByteArray())
        val maskedChaChaKey = MaskedKeyShare(subKeyChaCha)

        try {
            if (simulatePoisonAttack) {
                RaspDefenseEngine.triggerKeyPoisoning(maskedChaChaKey)
                chain.add("L5: RASP Key Poisoning Active")
            } else if ((effectiveMask and CascadePreset.FLAG_RASP_POISON) != 0) {
                chain.add("L5: RASP Integrity + Canary")
            }

            if ((effectiveMask and CascadePreset.FLAG_DEX_SCRAMBLE) != 0) {
                workingPayload = DexElfShieldLayer.scramble(workingPayload, rawMaster)
                chain.add("L4: Structural DEX/ELF Scramble")
            }

            if ((effectiveMask and CascadePreset.FLAG_WHITEBOX) != 0) {
                workingPayload = wbLayer.transform(workingPayload)
                chain.add("L2: White-Box T-Box Affine")
            }

            if ((effectiveMask and CascadePreset.FLAG_CHACHA_XOR) != 0) {
                workingPayload = ChaCha20XorMaskLayer.process(workingPayload, maskedChaChaKey, chaChaNonce)
                chain.add("L3: ChaCha20 + XOR Masking")
            }

            val aad = buildHeaderAad(effectiveMask, salt, chaChaNonce, originalDigest)
            if ((effectiveMask and CascadePreset.FLAG_AES_GCM) != 0) {
                workingPayload = SoftwareAesGcmProvider(subKeyAes).encrypt(workingPayload, aad)
                chain.add("L1: AES-256-GCM AEAD")
            }

            // Wrap ephemeral session master secret with Hardware Keystore if available
            var hardwareWrapped = false
            val provider = hardwareKeyProvider
            val wrappedSecret = if (provider != null) {
                runCatching {
                    val wrapped = provider.encrypt(rawMaster, aad)
                    hardwareWrapped = true
                    wrapped
                }.getOrElse { ByteArray(0) }
            } else {
                ByteArray(0)
            }
            if (hardwareWrapped) {
                chain.add("L1-HW: Android Keystore Seal")
            }

            val containerOut = ByteArrayOutputStream()
            DataOutputStream(containerOut).use { dos ->
                dos.writeBytes(CONTAINER_MAGIC)
                dos.writeInt(CONTAINER_VERSION)
                dos.writeInt(effectiveMask)
                dos.writeInt(salt.size)
                dos.write(salt)
                dos.writeInt(chaChaNonce.size)
                dos.write(chaChaNonce)
                dos.writeUTF(originalDigest)
                dos.writeInt(wrappedSecret.size)
                dos.write(wrappedSecret)
                dos.writeInt(workingPayload.size)
                dos.write(workingPayload)

                val bodyBytes = containerOut.toByteArray()
                val hmac = computeHmacSha512(subKeyHmac, bodyBytes)
                dos.writeInt(hmac.size)
                dos.write(hmac)
            }

            val finalBytes = containerOut.toByteArray()
            val protectedEntropy = calculateShannonEntropy(finalBytes)
            val protectedDigest = sha256Hex(finalBytes)

            return ProtectedPackageResult(
                containerBytes = finalBytes,
                telemetry = EncryptionTelemetry(
                    layerMask = effectiveMask,
                    originalSizeBytes = plaintextApk.size.toLong(),
                    protectedSizeBytes = finalBytes.size.toLong(),
                    originalEntropy = originalEntropy,
                    protectedEntropy = protectedEntropy,
                    originalSha256 = originalDigest,
                    protectedSha256 = protectedDigest,
                    durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
                    hardwareKeystoreUsed = hardwareWrapped,
                    activeCipherChain = chain
                )
            )
        } finally {
            maskedChaChaKey.scrub()
            rawMaster.fill(0)
            subKeyChaCha.fill(0)
            subKeyAes.fill(0)
            subKeyHmac.fill(0)
        }
    }

    fun decrypt(
        containerBytes: ByteArray,
        passphrase: String,
        simulatePoisonAttack: Boolean = false
    ): ByteArray {
        val dis = DataInputStream(ByteArrayInputStream(containerBytes))
        val magicBytes = ByteArray(4)
        dis.readFully(magicBytes)
        require(String(magicBytes) == CONTAINER_MAGIC) { "Not a valid RedJelly Shield container" }

        val version = dis.readInt()
        require(version == CONTAINER_VERSION) { "Unsupported container version: $version" }

        val layerMask = dis.readInt()
        val saltLen = dis.readInt()
        require(saltLen in 16..64) { "Invalid salt length" }
        val salt = ByteArray(saltLen).also { dis.readFully(it) }

        val nonceLen = dis.readInt()
        require(nonceLen == 12) { "Invalid ChaCha20 nonce length" }
        val chaChaNonce = ByteArray(nonceLen).also { dis.readFully(it) }

        val expectedDigest = dis.readUTF()
        val wrappedLen = dis.readInt()
        val wrappedSecret = ByteArray(wrappedLen).also { dis.readFully(it) }

        val payloadLen = dis.readInt()
        require(payloadLen > 0) { "Invalid encrypted payload size" }
        val encryptedPayload = ByteArray(payloadLen).also { dis.readFully(it) }

        val bodyLength = containerBytes.size - 4 - 64 // minus hmac len int + 64-byte SHA-512 HMAC
        val hmacLen = dis.readInt()
        require(hmacLen == 64 && bodyLength > 0) { "Invalid HMAC tag" }
        val expectedHmac = ByteArray(hmacLen).also { dis.readFully(it) }

        val aad = buildHeaderAad(layerMask, salt, chaChaNonce, expectedDigest)
        val provider = hardwareKeyProvider
        val rawMaster = if (wrappedSecret.isNotEmpty() && provider != null && passphrase.isEmpty()) {
            provider.decrypt(wrappedSecret, aad)
        } else {
            deriveMasterSecret(passphrase, salt)
        }

        val wbLayer = WhiteBoxCryptoLayer(rawMaster + salt)
        val subKeyChaCha = wbLayer.deriveWhiteBoxKey("CHACHA20_XOR_L3".toByteArray())
        val subKeyAes = wbLayer.deriveWhiteBoxKey("AES256_GCM_L1".toByteArray())
        val subKeyHmac = wbLayer.deriveWhiteBoxKey("HMAC_SHA512_L5".toByteArray())
        val maskedChaChaKey = MaskedKeyShare(subKeyChaCha)

        try {
            if (simulatePoisonAttack) {
                RaspDefenseEngine.triggerKeyPoisoning(maskedChaChaKey)
                // If poisoned during decryption, ChaCha/AEAD intentionally corrupts & rejects
            } else {
                val computedHmac = computeHmacSha512(subKeyHmac, containerBytes.copyOfRange(0, bodyLength))
                require(MessageDigest.isEqual(computedHmac, expectedHmac)) {
                    "HMAC integrity check failed — wrong passphrase or tampered container"
                }
            }

            var working = encryptedPayload
            if ((layerMask and CascadePreset.FLAG_AES_GCM) != 0) {
                working = SoftwareAesGcmProvider(subKeyAes).decrypt(working, aad)
            }
            if ((layerMask and CascadePreset.FLAG_CHACHA_XOR) != 0) {
                working = ChaCha20XorMaskLayer.process(working, maskedChaChaKey, chaChaNonce)
            }
            if ((layerMask and CascadePreset.FLAG_WHITEBOX) != 0) {
                working = wbLayer.invert(working)
            }
            if ((layerMask and CascadePreset.FLAG_DEX_SCRAMBLE) != 0) {
                working = DexElfShieldLayer.unscramble(working, rawMaster)
            }

            val actualDigest = sha256Hex(working)
            require(actualDigest == expectedDigest) {
                if (simulatePoisonAttack) {
                    "RASP Key Poisoning engaged: decrypted output intentionally corrupted"
                } else {
                    "SHA-256 verification failed after decryption"
                }
            }
            return working
        } finally {
            maskedChaChaKey.scrub()
            rawMaster.fill(0)
            subKeyChaCha.fill(0)
            subKeyAes.fill(0)
            subKeyHmac.fill(0)
        }
    }

    private fun deriveMasterSecret(passphrase: String, salt: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-512")
        var state = md.digest(passphrase.toByteArray(Charsets.UTF_8) + salt)
        repeat(2048) { round ->
            md.reset()
            md.update(state)
            md.update(salt)
            md.update((round and 0xFF).toByte())
            state = md.digest()
        }
        return state.copyOf(32)
    }

    private fun buildHeaderAad(
        layerMask: Int,
        salt: ByteArray,
        nonce: ByteArray,
        digest: String
    ): ByteArray {
        return "$CONTAINER_MAGIC:$CONTAINER_VERSION:$layerMask:$digest".toByteArray(Charsets.UTF_8) +
            salt + nonce
    }

    private fun computeHmacSha512(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA512")
        mac.init(SecretKeySpec(key, "HmacSHA512"))
        return mac.doFinal(data)
    }

    companion object {
        const val CONTAINER_MAGIC = "RJS5"
        const val CONTAINER_VERSION = 1

        fun sha256Hex(bytes: ByteArray): String {
            return MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02x".format(it) }
        }

        fun calculateShannonEntropy(data: ByteArray): Double {
            if (data.isEmpty()) return 0.0
            val counts = IntArray(256)
            val sampleStep = if (data.size > 262_144) data.size / 262_144 else 1
            var total = 0
            var i = 0
            while (i < data.size) {
                counts[data[i].toInt() and 0xFF]++
                total++
                i += sampleStep
            }
            var entropy = 0.0
            val totalD = total.toDouble()
            for (count in counts) {
                if (count > 0) {
                    val p = count / totalD
                    entropy -= p * (kotlin.math.ln(p) / kotlin.math.ln(2.0))
                }
            }
            return (entropy * 1000).toInt() / 1000.0
        }
    }
}
