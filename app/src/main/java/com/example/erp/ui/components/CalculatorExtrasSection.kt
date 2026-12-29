package com.example.erp.ui.components

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.erp.data.CalculatorExtras
import com.example.erp.data.CurrencyConverter
import com.example.erp.data.DolarQuote
import com.example.erp.data.PaymentProfile
import com.example.erp.ui.theme.accentColor
import com.example.erp.ui.theme.cardBorderColor
import com.example.erp.ui.theme.positiveColor
import java.math.BigDecimal

/**
 * Collapsible commerce & multi-currency tools shown under the main calculator:
 * - Simultaneous conversion across Bs, USD, EUR, and USDT
 * - IVA (16%) and custom commission (%)
 * - Change (vuelto) and mixed payment remainder
 * - One-tap share combining the calculated Bs amount with a saved payment profile
 */
@Composable
fun CalculatorExtrasSection(
    quote: DolarQuote,
    quotes: List<DolarQuote>,
    bolivaresAmount: BigDecimal,
    divisaAmount: BigDecimal,
    paymentProfiles: List<PaymentProfile> = emptyList()
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var ivaEnabled by remember { mutableStateOf(false) }
    var commissionText by remember { mutableStateOf("") }
    var paidForeignText by remember { mutableStateOf("") }
    var showProfilePicker by remember { mutableStateOf(false) }

    val ratesBySource = remember(quotes) {
        quotes.associate { it.fuente to BigDecimal.valueOf(it.promedio) }
    }
    val multiValues = remember(divisaAmount, quote.fuente, ratesBySource) {
        CalculatorExtras.convertAll(divisaAmount, quote.fuente, ratesBySource)
    }

    val commissionPercent = remember(commissionText) {
        commissionText.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
    }
    val totalWithExtrasBs = remember(bolivaresAmount, ivaEnabled, commissionPercent) {
        val afterIva = if (ivaEnabled) CalculatorExtras.applyIva(bolivaresAmount) else bolivaresAmount
        if (commissionPercent > BigDecimal.ZERO) {
            CalculatorExtras.applyCommission(afterIva, commissionPercent)
        } else {
            afterIva
        }
    }

    val paidForeign = remember(paidForeignText) {
        paidForeignText.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
    }
    val mixedResult = remember(divisaAmount, paidForeign, quote.promedio) {
        CalculatorExtras.calculateMixedPayment(
            totalInForeign = divisaAmount,
            paidInForeign = paidForeign,
            rate = BigDecimal.valueOf(quote.promedio)
        )
    }
    val changeForeign = remember(divisaAmount, paidForeign) {
        CalculatorExtras.calculateChange(total = divisaAmount, paid = paidForeign)
    }

    Spacer(Modifier.height(14.dp))
    HorizontalDivider(color = cardBorderColor())
    Spacer(Modifier.height(6.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(vertical = 6.dp)
            .semantics {
                contentDescription = if (expanded) {
                    "Ocultar herramientas de comercio y conversión múltiple"
                } else {
                    "Mostrar herramientas de comercio y conversión múltiple"
                }
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Más herramientas (IVA, vuelto, multi-moneda)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = accentColor()
        )
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (expanded) "Contraer" else "Expandir",
            tint = accentColor(),
            modifier = Modifier.size(20.dp)
        )
    }

    AnimatedVisibility(visible = expanded) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (multiValues.isNotEmpty()) {
                Text(
                    text = "Equivalente simultáneo",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("usd" to "USD", "eur" to "EUR", "usdt" to "USDT").forEach { (id, label) ->
                        val v = multiValues[id] ?: return@forEach
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyConverter.format(v),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor(),
                unfocusedBorderColor = cardBorderColor(),
                focusedLabelColor = accentColor(),
                cursorColor = accentColor()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = ivaEnabled,
                    onClick = { ivaEnabled = !ivaEnabled },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor().copy(alpha = 0.14f),
                        selectedLabelColor = accentColor()
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = ivaEnabled,
                        borderColor = cardBorderColor(),
                        selectedBorderColor = accentColor().copy(alpha = 0.55f)
                    ),
                    label = { Text("+ IVA 16%") }
                )
                OutlinedTextField(
                    value = commissionText,
                    onValueChange = { if (it.length <= 6) commissionText = it },
                    label = { Text("Comisión %") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            if (ivaEnabled || commissionPercent > BigDecimal.ZERO) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total con recargos (Bs)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Bs ${CurrencyConverter.format(totalWithExtrasBs)}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor()
                    )
                }
            }

            OutlinedTextField(
                value = paidForeignText,
                onValueChange = { if (it.length <= 12) paidForeignText = it },
                label = { Text("Pago recibido en ${quote.fuente.uppercase()} (vuelto / mixto)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            if (paidForeign > BigDecimal.ZERO && divisaAmount > BigDecimal.ZERO) {
                val isOverpaid = changeForeign > BigDecimal.ZERO
                val isExact = changeForeign.compareTo(BigDecimal.ZERO) == 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isExact -> "Pago exacto"
                            isOverpaid -> "Vuelto en ${quote.fuente.uppercase()}"
                            else -> "Resta por pagar en Bs"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when {
                            isExact -> "0,00"
                            isOverpaid -> "${quote.fuente.uppercase()} ${CurrencyConverter.format(changeForeign)}"
                            else -> "Bs ${CurrencyConverter.format(mixedResult.remainingVes)}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOverpaid || isExact) positiveColor() else accentColor()
                    )
                }
            }

            if (paymentProfiles.isNotEmpty() && totalWithExtrasBs > BigDecimal.ZERO) {
                OutlinedButton(
                    onClick = { showProfilePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, cardBorderColor()),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = accentColor()
                    ),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Compartir monto con datos de pago",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("Compartir monto + Pago móvil")
                }
            }
        }
    }

    if (showProfilePicker) {
        PaymentProfilePickerDialog(
            profiles = paymentProfiles,
            onDismiss = { showProfilePicker = false },
            onAddProfile = { showProfilePicker = false },
            onSelect = { profile ->
                showProfilePicker = false
                if (profile != null) {
                    val shareText = CalculatorExtras.buildAmountWithPaymentShareText(
                        vesAmount = totalWithExtrasBs,
                        foreignLabel = quote.fuente.uppercase(),
                        foreignAmount = divisaAmount.takeIf { it > BigDecimal.ZERO },
                        rateLabel = "${formatCalc(quote.promedio, 2)} Bs/${quote.fuente.uppercase()}",
                        profile = profile
                    )
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Compartir monto y pago"))
                }
            }
        )
    }
}
