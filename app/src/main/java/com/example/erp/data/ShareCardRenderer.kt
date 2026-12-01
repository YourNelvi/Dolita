package com.example.erp.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.content.res.ResourcesCompat
import com.example.erp.R
import kotlin.math.max

/**
 * Draws a [ShareCard] onto a bitmap sized for a chat.
 *
 * Canvas rather than a rendered Compose view on purpose: this runs off the
 * composition, must never depend on the current screen, and has to produce the
 * same picture whether the sheet is open or the app is in the background. A
 * Compose view would need a composition and a live window for no gain, because
 * this layout never scrolls, animates or reacts.
 *
 * The card is a landscape picture, not a poster. The figure and the
 * installation code sit side by side in two columns: a rate shared in a chat is
 * read on a phone, where a tall picture is shrunk to fit the bubble and the
 * number ends up smaller than the message around it. A wide card keeps the
 * figure large, keeps the QR large enough to scan, and spends the height it
 * does use on content.
 *
 * Nothing account-related is ever drawn here. The caption that travels with the
 * picture carries the payment block; the picture is the part that gets
 * forwarded beyond the chat the sender chose, so it stays limited to the rate,
 * its day and where to get the app.
 *
 * The width is fixed so the QR keeps a proven size in the rendered file: the
 * code was measured to stop decoding once its modules get thin, and the width
 * of the card is what decides that scale. The height follows the content.
 *
 * The palette is fixed and deliberately independent of the user's theme. A card
 * is read on someone else's phone, in their chat, next to other people's
 * messages: it has to look like the app's card every time, not like a
 * screenshot of whichever palette the sender happens to prefer.
 */
object ShareCardRenderer {

    const val WIDTH = 1080

    private const val PAD = 56f
    private const val PAD_TOP = 56f
    private const val PAD_BOTTOM = 56f
    private const val PLATE_MARGIN = 28f
    private const val PLATE_RADIUS = 36f

    private const val HEADER_HEIGHT = 56f
    private const val GAP_HEADER = 24f

    // Two columns: the figure keeps the room it needs to stay large, and the
    // installation code gets the rest. The gap is the space between the
    // figure and the code, never a margin either of them can eat.
    private const val LEFT_WIDTH = 580f
    private const val COLUMN_GAP = 24f
    private const val RIGHT_WIDTH = WIDTH - PAD * 2 - LEFT_WIDTH - COLUMN_GAP

    private const val TITLE_SIZE = 38f
    private const val GAP_TITLE_HEADLINE = 18f
    private const val HEADLINE_MAX = 116f
    private const val HEADLINE_MIN = 44f

    private const val GAP_HEADLINE_SUPPORT = 14f
    private const val SUPPORT_SIZE = 38f
    private const val SUPPORT_STEP = 38f

    private const val GAP_SUPPORT_DATE = 18f
    private const val FOOTNOTE_SIZE = 28f

    // The installation band: a scannable QR with the invitation and the social
    // handle under it, all inside one panel.
    private const val PROMO_PAD = 16f
    private const val PROMO_RADIUS = 24f
    private const val QR_SIZE = 196f
    private const val PROMO_GAP_QR_TITLE = 12f
    private const val PROMO_TITLE_SIZE = 32f
    private const val PROMO_HINT_SIZE = 23f
    private const val PROMO_GAP_HINT_SOCIAL = 12f
    private const val SOCIAL_ICON_SIZE = 26f
    private const val SOCIAL_TEXT_SIZE = 24f

    private const val MIN_HEIGHT = 520
    private const val MAX_HEIGHT = 840

    private val background = Color.rgb(0x0E, 0x11, 0x16)
    private val plate = Color.rgb(0x17, 0x1A, 0x20)
    private val panel = Color.rgb(0x1C, 0x20, 0x28)
    private val border = Color.rgb(0x2A, 0x2F, 0x38)
    private val panelBorder = Color.rgb(0x2F, 0x35, 0x40)
    private val accent = Color.rgb(0x00, 0xE6, 0x76)
    private val onSurface = Color.WHITE
    private val muted = Color.rgb(0xA8, 0xB0, 0xBD)
    private val promoHint = Color.rgb(0xC7, 0xCE, 0xD9)
    private val dim = Color.rgb(0x8A, 0x93, 0xA0)

