package com.example.erp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DolitaBackupTest {

    @Test
    fun encodeAndDecode_roundTripsAllFields() {
        val original = DolitaBackupData(
            paymentProfiles = listOf(
                PaymentProfile(
                    id = "1",
                    type = PaymentProfileType.PAGO_MOVIL,
                    telefono = "04120000000",
                    documentoTipo = "V",
                    documentoNumero = "20000000",
                    banco = "Mercantil"
                )
            ),
            priceAlert = BackupPriceAlert(
                enabled = true,
                fuente = "usdt",
                threshold = 120.0,
                direction = "up",
                spreadAlertEnabled = true,
                spreadThresholdPercent = 18.5
            ),
            usdtFilter = UsdtFilter(payTypes = listOf("PagoMovil"), transAmount = "1000"),
            themeId = "DOLAR_VERDE",
            amoledEnabled = true,
            historySamples = listOf(
                BackupRateSample("usd", "Dólar", 100.0, 1_700_000_000_000L, 99.0, 1.01)
            )
        )

        val encoded = DolitaBackup.encode(original, Instant.parse("2026-12-29T00:00:00Z"))
        val decoded = DolitaBackup.decode(encoded)
        assertTrue(decoded is DolitaBackupImportResult.Success)
        val data = (decoded as DolitaBackupImportResult.Success).data
        assertEquals(DolitaBackup.FORMAT, data.format)
        assertEquals(1, data.paymentProfiles.size)
        assertEquals(true, data.priceAlert?.spreadAlertEnabled)
        assertEquals(18.5, data.priceAlert?.spreadThresholdPercent ?: 0.0, 0.001)
        assertEquals(listOf("PagoMovil"), data.usdtFilter.payTypes)
        assertEquals(1, data.historySamples.size)
    }

    @Test
    fun decode_rejectsNewerVersionAndForeignJson() {
        val wrong = DolitaBackup.decode("""{"hello":"world"}""")
        assertEquals(
            DolitaBackupImportResult.Failure(DolitaBackupImportError.NOT_A_BACKUP),
            wrong
        )
        val newer = DolitaBackup.decode("""{"format":"dolita.backup","version":99}""")
        assertEquals(
            DolitaBackupImportResult.Failure(DolitaBackupImportError.NEWER_VERSION),
            newer
        )
    }
}
