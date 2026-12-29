package com.example.erp.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.erp.R
import com.example.erp.data.HighPrecision
import com.example.erp.data.ThemeMode
import com.example.erp.data.UpdateCheckInterval
import com.example.erp.data.UpdatePreferences
import com.example.erp.notification.NotificationAvailability
import com.example.erp.notification.NotificationHelper
import com.example.erp.ui.AlertThresholdText
import com.example.erp.ui.versionLabel
import com.example.erp.ui.theme.AppTheme
import com.example.erp.ui.theme.accentColor
import com.example.erp.ui.theme.cardBadgeColor
import com.example.erp.ui.theme.cardBorderColor
import com.example.erp.ui.theme.cardContainerColor

/**
 * Where the app's public links live.
 *
 * Both are constants rather than scattered literals so changing a handle is a
 * one-line edit in one place, and so a link can never be wrong in one spot and
 * right in another.
 */
object AppLinks {
    const val GITHUB = "https://github.com/YourNelvi/Dolita"
    const val GITHUB_PROFILE = "https://github.com/YourNelvi"
    const val INSTAGRAM = "https://www.instagram.com/yournelvi/"
}

/**
 * Open [url] outside the app.
 *
 * Guarded: a device with no browser, or one where the handler is missing,
 * throws rather than crashing. A dead link must not take the settings sheet
 * down with it. Returns whether an activity was actually launched.
 */
internal fun openExternal(context: android.content.Context, url: String): Boolean {
    if (url.isBlank()) return false
    return runCatching {
        context.startActivity(
            android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(url)
            )
        )
    }.isSuccess
}

/**
 * GitHub and Instagram, at the bottom of the settings sheet.
 *
 * Two rows and nothing else: these are the only destinations the app has, and
 * a section padded out with platforms it does not use would read as a directory
 * rather than a set of links.
 */
