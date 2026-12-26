package com.bildirimbutce.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bildirimbutce.app.data.TrackingEntry
import com.bildirimbutce.app.data.TrackingLog
import com.bildirimbutce.app.data.TrackingOutcome
import com.bildirimbutce.app.service.NotificationService
import com.bildirimbutce.app.ui.components.CardShape
import com.bildirimbutce.app.ui.components.PrimaryButton
import com.bildirimbutce.app.ui.components.softCard
import com.bildirimbutce.app.ui.motion.pressClick
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.util.NotificationAccess
import com.bildirimbutce.parser.TrTime
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.delay

/** Baglanti yeniden kurulurken "durdu" yanip sonmesin. */
private const val CONNECT_GRACE_MILLIS = 2_500L

/** Izin acikken gercekten kopuk mu; acilistaki kisa baglanma suresi sayilmaz. */
@Composable
private fun rememberStopped(): Boolean {
    val connected by NotificationService.connected.collectAsStateWithLifecycle()
    var stopped by remember { mutableStateOf(false) }
    LaunchedEffect(connected) {
        if (connected) stopped = false else { delay(CONNECT_GRACE_MILLIS); stopped = true }
    }
    return stopped
}

@Composable
private fun rememberEntries(): List<TrackingEntry> {
    val context = LocalContext.current
    val entries by remember { TrackingLog.entries(context) }.collectAsStateWithLifecycle()
    return entries.orEmpty()
}

/** Ozet'teki tek satir: takip calisiyor mu ve son bildirime ne oldu. */
@Composable
fun TrackingStrip(onClick: () -> Unit) {
    val stopped = rememberStopped()
    // Banka mesaji varsa o gosterilir; araya giren kisisel mesaj onu ortmesin.
    val entries = rememberEntries()
    val last = entries.firstOrNull { it.outcome != TrackingOutcome.UNKNOWN } ?: entries.firstOrNull()
    Row(
        Modifier
            .fillMaxWidth()
            .softCard(CardShape)
            .pressClick(onClick = onClick)
            .padding(horizontal = AppSpace.s5, vertical = AppSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        Dot(if (stopped) AppTheme.colors.danger else AppTheme.colors.refund)
        Column(Modifier.weight(1f)) {
            Text(
                if (stopped) "Takip durdu" else "Takip açık",
                style = AppText.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                when {
                    stopped -> "Dokun, yeniden bağla"
                    last == null -> "Henüz bildirim okunmadı"
                    else -> "${last.source} ${timeLabel(last.at)} · ${last.outcome.label}"
                },
                style = AppText.bodySmall,
                color = AppTheme.colors.onBackgroundMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Baglanti durumu ve son okunan bildirimlerin sonucu. Mesaj metni gosterilmez, saklanmaz. */
@Composable
fun TrackingScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val stopped = rememberStopped()
    val granted = NotificationAccess.isGranted(context)
    val entries = rememberEntries()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = AppSpace.s8)
    ) {
        item { SettingsTopBar("Takip durumu", onBack) }
        item {
            Column(Modifier.padding(horizontal = AppSpace.s6, vertical = AppSpace.s3)) {
                Text(
                    when {
                        !granted -> "Bildirim erişimi kapalı."
                        stopped -> "Android bağlantıyı kesmiş. Yeni bildirimler okunmuyor."
                        else -> "Çalışıyor. Yeni banka bildirimleri okunuyor."
                    },
                    style = AppText.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!granted || stopped) {
                    Spacer(Modifier.height(AppSpace.s4))
                    PrimaryButton(
                        if (granted) "Yeniden bağla" else "İzin ver",
                        onClick = {
                            if (granted) NotificationAccess.forceReconnect(context)
                            else context.startActivity(NotificationAccess.settingsIntent())
                        }
                    )
                }
                Spacer(Modifier.height(AppSpace.s3))
                Text(
                    "Mesaj geldiği halde aşağıda görünmüyorsa telefon bildirimi hiç göstermemiştir: " +
                        "mesaj uygulamasının bildirimleri kapalı, sohbet sessizde ya da o an ekranda açık olabilir. " +
                        "Mesaj metinleri burada saklanmaz.",
                    style = AppText.bodySmall,
                    color = AppTheme.colors.onBackgroundMuted
                )
            }
        }
        item { SettingsKicker("SON BİLDİRİMLER") }
        if (entries.isEmpty()) {
            item {
                Text(
                    "Henüz bildirim okunmadı.",
                    style = AppText.body,
                    color = AppTheme.colors.onBackgroundMuted,
                    modifier = Modifier.padding(horizontal = AppSpace.s6)
                )
            }
        }
        items(entries) { EntryRow(it) }
    }
}

@Composable
private fun EntryRow(entry: TrackingEntry) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpace.s6, vertical = AppSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        Dot(
            when (entry.outcome) {
                TrackingOutcome.RECORDED -> colors.refund
                TrackingOutcome.HIDDEN, TrackingOutcome.SOURCE_OFF -> colors.warning
                else -> colors.onBackgroundMuted
            }
        )
        Column(Modifier.weight(1f)) {
            Text(
                entry.source,
                style = AppText.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(entry.outcome.label, style = AppText.bodySmall, color = colors.onBackgroundMuted)
        }
        Text(timeLabel(entry.at), style = AppText.metaMono, color = colors.onBackgroundMuted)
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(10.dp).clip(CircleShape).background(color))

/** Bugunse "13:43", degilse "24.12 23:00" (Turkiye saati). */
internal fun timeLabel(at: Long, now: Long = System.currentTimeMillis()): String {
    val c = TrTime.calendar().apply { timeInMillis = at }
    val n = TrTime.calendar().apply { timeInMillis = now }
    val time = String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    val sameDay = c.get(Calendar.YEAR) == n.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == n.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return time
    return String.format(Locale.ROOT, "%02d.%02d %s", c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, time)
}
