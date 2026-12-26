package com.bildirimbutce.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Okunan bir bildirimin basina ne geldigi. [label] ekranda aynen gorunur. */
enum class TrackingOutcome(val label: String) {
    RECORDED("Kaydedildi"),
    DUPLICATE("Zaten kayıtlı"),
    OWN_TRANSFER("Kendi hesabına transfer, sayılmadı"),
    INCOMING("Gelen para, harcama sayılmadı"),
    SECRET("Şifre mesajı, okunmadı"),
    NOT_EXPENSE("Harcama değil"),
    UNKNOWN("Tanınmadı, kaydedilmedi"),
    SOURCE_OFF("Kaynak kapalı, okunmadı"),
    HIDDEN("Android içeriği gizledi")
}

data class TrackingEntry(val at: Long, val source: String, val outcome: TrackingOutcome)

/**
 * Son okunan bildirimlerin gunlugu.
 *
 * Bunsuz uygulama "gordum ama saymadim" ile "hic gormedim"i ayirt
 * ettirmiyordu; ikisi de ekranda sifir demekti.
 *
 * Mesaj metni ve tutar BILEREK tutulmuyor: yalnizca zaman, kaynak, sonuc.
 */
object TrackingLog {
    private const val FILE = "takip"
    private const val KEY = "entries"
    private const val KEY_SEEN = "last_seen_at"
    private const val LIMIT = 30

    private val state = MutableStateFlow<List<TrackingEntry>?>(null)

    @Synchronized
    fun entries(context: Context): StateFlow<List<TrackingEntry>?> {
        if (state.value == null) state.value = decode(sp(context).getString(KEY, "").orEmpty())
        return state.asStateFlow()
    }

    @Synchronized
    fun add(context: Context, entry: TrackingEntry) {
        val next = (listOf(entry) + entries(context).value.orEmpty()).sortedByDescending { it.at }.take(LIMIT)
        state.value = next
        sp(context).edit().putString(KEY, encode(next)).apply()
    }

    @Synchronized
    fun clear(context: Context) {
        state.value = emptyList()
        // Son gorulen an silinmez: silinen harcamalar acik bildirimlerden geri gelmesin.
        sp(context).edit().remove(KEY).apply()
    }

    /** Buraya kadarki bildirimler islendi; baglanti kopunca kaldigi yerden surer. */
    fun lastSeenAt(context: Context): Long = sp(context).getLong(KEY_SEEN, 0L)

    @Synchronized
    fun markSeen(context: Context, at: Long) {
        if (at > lastSeenAt(context)) sp(context).edit().putLong(KEY_SEEN, at).apply()
    }

    internal fun encode(list: List<TrackingEntry>): String =
        list.joinToString("\n") { "${it.at}\t${it.outcome.name}\t${it.source.replace(Regex("\\s+"), " ")}" }

    /** Bozuk satir atlanir; gunluk yuzunden uygulama acilmaz olmamali. */
    internal fun decode(raw: String): List<TrackingEntry> = raw.lines().mapNotNull { line ->
        val c = line.split("\t", limit = 3)
        val at = c[0].toLongOrNull() ?: return@mapNotNull null
        val outcome = TrackingOutcome.entries.firstOrNull { it.name == c.getOrNull(1) } ?: return@mapNotNull null
        TrackingEntry(at, c.getOrElse(2) { "" }, outcome)
    }

    private fun sp(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
