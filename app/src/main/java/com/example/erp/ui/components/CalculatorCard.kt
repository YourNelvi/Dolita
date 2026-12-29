package com.example.erp.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.erp.data.CalculatorSuggestions
import com.example.erp.data.CurrencyConverter
import com.example.erp.data.DolarQuote
import com.example.erp.ui.differentialGapLabel
import com.example.erp.ui.theme.accentColor
import com.example.erp.ui.theme.cardBorder
import com.example.erp.ui.theme.cardBorderColor
import com.example.erp.ui.theme.cardContainerColor
import com.example.erp.ui.theme.floatingFrameColor
import com.example.erp.ui.theme.positiveColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

// Amount inputs are numeric: tabular figures keep digits aligned while typing.
private val AmountTextStyle = TextStyle(
    fontSize = 20.sp,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum"
)

/**
 * The rate the calculator prints, with the digits the reader asked for.
 *
 * [fracDigits] is what "Alta precisión" controls: two decimals by default,
 * four when it is on. Formatting stays here rather than in a shared helper
 * because this line is the only place that prints a bare rate next to its
 * currency, without the "Bs" the quote card adds.
 */
internal fun formatCalc(value: Double, fracDigits: Int): String {
    val bd = BigDecimal.valueOf(value).setScale(fracDigits, RoundingMode.HALF_UP)
    val plain = bd.toPlainString().replace('.', ',')
    val parts = plain.split(',')
    val withThousands = parts[0].reversed().chunked(3).joinToString(".").reversed()
    val decimals = parts.getOrNull(1) ?: "0".repeat(fracDigits)
    return "$withThousands,$decimals"
}

/**
 * The other reference the calculator prices against, always in bolivars per
 * unit of the source. For the euro this is the implied value through the
 * official cross and the parallel dollar, which the label names so the number
 * is not mistaken for a euro parallel market that does not exist.
 */
private data class AlternativeMarket(
    val label: String,
    val rate: Double
)

/**
 * @param onAmountsChanged reports the two amount fields as the user has them,
 *   in the digit encoding the fields hold ("123456" is 1.234,56). The share
 *   control lives outside this card, so the amounts it must send are lifted out
 *   here instead of being read out of private state at the click site: one
 *   source of truth, and no second copy that can drift from what is on screen.
 * @param suggestionsEnabled shows the quick dollar amounts under the dollar
 *   field. Turning it off hides them without changing the calculator.
 * @param highPrecision prints the rate with four decimals instead of two, the
 *   same rule the quote card and both share texts follow.
 */
