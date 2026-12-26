package com.bildirimbutce.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bildirimbutce.app.BuildConfig
import com.bildirimbutce.app.debug.TestNotificationSeeder
import com.bildirimbutce.app.service.NotificationService
import com.bildirimbutce.app.ui.HomeViewModel
import com.bildirimbutce.app.ui.components.AmountSheet
import com.bildirimbutce.app.ui.components.BackTopBar
import com.bildirimbutce.app.ui.components.CardShape
import com.bildirimbutce.app.ui.components.IconBubble
import com.bildirimbutce.app.ui.components.Kicker
import com.bildirimbutce.app.ui.components.NameSheet
import com.bildirimbutce.app.ui.components.softCard
import com.bildirimbutce.app.ui.motion.Motion
import com.bildirimbutce.app.ui.motion.pressClick
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.ui.theme.ThemeMode
import com.bildirimbutce.app.ui.theme.ThemeState
import com.bildirimbutce.app.ui.theme.lira
import com.bildirimbutce.app.ui.theme.withLiraFallback
import com.bildirimbutce.app.util.NotificationAccess
import com.bildirimbutce.app.util.Prefs
import com.bildirimbutce.app.widget.BudgetWidgets
import kotlinx.coroutines.launch

/**
 * Ayarlar sekmesi.
 *
 * Bolumun tamami seffaflik uzerine kurulu: bildirimleri okuyan bir uygulamanin
 * neyi okudugunu ve neyi okumadigini gosterebilmesi gerekiyor. Sayilarin hepsi
 * calisan koddan okunuyor - hicbiri ekrana elle yazilmadi.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    homeViewModel: HomeViewModel,
    permissionGranted: Boolean,
    onSources: () -> Unit,
    onRules: () -> Unit,
    onPrivacy: () -> Unit,
    onTracking: () -> Unit
) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val sourceRows by viewModel.sourceRows.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val expenseCount by viewModel.expenseCount.collectAsStateWithLifecycle()
    val patternVersion by viewModel.patternVersion.collectAsStateWithLifecycle()
    val limits by homeViewModel.limits.collectAsStateWithLifecycle()

    val prefs = remember { Prefs(context) }
    val connected by NotificationService.connected.collectAsStateWithLifecycle()
    val ownerName by viewModel.ownerName.collectAsStateWithLifecycle()
    var editingName by remember { mutableStateOf(false) }
    var editingLimit by remember { mutableStateOf(false) }
    var hideAmounts by remember { mutableStateOf(prefs.hideWidgetAmounts) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = AppSpace.navClearance)
    ) {
        Text(
            "Ayarlar",
            style = AppText.screenTitle,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = AppSpace.screen, vertical = AppSpace.s4)
        )

        SettingsGroup("Bildirim") {
            SettingsRow(
                icon = Icons.Rounded.Notifications,
                tint = colors.accent,
                label = "Bildirim erişimi",
                sub = "Sistem ayarından verilir",
                value = if (permissionGranted) "Açık" else "Kapalı",
                valueColor = if (permissionGranted) colors.refund else colors.warning,
                onClick = { context.startActivity(NotificationAccess.settingsIntent()) }
            )
            SettingsRow(
                icon = Icons.Rounded.Sync,
                tint = Color(0xFF1FAF7F),
                label = "Takip durumu",
                sub = "Son okunan bildirimler",
                value = if (permissionGranted && connected) "Çalışıyor" else "Durdu",
                valueColor = if (permissionGranted && connected) colors.refund else colors.warning,
                onClick = onTracking
            )
            SettingsRow(
                icon = Icons.Rounded.AccountBalance,
                tint = Color(0xFF3B8EF5),
                label = "Kaynaklar",
                sub = "Dinlenen banka uygulamaları",
                value = "${sourceRows.count { it.enabled }} / ${sourceRows.size}",
                onClick = onSources
            )
            SettingsRow(
                icon = Icons.Rounded.Person,
                tint = Color(0xFF4F6BD8),
                label = "Adın soyadın",
                sub = "Kendine transfer harcama sayılmaz",
                value = ownerName.ifEmpty { "Ekle" },
                valueColor = if (ownerName.isEmpty()) colors.warning else Color.Unspecified,
                onClick = { editingName = true }
            )
        }

        SettingsGroup("Bütçe") {
            SettingsRow(
                icon = Icons.Rounded.Flag,
                tint = Color(0xFF1FAF7F),
                label = "Aylık bütçe",
                sub = "Yaklaşınca renkler uyarır",
                value = if (limits.monthlyMinor > 0) lira(limits.monthlyMinor) else "Yok",
                onClick = { editingLimit = true }
            )
            SettingsRow(
                icon = Icons.Rounded.VisibilityOff,
                tint = Color(0xFF8468F5),
                label = "Widget'ta tutarları gizle",
                sub = "Rakam yerine nokta görünür",
                value = if (hideAmounts) "Açık" else "Kapalı",
                valueColor = if (hideAmounts) colors.refund else Color.Unspecified,
                onClick = {
                    hideAmounts = !hideAmounts
                    prefs.hideWidgetAmounts = hideAmounts
                    BudgetWidgets.refreshAll(context.applicationContext)
                }
            )
        }

        SettingsGroup("Görünüm") {
            SettingsRow(
                icon = Icons.Rounded.Contrast,
                tint = Color(0xFFF09A1A),
                label = "Tema",
                sub = "Dokunarak değiştir",
                value = when (ThemeState.mode) {
                    ThemeMode.SYSTEM -> "Sistem"
                    ThemeMode.LIGHT -> "Aydınlık"
                    ThemeMode.DARK -> "Koyu"
                },
                onClick = {
                    val next = ThemeMode.entries[(ThemeState.mode.ordinal + 1) % ThemeMode.entries.size]
                    ThemeState.mode = next
                    prefs.themeMode = next.name
                }
            )
        }

        SettingsGroup("Veri") {
            SettingsRow(
                icon = Icons.Rounded.Psychology,
                tint = Color(0xFFF0609A),
                label = "Öğrenilen kurallar",
                sub = "İşyeri → kategori",
                value = "${rules.size}",
                onClick = onRules
            )
            SettingsRow(
                icon = Icons.Rounded.Lock,
                tint = Color(0xFF16A5B8),
                label = "Verilerin nereye gidiyor",
                sub = "İzin listesi ve sayılar",
                value = "",
                onClick = onPrivacy
            )
        }

        if (BuildConfig.DEBUG) {
            SettingsGroup("Geliştirici") {
                SettingsRow(
                    icon = Icons.Rounded.BugReport,
                    tint = colors.onBackgroundMuted,
                    label = "Test bildirimi ekle",
                    sub = "Yalnızca debug derlemesinde",
                    value = "",
                    onClick = {
                        scope.launch {
                            val added = TestNotificationSeeder.seed(context)
                            Toast.makeText(context, "$added test kaydı eklendi", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                SettingsRow(
                    icon = Icons.Rounded.BugReport,
                    tint = colors.onBackgroundMuted,
                    label = "Örnek veri yükle",
                    sub = "Son aylara yayılmış harcamalar",
                    value = "",
                    onClick = {
                        scope.launch {
                            val added = TestNotificationSeeder.seedDemo(context)
                            Toast.makeText(context, "$added örnek kayıt eklendi", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        Spacer(Modifier.height(AppSpace.s5))
        Text(
            "Sürüm ${BuildConfig.VERSION_NAME} · desen seti v$patternVersion · $expenseCount kayıt",
            style = AppText.bodySmall,
            color = colors.onBackgroundMuted,
            modifier = Modifier.padding(horizontal = AppSpace.screen)
        )
    }

    if (editingName) {
        NameSheet(
            title = "Adın soyadın",
            description = "Bankada yazdığı gibi gir. Alıcısı sen olan transferler harcama sayılmaz, " +
                "daha önce sayılanlar da listeden silinir. Adın telefonundan çıkmaz.",
            current = ownerName,
            onDismiss = { editingName = false },
            onSave = { viewModel.setOwnerName(it); editingName = false }
        )
    }

    if (editingLimit) {
        AmountSheet(
            title = "Aylık bütçe",
            description = "Bir ayda harcamak istediğin toplam tutar. Yüzde 80'ine gelince renkler uyarı tonuna döner.",
            currentMinor = limits.monthlyMinor,
            onDismiss = { editingLimit = false },
            onSave = { homeViewModel.setMonthlyLimit(it); editingLimit = false }
        )
    }
}

/** Ayarlar alt ekranlarinin (kaynaklar, kurallar, gizlilik) baslik cubugu. */
@Composable
internal fun SettingsTopBar(title: String, onBack: () -> Unit) = BackTopBar(title, onBack)

