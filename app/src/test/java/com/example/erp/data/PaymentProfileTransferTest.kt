package com.example.erp.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.LocalDate

/**
 * The export file is the only copy of the profiles that survives a reinstall,
 * so these cases pin what the user can trust: a backup restores exactly what it
 * holds, a file that is not a Dolita backup is refused instead of guessed, and
 * importing never deletes or rewrites a profile that already lives on the
 * phone.
 */
class PaymentProfileTransferTest {

    private val exportedAt = Instant.parse("2026-12-03T12:00:00Z")

    private fun pagoMovil(id: String = "pm-1", nombre: String = "Ana Pérez") = PaymentProfile(
        id = id,
        type = PaymentProfileType.PAGO_MOVIL,
        nombre = nombre,
        telefono = "04141234567",
        documentoTipo = "V",
        documentoNumero = "12345678",
        banco = "Banesco"
    )

    private fun cuentaBanco(id: String = "cb-1") = PaymentProfile(
        id = id,
        type = PaymentProfileType.CUENTA_BANCO,
        nombre = "Luis Gómez",
        documentoTipo = "E",
        documentoNumero = "87654321",
        banco = "Mercantil",
        numeroCuenta = "01050000000000000000"
    )

    @Test
    fun `round trip keeps every profile`() {
        val profiles = listOf(pagoMovil(), cuentaBanco())

        val result = PaymentProfileTransfer.decode(
            PaymentProfileTransfer.encode(profiles, exportedAt)
        )

        assertEquals(PaymentProfileImportResult.Success(profiles), result)
    }

    @Test
    fun `the file states what it is and when it was written`() {
        val file = JSONObject(PaymentProfileTransfer.encode(listOf(pagoMovil()), exportedAt))

        assertEquals("dolita.payment-profiles", file.getString("format"))
        assertEquals(1, file.getInt("version"))
        assertEquals("2026-12-03T12:00:00Z", file.getString("exportedAt"))
        assertEquals(1, file.getJSONArray("profiles").length())
    }

    @Test
    fun `anything that is not a Dolita backup is rejected`() {
        val notBackups = listOf(
            "",
            "{not json",
            "[]",
            """{"profiles":[]}""",
            """{"format":"otra-app","version":1,"profiles":[]}"""
        )

        notBackups.forEach { raw ->
            assertEquals(
                raw,
                PaymentProfileImportResult.Failure(PaymentProfileImportError.NOT_A_BACKUP),
                PaymentProfileTransfer.decode(raw)
            )
        }
    }

    @Test
    fun `a backup without profiles is rejected`() {
        val raw = PaymentProfileTransfer.encode(emptyList(), exportedAt)

        assertEquals(
            PaymentProfileImportResult.Failure(PaymentProfileImportError.EMPTY),
            PaymentProfileTransfer.decode(raw)
        )
    }

    @Test
    fun `a backup from a newer app version is rejected`() {
        val raw = """
            {"format":"dolita.payment-profiles","version":2,"exportedAt":"2026-12-03T12:00:00Z",
            "profiles":[{"id":"pm-1","type":"PAGO_MOVIL"}]}
        """.trimIndent()

        assertEquals(
            PaymentProfileImportResult.Failure(PaymentProfileImportError.NEWER_VERSION),
            PaymentProfileTransfer.decode(raw)
        )
    }

    @Test
    fun `entries without an id are dropped`() {
        val raw = PaymentProfileTransfer.encode(listOf(pagoMovil(id = ""), cuentaBanco()), exportedAt)

        val result = PaymentProfileTransfer.decode(raw) as PaymentProfileImportResult.Success

        assertEquals(listOf("cb-1"), result.profiles.map { it.id })
    }

    @Test
    fun `the first copy of a duplicated id wins`() {
        val raw = PaymentProfileTransfer.encode(
            listOf(pagoMovil(nombre = "Primera"), pagoMovil(nombre = "Segunda")),
            exportedAt
        )

        val result = PaymentProfileTransfer.decode(raw) as PaymentProfileImportResult.Success

        assertEquals("Primera", result.profiles.single().nombre)
    }

    @Test
    fun `a byte order mark does not break the import`() {
        val raw = "\uFEFF" + PaymentProfileTransfer.encode(listOf(pagoMovil()), exportedAt)

        assertTrue(PaymentProfileTransfer.decode(raw) is PaymentProfileImportResult.Success)
    }

    @Test
    fun `the backup is read from a stream`() {
        val profiles = listOf(pagoMovil(), cuentaBanco())
        val stream = ByteArrayInputStream(
            PaymentProfileTransfer.encode(profiles, exportedAt).toByteArray()
        )

        assertEquals(
            PaymentProfileImportResult.Success(profiles),
            PaymentProfileTransfer.decode(stream)
        )
    }

    @Test
    fun `a stream larger than the limit is rejected`() {
        val oversized = ByteArray(PaymentProfileTransfer.MAX_FILE_BYTES + 1) { ' '.code.toByte() }

        assertEquals(
            PaymentProfileImportResult.Failure(PaymentProfileImportError.TOO_LARGE),
            PaymentProfileTransfer.decode(ByteArrayInputStream(oversized))
        )
    }

    @Test
    fun `merge adds unknown profiles and leaves the local ones untouched`() {
        val existing = listOf(pagoMovil(nombre = "Local"), cuentaBanco())
        val imported = listOf(pagoMovil(nombre = "Del respaldo"), pagoMovil(id = "pm-2", nombre = "Nueva"))

        val merge = PaymentProfileTransfer.merge(existing, imported)

        assertEquals(listOf("pm-1", "cb-1", "pm-2"), merge.profiles.map { it.id })
        assertEquals("Local", merge.profiles.first().nombre)
        assertEquals(1, merge.added)
        assertEquals(1, merge.skipped)
    }

    @Test
    fun `merge never deletes or rewrites what is already saved`() {
        val existing = listOf(pagoMovil(nombre = "Local"), cuentaBanco())
        val imported = listOf(pagoMovil(nombre = "Del respaldo"), cuentaBanco())

        val merge = PaymentProfileTransfer.merge(existing, imported)

        assertEquals(existing, merge.profiles)
        assertEquals(0, merge.added)
        assertEquals(2, merge.skipped)
    }

    @Test
    fun `merge ignores a duplicated id inside the file`() {
        val merge = PaymentProfileTransfer.merge(emptyList(), listOf(pagoMovil(), pagoMovil()))

        assertEquals(1, merge.added)
        assertEquals(0, merge.skipped)
        assertEquals(1, merge.profiles.size)
    }

    @Test
    fun `the suggested file name ends in json`() {
        assertEquals(
            "dolita-perfiles-20261203.json",
            PaymentProfileTransfer.suggestedFileName(LocalDate.of(2026, 12, 3))
        )
    }
}