@Composable
fun CalculatorCard(
    quote: DolarQuote?,
    quotes: List<DolarQuote> = emptyList(),
    suggestionsEnabled: Boolean = true,
    highPrecision: Boolean = false,
    paymentProfiles: List<com.example.erp.data.PaymentProfile> = emptyList(),
    onAmountsChanged: (bolivaresDigits: String, divisaDigits: String) -> Unit = { _, _ -> }
) {
    if (quote == null) return
    val rate = quote.promedio
    val shortName = quote.fuente.uppercase()
    // The rate line is the calculator's own copy of the number the quote card
    // shows, so it answers to the same switch: two decimals, or four when the
    // reader turned "Alta precisión" on.
    val rateDigits = if (highPrecision) 4 else 2

    /**
     * The same amount priced against the other reference, so the comparison
     * reads the same whichever tab you are on: on the official rate you learn
     * what the parallel costs you, on the parallel you learn what the official
     * saves you.
     *
     * The euro has no parallel market of its own, so its alternative is the
     * euro valued through the official EUR/USD cross and the parallel dollar
     * rate — but the result is shown in BOLIVARES, because that is the unit the
     * user is counting in. The dollars are the method, not the answer.
     */
    val usdRate = quotes.firstOrNull { it.fuente == "usd" }?.promedio
    val eurRate = quotes.firstOrNull { it.fuente == "eur" }?.promedio
    val usdtRate = quotes.firstOrNull { it.fuente == "usdt" }?.promedio

    val alternative: AlternativeMarket? = remember(quote.fuente, rate, usdRate, eurRate, usdtRate) {
        when (quote.fuente) {
            "usd" -> usdtRate?.let { AlternativeMarket("Al paralelo", it) }
            "usdt" -> usdRate?.let { AlternativeMarket("Al oficial", it) }
            "eur" -> if (usdRate != null && usdRate > 0.0 && usdtRate != null) {
                AlternativeMarket("Al paralelo estimado (vía dólar)", (eurRate!! / usdRate) * usdtRate)
            } else {
                null
            }
            else -> null
        }
    }
    val alternativeRate = alternative?.rate?.takeIf { it > 0.0 && rate > 0.0 }
    var lastEdited by remember { mutableStateOf("ves") }
    // Estado: solo dígitos puros (ej: "1234" = 1234,00)
    var vesDigits by remember { mutableStateOf("") }
    var divDigits by remember { mutableStateOf("100") } // Empezar en 1,00
    var hasTyped by remember { mutableStateOf(false) }
    var showSuggestions by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // The quick amounts are a floating palette, not a permanent row: back
    // closes it without leaving the calculator.
    BackHandler(enabled = showSuggestions) { showSuggestions = false }

    // Estado de animación para cada botón
    var copiedVes by remember { mutableStateOf(false) }
    var copiedDiv by remember { mutableStateOf(false) }

    fun copyToClipboard(text: String, label: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "$label copiado", Toast.LENGTH_SHORT).show()
    }

    // Initialize once per source. Keyed on the source ONLY: a background rate
    // refresh used to reset both fields, which wiped what the user was typing
    // and made the focused field jump under the LazyColumn's bring-into-view.
    LaunchedEffect(quote.fuente) {
        if (!hasTyped) {
            // Nothing of the reader's to preserve. This is the "one unit"
            // preview the card opens with, so re-expressing it in the new
            // currency is correct rather than a loss.
            hasTyped = false
            lastEdited = "div"
            divDigits = "100"
            vesDigits = if (rate > 0.0) CurrencyConverter.toDigits(CurrencyConverter.format(BigDecimal.valueOf(rate))) else ""
        } else {
            // The amount the reader typed is kept, and BOLIVARES is what is
            // kept. Every currency prices the same bolivar, so the bolivares
            // figure is the one amount that is comparable across tabs; switching
            // from dollars to euros should re-price what they entered, not
            // replace it with a unit's worth of the new currency.
            //
            // The foreign amount is derived from it, which is the whole point of
            // the card: the rate factor changes, the quantity in the other
            // currency changes, and the quantity they typed does not.
            lastEdited = "ves"
            divDigits = CurrencyConverter.vesToDiv(vesDigits, rate)
        }
    }

    // A new rate re-prices the calculator but never touches the field being
    // typed in: the user's digits are the source of truth, the rate is a
    // multiplier.
    LaunchedEffect(rate) {
        if (rate <= 0.0) {
            vesDigits = ""
            return@LaunchedEffect
        }
        if (hasTyped) {
            if (lastEdited == "ves") {
                divDigits = CurrencyConverter.vesToDiv(vesDigits, rate)
            } else {
                vesDigits = CurrencyConverter.divToVes(divDigits, rate)
            }
        } else {
            divDigits = "100"
            vesDigits = CurrencyConverter.toDigits(CurrencyConverter.format(BigDecimal.valueOf(rate)))
        }
    }

    // Publish the amounts once they settle — after the prefill above and after
    // every keystroke — so the share control reads exactly what the fields show.
    // Keyed on the digits only: a recomposition with unchanged amounts has
    // nothing new to report.
    LaunchedEffect(vesDigits, divDigits) {
        onAmountsChanged(vesDigits, divDigits)
    }

    // Fintech card: flat surface + hairline border, no M3 elevation.
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor()),
        border = cardBorder(),
        // Fintech cards sit flat: no Material elevation/shadow.
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Conversión a Bs. según $shortName",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            // Only the number rolls: "1 BCV =" and "Bs" stay put so the eye
            // tracks the value, not the sentence.
            if (rate > 0.0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "1 $shortName =",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TickerNumber(
                        value = formatCalc(rate, rateDigits),
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor(),
                        modifier = Modifier.padding(horizontal = 5.dp)
                    )
                    Text(
                        text = "Bs",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    text = "Tasa no disponible",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(16.dp))

            // Campo Bolívares con botón de copiar dentro
            AmountField(
                value = vesDigits,
                label = "Bolívares",
                onValueChange = { raw ->
                    if (!hasTyped) {
                        hasTyped = true
                        // First keystroke replaces the prefilled default: keep only
                        // the freshly typed digits (cursor is pinned to the end, so
                        // the new input arrives appended to the current value).
                        val fresh = CurrencyConverter.normalizeDigits(raw.removePrefix(vesDigits))
                        vesDigits = fresh
                        lastEdited = "ves"
                        divDigits = CurrencyConverter.vesToDiv(vesDigits, rate)
                    } else {
                        vesDigits = CurrencyConverter.normalizeDigits(raw)
                        lastEdited = "ves"
                        divDigits = CurrencyConverter.vesToDiv(vesDigits, rate)
                    }
                },
                trailingIcon = {
                    CopyIconButton(
                        copied = copiedVes,
                        onClick = {
                            val displayValue = if (vesDigits.isNotEmpty()) {
                                val v = CurrencyConverter.parseDigits(vesDigits)
                                if (v != null) CurrencyConverter.format(v) else ""
                            } else {
                                "0,00"
                            }
                            if (displayValue.isNotEmpty()) {
                                copyToClipboard(displayValue, "Bolívares")
                                copiedVes = true
                            }
                        },
                        onReset = { copiedVes = false },
                        contentDescription = "Copiar bolívares"
                    )
                }
            )
            Spacer(Modifier.height(10.dp))

            // Campo divisa con botón de copiar dentro. The quick amounts are
            // a floating palette anchored above this field: they appear when
            // the reader stands on it and leave on selection or first digit.
            val canSuggest = suggestionsEnabled && rate > 0.0 &&
                (quote.fuente == "usd" || quote.fuente == "usdt")
            val dollarInteraction = remember { MutableInteractionSource() }

            LaunchedEffect(dollarInteraction, canSuggest) {
                if (!canSuggest) return@LaunchedEffect
                dollarInteraction.interactions.collect { interaction ->
                    if (interaction is PressInteraction.Release) {
                        showSuggestions = true
                    }
                }
            }
            LaunchedEffect(canSuggest) {
                if (!canSuggest) showSuggestions = false
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                AmountField(
                    value = divDigits,
                    label = shortName,
                    onValueChange = { raw ->
                        // A custom amount means the reader is done with the
                        // shortcuts; keep the field clear of the palette.
                        showSuggestions = false
                        if (!hasTyped) {
                            hasTyped = true
                            // First keystroke replaces the prefilled default (see VES field).
                            val fresh =
                                CurrencyConverter.normalizeDigits(raw.removePrefix(divDigits))
                            divDigits = fresh
                            lastEdited = "div"
                            vesDigits = CurrencyConverter.divToVes(divDigits, rate)
                        } else {
                            divDigits = CurrencyConverter.normalizeDigits(raw)
                            lastEdited = "div"
                            vesDigits = CurrencyConverter.divToVes(divDigits, rate)
                        }
                    },
                    trailingIcon = {
                        CopyIconButton(
                            copied = copiedDiv,
                            onClick = {
                                val displayValue = if (divDigits.isNotEmpty()) {
                                    val v = CurrencyConverter.parseDigits(divDigits)
                                    if (v != null) CurrencyConverter.format(v) else ""
                                } else {
                                    "1,00"
                                }
                                if (displayValue.isNotEmpty()) {
                                    copyToClipboard(displayValue, shortName)
                                    copiedDiv = true
                                }
                            },
                            onReset = { copiedDiv = false },
                            contentDescription = "Copiar $shortName"
                        )
                    },
                    interactionSource = dollarInteraction,
                    onFocusChanged = { focused ->
                        if (focused && canSuggest) showSuggestions = true
                        if (!focused) showSuggestions = false
                    }
                )

                if (showSuggestions && canSuggest) {
                    Popup(
                        alignment = Alignment.TopCenter,
                        offset = IntOffset(
                            x = 0,
                            y = -with(LocalDensity.current) { 92.dp.roundToPx() }
                        ),
                        onDismissRequest = { showSuggestions = false },
                        properties = PopupProperties(focusable = false)
                    ) {
                        AmountSuggestionsPopup(
                            selectedDigits = divDigits,
                            onSelect = { amount ->
                                hasTyped = true
                                lastEdited = "div"
                                divDigits = CalculatorSuggestions.digits(amount)
                                vesDigits = CurrencyConverter.divToVes(divDigits, rate)
                                showSuggestions = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = if (lastEdited == "ves") {
                    "Convertido a $shortName"
                } else {
                    "Convertido a Bs."
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // The same money, priced at the other market.
            val editingBolivares = lastEdited == "ves"
            val entered = if (editingBolivares) {
                CurrencyConverter.parseDigits(vesDigits)
            } else {
                CurrencyConverter.parseDigits(divDigits)
            }
            if (alternativeRate != null && alternative != null && entered != null && entered > BigDecimal.ZERO) {
                // Keep the same conversion direction for both markets, with
                // the arithmetic in CurrencyConverter so it is covered by JVM tests.
                val atSelected = CurrencyConverter.convertForComparison(
                    entered,
                    rate,
                    editingBolivares
                )
                val atOther = CurrencyConverter.convertForComparison(
                    entered,
                    alternativeRate,
                    editingBolivares
                )
                val delta = atOther.subtract(atSelected)
                val difference = delta.abs()
                val unit = if (editingBolivares) shortName else "Bs"
                // Editing bolivars: the output is an asset, more is better.
                // Editing the currency: the output is a cost, less is better.
                val better = if (editingBolivares) delta.signum() > 0 else delta.signum() < 0

                // The question is not what each rate costs — the card already
                // says that above — it is HOW MUCH APART they are. Stating
                // the gap as a percentage AND as money answers both halves,
                // and cannot be misread as a second conversion of the same
                // amount, which is what "EUR 1,00 -> Bs 1.082,38" looked like
                // two lines under "1 EUR = 974,71 Bs".
                //
                // The gap is always quoted over the OFFICIAL rate, on every tab,
                // so the official and parallel views report the same number for
                // the same market instead of two figures that read as two facts.
                val officialReference = if (quote.fuente == "usdt") {
                    // On the parallel tab the selected rate IS the parallel, so
                    // the official side is the alternative.
                    usdRate ?: rate
                } else {
                    rate
                }
                val parallelSide = if (quote.fuente == "usdt") rate else alternativeRate
                val gap = com.example.erp.data.differentialGap(parallelSide, officialReference)
                val gapPercent = gap?.percent ?: 0.0
                val gapPerUnit = gap?.perUnit ?: 0.0
                val gapUp = gap?.parallelAbove ?: false

                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.HorizontalDivider(
                    color = cardBorderColor()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = alternative.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        // The unit comes from the open tab, never from the side the
                        // rate sits on: on the parallel tab the official side of
                        // the gap is the official DOLLAR rate, so that tab is also
                        // "por dólar" — and the percentage above it is the same on
                        // every tab by construction, which is why the Bs figure has
                        // to name its unit to not read as a wrong calculation.
                        text = differentialGapLabel(
                            percent = gapPercent,
                            perUnitBs = gapPerUnit,
                            parallelAbove = gapUp,
                            fuente = quote.fuente
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = accentColor()
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    // Which side is "better" depends on what is being
                    // compared. Dollars are an asset you want MORE of;
                    // bolivars are what you pay, so you want FEWER. Painting
                    // an official rate that saves you money red — because the
                    // number went down — is how a true saving reads as a loss.
                    text = when {
                        editingBolivares && better ->
                            "Te quedan $unit más: ${CurrencyConverter.format(difference)}"
                        editingBolivares ->
                            "Te quedan $unit menos: ${CurrencyConverter.format(difference)}"
                        better -> "Te ahorrás ${CurrencyConverter.format(difference)} Bs"
                        else -> "Te cuesta Bs más: ${CurrencyConverter.format(difference)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (better) {
                        positiveColor()
                    } else {
                        com.example.erp.ui.theme.DownRedLight
                    }
                )

            }

            // The parallel tab asks a question the percentage above cannot
            // answer: how many OFFICIAL dollars is this amount actually worth,
            // and what did the differential cost. Those are two different units,
            // and the gap line above states neither — it only says the two rates
            // are 11% apart. The math lives in CurrencyConverter, where it is
            // unit-testable without a composition.
            val differential = if (quote.fuente == "usdt") {
                // Bound to locals first: smart casts do not survive the closure
                // capture that a composable body implies.
                val officialRate = usdRate
                val amount = entered
                if (officialRate != null && amount != null) {
                    CurrencyConverter.differentialCambiario(amount, rate, officialRate, editingBolivares)
                } else {
                    null
                }
            } else {
                null
            }

            if (differential != null) {
                val officialDollars = differential.officialDollars
                val costExtraBs = differential.costExtraBs
                val overpaying = differential.overpaying

                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.HorizontalDivider(color = cardBorderColor())
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Diferencial cambiario",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    // Naming the base keeps "A dólar oficial" unambiguous: the
                    // reader knows the $111,07 is the answer for THIS amount.
                    text = "Sobre ${CurrencyConverter.format(differential.enteredAmount)} " +
                        if (editingBolivares) "Bs" else shortName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "A dólar oficial (BCV)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "\$${CurrencyConverter.format(officialDollars)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = accentColor()
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (overpaying) "Costo frente a la oficial" else "Ahorro frente a la oficial",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Bs ${CurrencyConverter.format(costExtraBs.abs())}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        // A parallel rate under the official one would be a
                        // saving, and painting that red would be a lie.
                        color = if (overpaying) {
                            com.example.erp.ui.theme.DownRedLight
                        } else {
                            positiveColor()
                        }
                    )
                }
            }

            // Real pairwise differences, not a parallel estimate: each row is
            // the selected rate against another quoted rate, so the same three
            // rates answer the question from every tab. The selected currency
            // is left out by the function itself.
            val otrasDiferencias = com.example.erp.data.diferenciasPorMoneda(
                selectedFuente = quote.fuente,
                usdRate = usdRate,
                usdtRate = usdtRate,
                eurRate = eurRate
            )

            val filasDiferencia = buildList {
                otrasDiferencias.dolarBs?.let { add("Dólar" to it) }
                otrasDiferencias.euroBs?.let { add("Euro" to it) }
                otrasDiferencias.usdtBs?.let { add("USDT" to it) }
            }

            if (filasDiferencia.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.HorizontalDivider(color = cardBorderColor())
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Diferencia en las otras monedas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filasDiferencia.forEach { (nombre, gap) ->
                        DifferentialRow(
                            label = nombre,
                            value = "Bs ${CurrencyConverter.format(gap.abs())}",
                            otherAbove = gap.signum() > 0
                        )
                    }
                }
            }

            CalculatorExtrasSection(
                quote = quote,
                quotes = quotes,
                bolivaresAmount = CurrencyConverter.parseDigits(vesDigits) ?: BigDecimal.ZERO,
                divisaAmount = CurrencyConverter.parseDigits(divDigits) ?: BigDecimal.ZERO,
                paymentProfiles = paymentProfiles
            )
        }
    }
}

/**
 * One currency's difference. The same shape for every row, so the reader
 * compares the numbers without comparing the formatting.
 */
@Composable
private fun DifferentialRow(label: String, value: String, otherAbove: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            // Red when the other currency is worth more bolivares per unit,
            // green when it is worth less. This row is a comparison, not a
            // cost, so the colour only shows direction.
            color = if (otherAbove) {
                com.example.erp.ui.theme.DownRedLight
            } else {
                positiveColor()
            }
        )
    }
}

/**
 * The quick dollar amounts. A single row of equal pills keeps the five values
 * on one line on the narrowest phone, and the selected pill marks the amount
 * currently in the dollar field.
 */
@Composable
private fun AmountSuggestions(
    selectedDigits: String,
    onSelect: (Int) -> Unit
) {
    val shape = RoundedCornerShape(50)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CalculatorSuggestions.amounts.forEach { amount ->
            val digits = CalculatorSuggestions.digits(amount)
            val selected = selectedDigits == digits
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(
                        if (selected) accentColor().copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) accentColor().copy(alpha = 0.55f)
                        else floatingFrameColor(),
                        shape = shape
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) { onSelect(amount) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = amount.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) accentColor()
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * The floating counterpart of [AmountSuggestions]. It sits above the dollar
 * field while that field is focused, so the shortcuts are available only when
 * the reader is actually working on the amount and never rent permanent space
 * in the card.
 */
@Composable
private fun AmountSuggestionsPopup(
    selectedDigits: String,
    onSelect: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.width(300.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 16.dp,
        // A floating panel over a card needs a frame of its own. On AMOLED the
        // theme hairline is invisible against the pure black, so the frame is
        // the only thing that tells the reader where the panel starts.
        border = BorderStroke(1.dp, floatingFrameColor())
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = "Monto rápido",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            AmountSuggestions(
                selectedDigits = selectedDigits,
                onSelect = onSelect
            )
        }
    }
}

@Composable
private fun CopyIconButton(
    copied: Boolean,
    onClick: () -> Unit,
    onReset: () -> Unit,
    contentDescription: String
) {
    // Copy confirmation: a state change, not a direction, so it wears the
    // theme accent instead of the semantic up/down green.
    val haptics = LocalHapticFeedback.current
    val iconColor by animateColorAsState(
        targetValue = if (copied) accentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 300),
        label = "copyIconColor"
    )

    // Auto-reset después de 1.5 segundos
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            onReset()
        }
    }

    IconButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = Modifier.padding(0.dp)
    ) {
        AnimatedContent(
            targetState = copied,
            transitionSpec = {
                scaleIn(animationSpec = tween(300)) + fadeIn(animationSpec = tween(300)) togetherWith
                scaleOut(animationSpec = tween(300)) + fadeOut(animationSpec = tween(300))
            },
            label = "copyIcon"
        ) { isCopied ->
            Icon(
                imageVector = if (isCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                contentDescription = contentDescription,
                // Minimal copy affordance: 18dp glyph inside the 48dp touch target.
                modifier = Modifier.size(18.dp),
                tint = iconColor
            )
        }
    }
}

