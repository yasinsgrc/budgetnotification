package com.bildirimbutce.app.ui.settings

import androidx.compose.foundation.background
import com.bildirimbutce.app.widget.BudgetWidgets
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.text.input.KeyboardType
import com.bildirimbutce.app.ui.theme.LIRA
import com.bildirimbutce.app.ui.theme.withLiraFallback
import com.bildirimbutce.app.util.Prefs
import com.bildirimbutce.parser.Money
import com.bildirimbutce.app.ui.motion.pressClick
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bildirimbutce.app.BuildConfig
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.util.NotificationAccess

/**
 * F1 - ayarlar.
 *
 * Bolumun tamami seffaflik uzerine kurulu: bildirimleri okuyan bir uygulamanin
 * neyi okudugunu ve neyi okumadigini gosterebilmesi gerekiyor. Bu yuzden dort
 * ekranin ucu (kaynaklar, kurallar, izinler) sayilarla konusuyor ve sayilarin
 * hepsi calisan koddan okunuyor - hicbiri ekrana elle yazilmadi.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onSources: () -> Unit,
    onRules: () -> Unit,
    onPrivacy: () -> Unit
) {
    val context = LocalContext.current
    val sourceRows by viewModel.sourceRows.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val expenseCount by viewModel.expenseCount.collectAsStateWithLifecycle()
    val patternVersion by viewModel.patternVersion.collectAsStateWithLifecycle()

    // Izin sistem ayarindan veriliyor; kullanici oradan dondugunde satirin hala
    // "kapali" demesi, uygulamanin kendi durumunu bilmedigi izlenimini verirdi.
    var permissionGranted by remember { mutableStateOf(NotificationAccess.isGranted(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = NotificationAccess.isGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val prefs = remember { Prefs(context) }
    var limitMinor by remember { mutableLongStateOf(prefs.monthlyLimitMinor) }
    var editingLimit by remember { mutableStateOf(false) }
    var hideAmounts by remember { mutableStateOf(prefs.hideWidgetAmounts) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        SettingsTopBar("Ayarlar", onBack)

        SettingsGroup("BİLDİRİM") {
            SettingsRow(
                icon = "🔔",
                label = "Bildirim erişimi",
                sub = "sistem ayarından verilir",
                value = if (permissionGranted) "AÇIK" else "KAPALI",
                valueColor = if (permissionGranted) AppTheme.colors.refund else AppTheme.colors.warning,
                onClick = { context.startActivity(NotificationAccess.settingsIntent()) }
            )
            SettingsRow(
                icon = "🏦",
                label = "Kaynaklar",
                sub = "dinlenen uygulamalar",
                value = "${sourceRows.count { it.enabled }} / ${sourceRows.size}",
                onClick = onSources
            )
        }

        SettingsGroup("BÜTÇE") {
            SettingsRow(
                icon = "🎯",
                label = "Aylık limit",
                sub = "yaklaşınca ana ekran uyarır",
                value = if (limitMinor > 0) "${Money.format(limitMinor)} $LIRA" else "YOK",
                onClick = { editingLimit = true }
            )
            SettingsRow(
                icon = "🙈",
                label = "Widget'ta tutarları gizle",
                sub = "rakam yerine nokta görünür",
                value = if (hideAmounts) "AÇIK" else "KAPALI",
                valueColor = if (hideAmounts) AppTheme.colors.refund else Color.Unspecified,
                onClick = {
                    hideAmounts = !hideAmounts
                    prefs.hideWidgetAmounts = hideAmounts
                    BudgetWidgets.refreshAll(context.applicationContext)
                }
            )
        }

        SettingsGroup("VERİ") {
            SettingsRow(
                icon = "🧠",
                label = "Öğrenilen kurallar",
                sub = "işyeri → kategori",
                value = "${rules.size}",
                onClick = onRules
            )
            SettingsRow(
                icon = "🔒",
                label = "Verilerin nereye gidiyor",
                sub = "izin listesi ve sayılar",
                value = "→",
                onClick = onPrivacy
            )
        }

        Spacer(Modifier.height(AppSpace.s5))
        Text(
            "sürüm ${BuildConfig.VERSION_NAME} · desen seti v$patternVersion · $expenseCount kayıt\n" +
                "MIT lisansı · internet izni yok",
            style = AppText.metaMono,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.32f),
            modifier = Modifier.padding(horizontal = AppSpace.s6)
        )
        Spacer(Modifier.height(AppSpace.s8))
    }

    if (editingLimit) {
        LimitDialog(
            currentMinor = limitMinor,
            onDismiss = { editingLimit = false },
            onSave = { minor ->
                prefs.monthlyLimitMinor = minor
                limitMinor = minor
                BudgetWidgets.refreshAll(context.applicationContext)
                editingLimit = false
            }
        )
    }
}

/**
 * Aylik limit girisi. Tutar [Money.toMinor] ile okunur: banka bildirimleriyle
 * ayni ayristirici, "12.500" ve "12500,50" ikisi de kabul.
 */
