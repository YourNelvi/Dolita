package com.example.erp.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

/**
 * Full Dolita backup envelope covering payment profiles, price alert config,
 * USDT P2P filter, theme/source preferences, and rate history samples.
 */
@Serializable
data class DolitaBackupData(
    val format: String = "",
    val version: Int = 0,
    val exportedAt: String = "",
    val paymentProfiles: List<PaymentProfile> = emptyList(),
    val priceAlert: BackupPriceAlert? = null,
    val usdtFilter: UsdtFilter = UsdtFilter(),
    val themeId: String? = null,
    val amoledEnabled: Boolean? = null,
    val historySamples: List<BackupRateSample> = emptyList()
)

@Serializable
data class BackupPriceAlert(
    val enabled: Boolean = false,
    val fuente: String = "usdt",
    val threshold: Double = 0.0,
    val direction: String = "up",
    val spreadAlertEnabled: Boolean = false,
    val spreadThresholdPercent: Double = 0.0
)

@Serializable
data class BackupRateSample(
    val fuente: String,
    val nombre: String,
    val precio: Double,
    val timestampEpochMillis: Long,
    val anterior: Double? = null,
    val variacion: Double? = null
) {
    fun toRateSample(): RateSample = RateSample(
        fuente = fuente,
        nombre = nombre,
        precio = precio,
        timestampEpochMillis = timestampEpochMillis,
        anterior = anterior,
        variacion = variacion
    )

    companion object {
        fun fromRateSample(sample: RateSample): BackupRateSample = BackupRateSample(
            fuente = sample.fuente,
            nombre = sample.nombre,
            precio = sample.precio,
            timestampEpochMillis = sample.timestampEpochMillis,
            anterior = sample.anterior,
            variacion = sample.variacion
        )
    }
}

enum class DolitaBackupImportError {
    NOT_A_BACKUP,
    NEWER_VERSION,
    UNREADABLE,
    TOO_LARGE
}

sealed interface DolitaBackupImportResult {
    data class Success(val data: DolitaBackupData) : DolitaBackupImportResult
    data class Failure(val error: DolitaBackupImportError) : DolitaBackupImportResult
}

object DolitaBackup {
    const val FORMAT = "dolita.backup"
    const val VERSION = 1
    const val MAX_FILE_BYTES = 10 * 1024 * 1024

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(data: DolitaBackupData, exportedAt: Instant = Instant.now()): String =
        json.encodeToString(
            data.copy(
                format = FORMAT,
                version = VERSION,
                exportedAt = exportedAt.toString()
            )
        )

    fun decode(text: String): DolitaBackupImportResult {
        val cleaned = text.removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return DolitaBackupImportResult.Failure(DolitaBackupImportError.NOT_A_BACKUP)
        }
        val parsed = runCatching { json.decodeFromString<DolitaBackupData>(cleaned) }
            .getOrElse {
                return DolitaBackupImportResult.Failure(DolitaBackupImportError.NOT_A_BACKUP)
            }
        if (parsed.format != FORMAT || parsed.version < 1) {
            return DolitaBackupImportResult.Failure(DolitaBackupImportError.NOT_A_BACKUP)
        }
        if (parsed.version > VERSION) {
            return DolitaBackupImportResult.Failure(DolitaBackupImportError.NEWER_VERSION)
        }
        return DolitaBackupImportResult.Success(parsed)
    }
}
