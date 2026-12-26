package com.bildirimbutce.app.service

import com.bildirimbutce.app.data.ExpenseRepository
import com.bildirimbutce.app.data.PatternProvider
import com.bildirimbutce.app.data.TrackingEntry
import com.bildirimbutce.app.data.TrackingLog
import com.bildirimbutce.app.data.TrackingOutcome
import com.bildirimbutce.app.data.db.AppDatabase
import com.bildirimbutce.app.hourBucketStart
import com.bildirimbutce.app.inMemoryDb
import com.bildirimbutce.app.testContext
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.Ledger
import com.bildirimbutce.parser.ParseResult
import com.bildirimbutce.parser.TxKind
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Bildirim -> ayristirma -> kayit akisi.
 *
 * NotificationService'in kendisi burada kurulamiyor: StatusBarNotification'in
 * kurucusu @hide, derleme SDK'sinda yok. Bu yuzden servisin yaptigi is birebir
 * ayni sirada test ediliyor: paket suzgeci, gercek patterns.json ile
 * ayristirma, ExpenseRepository.record, tekrar teslim. Servis sinifinda geriye
 * yalnizca Android baglantisi kaliyor.
 */
@RunWith(RobolectricTestRunner::class)
class NotificationFlowTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: ExpenseRepository

    private val bucketStart = hourBucketStart(1_700_000_000_000L)

    @Before
    fun setUp() {
        // PatternProvider surec omurlu onbellek tutuyor; testler birbirini etkilemesin.
        PatternProvider.invalidate()
        db = inMemoryDb()
        repository = ExpenseRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
        PatternProvider.invalidate()
    }

    private fun parser() = PatternProvider.parser(testContext())

    @Test
    fun `bilinen banka paketleri dinleniyor bilinmeyenler atlaniyor`() {
        val parser = parser()

        assertTrue(parser.isKnownSource(GARANTI))
        assertTrue(
            "SMS uygulamalari da banka mesaji tasiyor",
            parser.isKnownSource("com.android.mms")
        )
        assertFalse(
            "listede olmayan uygulamanin bildirimi hic okunmamali - gizlilik ve pil",
            parser.isKnownSource("com.instagram.android")
        )
    }

    @Test
    fun `harcama bildirimi ayristirilip kaydediliyor`() = runBlocking {
        val result = parser().parse(HARCAMA)
        assertTrue("paketle gelen patterns.json bu metni tanimali", result is ParseResult.Match)

        assertTrue(repository.record((result as ParseResult.Match).transaction, GARANTI, bucketStart))

        val row = rows().single()
        assertEquals(24_590L, row.amountMinor)
        assertEquals("TL", row.currency)
        assertEquals(TxKind.EXPENSE.name, row.kind)
        assertEquals(Category.MARKET.name, row.category)
        assertEquals(GARANTI, row.sourceApp)
        assertEquals(bucketStart, row.occurredAt)
        assertTrue("magaza adi cikarilmali", row.merchant?.contains("migros", true) == true)
    }

    @Test
    fun `iade bildirimi REFUND olarak kaydediliyor`() = runBlocking {
        assertTrue(handle(IADE, bucketStart))

        val row = rows().single()
        assertEquals(TxKind.REFUND.name, row.kind)
        assertEquals(4_500L, row.amountMinor)
    }

    /**
     * Android bildirimi guncelledikce ayni metni tekrar teslim eder; akis
     * bastan sona kosuldugunda ikinci teslim tabloya yeni satir eklememeli.
     */
    @Test
    fun `ayni bildirimin tekrar teslimi yeni kayit acmiyor`() = runBlocking {
        val eklendi = listOf(bucketStart, bucketStart + 5_000, bucketStart + 30_000)
            .count { postedAt -> handle(HARCAMA, postedAt) }

        assertEquals(1, eklendi)
        assertEquals(1, rows().size)
    }

    @Test
    fun `eslesmeyen bildirim kayit acmiyor`() = runBlocking {
        assertFalse(handle("Yarin hava parcali bulutlu, 18 derece.", bucketStart))

        assertTrue(rows().isEmpty())
    }

    @Test
    fun `farkli bildirimler ayri kayit oluyor ve toplam iadeyi dusuyor`() = runBlocking {
        assertTrue(handle(HARCAMA, bucketStart))
        assertTrue(handle(IADE, bucketStart))

        assertEquals(2, rows().size)
        val total = rows().sumOf { Ledger.signedMinor(TxKind.valueOf(it.kind), it.amountMinor) }
        assertEquals(24_590L - 4_500L, total)
    }

    @Test
    fun `limit cumlesi tasiyan harcama kaydediliyor`() = runBlocking {
        assertTrue(handle("$HARCAMA Kullanilabilir limitiniz 12.000,00 TL", bucketStart))

        assertEquals("limit degil harcama tutari", 24_590L, rows().single().amountMinor)
    }

    @Test
    fun `ayni harcama SMS ve banka uygulamasindan gelince tek kayit kaliyor`() = runBlocking {
        val sms = parser().parse("GARANTI", "Kartinizla MIGROS isyerinde 245,90 TL harcama yapilmistir.")
        val app = parser().parse("Garanti BBVA", HARCAMA)

        assertTrue(repository.record((sms as ParseResult.Match).transaction, "com.android.mms", bucketStart))
        assertFalse(repository.record((app as ParseResult.Match).transaction, GARANTI, bucketStart + 20_000))

        assertEquals(1, rows().size)
    }

    @Test
    fun `her bildirimin sonucu kullaniciya soylenebiliyor`() = runBlocking {
        val processor = NotificationProcessor(parser(), repository)
        suspend fun sonuc(text: String, at: Long = bucketStart) =
            processor.process(GARANTI, "BANKA", text, at, OWNER, hiddenText = "Gizlendi")

        assertEquals(TrackingOutcome.RECORDED, sonuc(HARCAMA))
        assertEquals(TrackingOutcome.DUPLICATE, sonuc(HARCAMA, bucketStart + 1_000))
        assertEquals(TrackingOutcome.OWN_TRANSFER, sonuc(transfer("Ali Sigirci")))
        assertEquals(TrackingOutcome.INCOMING, sonuc(GELEN))
        assertEquals(TrackingOutcome.SECRET, sonuc("Tek kullanimlik sifreniz: 123456"))
        assertEquals(TrackingOutcome.NOT_EXPENSE, sonuc("Ekstre borcunuz 500,00 TL"))
        assertEquals(TrackingOutcome.UNKNOWN, sonuc("Kasada 500,00 TL kaldi"))
        assertEquals("kisisel mesaj gunluge girmez", null, sonuc("Yarin gorusuruz"))
        assertEquals(TrackingOutcome.HIDDEN, sonuc("Gizlendi"))
        assertEquals(1, rows().size)
    }

    @Test
    fun `takip gunlugu diske yazilip aynen okunuyor`() {
        val list = listOf(
            TrackingEntry(2, "KUVEYT TURK", TrackingOutcome.RECORDED),
            TrackingEntry(1, "ZIRAAT", TrackingOutcome.INCOMING)
        )
        assertEquals(list, TrackingLog.decode(TrackingLog.encode(list)))
        assertTrue(TrackingLog.decode("bozuk\n1\tYOK\tx\n").isEmpty())
    }

    // --- Transfer ---

    @Test
    fun `baskasina transfer Transfer kategorisinde kaydediliyor`() = runBlocking {
        assertTrue(handle(transfer("ayse yilmaz"), bucketStart, OWNER))

        val row = rows().single()
        assertEquals(200_000L, row.amountMinor)
        assertEquals("Ayse Yilmaz", row.merchant)
        assertEquals(Category.TRANSFER.name, row.category)
        assertEquals(TxKind.EXPENSE.name, row.kind)
    }

    @Test
    fun `kendi hesabina transfer ve gelen para kaydedilmiyor`() = runBlocking {
        assertFalse(handle(transfer("Ali Sigirci"), bucketStart, OWNER))
        assertFalse(handle(GELEN, bucketStart, OWNER))

        assertTrue(rows().isEmpty())
    }

    @Test
    fun `ad sonradan yazilinca yalnizca kendi transferleri siliniyor`() = runBlocking {
        assertTrue(handle(transfer("Ali Sigirci"), bucketStart))
        assertTrue(handle(transfer("ayse yilmaz"), bucketStart))
        assertTrue(handle(HARCAMA, bucketStart))

        assertEquals(1, repository.removeOwnTransfers(OWNER))
        assertEquals(setOf("Ayse Yilmaz", "Migros"), rows().map { it.merchant }.toSet())
        assertEquals("bos ad hicbir sey silmez", 0, repository.removeOwnTransfers(""))
    }

    @Test
    fun `elle duzeltilen transfer ad yazilinca silinmiyor`() = runBlocking {
        assertTrue(handle(transfer("Ali Sigirci"), bucketStart))
        repository.correctCategory(rows().single(), Category.FATURA)

        assertEquals(0, repository.removeOwnTransfers(OWNER))
        assertEquals(1, rows().size)
    }

    @Test
    fun `aliciya ogretilen kategori sonraki transferde kullaniliyor`() = runBlocking {
        assertTrue(handle(transfer("ayse yilmaz"), bucketStart))
        repository.correctCategory(rows().single(), Category.FATURA)
        assertTrue(handle(transfer("ayse yilmaz"), bucketStart + 2 * Ledger.HOUR_MILLIS))

        assertTrue(rows().all { it.category == Category.FATURA.name })
    }

    /** Servisteki sirayi tekrarlar: ayristir, esleserse kaydet. */
    private suspend fun handle(text: String, postedAt: Long, owner: String = ""): Boolean =
        when (val result = parser().parse(text)) {
            is ParseResult.Match -> repository.record(result.transaction, GARANTI, postedAt, owner)
            is ParseResult.Ignored, ParseResult.NoMatch -> false
        }

    private suspend fun rows() = db.expenseDao().getBetween(0L, Long.MAX_VALUE)

    private companion object {
        const val OWNER = "Ali Şığırcı"
        const val GELEN =
            "24.12.2026 tarihinde saat 23:00'de 5001 nolu hesabiniza ALI SIGIRCI tarafindan FAST ile 3.000,00 TL gonderilmistir B001"

        fun transfer(to: String) = "Degerli musterimiz, 12345678 - 1 numarali hesabinizdan FAST ile para gonderildi. " +
            "Tutar: 2.000,00 TL Alici: $to Alici Hesap No: TR00****02 Aciklama: Islem Zamani: 21.12.2026 13:37:36 B002"

        const val GARANTI = "com.garanti.cepsubesi"

        // TestNotificationSeeder.SAMPLE_TEXTS ile ayni metinler - uctan uca
        // dogrulamada gercek cihazda islendikleri gorulmustu.
        const val HARCAMA =
            "Garanti BBVA: 1234 kartiniz ile MIGROS isyerinde 245,90 TL tutarinda harcama yapilmistir."
        const val IADE = "MIGROS isyerinden 45,00 TL iade yapılmıştır."
    }
}