@Composable
private fun LimitDialog(currentMinor: Long, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var text by remember { mutableStateOf(if (currentMinor > 0) Money.format(currentMinor) else "") }
    val parsed = Money.toMinor(text)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Aylık limit", style = AppText.titleCard) },
        text = {
            Column {
                Text(
                    "Bir ayda aşmak istemediğin toplam. Yüzde 80'ine gelince ana ekrandaki çubuk uyarı rengine döner.",
                    style = AppText.bodySmall,
                    color = AppTheme.colors.onBackgroundMuted
                )
                Spacer(Modifier.height(AppSpace.s4))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = AppText.amountRow,
                    placeholder = { Text("10.000", style = AppText.amountRow) },
                    suffix = { Text(withLiraFallback(LIRA), style = AppText.amountRow) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let(onSave) }, enabled = parsed != null) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (currentMinor > 0) TextButton(onClick = { onSave(0L) }) { Text("Limiti kaldır") }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        }
    )
}

/** Ayarlar bolumundeki dort ekranin ortak baslik cubugu. */
@Composable
internal fun SettingsTopBar(title: String, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpace.s6, vertical = AppSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        Box(
            Modifier
                .size(AppSpace.s6)
                .clip(RoundedCornerShape(AppRadius.sm))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(AppRadius.sm))
                .pressClick(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Text("‹", style = AppText.bodyLarge, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.66f))
        }
        Text(title, style = AppText.titleScreen, color = MaterialTheme.colorScheme.onBackground)
    }
}

/** Ayarlar bolumundeki bolum basligi. */
@Composable
internal fun SettingsKicker(text: String) {
    Text(
        text,
        style = AppText.kicker,
        color = AppTheme.colors.onBackgroundMuted,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpace.s6, vertical = AppSpace.s3)
    )
}

/**
 * Baslik + satirlarin tek bir kart icinde toplanmasi.
 *
 * Satirlari ayiran 1dp cizgi kartin zemininden geliyor: her satira ayri
 * kenarlik cizmek 26dp'lik ekran boslugunda cizgileri kalinlastirip listeyi
 * tabloya cevirmisti.
 */
@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column {
        SettingsKicker(title)
        Column(
            Modifier
                .padding(horizontal = AppSpace.s6)
                .fillMaxWidth()
                .clip(RoundedCornerShape(AppRadius.md))
                .background(MaterialTheme.colorScheme.outlineVariant),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsRow(
    icon: String,
    label: String,
    sub: String,
    value: String,
    valueColor: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .pressClick(onClick = onClick)
            .padding(horizontal = AppSpace.s4, vertical = AppSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(AppRadius.sm))
                .background(AppTheme.colors.surfaceMuted),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, style = AppText.labelChip)
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = AppText.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(2.dp))
            Text(sub, style = AppText.bodySmall, color = AppTheme.colors.onBackgroundMuted)
        }
        Text(
            withLiraFallback(value),
            style = AppText.metaMono,
            color = if (valueColor == Color.Unspecified) AppTheme.colors.onBackgroundMuted else valueColor
        )
    }
}
