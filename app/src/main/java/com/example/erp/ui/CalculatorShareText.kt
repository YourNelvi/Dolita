package com.example.erp.ui

import com.example.erp.data.CurrencyConverter
import com.example.erp.data.DolarQuote
import com.example.erp.data.PaymentProfile
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The caption a calculator RESULT is shared as.
 *
 * The `EXTRA_TEXT` half of the share: `ShareImage` draws a card out of these
 * same lines and sends both together, so the amounts stay selectable and the
 * picture carries the day's rate. The payload stays plain text on purpose —
 * it is what the reader pastes into a calculator, and it is what still goes out
 * when the card cannot be drawn.
 *
 * The rate alone is already shareable from the hero. What this adds is the
 * answer the user actually produced: the divisa amount first, what it comes to
 * in bolívares next, and the rate that produced the conversion under them. A
 * pure object with no Android types so the whole payload can be asserted on a
 * plain JVM: what leaves the device is decided here, not inside a click
 * handler.
 *
 * The message ends there. It used to close with the total again — the same
 * amounts the reader had already met two lines above — so the last line is the
 * rate now. The day stays on the card, where the picture can carry it without
 * turning the message into a timestamp.
 */
object CalculatorShareText {

    private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    /**
     * @param bolivaresDigits the Bolívares field's digit string, exactly as the
     *   card holds it ("123456" is 1.234,56). Read as digits, not as a formatted
     *   string, so the message shows the amount the user sees rather than a
     *   second formatting of the same number.
     * @param divisaDigits the divisa field's digit string.
     * @param highPrecision same digit rule the screen renders the rate with:
     *   four decimals when the user asked for them, two otherwise.
     * @param nowMillis injectable so the "when this was sent" line is testable.
     * @param payment the profile to attach as a payment block, or null to send
     *   the calculation alone. The block never touches the amounts or the date.
     * @return the text to share, or **null** when there is nothing worth
     *   sending: no rate, or nothing typed at all. A message that carries a
     *   rate and two blank amounts teaches the reader nothing, so the caller
     *   never launches a share sheet for it.
     */
    fun build(
        quote: DolarQuote?,
        bolivaresDigits: String,
        divisaDigits: String,
        highPrecision: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
        nowMillis: Long = System.currentTimeMillis(),
        payment: PaymentProfile? = null
    ): String? = content(
        quote = quote,
        bolivaresDigits = bolivaresDigits,
        divisaDigits = divisaDigits,
        highPrecision = highPrecision,
        zoneId = zoneId,
        locale = locale,
        nowMillis = nowMillis,
        payment = payment
    )?.toText()

    /**
     * The same payload as structured content, so the caption and the card are
     * built from one place. The null rules are exactly [build]'s: no rate, or
     * no typed amount, means there is nothing to send.
     */
    fun content(
        quote: DolarQuote?,
        bolivaresDigits: String,
        divisaDigits: String,
        highPrecision: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
        nowMillis: Long = System.currentTimeMillis(),
        payment: PaymentProfile? = null
    ): ShareContent? {
        if (quote == null) return null

        // An empty field is "the user has not typed that yet", which is not the
        // same as zero: it is omitted rather than printed as 0,00.
        val bolivares = amount(bolivaresDigits)
        val divisa = amount(divisaDigits)
        if (bolivares == null && divisa == null) return null

        val fracDigits = if (highPrecision) 4 else 2
        val priceFormat = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = fracDigits
            maximumFractionDigits = fracDigits
        }
        val sentAt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val currency = quote.fuente.uppercase()

        // Two lines, no decoration: what the amount comes to, and the rate that
        // did it. The divisa leads because it is the amount the user is working
        // with; the bolívares are what it comes to. A half-empty conversion line
        // is built from the sides that exist rather than padded with a blank.
        val conversion = buildList {
            divisa?.let { add("$currency $it") }
            bolivares?.let { add("Bs $it") }
        }.joinToString(" = ")

        return ShareContent(
            title = quote.nombre,
            body = listOf(
                conversion,
                "Tasa: Bs ${priceFormat.format(quote.promedio)}"
            ),
            payment = payment?.shareLines().orEmpty(),
            footnote = "Tasa del ${RateShareText.quoteDay(quote.fechaActualizacion)} · ${timeFormat.format(sentAt)}"
        )
    }

    /**
     * The amount as the card shows it, reusing the card's own digits-to-"es-VE"
     * formatting so the shared number and the on-screen number are the same
     * string, not two spellings of one value.
     */
    private fun amount(digits: String): String? =
        CurrencyConverter.parseDigits(digits)?.let { CurrencyConverter.format(it) }
}
