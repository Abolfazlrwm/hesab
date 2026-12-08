package io.github.abolfazlrwm.hesab.backup

import io.github.abolfazlrwm.hesab.data.CategoryRule
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BackupTest {
    @Test
    fun encryptDecryptRoundTrip() {
        val plain = "سلام، حساب".toByteArray()
        val encrypted = BackupCrypto.encrypt(plain, "correct horse".toCharArray())
        assertFalse(encrypted.toString(Charsets.ISO_8859_1).contains("حساب"))
        assertArrayEquals(plain, BackupCrypto.decrypt(encrypted, "correct horse".toCharArray()))
    }

    @Test(expected = BackupCrypto.WrongPasswordException::class)
    fun wrongPasswordIsDetected() {
        val encrypted = BackupCrypto.encrypt("data".toByteArray(), "password-1".toCharArray())
        BackupCrypto.decrypt(encrypted, "password-2".toCharArray())
    }

    @Test(expected = BackupCrypto.NotABackupException::class)
    fun randomFilesAreRejected() {
        BackupCrypto.decrypt(ByteArray(64) { it.toByte() }, "x".toCharArray())
    }

    @Test
    fun codecRoundTrip() {
        val rows = DemoData.messages(1_765_000_000_000L).mapNotNull { SmsIngestor.toEntity(it) }
        val file = BackupFile(
            appVersion = "test",
            exportedAt = 1L,
            transactions = rows,
            rules = listOf(CategoryRule("cp:out:8820", "HOUSING")),
        )
        assertEquals(file, BackupCodec.decode(BackupCodec.encode(file)))
    }
}
