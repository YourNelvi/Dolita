package com.example.erp.ui

/**
 * The price-alert threshold as it is typed into its field.
 *
 * The field used to rewrite itself on every keystroke: it was remembered keyed
 * on the stored number, so typing "9" stored 9.0 and the state was rebuilt as
 * "9.0" — the next digit landed after a decimal point the user had not typed.
 * It also filtered out the comma, so "930,50" was stored as 93050, a threshold
 * nobody chose. The typing rule therefore lives here, away from Compose, so it
 * can be asserted on a plain JVM.
 *
 * Amounts are in bolivars, so the separator the field shows is the comma. A dot
 * is accepted on input because some keyboards produce one anyway.
 */
object AlertThresholdText {

    private const val SEPARATOR = ','

    /**
     * What a keystroke is allowed to put in the field: digits, and at most one
     * decimal separator, normalized to a comma.
     */
    fun sanitize(raw: String): String {
        val out = StringBuilder(raw.length)
        var hasSeparator = false
        for (ch in raw) {
            when {
                ch.isDigit() -> out.append(ch)
                (ch == SEPARATOR || ch == '.') && !hasSeparator -> {
                    out.append(SEPARATOR)
                    hasSeparator = true
                }
                // Anything else — a letter, a second separator — is not part of
                // an amount. Dropping it is not the same as rejecting the whole
                // text: a pasted "Bs 930,50" still leaves 930,50 in the field.
            }
        }
        return out.toString()
    }

    /** The value to store, or null while the text is not a number at all. */
    fun parse(text: String): Double? = text.replace(SEPARATOR, '.').toDoubleOrNull()

    /** A stored threshold as the field shows it; no threshold reads as empty. */
    fun format(value: Double): String {
        if (!value.isFinite() || value <= 0.0) return ""
        // toBigDecimal() goes through the shortest representation of the double,
        // so 1012.51 stays 1012.51 instead of gaining binary noise.
        return value.toBigDecimal().stripTrailingZeros().toPlainString().replace('.', SEPARATOR)
    }
}