    fun render(card: ShareCard, context: Context): Bitmap {
        // The figure, as large as it can be without touching the edges of its
        // column. This is the one thing the reader is here for, so it decides
        // its own size before the bitmap height is known.
        val headline = card.body.firstOrNull()
        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurface
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val headlineSize = headline
            ?.let { fitSize(headlinePaint, it, LEFT_WIDTH, HEADLINE_MAX, HEADLINE_MIN) }
            ?: 0f
        headlinePaint.textSize = headlineSize

        val supporting = card.body.drop(1)

        val leftHeight = leftColumnHeight(headlineSize, supporting.size)
        val rowHeight = max(leftHeight, promoHeight())

        val height = (PAD_TOP + HEADER_HEIGHT + GAP_HEADER + rowHeight + PAD_BOTTOM)
            .toInt()
            .coerceIn(MIN_HEIGHT, MAX_HEIGHT)

        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(background)

        drawPlate(canvas, height)
        drawWordmark(canvas, context)

        val rowTop = PAD_TOP + HEADER_HEIGHT + GAP_HEADER
        drawLeftColumn(canvas, card, headline, headlineSize, headlinePaint, supporting, rowTop)

        val promoX = PAD + LEFT_WIDTH + COLUMN_GAP
        drawPromo(canvas, context, promoX, rowTop, RIGHT_WIDTH)

        return bitmap
    }

    /**
     * Height of the left column: the title, the figure, the supporting lines
     * and the day the rate belongs to.
     */
    private fun leftColumnHeight(headlineSize: Float, supportCount: Int): Float {
        var height = TITLE_SIZE + GAP_TITLE_HEADLINE + headlineSize
        if (supportCount > 0) {
            height += GAP_HEADLINE_SUPPORT + supportCount * SUPPORT_STEP
        }
        return height + GAP_SUPPORT_DATE + FOOTNOTE_SIZE
    }

    /** Height of the installation panel, measured from the same parts it draws. */
    private fun promoHeight(): Float =
        PROMO_PAD * 2 + QR_SIZE + PROMO_GAP_QR_TITLE + PROMO_TITLE_SIZE + 4f +
            PROMO_HINT_SIZE + PROMO_GAP_HINT_SOCIAL + SOCIAL_ICON_SIZE