@Composable
private fun AmountField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: @Composable (() -> Unit)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onFocusChanged: (Boolean) -> Unit = {}
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        trailingIcon = trailingIcon,
        textStyle = AmountTextStyle,
        shape = RoundedCornerShape(12.dp),
        interactionSource = interactionSource,
        colors = OutlinedTextFieldDefaults.colors(
            // Clean inset box sitting on the fintech surface.
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            // Quiet hairline at rest, accent focus ring while editing.
            focusedBorderColor = accentColor(),
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedLabelColor = accentColor(),
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            cursorColor = accentColor()
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = androidx.compose.ui.text.input.ImeAction.Next
        ),
        visualTransformation = NumberVisualTransformation,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { onFocusChanged(it.isFocused) }
    )
}

private object NumberVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        // Calculadora clásica: dígitos entran derecha→izquierda
        // "3" -> "0,03", "30" -> "0,30", "300" -> "3,00", "3000" -> "30,00"
        val formatted = if (digits.isEmpty()) {
            "0,00"
        } else {
            val padded = digits.padStart(3, '0')
            val integerPart = padded.substring(0, padded.length - 2)
            val decimalPart = padded.substring(padded.length - 2)
            val withThousands = integerPart.reversed().chunked(3).joinToString(".").reversed()
            "$withThousands,$decimalPart"
        }
        return TransformedText(
            AnnotatedString(formatted),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int = formatted.length
                override fun transformedToOriginal(offset: Int): Int = digits.length
            }
        )
    }
}
