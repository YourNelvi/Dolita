package com.example.erp.ui

import com.example.erp.data.DolarQuote
import com.example.erp.data.PaymentProfile
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The caption a rate is shared as.
 *
 * This is the `EXTRA_TEXT` half of the share: `ShareImage` draws a card out of
 * these same lines and sends both together, so the number stays selectable and
 * the picture carries the day's rate. The payload stays plain text on purpose —
 * it is what the reader pastes into a calculator, and it is what still goes out
 * when the card cannot be drawn.
 *
 * A pure object with no Android types so the whole payload can be asserted on a
 * plain JVM: what actually leaves the device is decided here, not inside a
 * click handler.
 *
 * Every value comes from the quote itself, plus the moment the share happens —
 * never a re-fetch and never a stored "last shared" string. The caption is the
 * rate's name and its amount in bolívares, nothing else: the closing line that
 * restated the same figure is gone, and the day and the hour stay on the card.
 */
object RateShareText {

    private val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    /**
     * @param highPrecision same digit rule the screen renders with: four
     *   decimals when the user asked for them, two otherwise.
     * @param nowMillis injectable so the "when this was sent" line is testable.
     * @param payment the profile to attach as a payment block, or null to send
     *   the rate alone. The block never touches the figure or the date.
     * @return the text to share, or **null** when there is no quote to describe —
     *   an empty string would put a blank card in front of the reader.
     */
    fun build(
        quote: DolarQuote?,
        highPrecision: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
        nowMillis: Long = System.currentTimeMillis(),
        payment: PaymentProfile? = null
    ): String? = content(quote, highPrecision, zoneId, locale, nowMillis, payment)?.toText()

    /**
     * The same payload as structured content, so the caption and the card are
     * built from one place. A null quote yields null for the same reason
     * [build] does: there is nothing worth sending.
     */
    fun content(
        quote: DolarQuote?,
        highPrecision: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
        nowMillis: Long = System.currentTimeMillis(),
        payment: PaymentProfile? = null
    ): ShareContent? {
        if (quote == null) return null

        val fracDigits = if (highPrecision) 4 else 2
        val priceFormat = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = fracDigits
            maximumFractionDigits = fracDigits
        }
        val sentAt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val rate = "Bs ${priceFormat.format(quote.promedio)}"

        // Two bands, no decoration: what it is and what it costs. The day and
        // the hour stay on the card.
        return ShareContent(
            title = quote.nombre,
            body = listOf(rate),
            payment = payment?.shareLines().orEmpty(),
            footnote = "Tasa del ${quoteDay(quote.fechaActualizacion)} · ${timeFormat.format(sentAt)}"
        )
    }

    /**
     * The quote's own day. `fechaActualizacion` arrives either as a plain day
     * (BCV) or as a full timestamp (P2P); both name the same thing the reader
     * needs, so both land on dd/MM/yyyy. An unrecognised value is passed through
     * untouched rather than dropped — a raw string is still better than a wrong
     * day.
     *
     * Shared with [CalculatorShareText] so both payloads name a rate's day the
     * same way; a second copy of this parsing is how two share messages end up
     * disagreeing about which day a rate belongs to.
     */
    internal fun quoteDay(fechaActualizacion: String): String = try {
        LocalDate.parse(fechaActualizacion).format(dayFormat)
    } catch (_: Exception) {
        try {
            // ISO_DATE_TIME takes both shapes the API uses — an offset
            // ("…T10:30:00-04:00") and a bare local stamp ("…T10:30:00", P2P) —
            // and resolves each to its own day. A parser that only accepts the
            // offset form silently drops the whole day for the P2P source.
            LocalDate.from(DateTimeFormatter.ISO_DATE_TIME.parse(fechaActualizacion))
                .format(dayFormat)
        } catch (_: Exception) {
            fechaActualizacion
        }
    }
}