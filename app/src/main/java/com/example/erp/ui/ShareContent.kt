package com.example.erp.ui

import com.example.erp.data.ShareCard

/**
 * What a share sends, in the order the reader receives it.
 *
 * The caption and the picture are derived from this one value: [toText] is the
 * message and [toCard] is the same figure drawn on the PNG, so the two cannot
 * disagree about the rate or the amount.
 *
 * [payment] travels in the caption only, never on the picture. A card gets
 * forwarded, screenshotted and re-shared into groups the sender never chose,
 * and an account number does not come back once it leaves. The message is the
 * copy the sender can still read before sending, and it is the one that carries
 * the account to pay into.
 *
 * The caption is [title], [body] and the payment block, in that order, and
 * nothing else: a closing line that repeated the amounts was the same number
 * twice in one message. The card closes with [footnote], the day the rate
 * belongs to.
 */
data class ShareContent(
    val title: String,
    val body: List<String>,
    val payment: List<String> = emptyList(),
    val footnote: String
) {

    /**
     * The caption exactly as it leaves the device.
     *
     * The payment block, when there is one, is last, behind its own header and
     * a blank line of air: the reader meets the figure first and the account to
     * pay it into after.
     */
    fun toText(): String = buildString {
        append(title)
        body.forEach { line -> append('\n').append(line) }
        if (payment.isNotEmpty()) {
            append("\n\nDatos de pago:")
            payment.forEach { line -> append('\n').append(line) }
        }
    }

    /**
     * The same payload as a card, or **null** when there is no figure to draw.
     *
     * The payment block is deliberately left out: it is not part of the figure
     * and the picture outlives the chat it was sent in. It stays in [toText],
     * which is the copy the sender reviews before sending.
     *
     * The rule mirrors [ShareCard.fromText]: a card without a body is an empty
     * plate in the conversation, so the caller falls back to sharing the text.
     */
    fun toCard(): ShareCard? =
        if (body.isEmpty()) null else ShareCard(title, body, footnote)
}
