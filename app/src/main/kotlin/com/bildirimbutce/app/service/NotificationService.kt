package com.bildirimbutce.app.service

import android.app.Notification
import android.content.res.Resources
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.bildirimbutce.app.data.ExpenseRepository
import com.bildirimbutce.app.data.PatternProvider
import com.bildirimbutce.app.data.SourceSelection
import com.bildirimbutce.app.data.TrackingEntry
import com.bildirimbutce.app.data.TrackingLog
import com.bildirimbutce.app.data.TrackingOutcome
import com.bildirimbutce.app.util.NotificationAccess
import com.bildirimbutce.app.util.Prefs
import com.bildirimbutce.app.widget.BudgetWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Bildirimleri yakalar, ayristirir, kaydeder.
 *
 * Tasarim kurallari:
 *  - Bildirim metni ASLA cihazdan cikmaz (manifest'te INTERNET izni yok).
 *  - onNotificationPosted ana is parcaciginda calisir; disk islemleri IO'ya atilir.
 *  - Yalnizca patterns.json icindeki bilinen paketler islenir; geri kalani
 *    hic okunmaz - hem gizlilik hem pil icin.
 */
class NotificationService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: ExpenseRepository
    private lateinit var prefs: Prefs

    override fun onCreate() {
        super.onCreate()
        repository = ExpenseRepository(applicationContext)
        prefs = Prefs(applicationContext)
    }

    override fun onDestroy() {
        _connected.value = false
        scope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _connected.value = true
        catchUp()
    }

    /** Sistem baglantiyi kesebiliyor (guncelleme, pil yonetimi); hemen geri istenir. */
    override fun onListenerDisconnected() {
        _connected.value = false
        requestRebind(NotificationAccess.component(this))
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val message = sbn?.let(::read) ?: return
        scope.launch { handle(message) }
    }

    /**
     * Baglanti yokken gelip hala bildirim cubugunda duran mesajlari isler.
     *
     * Mesaj uygulamasi ayni gonderenin SMS'lerini tek bildirimde toplar; bu
     * yuzden sohbetin icindeki her mesaja kendi saatiyle bakilir.
     */
    private fun catchUp() {
        val since = TrackingLog.lastSeenAt(applicationContext)
        val active = runCatching { activeNotifications?.toList() }.getOrNull().orEmpty()
        val pending = active.flatMap { sbn ->
            val latest = read(sbn) ?: return@flatMap emptyList()
            val history = NotificationCompat.MessagingStyle
                .extractMessagingStyleFromNotification(sbn.notification)?.messages.orEmpty()
                .mapNotNull { m -> m.text?.toString()?.let { latest.copy(body = it.trim(), at = m.timestamp) } }
            history.ifEmpty { listOf(latest) }
        }.filter { it.at > since }.sortedBy { it.at }
        if (pending.isNotEmpty()) scope.launch { pending.forEach { handle(it) } }
    }

    private data class Incoming(
        val pkg: String,
        val title: String?,
        val body: String,
        val at: Long,
        /** Mesaj uygulamasinin "3 yeni mesaj" basligi; kendi basina mesaj degildir. */
        val isGroupSummary: Boolean
    )

    /** Bilinen kaynak degilse null: baska uygulamanin metni hic okunmaz. */
    private fun read(sbn: StatusBarNotification): Incoming? {
        val pkg = sbn.packageName ?: return null
        if (!PatternProvider.parser(applicationContext).isKnownSource(pkg)) return null
        val extras = sbn.notification?.extras ?: return null
        // getString degil: bicimli (Spannable) baslikta null donerdi.
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val body = NotificationText.body(
            body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        )
        if (body.isBlank() && title.isNullOrBlank()) return null
        val summary = sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
        return Incoming(pkg, title, body, sbn.postTime, summary)
    }

    private suspend fun handle(message: Incoming) {
        val context = applicationContext
        // Kullanicinin ayarlardan daralttigi liste (F2). Kural SourceSelection'da
        // duruyor: ekran ile servis ayni cevabi vermek zorunda.
        val outcome = if (!SourceSelection.listensTo(prefs.enabledSources, message.pkg)) {
            TrackingOutcome.SOURCE_OFF
        } else {
            NotificationProcessor(PatternProvider.parser(context), repository)
                .process(message.pkg, message.title, message.body, message.at, prefs.ownerName, hiddenText)
        }
        TrackingLog.markSeen(context, message.at)
        if (message.isGroupSummary && outcome == TrackingOutcome.UNKNOWN) return
        // Gonderen adi yalnizca banka mesajinda yazilir; kisisel sohbetin kimle
        // oldugu gunluge girmesin.
        val isBank = outcome != TrackingOutcome.UNKNOWN && outcome != TrackingOutcome.NOT_EXPENSE &&
            outcome != TrackingOutcome.SOURCE_OFF && outcome != TrackingOutcome.HIDDEN
        val source = message.title?.takeIf { isBank && it.isNotBlank() }
            ?: PatternProvider.sources(context).firstOrNull { it.packageName == message.pkg }?.label
            ?: message.pkg
        TrackingLog.add(context, TrackingEntry(message.at, source, outcome))
        // Var olan kaydin isyeri/kategorisi de tamamlanmis olabilir.
        if (outcome == TrackingOutcome.RECORDED || outcome == TrackingOutcome.DUPLICATE) {
            BudgetWidgets.refreshAll(context)
        }
    }

    /** Android 15+ sifre icerdigini dusundugu bildirimin metnini bununla degistirir. */
    private val hiddenText: String? by lazy {
        val res = Resources.getSystem()
        val id = res.getIdentifier("redacted_notification_message", "string", "android")
        if (id == 0) null else runCatching { res.getString(id) }.getOrNull()
    }

    companion object {
        private val _connected = MutableStateFlow(false)

        /** Sistem su an servise bildirim gonderiyor mu. Izin acikken de kopuk olabilir. */
        val connected: StateFlow<Boolean> = _connected.asStateFlow()
    }
}

/**
 * Bildirim alanlarindan ayristirilacak govdeyi secer.
 *
 * Banka bildirimleri uzun oldugu icin govde sikca kisaltilir; bigText
 * mevcutsa tercih edilir. Baslik burada eklenmez, ayristiriciya ayri gider. Kisaltilmis
 * govdeyi kullanmak "245,90 TL"yi "245,9..." haline getirip ayristirmayi
 * sessizce bozar - bu yuzden kural ayri ve test altinda.
 *
 * Servisten ayri duruyor cunku StatusBarNotification derleme SDK'sinda
 * kurulamaz (kurucusu @hide), yani kural servis uzerinden test edilemez.
 */
internal object NotificationText {

    fun body(body: String?, bigText: String?): String =
        (bigText?.takeIf { it.isNotBlank() } ?: body.orEmpty()).trim()
}