@Composable
private fun SocialLinksSection() {
    val context = LocalContext.current

    val destinos = listOf(
        SocialLink("GitHub", AppLinks.GITHUB, R.drawable.ic_github, tintToTheme = true),
        SocialLink("Instagram", AppLinks.INSTAGRAM, R.drawable.ic_instagram, tintToTheme = false)
    )

    if (destinos.isEmpty()) return

    Spacer(modifier = Modifier.height(24.dp))
    androidx.compose.material3.HorizontalDivider(color = cardBorderColor())
    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = "REDES",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(8.dp))

    destinos.forEach { link ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { openExternal(context, link.url) }
                .padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = androidx.compose.ui.res.painterResource(link.icon),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (link.tintToTheme) {
                    androidx.compose.material3.LocalContentColor.current
                } else {
                    Color.Unspecified
                }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = link.nombre,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "Abrir",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * One destination: what it is called, where it goes, which mark shows it, and
 * whether that mark should follow the theme.
 *
 * A monochrome mark (GitHub) has to be tinted or it disappears on one of the two
 * backgrounds; a mark that carries its own brand colors (Instagram) must never be
 * tinted, or the gradient collapses into a flat silhouette.
 */
private data class SocialLink(
    val nombre: String,
    val url: String,
    val icon: Int,
    val tintToTheme: Boolean
)

/** Sections of the settings screen a notification can jump to. */
enum class SettingsSection { APARIENCIA, ALERTAS }

/**
 * Settings as a full screen, not as a sheet.
 *
 * The sheet had two problems that tuning could not fix: its scroll competed
 * with the drag that closed it, and a stray `clickable` on the panel swallowed
 * taps meant for the rows underneath. A screen has neither — it owns the window,
 * has no dismiss gesture, and leaves through the back arrow or Back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentTheme: AppTheme,
    currentMode: ThemeMode,
    currentDynamicColor: Boolean,
    currentHighPrecisionScope: String,
    currentCalculatorSuggestions: Boolean,
    currentAmoledBlack: Boolean,
    onThemeChange: (AppTheme) -> Unit,
    onModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onHighPrecisionScopeChange: (String) -> Unit,
    onCalculatorSuggestionsChange: (Boolean) -> Unit,
    onAmoledBlackChange: (Boolean) -> Unit,
    isDynamicColorAvailable: Boolean,
    onBack: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    checkingUpdate: Boolean = false,
    paymentProfileCount: Int = 0,
    onOpenPaymentProfiles: () -> Unit = {},
    currentFavoriteSource: String = "usd",
    onFavoriteSourceChange: (String) -> Unit = {},
    currentShareAsImage: Boolean = true,
    onShareAsImageChange: (Boolean) -> Unit = {},
    focusSection: SettingsSection? = null
) {
    BackHandler(onBack = onBack)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Ajustes",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        SettingsContent(
            currentTheme = currentTheme,
            currentMode = currentMode,
            currentDynamicColor = currentDynamicColor,
            currentHighPrecisionScope = currentHighPrecisionScope,
            currentCalculatorSuggestions = currentCalculatorSuggestions,
            currentAmoledBlack = currentAmoledBlack,
            onThemeChange = onThemeChange,
            onModeChange = onModeChange,
            onDynamicColorChange = onDynamicColorChange,
            onHighPrecisionScopeChange = onHighPrecisionScopeChange,
            onCalculatorSuggestionsChange = onCalculatorSuggestionsChange,
            onAmoledBlackChange = onAmoledBlackChange,
            isDynamicColorAvailable = isDynamicColorAvailable,
            onCheckForUpdates = onCheckForUpdates,
            checkingUpdate = checkingUpdate,
            paymentProfileCount = paymentProfileCount,
            onOpenPaymentProfiles = onOpenPaymentProfiles,
            currentFavoriteSource = currentFavoriteSource,
            onFavoriteSourceChange = onFavoriteSourceChange,
            currentShareAsImage = currentShareAsImage,
            onShareAsImageChange = onShareAsImageChange,
            focusSection = focusSection,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@ExperimentalMaterial3Api
@Composable
fun SettingsContent(
    currentTheme: AppTheme,
    currentMode: ThemeMode,
    currentDynamicColor: Boolean,
    currentHighPrecisionScope: String,
    currentCalculatorSuggestions: Boolean,
    currentAmoledBlack: Boolean,
    onThemeChange: (AppTheme) -> Unit,
    onModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onHighPrecisionScopeChange: (String) -> Unit,
    onCalculatorSuggestionsChange: (Boolean) -> Unit,
    onAmoledBlackChange: (Boolean) -> Unit,
    isDynamicColorAvailable: Boolean,
    onCheckForUpdates: () -> Unit = {},
    checkingUpdate: Boolean = false,
    paymentProfileCount: Int = 0,
    onOpenPaymentProfiles: () -> Unit = {},
    currentFavoriteSource: String = "usd",
    onFavoriteSourceChange: (String) -> Unit = {},
    currentShareAsImage: Boolean = true,
    onShareAsImageChange: (Boolean) -> Unit = {},
    focusSection: SettingsSection? = null,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp

    val horizontalPadding = if (screenWidthDp < 360) 16.dp else 24.dp

    var showThemeDialog by remember { mutableStateOf(false) }
    var showFavoriteSourceDialog by remember { mutableStateOf(false) }
    var showHighPrecisionDialog by remember { mutableStateOf(false) }
    val alertsRequester = remember { BringIntoViewRequester() }

    // The update schedule is stored the same way every other preference is:
    // directly in Settings, read back by the checker when it is due to run.
    val context = LocalContext.current
    val updatePreferences = remember(context) { UpdatePreferences(context) }
    var currentUpdateInterval by remember { mutableStateOf(updatePreferences.interval) }
    var showUpdateIntervalDialog by remember { mutableStateOf(false) }

    // A notification about a price alert lands here with ALERTAS, so the reader
    // does not have to hunt for the section it is talking about.
    LaunchedEffect(focusSection) {
        if (focusSection == SettingsSection.ALERTAS) {
            alertsRequester.bringIntoView()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // The settings list outgrew a phone screen. Without a scroll the
            // bottom of it was simply unreachable.
            .verticalScroll(
                state = rememberScrollState(),
                overscrollEffect = null
            )
            .padding(horizontal = horizontalPadding)
            .padding(top = 8.dp, bottom = 24.dp)
    ) {
        // Payment profiles are the shortest path between the rate and getting
        // paid, so they sit above appearance: a reader looking for the account
        // they send to a client should not have to scroll past theme controls.
        Text(
            text = "PAGOS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenPaymentProfiles)
                .padding(vertical = 10.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Perfiles de pago",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Pago móvil y cuenta de banco",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (paymentProfileCount > 0) {
                    "$paymentProfileCount · Administrar"
                } else {
                    "Administrar"
                },
                style = MaterialTheme.typography.labelLarge,
                color = accentColor(),
                modifier = Modifier.padding(start = 12.dp)
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // The favorite only governs the next launch; the source chips above the
        // rate still select freely, and tapping one does not rewrite this.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showFavoriteSourceDialog = true }
                .padding(vertical = 10.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Moneda favorita",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Al abrir la app se muestra esta moneda",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = favoriteSourceLabel(currentFavoriteSource),
                style = MaterialTheme.typography.labelLarge,
                color = accentColor(),
                modifier = Modifier.padding(start = 12.dp)
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Sharing the card is the default because it is what the app did before
        // this switch existed. A reader who wants a plain, selectable message
        // turns it off here, and the share becomes text only.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = currentShareAsImage,
                    role = Role.Switch,
                    onValueChange = onShareAsImageChange
                )
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Compartir como imagen",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Adjunta una tarjeta con la tasa y el monto. Si lo desactivas, se envía solo el texto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = currentShareAsImage,
                onCheckedChange = null
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        androidx.compose.material3.HorizontalDivider(
            color = cardBorderColor()
        )
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "APARIENCIA",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Dynamic Color Toggle
        if (isDynamicColorAvailable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // The whole row toggles, not only the switch: a reader aims
                    // at the label, and a switch that answers alone makes the
                    // rest of the row look broken.
                    .toggleable(
                        value = currentDynamicColor,
                        role = Role.Switch,
                        onValueChange = onDynamicColorChange
                    )
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Color dinámico (Material You)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Usa los colores del fondo de pantalla del sistema",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = currentDynamicColor,
                    // The row owns the gesture; a switch that also handled it
                    // would fire twice for one tap.
                    onCheckedChange = null
                )
            }
            androidx.compose.material3.HorizontalDivider(
                color = cardBorderColor()
            )
        }

        // AMOLED pure black toggle. No auto-detection: Android exposes no API that
        // reports whether the panel is AMOLED, and the Build.MODEL allow-lists that
        // some apps use go stale the day a new phone ships. The user knows their
        // screen; the app only has to honour the choice.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = currentAmoledBlack,
                    role = Role.Switch,
                    onValueChange = onAmoledBlackChange
                )
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Negro puro (AMOLED)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Fondo negro real en modo oscuro. En AMOLED esos píxeles se apagan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = currentAmoledBlack,
                onCheckedChange = null
            )
        }
        androidx.compose.material3.HorizontalDivider(
            color = cardBorderColor()
        )

        // High precision scope: four decimals on every rate, on none, or on any
        // combination of them. A switch could only say "all", which forced the
        // extra decimals on rates the reader was not looking at.
        //
        // The chosen rates sit on the title line, the way "Moneda favorita"
        // already does it: a value centered between a title and a wrapped
        // description reads as belonging to neither.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showHighPrecisionDialog = true }
                .padding(vertical = 10.dp, horizontal = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Alta precisión",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = highPrecisionLabel(currentHighPrecisionScope),
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor(),
                    modifier = Modifier.padding(start = 12.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Cuatro decimales en las tasas que elijas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        androidx.compose.material3.HorizontalDivider(
            color = cardBorderColor()
        )

        // Calculator suggestions Toggle. The calculator itself stays intact;
        // this only hides the quick amounts under the dollar field.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = currentCalculatorSuggestions,
                    role = Role.Switch,
                    onValueChange = onCalculatorSuggestionsChange
                )
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sugerencias en la calculadora",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Atajos de 2, 5, 10, 20 y 50 en el campo de dólares",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = currentCalculatorSuggestions,
                onCheckedChange = null
            )
        }
        androidx.compose.material3.HorizontalDivider(
            color = cardBorderColor()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Theme Mode Selector
        Text(
            text = "Modo de tema",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        val modeInteractionSource = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, cardBorderColor(), RoundedCornerShape(50))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                val isSelected = currentMode == mode
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) cardBadgeColor() else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.outline
                            else Color.Transparent,
                            shape = RoundedCornerShape(50)
                        )
                        .clickable(
                            interactionSource = modeInteractionSource,
                            indication = null
                        ) { onModeChange(mode) }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = mode.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    // Subtle active-state indicator, grown rather than toggled.
                    val modeIndicator by animateDpAsState(
                        targetValue = if (isSelected) 16.dp else 0.dp,
                        animationSpec = tween(MotionDurations.BASE, easing = Emphasized),
                        label = "modeIndicator"
                    )
                    Box(
                        modifier = Modifier
                            .width(modeIndicator)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accentColor())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        androidx.compose.material3.HorizontalDivider(
            color = cardBorderColor()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Theme Selector — button that opens a dialog
        Text(
            text = "Tema de color",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        val lightPrimary = Color(currentTheme.lightPrimary)
        val darkPrimary = Color(currentTheme.darkPrimary)

        // Current theme preview button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardContainerColor())
                .border(1.dp, cardBorderColor(), RoundedCornerShape(16.dp))
                .clickable { showThemeDialog = true }
                .padding(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.size(56.dp, 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(lightPrimary, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(darkPrimary, CircleShape)
                    )
                }
                Text(
                    text = currentTheme.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Cambiar",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        androidx.compose.material3.HorizontalDivider(
            color = cardBorderColor()
        )
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "PREFERENCIAS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(4.dp))

        NotificationStatusSection()

        Spacer(modifier = Modifier.height(12.dp))

        Column(modifier = Modifier.bringIntoViewRequester(alertsRequester)) {
            PriceAlertSection()
            Spacer(modifier = Modifier.height(12.dp))
            SpreadAlertSection()
        }

        Spacer(modifier = Modifier.height(16.dp))
        UsdtFilterSection()

        Spacer(modifier = Modifier.height(16.dp))
        ExportAndBackupSection()

        SocialLinksSection()

        Spacer(modifier = Modifier.height(24.dp))
        androidx.compose.material3.HorizontalDivider(
            color = cardBorderColor()
        )
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "ACTUALIZACIONES",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(4.dp))

        // The interval only governs the check an app launch runs on its own.
        // The button below always runs, whatever is chosen here.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showUpdateIntervalDialog = true }
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Buscar actualizaciones",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = currentUpdateInterval.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = currentUpdateInterval.label,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor(),
                modifier = Modifier.padding(start = 12.dp)
            )
        }

        TextButton(
            onClick = onCheckForUpdates,
            enabled = !checkingUpdate,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (checkingUpdate) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (checkingUpdate) "Buscando actualización…" else "Buscar actualización",
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        androidx.compose.material3.HorizontalDivider(
            color = cardBorderColor()
        )
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "ACERCA DE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Build identity at the very bottom. It is the first thing a bug report
        // needs and the last thing a reader wants to scroll past.
        versionLabel(com.example.erp.BuildConfig.VERSION_NAME)?.let { label ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }

    // Theme Selection Dialog
    if (showThemeDialog) {
        ThemeSelectionDialog(
            currentTheme = currentTheme,
            onThemeSelected = {
                onThemeChange(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showUpdateIntervalDialog) {
        UpdateIntervalDialog(
            current = currentUpdateInterval,
            onSelect = { interval ->
                updatePreferences.interval = interval
                currentUpdateInterval = interval
                showUpdateIntervalDialog = false
            },
            onDismiss = { showUpdateIntervalDialog = false }
        )
    }

    if (showFavoriteSourceDialog) {
        FavoriteSourceDialog(
            current = currentFavoriteSource,
            onSelect = { source ->
                onFavoriteSourceChange(source)
                showFavoriteSourceDialog = false
            },
            onDismiss = { showFavoriteSourceDialog = false }
        )
    }

    if (showHighPrecisionDialog) {
        HighPrecisionScopeDialog(
            current = currentHighPrecisionScope,
            // Toggling keeps the dialog open: this is a set of decisions, and
            // closing on the first tap would force one trip per rate.
            onScopeChange = onHighPrecisionScopeChange,
            onDismiss = { showHighPrecisionDialog = false }
        )
    }
}

/**
 * "Avisame cuando el paralelo pase de 900."
 *
 * The threshold is a plain number field, not a slider: a slider implies
 * precision the rate does not have and makes an exact target fiddly to hit.
 */
/**
 * The two switches that can silence the rate alerts, plus the proof they work.
 *
 * Settings is where a reader looks after an alert did not arrive, and on phones
 * that manage background work themselves (MIUI, EMUI) the notification switch is
 * the first suspect. The state is re-read on every resume, so returning from the
 * system screen updates the row instead of leaving a stale verdict.
 */
@Composable
private fun NotificationStatusSection() {
    val context = LocalContext.current
    var availability by remember { mutableStateOf(NotificationHelper.availability(context)) }

    LifecycleResumeEffect(Unit) {
        availability = NotificationHelper.availability(context)
        onPauseOrDispose { }
    }

    val title = when (availability) {
        NotificationAvailability.AVAILABLE -> "Avisos activos"
        NotificationAvailability.APP_DISABLED -> "Avisos bloqueados"
        NotificationAvailability.CHANNEL_DISABLED -> "Avisos silenciados"
    }
    val detail = when (availability) {
        NotificationAvailability.AVAILABLE ->
            "Dolita puede avisarte cuando BCV publica la próxima tasa."

        NotificationAvailability.APP_DISABLED ->
            "Android no deja que Dolita te avise. Habilitalos para no perderte la próxima tasa."

        NotificationAvailability.CHANNEL_DISABLED ->
            "El canal de la próxima tasa está silenciado. Activalo para volver a recibir el aviso."
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { NotificationHelper.openNotificationSettings(context) }) {
                Text(
                    if (availability == NotificationAvailability.AVAILABLE) {
                        "Ajustes"
                    } else {
                        "Abrir ajustes"
                    }
                )
            }
            if (availability == NotificationAvailability.AVAILABLE) {
                TextButton(onClick = { NotificationHelper.showTestNotification(context) }) {
                    Text("Probar aviso")
                }
            }
        }
    }
}

