package com.example.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

interface AesGcmCipherProvider {
    val isHardwareBacked: Boolean
    fun encrypt(plaintext: ByteArray, aad: ByteArray): ByteArray
    fun decrypt(ivAndCiphertext: ByteArray, aad: ByteArray): ByteArray
}

/**
 * Layer 1: AES-256-GCM + Android Hardware Keystore.
 * Defends against non-root and root file system extraction by binding master wrapping keys
 * to TEE / StrongBox hardware when available.
 */
class AndroidKeystoreAesGcmProvider(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : AesGcmCipherProvider {

    override val isHardwareBacked: Boolean
        get() = runCatching { getOrCreateKey() != null }.getOrDefault(false)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                builder.setIsStrongBoxBacked(true)
                generator.init(builder.build())
                return generator.generateKey()
            }
            // Fallback to TEE-backed Keystore if StrongBox is unavailable on device
            builder.setIsStrongBoxBacked(false)
        }

        generator.init(builder.build())
        return generator.generateKey()
    }

    override fun encrypt(plaintext: ByteArray, aad: ByteArray): ByteArray {
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext)
        return ByteArray(1 + iv.size + encrypted.size).apply {
            this[0] = iv.size.toByte()
            System.arraycopy(iv, 0, this, 1, iv.size)
            System.arraycopy(encrypted, 0, this, 1 + iv.size, encrypted.size)
        }
    }

    override fun decrypt(ivAndCiphertext: ByteArray, aad: ByteArray): ByteArray {
        require(ivAndCiphertext.size > 13) { "Invalid AES-GCM payload" }
        val ivLen = ivAndCiphertext[0].toInt() and 0xFF
        require(ivLen in 12..16 && ivAndCiphertext.size > 1 + ivLen) { "Corrupted GCM IV" }
        val iv = ivAndCiphertext.copyOfRange(1, 1 + ivLen)
        val ciphertext = ivAndCiphertext.copyOfRange(1 + ivLen, ivAndCiphertext.size)
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        return cipher.doFinal(ciphertext)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "redjelly_shield_l1_master_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}

/**
 * Portable AES-256-GCM AEAD engine used for per-package session envelopes and JVM tests.
 */
class SoftwareAesGcmProvider(
    private val keyBytes: ByteArray
) : AesGcmCipherProvider {

    override val isHardwareBacked: Boolean = false

    init {
        require(keyBytes.size == 32) { "AES-256 requires a 32-byte key" }
    }

    override fun encrypt(plaintext: ByteArray, aad: ByteArray): ByteArray {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        if (aad.isNotEmpty()) cipher.updateAAD(aad)
        val encrypted = cipher.doFinal(plaintext)
        return ByteArray(1 + iv.size + encrypted.size).apply {
            this[0] = iv.size.toByte()
            System.arraycopy(iv, 0, this, 1, iv.size)
            System.arraycopy(encrypted, 0, this, 1 + iv.size, encrypted.size)
        }
    }

    override fun decrypt(ivAndCiphertext: ByteArray, aad: ByteArray): ByteArray {
        require(ivAndCiphertext.size > 13) { "Invalid AES-GCM payload" }
        val ivLen = ivAndCiphertext[0].toInt() and 0xFF
        val iv = ivAndCiphertext.copyOfRange(1, 1 + ivLen)
        val ciphertext = ivAndCiphertext.copyOfRange(1 + ivLen, ivAndCiphertext.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        if (aad.isNotEmpty()) cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }
}
