package com.example.erp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RateHistoryExportTest {

    private val samples = listOf(
        RateSample("usdt", "USDT (P2P)", 100.5, 1_700_000_000_000L, null, null),
        RateSample("usd", "Dólar, BCV", 90.25, 1_699_999_000_000L, 89.5, 0.84)
    )

    @Test
    fun toCsv_sortsChronologicallyAndEscapesCommas() {
        val csv = RateHistoryExport.toCsv(samples)
        val lines = csv.trim().lines()
        assertEquals(3, lines.size)
        assertEquals("timestamp_iso,timestamp_ms,fuente,nombre,precio,anterior,variacion", lines[0])
        assertTrue(lines[1].contains("\"Dólar, BCV\""))
        assertTrue(lines[1].contains(",89.5,0.84"))
        assertTrue(lines[2].contains(",usdt,USDT (P2P),100.5,,"))
    }

    @Test
    fun toJson_includesFormatVersionAndSortedSamples() {
        val json = RateHistoryExport.toJson(samples, Instant.parse("2026-12-29T00:00:00Z"))
        assertTrue(json.contains("\"format\": \"dolita.rate-history\""))
        assertTrue(json.contains("\"version\": 1"))
        val idxUsd = json.indexOf("\"usd\"")
        val idxUsdt = json.indexOf("\"usdt\"")
        assertTrue(idxUsd in 0 until idxUsdt)
    }
}
