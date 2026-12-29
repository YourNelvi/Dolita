package com.example.erp.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.erp.data.BackupPriceAlert
import com.example.erp.data.BackupRateSample
import com.example.erp.data.DolitaBackup
import com.example.erp.data.DolitaBackupData
import com.example.erp.data.DolitaBackupImportError
import com.example.erp.data.DolitaBackupImportResult
import com.example.erp.data.FileHistoryStore
import com.example.erp.data.PaymentProfileStore
import com.example.erp.data.PriceAlert
import com.example.erp.data.PriceAlertStore
import com.example.erp.data.RateHistoryExport
import com.example.erp.data.UsdtFilterStore
import com.example.erp.data.UsdtPayMethods
import com.example.erp.ui.theme.accentColor
import com.example.erp.ui.theme.cardBorderColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Percentage spread/gap alert configuration (USDT vs BCV USD).
 */
@Composable
fun SpreadAlertSection() {
    val context = LocalContext.current
    val store = remember(context) { PriceAlertStore(context) }
    var config by remember { mutableStateOf(store.load()) }
    var thresholdText by remember {
        mutableStateOf(
            if (config.spreadThresholdPercent > 0.0) {
                config.spreadThresholdPercent.toString()
            } else {
                ""
            }
        )
    }

    fun persist(next: PriceAlertStore.Config) {
        config = next
        store.save(next)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = config.spreadAlertEnabled,
                    role = Role.Switch,
                    onValueChange = { persist(config.copy(spreadAlertEnabled = it)) }
                )
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Alerta por brecha cambiaria (%)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Avisa si el diferencial USDT vs BCV supera el umbral",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = config.spreadAlertEnabled,
                onCheckedChange = null
            )
        }

        if (config.spreadAlertEnabled) {
            OutlinedTextField(
                value = thresholdText,
                onValueChange = { raw ->
                    thresholdText = raw
                    val parsed = raw.replace(',', '.').toDoubleOrNull()
                    if (parsed != null && parsed >= 0.0) {
                        persist(config.copy(spreadThresholdPercent = parsed))
                    }
                },
                label = { Text("Brecha máxima (%) ej. 15") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor(),
                    unfocusedBorderColor = cardBorderColor(),
                    focusedLabelColor = accentColor(),
                    cursorColor = accentColor()
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Binance P2P filters (payment methods and optional transaction amount).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsdtFilterSection() {
    val context = LocalContext.current
    val store = remember(context) { UsdtFilterStore(context) }
    var filter by remember { mutableStateOf(store.load()) }
    var amountText by remember { mutableStateOf(filter.transAmount.orEmpty()) }

    fun persist(next: com.example.erp.data.UsdtFilter) {
        filter = next
        store.save(next)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(color = cardBorderColor())
        Spacer(Modifier.height(4.dp))
        Text(
            text = "FILTROS BINANCE P2P (USDT)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Filtra las ofertas usadas para calcular la tasa paralela (sin selección = todos).",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            UsdtPayMethods.ALL.forEach { (id, label) ->
                val selected = filter.payTypes.contains(id)
                FilterChip(
                    selected = selected,
                    onClick = {
                        val updated = if (selected) {
                            filter.payTypes - id
                        } else {
                            filter.payTypes + id
                        }
                        persist(filter.copy(payTypes = updated))
                    },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor().copy(alpha = 0.14f),
                        selectedLabelColor = accentColor()
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = cardBorderColor(),
                        selectedBorderColor = accentColor().copy(alpha = 0.55f)
                    ),
                    label = { Text(label) }
                )
            }
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { raw ->
                amountText = raw
                persist(filter.copy(transAmount = raw.trim().ifEmpty { null }))
            },
            label = { Text("Monto mínimo en Bs (opcional)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor(),
                unfocusedBorderColor = cardBorderColor(),
                focusedLabelColor = accentColor(),
                cursorColor = accentColor()
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * History CSV/JSON export and full Dolita backup/restore controls.
 */
@Composable
fun ExportAndBackupSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext DolitaBackupImportResult.Failure(DolitaBackupImportError.UNREADABLE)
                    if (bytes.size > DolitaBackup.MAX_FILE_BYTES) {
                        return@withContext DolitaBackupImportResult.Failure(DolitaBackupImportError.TOO_LARGE)
                    }
                    DolitaBackup.decode(bytes.toString(Charsets.UTF_8))
                }.getOrElse {
                    DolitaBackupImportResult.Failure(DolitaBackupImportError.UNREADABLE)
                }
            }

            when (result) {
                is DolitaBackupImportResult.Success -> {
                    val data = result.data
                    withContext(Dispatchers.IO) {
                        if (data.paymentProfiles.isNotEmpty()) {
                            val profileStore = PaymentProfileStore(context)
                            val existing = profileStore.load()
                            val existingIds = existing.map { it.id }.toSet()
                            val merged = existing + data.paymentProfiles.filterNot { it.id in existingIds }
                            profileStore.save(merged)
                        }
                        data.priceAlert?.let { alert ->
                            PriceAlertStore(context).save(
                                PriceAlertStore.Config(
                                    enabled = alert.enabled,
                                    fuente = PriceAlert.Fuente.fromId(alert.fuente),
                                    threshold = alert.threshold,
                                    direction = if (alert.direction == "down") {
                                        PriceAlert.Direccion.ABAJO
                                    } else {
                                        PriceAlert.Direccion.ARRIBA
                                    },
                                    spreadAlertEnabled = alert.spreadAlertEnabled,
                                    spreadThresholdPercent = alert.spreadThresholdPercent
                                )
                            )
                        }
                        UsdtFilterStore(context).save(data.usdtFilter)
                        if (data.historySamples.isNotEmpty()) {
                            val historyStore = FileHistoryStore(FileHistoryStore.defaultDir(context))
                            historyStore.append(data.historySamples.map { it.toRateSample() })
                        }
                    }
                    Toast.makeText(context, "Respaldo restaurado correctamente", Toast.LENGTH_SHORT).show()
                }
                is DolitaBackupImportResult.Failure -> {
                    val message = when (result.error) {
                        DolitaBackupImportError.NOT_A_BACKUP -> "El archivo no es un respaldo válido de Dolita"
                        DolitaBackupImportError.NEWER_VERSION -> "El respaldo pertenece a una versión más nueva"
                        DolitaBackupImportError.TOO_LARGE -> "El archivo es demasiado grande"
                        DolitaBackupImportError.UNREADABLE -> "No se pudo leer el archivo"
                    }
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun shareText(title: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(color = cardBorderColor())
        Spacer(Modifier.height(4.dp))
        Text(
            text = "DATOS, HISTÓRICO Y RESPALDO",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val buttonShape = RoundedCornerShape(12.dp)
        val buttonBorder = BorderStroke(1.dp, cardBorderColor())
        val buttonColors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor())
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val csv = withContext(Dispatchers.IO) {
                            val samples = FileHistoryStore(FileHistoryStore.defaultDir(context)).readCurrentYear()
                            RateHistoryExport.toCsv(samples)
                        }
                        shareText("Histórico Dolita (CSV)", csv)
                    }
                },
                shape = buttonShape,
                border = buttonBorder,
                colors = buttonColors,
                modifier = Modifier.weight(1f)
            ) {
                Text("Exportar CSV")
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val json = withContext(Dispatchers.IO) {
                            val samples = FileHistoryStore(FileHistoryStore.defaultDir(context)).readCurrentYear()
                            RateHistoryExport.toJson(samples)
                        }
                        shareText("Histórico Dolita (JSON)", json)
                    }
                },
                shape = buttonShape,
                border = buttonBorder,
                colors = buttonColors,
                modifier = Modifier.weight(1f)
            ) {
                Text("Exportar JSON")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val backupJson = withContext(Dispatchers.IO) {
                            val profiles = PaymentProfileStore(context).load()
                            val alert = PriceAlertStore(context).load()
                            val filter = UsdtFilterStore(context).load()
                            val samples = FileHistoryStore(FileHistoryStore.defaultDir(context)).readCurrentYear()
                            DolitaBackup.encode(
                                DolitaBackupData(
                                    paymentProfiles = profiles,
                                    priceAlert = BackupPriceAlert(
                                        enabled = alert.enabled,
                                        fuente = alert.fuente.id,
                                        threshold = alert.threshold,
                                        direction = if (alert.direction == PriceAlert.Direccion.ABAJO) "down" else "up",
                                        spreadAlertEnabled = alert.spreadAlertEnabled,
                                        spreadThresholdPercent = alert.spreadThresholdPercent
                                    ),
                                    usdtFilter = filter,
                                    historySamples = samples.map { BackupRateSample.fromRateSample(it) }
                                )
                            )
                        }
                        shareText("Respaldo completo Dolita", backupJson)
                    }
                },
                shape = buttonShape,
                border = buttonBorder,
                colors = buttonColors,
                modifier = Modifier.weight(1f)
            ) {
                Text("Exportar todo")
            }
            OutlinedButton(
                onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/*"))
                },
                shape = buttonShape,
                border = buttonBorder,
                colors = buttonColors,
                modifier = Modifier.weight(1f)
            ) {
                Text("Importar respaldo")
            }
        }
    }
}