@Composable
private fun PriceAlertSection() {
    val context = LocalContext.current
    val store = remember(context) { com.example.erp.data.PriceAlertStore(context) }
    var config by remember { mutableStateOf(store.load()) }
    // Not keyed on the stored number. Re-keying rebuilt the text on every
    // keystroke, which put the next digit after a decimal point the user had
    // not typed yet; the field now owns what is on screen while it is edited.
    var thresholdText by remember { mutableStateOf(AlertThresholdText.format(config.threshold)) }

    fun persist(next: com.example.erp.data.PriceAlertStore.Config) {
        config = next
        store.save(next)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = config.enabled,
                    role = Role.Switch,
                    onValueChange = { persist(config.copy(enabled = it)) }
                )
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Avisarme cuando cruce un precio",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Un aviso por cruce, no cada hora",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = config.enabled,
                onCheckedChange = null
            )
        }

        if (config.enabled) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                com.example.erp.data.PriceAlert.Fuente.entries.forEach { fuente ->
                    val isSelected = config.fuente == fuente
                    val label = when (fuente) {
                        com.example.erp.data.PriceAlert.Fuente.USD -> "BCV"
                        com.example.erp.data.PriceAlert.Fuente.EUR -> "Euro"
                        com.example.erp.data.PriceAlert.Fuente.PARALELO -> "Paralelo"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (isSelected) accentColor() else Color.Transparent)
                            .border(1.dp, cardBorderColor(), RoundedCornerShape(50))
                            .clickable { persist(config.copy(fuente = fuente)) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) {
                                androidx.compose.ui.graphics.Color.Black
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    "Sube de" to com.example.erp.data.PriceAlert.Direccion.ARRIBA,
                    "Baja de" to com.example.erp.data.PriceAlert.Direccion.ABAJO
                ).forEach { (label, direction) ->
                    val isSelected = config.direction == direction
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (isSelected) accentColor() else Color.Transparent)
                            .border(1.dp, cardBorderColor(), RoundedCornerShape(50))
                            .clickable { persist(config.copy(direction = direction)) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) {
                                androidx.compose.ui.graphics.Color.Black
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = thresholdText,
                onValueChange = { entered ->
                    val clean = AlertThresholdText.sanitize(entered)
                    thresholdText = clean
                    // An empty field is the answer "no threshold"; anything that
                    // parses is the value being typed. The comma is part of the
                    // text now, so "930,50" stays 930,50 instead of collapsing
                    // into 93050 the moment it is typed.
                    val value = AlertThresholdText.parse(clean)
                    when {
                        clean.isEmpty() -> persist(config.copy(threshold = 0.0))
                        value != null -> persist(config.copy(threshold = value))
                    }
                },
                label = { Text("Precio en bolívares") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * The three currencies the app can open on, in tab order.
 *
 * The ids are the values `SourcePreferences` stores; only the labels are
 * user-facing.
 */
private val favoriteSourceOptions = listOf(
    "usd" to "Dólar",
    "eur" to "Euro",
    "usdt" to "USDT"
)

/** Label for a stored id, defaulting to the dollar for anything unreadable. */
private fun favoriteSourceLabel(source: String): String =
    favoriteSourceOptions.firstOrNull { it.first == source }?.second ?: "Dólar"

/**
 * The rates the precision setting can touch, in the order the dialog lists them.
 *
 * The same ids and labels the favorite dialog uses, so a rate is named the same
 * way in both places.
 */
private val highPrecisionSources: List<Pair<String, String>> = favoriteSourceOptions

/** The source ids [HighPrecision] stores, in display order. */
private val highPrecisionSourceIds: List<String> = highPrecisionSources.map { it.first }

/**
 * Label for a stored scope.
 *
 * The two sentinels read as plain answers; a list names the rates it turns on,
 * so the row never makes the reader open the dialog to remember what is on.
 */
private fun highPrecisionLabel(scope: String): String {
    val enabled = HighPrecision.sourcesOf(scope, highPrecisionSourceIds)
    return when {
        enabled.isEmpty() -> "Ninguna"
        enabled.size == highPrecisionSourceIds.size -> "Todas las tasas"
        else -> highPrecisionSources.filter { it.first in enabled }.joinToString(", ") { it.second }
    }
}

/**
 * Checkbox dialog for which rates keep four decimals.
 *
 * One decision per rate, not one choice for all of them: a reader may want the
 * extra digits on the parallel rate and the plain two on the euro. Each row
 * spells out the answer it produces ("4 decimales" / "2 decimales") so the
 * result is readable without leaving the dialog, and the whole row is the
 * target because the label is what the reader aims at.
 */
@Composable
private fun HighPrecisionScopeDialog(
    current: String,
    onScopeChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val enabled = HighPrecision.sourcesOf(current, highPrecisionSourceIds)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, cardBorderColor(), RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Alta precisión",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // Three rates on a small phone: bound the list and let it
                    // scroll instead of stretching the dialog past the screen.
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                highPrecisionSources.forEach { (source, label) ->
                    val isOn = source in enabled

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                color = if (isOn) MaterialTheme.colorScheme.surfaceVariant
                                else Color.Transparent
                            )
                            .border(
                                width = 1.dp,
                                color = if (isOn) MaterialTheme.colorScheme.outline
                                else cardBorderColor(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                val next = enabled.toMutableSet()
                                if (isOn) next.remove(source) else next.add(source)
                                onScopeChange(HighPrecision.scopeOf(next, highPrecisionSourceIds))
                            }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // The row owns the gesture; a checkbox that also handled
                        // it would fire twice for one tap.
                        Checkbox(checked = isOn, onCheckedChange = null)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (isOn) "4 decimales" else "2 decimales",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOn) accentColor()
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo")
            }
        }
    )
}

