package com.example.erp.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Pure formatters for exporting the locally stored rate history to CSV or JSON.
 *
 * No Android framework classes are touched so the output can be verified
 * directly on the JVM.
 */
object RateHistoryExport {

    private val ISO_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_INSTANT

    /**
     * Renders [samples] as RFC 4180 CSV ordered chronologically.
     *
     * Columns: `timestamp_iso,timestamp_ms,fuente,nombre,precio,anterior,variacion`
     */
    fun toCsv(samples: List<RateSample>): String {
        val sb = StringBuilder()
        sb.appendLine("timestamp_iso,timestamp_ms,fuente,nombre,precio,anterior,variacion")
        for (sample in samples.sortedBy { it.timestampEpochMillis }) {
            val iso = ISO_FORMATTER.format(
                Instant.ofEpochMilli(sample.timestampEpochMillis).atOffset(ZoneOffset.UTC)
            )
            sb.append(csvEscape(iso)).append(',')
                .append(sample.timestampEpochMillis).append(',')
                .append(csvEscape(sample.fuente)).append(',')
                .append(csvEscape(sample.nombre)).append(',')
                .append(sample.precio).append(',')
                .append(sample.anterior?.toString().orEmpty()).append(',')
                .append(sample.variacion?.toString().orEmpty())
                .appendLine()
        }
        return sb.toString()
    }

    /**
     * Renders [samples] as a self-describing JSON document ordered chronologically.
     */
    fun toJson(
        samples: List<RateSample>,
        exportedAt: Instant = Instant.now()
    ): String {
        val array = JSONArray()
        for (sample in samples.sortedBy { it.timestampEpochMillis }) {
            val obj = JSONObject()
                .put("timestampEpochMillis", sample.timestampEpochMillis)
                .put(
                    "timestampIso",
                    ISO_FORMATTER.format(Instant.ofEpochMilli(sample.timestampEpochMillis))
                )
                .put("fuente", sample.fuente)
                .put("nombre", sample.nombre)
                .put("precio", sample.precio)
            sample.anterior?.let { obj.put("anterior", it) }
            sample.variacion?.let { obj.put("variacion", it) }
            array.put(obj)
        }
        return JSONObject()
            .put("format", "dolita.rate-history")
            .put("version", 1)
            .put("exportedAt", exportedAt.toString())
            .put("samples", array)
            .toString(2)
    }

    private fun csvEscape(value: String): String {
        if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            return "\"" + value.replace("\"", "\"\"") + "\""
        }
        return value
    }
}
