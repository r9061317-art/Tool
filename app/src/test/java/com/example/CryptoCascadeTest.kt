package com.example

import com.example.crypto.CascadePreset
import com.example.crypto.ChaCha20XorMaskLayer
import com.example.crypto.CryptoCascadeEngine
import com.example.crypto.DexElfShieldLayer
import com.example.crypto.MaskedKeyShare
import com.example.crypto.RaspDefenseEngine
import com.example.crypto.SoftwareAesGcmProvider
import com.example.crypto.WhiteBoxCryptoLayer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom

class CryptoCascadeTest {

    @Test
    fun whiteBoxTransformAndInvertRoundtrip() {
        val seed = "redjelly-whitebox-seed".toByteArray()
        val wb = WhiteBoxCryptoLayer(seed)
        val sample = ByteArray(1024).also { SecureRandom().nextBytes(it) }

        val transformed = wb.transform(sample)
        assertFalse(transformed.contentEquals(sample))

        val restored = wb.invert(transformed)
        assertArrayEquals(sample, restored)
    }

    @Test
    fun chacha20XorMaskRoundtripAndPoisoning() {
        val rawKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val payload = "PK\u0003\u0004DEX_ELF_TEST_PAYLOAD_BYTES".repeat(32).toByteArray()

        val shareEnc = MaskedKeyShare(rawKey)
        val encrypted = ChaCha20XorMaskLayer.process(payload, shareEnc, nonce)
        assertFalse(encrypted.contentEquals(payload))

        val shareDec = MaskedKeyShare(rawKey)
        val decrypted = ChaCha20XorMaskLayer.process(encrypted, shareDec, nonce)
        assertArrayEquals(payload, decrypted)

        // Trigger Key Poisoning on active share and confirm corrupted output
        assertTrue(RaspDefenseEngine.triggerKeyPoisoning(shareDec))
        val poisonedOutput = ChaCha20XorMaskLayer.process(encrypted, shareDec, nonce)
        assertFalse(poisonedOutput.contentEquals(payload))
    }

    @Test
    fun dexElfScrambleRoundtrip() {
        val keySeed = "dex-elf-scramble-seed".toByteArray()
        val sample = ByteArray(10_000).also { SecureRandom().nextBytes(it) }
        val scrambled = DexElfShieldLayer.scramble(sample, keySeed)
        assertFalse(scrambled.contentEquals(sample))

        val unscrambled = DexElfShieldLayer.unscramble(scrambled, keySeed)
        assertArrayEquals(sample, unscrambled)
    }

    @Test
    fun fullFiveLayerCascadeRoundtripAndAttacksBlocked() {
        val masterKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val engine = CryptoCascadeEngine(SoftwareAesGcmProvider(masterKey))
        val fakeApk = ByteArray(16_384).also { SecureRandom().nextBytes(it) }
        fakeApk[0] = 0x50
        fakeApk[1] = 0x4B
        fakeApk[2] = 0x03
        fakeApk[3] = 0x04

        for (preset in listOf(
            CascadePreset.TRIPLE_SHIELD,
            CascadePreset.CRIMSON_QUAD,
            CascadePreset.OMEGA_FIVE
        )) {
            val result = engine.encrypt(
                plaintextApk = fakeApk,
                layerMask = preset.layerMask,
                passphrase = "CrimsonJellySecret!99"
            )
            assertTrue(result.telemetry.protectedEntropy > 7.5)

            val decrypted = engine.decrypt(
                containerBytes = result.containerBytes,
                passphrase = "CrimsonJellySecret!99"
            )
            assertArrayEquals(fakeApk, decrypted)

            // Verify Key Poisoning blocks decryption
            val poisonAttempt = runCatching {
                engine.decrypt(
                    containerBytes = result.containerBytes,
                    passphrase = "CrimsonJellySecret!99",
                    simulatePoisonAttack = true
                )
            }
            assertTrue(poisonAttempt.isFailure)

            // Verify Wrong Passphrase blocks decryption
            val wrongPassAttempt = runCatching {
                engine.decrypt(
                    containerBytes = result.containerBytes,
                    passphrase = "WrongPassphrase"
                )
            }
            assertTrue(wrongPassAttempt.isFailure)
        }
    }
}
