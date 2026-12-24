package com.bildirimbutce.parser

import java.security.MessageDigest
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

/**
 * Kaydedilmeye hazir islem. Room'a bagimli degildir; Android katmani bunu
 * kendi entity'sine cevirir. Boylece tum is mantigi emulator olmadan
 * test edilebilir.
 */
data class LedgerEntry(
    val amountMinor: Long,
    val currency: String,
    val merchant: String?,
    val category: Category,
    val kind: TxKind,
    val occurredAt: Long,
    val sourceApp: String,
    val patternId: String,
    val confidence: Float,
    val rawText: String,
    val sourceKey: String
)

/** Iki bildirimin ayni islemi anlatip anlatmadigina bakilan alanlar. */
data class TxFingerprint(
    val amountMinor: Long,
    val currency: String,
    val kind: TxKind,
    val merchant: String?,
    val occurredAt: Long,
    val sourceApp: String,
    val rawText: String
)

object Ledger {

    /**
     * Toplamlarin para birimi. Uygulama cevrimdisi oldugu icin kur bilgisi yok;
     * doviz harcamasi listede durur ama hicbir TL toplamina katilmaz.
     */
    const val HOME_CURRENCY = "TL"

    /** Ayni islemin SMS'i ile banka uygulamasi bildirimi en fazla bu kadar arayla gelir. */
    const val CROSS_SOURCE_WINDOW_MILLIS = 10 * 60_000L

    /** Ayni bildirimin yeniden teslimi; saat kovasinin sinirina denk gelirse bu yakalar. */
    const val REDELIVERY_WINDOW_MILLIS = 2 * 60_000L

