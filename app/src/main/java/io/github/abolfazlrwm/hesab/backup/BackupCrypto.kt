package io.github.abolfazlrwm.hesab.backup

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-encrypted backup files.
 *
 * Format: `HESAB1` magic · 16-byte salt · 12-byte IV · AES-256-GCM ciphertext (with tag).
 * The key is derived with PBKDF2-HMAC-SHA256 (210,000 iterations, OWASP 2023 guidance).
 */
object BackupCrypto {
    private val MAGIC = "HESAB1".toByteArray(Charsets.US_ASCII)
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128

    class WrongPasswordException : Exception("Wrong password or corrupted backup")
    class NotABackupException : Exception("Not a Hesab backup file")

    fun encrypt(plain: ByteArray, password: CharArray, random: SecureRandom = SecureRandom()): ByteArray {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        val encrypted = cipher.doFinal(plain)
        return ByteBuffer.allocate(MAGIC.size + SALT_BYTES + IV_BYTES + encrypted.size)
            .put(MAGIC).put(salt).put(iv).put(encrypted).array()
    }

    fun decrypt(file: ByteArray, password: CharArray): ByteArray {
        if (file.size < MAGIC.size + SALT_BYTES + IV_BYTES + TAG_BITS / 8 ||
            !file.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)
        ) {
            throw NotABackupException()
        }
        val salt = file.copyOfRange(MAGIC.size, MAGIC.size + SALT_BYTES)
        val iv = file.copyOfRange(MAGIC.size + SALT_BYTES, MAGIC.size + SALT_BYTES + IV_BYTES)
        val encrypted = file.copyOfRange(MAGIC.size + SALT_BYTES + IV_BYTES, file.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        return try {
            cipher.doFinal(encrypted)
        } catch (error: AEADBadTagException) {
            throw WrongPasswordException()
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_BITS)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
