package com.bildirimbutce.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.bildirimbutce.app.data.ExpenseRepository
import com.bildirimbutce.app.data.PatternProvider
import com.bildirimbutce.app.data.SourceSelection
import com.bildirimbutce.app.util.Prefs
import com.bildirimbutce.app.widget.BudgetWidgets
import com.bildirimbutce.parser.ParseResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        val pkg = notification.packageName ?: return
        val postedAt = notification.postTime

        val parser = PatternProvider.parser(applicationContext)
        if (!parser.isKnownSource(pkg)) return

        // Kullanicinin ayarlardan daralttigi liste (F2). Kural SourceSelection'da
        // duruyor: ekran ile servis ayni cevabi vermek zorunda.
        if (!SourceSelection.listensTo(prefs.enabledSources, pkg)) return

        val extras = notification.notification?.extras ?: return
        // getString degil: bicimli (Spannable) baslikta null donerdi.
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val body = NotificationText.body(
            body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        )
        if (body.isBlank() && title.isNullOrBlank()) return

        scope.launch {
            when (val result = if (body.isBlank()) parser.parse(title.orEmpty()) else parser.parse(title, body)) {
                is ParseResult.Match -> {
                    // Yeni kayit acilmasa da var olan kaydin isyeri/kategorisi
                    // tamamlanmis olabilir; widget her durumda yenilenir.
                    repository.record(result.transaction, pkg, postedAt, prefs.ownerName)
                    BudgetWidgets.refreshAll(applicationContext)
                }
                is ParseResult.Ignored -> Log.d(TAG, "Atlandi: ${result.reason}")
                ParseResult.NoMatch -> Log.d(TAG, "Eslesme yok ($pkg)")
            }
        }
    }

    private companion object {
        const val TAG = "NotificationService"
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