    /** Banka uygulamasi olmayan, SMS tasiyan kaynaklar. */
    private val MESSAGING_SOURCES = setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.mms"
    )

    /** Tekrar korumasinin kova boyu; testler de bunu kullanir ki degisirse birlikte degissin. */
    const val HOUR_MILLIS = 3_600_000L

    /**
     * Elle girilen kayitlarin kaynak damgasi.
     *
     * Bildirimden gelenler paket adiyla (`com.garanti.cepsubesi` gibi)
     * damgalanir; elle girilenin paketi yok. Ekranlar "elle girilenler"
     * listesini bu damgayla ayirir - yeni bir sutun ve sema surumu gerekmiyor.
     */
    const val MANUAL_SOURCE = "manual"

    /** Elle girilenlerin desen kimligi: ayristirma yapilmadi, kullanici yazdi. */
    const val MANUAL_PATTERN = "manual"

    /**
     * Bildirim kimligi.
     *
     * Saat kovasi kullaniliyor: Android ayni bildirimi guncellendiginde
     * saniyeler icinde tekrar teslim eder (tekrar kayit olur), ama kullanici
     * ayni magazadan ertesi saat gercekten tekrar alisveris yapabilir
     * (kaybolmamali).
     */
    fun sourceKey(sourceApp: String, rawText: String, postedAt: Long): String {
        val hourBucket = postedAt / HOUR_MILLIS
        val seed = "$sourceApp|${rawText.trim()}|$hourBucket"
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun entryFor(
        tx: ParsedTransaction,
        sourceApp: String,
        postedAt: Long,
        category: Category = Categorizer.guess(tx.merchant)
    ): LedgerEntry = LedgerEntry(
        amountMinor = tx.amountMinor,
        currency = tx.currency,
        merchant = tx.merchant,
        category = category,
        kind = tx.kind,
        occurredAt = postedAt,
        sourceApp = sourceApp,
        patternId = tx.patternId,
        confidence = tx.confidence,
        rawText = tx.rawText,
        sourceKey = sourceKey(sourceApp, tx.rawText, postedAt)
    )

    /**
     * Elle girilen kayit.
     *
     * Bildirimden gelenin aksine tekrar korumasi YOK: kullanici ayni saat
     * icinde ayni tutari gercekten iki kez harcamis olabilir ve ikisini de
     * gormeli. Bu yuzden [sourceKey] metinden turetilmiyor, disaridan
     * benzersiz veriliyor - unique index iki gercek girisi birbirine yemesin.
     *
     * [rawText] bos: ayristirilacak bir bildirim metni yok. Duzeltme sayfasi
     * "kaynak/desen/guven" satirlarini bu alanlardan okuyor, bu yuzden hepsi
     * doldurulmali; guven 1.0 cunku tahmin degil, kullanicinin beyani.
     */
    fun manualEntry(
        amountMinor: Long,
        merchant: String?,
        category: Category,
        occurredAt: Long,
        sourceKey: String,
        currency: String = HOME_CURRENCY
    ): LedgerEntry = LedgerEntry(
        amountMinor = amountMinor,
        currency = currency,
        merchant = merchant,
        category = category,
        kind = TxKind.EXPENSE,
        occurredAt = occurredAt,
        sourceApp = MANUAL_SOURCE,
        patternId = MANUAL_PATTERN,
        confidence = 1f,
        rawText = "",
        sourceKey = sourceKey
    )

    /**
     * Iki kayit ayni islem mi?
     *
     * Banka ayni harcamayi hem SMS hem kendi uygulamasindan bildirebilir;
     * metinler farkli oldugu icin [sourceKey] bunu yakalayamaz. Kural bilerek
     * dar: biri SMS digeri banka uygulamasi olmali, tutar, para birimi ve tur
     * ayni, isyerleri uyumlu, aralik [CROSS_SOURCE_WINDOW_MILLIS] icinde. Ayni
     * kaynaktan gelen iki farkli metin her zaman iki ayri harcamadir.
     */
    fun isDuplicate(a: TxFingerprint, b: TxFingerprint): Boolean {
        if (a.sourceApp == MANUAL_SOURCE || b.sourceApp == MANUAL_SOURCE) return false
        if (a.amountMinor != b.amountMinor || a.currency != b.currency || a.kind != b.kind) return false
        val gap = kotlin.math.abs(a.occurredAt - b.occurredAt)
        if (a.sourceApp == b.sourceApp) {
            return gap <= REDELIVERY_WINDOW_MILLIS && a.rawText.trim() == b.rawText.trim()
        }
        val smsAndBank = (a.sourceApp in MESSAGING_SOURCES) != (b.sourceApp in MESSAGING_SOURCES)
        return smsAndBank && gap <= CROSS_SOURCE_WINDOW_MILLIS && merchantsAgree(a.merchant, b.merchant)
    }

    /** SMS "SOK MARKETLER", uygulama "Şok" yazabilir: aksansiz ilk kelime yeter. */
    private fun merchantsAgree(a: String?, b: String?): Boolean {
        val first = a?.firstWordKey() ?: return true
        val second = b?.firstWordKey() ?: return true
        return first == second
    }

    private fun String.firstWordKey(): String? =
        Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
            .lowercase(Locale.ROOT)
            .replace('ı', 'i')
            .split(Regex("""[^\p{L}0-9]+"""))
            .firstOrNull { it.isNotEmpty() }

    /** Iade negatif sayilir. */
    fun signedMinor(kind: TxKind, amountMinor: Long): Long =
        if (kind == TxKind.REFUND) -amountMinor else amountMinor

    fun total(entries: List<LedgerEntry>): Long =
        entries.filter { it.currency == HOME_CURRENCY }.sumOf { signedMinor(it.kind, it.amountMinor) }

    fun byCategory(entries: List<LedgerEntry>): List<Pair<Category, Long>> =
        entries.groupBy { it.category }
            .map { (category, items) -> category to total(items) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }

    /** [year] ve 0-tabanli [month] icin [from, to] zaman araligi. */
    fun monthRange(year: Int, month: Int): Pair<Long, Long> {
        val cal = TrTime.calendar().apply { clear(); set(year, month, 1, 0, 0, 0) }
        val from = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        return from to (cal.timeInMillis - 1)
    }

    /**
     * [year]/[month] ayinda biten, [monthCount] ay uzunlugunda aralik.
     *
     * Rapor ekrani "son 6 ay" grafigini tek sorguyla okuyor: ay basina ayri
     * sorgu acmak yerine pencerenin tamami bir kez cekilip bellekte aylara
     * bolunuyor. Hesabin burada durmasi, artik yil ve farkli ay uzunluklarinin
     * emulator olmadan test edilebilmesini sagliyor.
     */
    fun rangeEndingAt(year: Int, month: Int, monthCount: Int): Pair<Long, Long> {
        require(monthCount >= 1) { "monthCount en az 1 olmali: $monthCount" }
        val cal = TrTime.calendar().apply { clear(); set(year, month, 1, 0, 0, 0) }
        cal.add(Calendar.MONTH, -(monthCount - 1))
        return cal.timeInMillis to monthRange(year, month).second
    }
}