/** Ayarlar bolumundeki bolum basligi. */
@Composable
internal fun SettingsKicker(text: String) {
    Kicker(
        text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpace.screen + AppSpace.s1, vertical = AppSpace.s3)
    )
}

/** Baslik + satirlarin tek bir beyaz kart icinde toplanmasi. */
@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column {
        SettingsKicker(title)
        Column(
            Modifier
                .padding(horizontal = AppSpace.screen)
                .fillMaxWidth()
                .softCard(CardShape, elevation = 10.dp)
                .padding(vertical = AppSpace.s1)
        ) {
            content()
        }
        Spacer(Modifier.height(AppSpace.s2))
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    sub: String,
    value: String,
    valueColor: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .pressClick(scale = Motion.PRESS_SCALE_ROW, onClick = onClick)
            .padding(horizontal = AppSpace.s4, vertical = AppSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        IconBubble(icon, tint = tint, background = tint.copy(alpha = 0.14f), size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = AppText.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                sub,
                style = AppText.bodySmall,
                color = AppTheme.colors.onBackgroundMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (value.isNotEmpty()) {
            Text(
                withLiraFallback(value),
                style = AppText.labelChip,
                color = if (valueColor == Color.Unspecified) AppTheme.colors.onBackgroundMuted else valueColor,
                maxLines = 1
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AppTheme.colors.onBackgroundMuted.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
    }
}
