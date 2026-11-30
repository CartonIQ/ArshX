package com.arshx.assistant.data

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Passphrase encryption for backups: PBKDF2-SHA256 key, AES-256-GCM. The passphrase is never stored. */
object Crypto {
    private val MAGIC = "ARSHXENC1".toByteArray()

    fun isEncrypted(b: ByteArray): Boolean = b.size > MAGIC.size + 28 && b.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    private fun key(pass: String, salt: ByteArray): SecretKeySpec {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(f.generateSecret(PBEKeySpec(pass.toCharArray(), salt, 120_000, 256)).encoded, "AES")
    }

    fun encrypt(data: ByteArray, pass: String): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(pass, salt), GCMParameterSpec(128, iv))
        return MAGIC + salt + iv + c.doFinal(data)
    }

    /** Returns null for a wrong passphrase or a damaged file. */
    fun decrypt(b: ByteArray, pass: String): ByteArray? = try {
        val o = MAGIC.size
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(pass, b.copyOfRange(o, o + 16)), GCMParameterSpec(128, b.copyOfRange(o + 16, o + 28)))
        c.doFinal(b, o + 28, b.size - (o + 28))
    } catch (_: Exception) { null }
}