/**
 * Single-select dialog for the source the app opens on.
 *
 * The checked row is [current] — the stored favorite — not the source currently
 * on screen: tapping a chip must leave this dialog agreeing with the next
 * launch, not with the last tap.
 */
@Composable
private fun FavoriteSourceDialog(
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, cardBorderColor(), RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Moneda favorita",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                favoriteSourceOptions.forEach { (source, label) ->
                    val isSelected = current == source

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant
                                else Color.Transparent
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.outline
                                else cardBorderColor(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelect(source) }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // The row owns the gesture; a radio that also handled
                        // it would fire twice for one tap.
                        RadioButton(selected = isSelected, onClick = null)
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun ThemeSelectionDialog(
    currentTheme: AppTheme,
    onThemeSelected: (AppTheme) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // AMOLED turns every surface pure black, so the dialog needs the same
        // hairline the cards use or it disappears into the scrim.
        modifier = Modifier.border(1.dp, cardBorderColor(), RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Seleccionar tema",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // The list can be taller than a small phone's dialog. A
                    // bounded, scrollable column keeps every theme reachable
                    // without stretching the dialog past the screen.
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppTheme.entries.forEach { theme ->
                    val isSelected = currentTheme == theme
                    val lightPrimary = Color(theme.lightPrimary)
                    val darkPrimary = Color(theme.darkPrimary)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant
                                else Color.Transparent
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.outline
                                else cardBorderColor(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onThemeSelected(theme) }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Color preview circles
                        Row(
                            modifier = Modifier.size(56.dp, 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(lightPrimary, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(darkPrimary, CircleShape)
                            )
                        }

                        Text(
                            text = theme.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )

                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Seleccionado",
                                // Active-state indicator -> accent.
                                tint = accentColor(),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

/**
 * The automatic update schedule.
 *
 * One option per row, each with what it actually means: "Cada semana" alone
 * does not tell a reader whether a manual check still works, and it does.
 */
@Composable
private fun UpdateIntervalDialog(
    current: UpdateCheckInterval,
    onSelect: (UpdateCheckInterval) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, cardBorderColor(), RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Buscar actualizaciones",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UpdateCheckInterval.entries.forEach { interval ->
                    val isSelected = current == interval

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant
                                else Color.Transparent
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.outline
                                else cardBorderColor(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelect(interval) }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // The row owns the gesture; a radio that also handled
                        // it would fire twice for one tap.
                        RadioButton(selected = isSelected, onClick = null)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = interval.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = interval.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

private val ThemeMode.displayName: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "Sistema"
        ThemeMode.LIGHT -> "Claro"
        ThemeMode.DARK -> "Oscuro"
    }
