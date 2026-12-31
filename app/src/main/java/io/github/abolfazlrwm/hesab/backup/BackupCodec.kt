package io.github.abolfazlrwm.hesab.backup

import io.github.abolfazlrwm.hesab.data.Budget
import io.github.abolfazlrwm.hesab.data.CategoryRule
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupFile(
    val format: Int = FORMAT,
    val appVersion: String,
    val exportedAt: Long,
    val transactions: List<TransactionEntity>,
    val rules: List<CategoryRule>,
    // Backups made before 0.5.0 have none.
    val budgets: List<Budget> = emptyList(),
) {
    companion object {
        const val FORMAT = 1
    }
}

object BackupCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(file: BackupFile): ByteArray = json.encodeToString(file).toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): BackupFile = json.decodeFromString(bytes.toString(Charsets.UTF_8))
}
