package com.example.erp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.erp.data.PaymentProfile
import com.example.erp.data.PaymentProfileType
import com.example.erp.ui.theme.cardBorderColor
import com.example.erp.ui.theme.cardContainerColor

/**
 * Asks which saved payment profile rides along with a share.
 *
 * The dialog only exists when the user has profiles; without them the share
 * goes out exactly as it did before, because an empty picker is a step that
 * cannot change the answer.
 *
 * Profiles are grouped by type and every row names the account by its holder
 * and summary line, never by decoding the fields again: the same
 * [PaymentProfile.shareLines] the client receives decides what is listed.
 *
 * Each option is its own framed row instead of a bare line of text. The dialog
 * lists several accounts at once and the tap sends one of them to a client, so
 * a row that runs into the next one is a row the user picks wrong. The frame is
 * the same hairline the cards use, which also keeps the rows visible on the
 * AMOLED palette, where every fill is black and only a border separates a
 * surface from its container.
 */
@Composable
fun PaymentProfilePickerDialog(
    profiles: List<PaymentProfile>,
    onSelect: (PaymentProfile?) -> Unit,
    onDismiss: () -> Unit,
    onAddProfile: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "¿Incluir datos de pago?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            if (profiles.isEmpty()) {
                Text(
                    text = "No tienes perfiles guardados",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Many profiles on a small phone: bound the list and let it
                // scroll instead of stretching the dialog past the screen.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    PickerRow(
                        title = "No incluir",
                        muted = true,
                        onClick = { onSelect(null) }
                    )

                    PaymentProfileType.entries.forEach { type ->
                        val group = profiles.filter { it.type == type }
                        if (group.isEmpty()) return@forEach

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(top = 14.dp, bottom = 10.dp)
                        )

                        Text(
                            text = group.first().typeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { profile ->
                                PickerRow(
                                    title = profile.nombre.ifBlank { profile.typeLabel },
                                    subtitle = profile.summaryLine,
                                    onClick = { onSelect(profile) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (profiles.isEmpty()) {
                TextButton(onClick = onAddProfile) {
                    Text("Agregar perfil")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * One option, framed so it reads as a separate target.
 *
 * [muted] marks the option that attaches nothing: it is not a profile, and a
 * title in the same weight as the accounts would present it as one.
 */
@Composable
private fun PickerRow(
    title: String,
    subtitle: String? = null,
    muted: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardContainerColor())
            .border(1.dp, cardBorderColor(), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (muted) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