/**
 * Bildirim metninin kurulusu.
 *
 * Kisaltilmis govde kullanilirsa tutar "245,90 TL" yerine "245,9..." olarak
 * gelir ve ayristirma sessizce basarisiz olur - kullanici harcamanin
 * kaydedilmedigini fark etmez. Bu yuzden bigText onceligi test altinda.
 */
class NotificationTextTest {

    @Test
    fun `bigText varsa kisaltilmis govde yerine o kullaniliyor`() {
        val text = NotificationText.body(
            body = "1234 kartiniz ile MIGROS isyerinde 245,9...",
            bigText = "1234 kartiniz ile MIGROS isyerinde 245,90 TL tutarinda harcama yapilmistir."
        )

        assertTrue(text.contains("245,90 TL"))
        assertFalse(text.contains("245,9..."))
    }

    @Test
    fun `bigText yoksa ya da bossa govde kullaniliyor`() {
        assertEquals("MIGROS 245,90 TL", NotificationText.body("MIGROS 245,90 TL", null))
        assertEquals("MIGROS 245,90 TL", NotificationText.body("MIGROS 245,90 TL", "   "))
    }

    @Test
    fun `tum alanlar bossa bos metin doner`() {
        assertEquals("", NotificationText.body(null, null))
        assertEquals("", NotificationText.body("", "   "))
    }
}