    private fun drawPlate(canvas: Canvas, height: Int) {
        val rect = RectF(PLATE_MARGIN, PLATE_MARGIN, WIDTH - PLATE_MARGIN, height - PLATE_MARGIN)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = plate }
        canvas.drawRoundRect(rect, PLATE_RADIUS, PLATE_RADIUS, fill)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = border
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(rect, PLATE_RADIUS, PLATE_RADIUS, stroke)
    }

    /**
     * Identity first, so a reader knows where the number came from before
     * reading the number.
     */
    private fun drawWordmark(canvas: Canvas, context: Context) {
        // The launcher mark is the app identity, so it leads the wordmark. The
        // vector itself is white strokes; the green badge is the launcher color.
        val logoTop = PAD_TOP
        val badge = RectF(PAD, logoTop, PAD + HEADER_HEIGHT, logoTop + HEADER_HEIGHT)
        canvas.drawRoundRect(
            badge, 14f, 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x0F, 0x7B, 0x46) }
        )
        drawResource(canvas, context, R.drawable.ic_launcher_foreground, PAD, logoTop, HEADER_HEIGHT)

        val wordmark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurface
            textSize = 48f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        canvas.drawText("Dolita", PAD + 72f, PAD_TOP + 44f, wordmark)

        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRoundRect(
            RectF(PAD + 72f, PAD_TOP + 58f, PAD + 72f + 100f, PAD_TOP + 65f),
            4f, 4f, bar
        )
    }

    /**
     * The left column: what the rate is, how big it is, and the day it belongs
     * to. The date closes the column because a rate without its day is the
     * mistake this card exists to prevent.
     */
    private fun drawLeftColumn(
        canvas: Canvas,
        card: ShareCard,
        headline: String?,
        headlineSize: Float,
        headlinePaint: Paint,
        supporting: List<String>,
        top: Float
    ) {
        var cursor = top

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = TITLE_SIZE
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        canvas.drawText(card.title, PAD, cursor + TITLE_SIZE, titlePaint)
        cursor += TITLE_SIZE + GAP_TITLE_HEADLINE

        if (headline != null) {
            canvas.drawText(headline, PAD, cursor + headlineSize, headlinePaint)
            cursor += headlineSize
        }

        if (supporting.isNotEmpty()) {
            cursor += GAP_HEADLINE_SUPPORT
            val supportPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = SUPPORT_SIZE
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            supporting.forEach { line ->
                canvas.drawText(line, PAD, cursor + SUPPORT_SIZE, supportPaint)
                cursor += SUPPORT_STEP
            }
        }

        cursor += GAP_SUPPORT_DATE
        val footnotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dim
            textSize = FOOTNOTE_SIZE
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        canvas.drawText(card.footnote, PAD, cursor + FOOTNOTE_SIZE, footnotePaint)
    }

    /**
     * The installation band: a scannable QR, a short invitation and the social
     * handle, stacked inside their own panel. Nothing here depends on the
     * reader's theme for the same reason the figure does not — it is printed
     * identity.
     */
    private fun drawPromo(canvas: Canvas, context: Context, x: Float, top: Float, width: Float) {
        val rect = RectF(x, top, x + width, top + promoHeight())
        canvas.drawRoundRect(
            rect, PROMO_RADIUS, PROMO_RADIUS,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = panel }
        )
        canvas.drawRoundRect(
            rect, PROMO_RADIUS, PROMO_RADIUS,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = panelBorder
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )

        val centerX = x + width / 2f
        val qrX = centerX - QR_SIZE / 2f
        val qrY = top + PROMO_PAD
        drawQr(canvas, context, qrX, qrY)

        val invite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurface
            textSize = PROMO_TITLE_SIZE
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val inviteBaseline = qrY + QR_SIZE + PROMO_GAP_QR_TITLE + PROMO_TITLE_SIZE
        canvas.drawText("Descargá Dolita", centerX - invite.measureText("Descargá Dolita") / 2f, inviteBaseline, invite)

        val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = promoHint
            textSize = PROMO_HINT_SIZE
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val hintText = "Escaneá e instalá la app"
        val hintBaseline = inviteBaseline + 4f + PROMO_HINT_SIZE
        canvas.drawText(hintText, centerX - hint.measureText(hintText) / 2f, hintBaseline, hint)

        val handle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = SOCIAL_TEXT_SIZE
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val handleWidth = handle.measureText(ShareBranding.INSTAGRAM_HANDLE)
        val rowWidth = SOCIAL_ICON_SIZE + 10f + handleWidth
        val iconX = centerX - rowWidth / 2f
        val iconY = hintBaseline + PROMO_GAP_HINT_SOCIAL
        drawResource(canvas, context, R.drawable.ic_instagram, iconX, iconY, SOCIAL_ICON_SIZE)
        canvas.drawText(
            ShareBranding.INSTAGRAM_HANDLE,
            iconX + SOCIAL_ICON_SIZE + 10f,
            iconY + SOCIAL_ICON_SIZE - 4f,
            handle
        )
    }

    /** A white tile behind the code keeps its quiet zone on any dark panel. */
    private fun drawQr(canvas: Canvas, context: Context, x: Float, y: Float) {
        val qr = BitmapFactory.decodeResource(context.resources, R.drawable.qr_dolita) ?: return
        try {
            canvas.drawRoundRect(
                RectF(x - 6f, y - 6f, x + QR_SIZE + 6f, y + QR_SIZE + 6f),
                12f, 12f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            )
            canvas.drawBitmap(
                qr,
                null,
                RectF(x, y, x + QR_SIZE, y + QR_SIZE),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
        } finally {
            qr.recycle()
        }
    }

    private fun drawResource(
        canvas: Canvas,
        context: Context,
        resId: Int,
        x: Float,
        y: Float,
        size: Float
    ) {
        val drawable: Drawable = ResourcesCompat.getDrawable(context.resources, resId, null)
            ?: return
        drawable.setBounds(x.toInt(), y.toInt(), (x + size).toInt(), (y + size).toInt())
        drawable.draw(canvas)
    }

    /**
     * Largest size at or below [max] where [text] still fits [maxWidth].
     *
     * Shrinking beats wrapping here: a figure split across two lines stops
     * reading as one amount, and a wrapped line would push the date out of the
     * height measured before drawing.
     */
    private fun fitSize(
        paint: Paint,
        text: String,
        maxWidth: Float,
        max: Float,
        min: Float
    ): Float {
        var size = max
        paint.textSize = size
        while (size > min && paint.measureText(text) > maxWidth) {
            size -= 2f
            paint.textSize = size
        }
        return size
    }
}
