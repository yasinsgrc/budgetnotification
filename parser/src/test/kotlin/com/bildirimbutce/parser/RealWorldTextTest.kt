package com.bildirimbutce.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Emulatorde gercek SMS akisiyla bulunan hatalarin regresyon testleri. */
class RealWorldTextTest {

    private val parser: BankNotificationParser by lazy {
        val json = requireNotNull(javaClass.getResourceAsStream("/patterns.json")).bufferedReader().readText()
        BankNotificationParser(PatternSet.fromJson(json))
    }

    private fun match(title: String?, body: String): ParsedTransaction {
        val result = parser.parse(title, body)
        assertTrue("islem bekleniyordu, gelen: $result - $body", result is ParseResult.Match)
        return (result as ParseResult.Match).transaction
    }

    // --- Limit / bakiye cumlesi ---

    @Test
    fun `limit cumlesi harcamayi yutmuyor ve tutar karismiyor`() {
        listOf(
            "1234 kartiniz ile SHELL isyerinde 850,00 TL tutarinda harcama yapilmistir. Kullanilabilir limitiniz 12.000,00 TL",
            "Kartınızla SHELL işyerinde 850,00 TL harcama yapılmıştır. Kullanılabilir bakiyeniz 3.450,75 TL'dir.",
            "Kullanılabilir limitiniz: 12.000 TL. Kartınızla SHELL işyerinde 850,00 TL harcama yapılmıştır.",
            "Kartınızla SHELL işyerinde 850,00 TL tutarında harcama. Limitiniz 12.000,00 TL"
        ).forEach { text ->
            val tx = match(null, text)
            assertEquals(text, 85_000L, tx.amountMinor)
            assertEquals(text, "Shell", tx.merchant)
        }
    }

    @Test
    fun `harcama olmayan limit ve bakiye mesajlari hala atlaniyor`() {
        listOf(
            "Kart limitiniz 20.000,00 TL olarak güncellenmiştir.",
            "Hesabınızın kullanılabilir bakiyesi 450,00 TL'dir.",
            "Kredi kartınıza 3.000,00 TL ödeme yapılmıştır. Kullanılabilir limitiniz 10.000,00 TL.",
            "Hesabınıza 5.000,00 TL ödeme yapılmıştır. Bakiyeniz 12.000,00 TL.",
            "Limitiniz yetersiz olduğu için 500,00 TL tutarındaki harcama gerçekleştirilemedi.",
            "Limitinizi yükseltmek için bu ay 500,00 TL harcama yapmanız yeterli."
        ).forEach { text ->
            assertTrue(text, parser.parse(text) is ParseResult.Ignored)
        }
    }

    // --- Bildirim basligi ---

    @Test
    fun `gonderen numarasi ve banka adi isyerine karismiyor`() {
        val body = "Kartinizla NETFLIX isyerinde 9,99 USD tutarinda harcama yapilmistir."

        listOf("(555) 100-2", "0850 222 0 333", "GARANTI", "Yapı Kredi", null).forEach { title ->
            assertEquals("baslik: $title", "Netflix", match(title, body).merchant)
        }
        assertEquals("Migros", match("AKBANK", "MIGROS isyerinde 245,90 TL harcama yapilmistir.").merchant)
        assertEquals("Migros", MerchantCleaner.clean("ABC Bankasi Kartinizla MIGROS"))
    }

    @Test
    fun `basliktaki onay kodu bildirimi eliyor`() {
        assertTrue(
            parser.parse("Onay kodu", "MIGROS isyerinde 250,00 TL tutarinda harcama icin 123456") is ParseResult.Ignored
        )
    }

    // --- Doviz ---

    @Test
    fun `defter toplami dovizi TL saymiyor`() {
        fun entry(amount: Long, currency: String) = Ledger.manualEntry(
            amount, "X", Category.MARKET, 0L, "k-$amount-$currency", currency
        )
        val entries = listOf(entry(24_590, "TL"), entry(999, "USD"))

        assertEquals(24_590L, Ledger.total(entries))
        assertEquals(listOf(Category.MARKET to 24_590L), Ledger.byCategory(entries))
    }

    // --- SMS + banka uygulamasi ---

    private val sms = TxFingerprint(24_590, "TL", TxKind.EXPENSE, "Sok Marketler", 1_000_000L, "com.android.mms", "a")
    private val app = sms.copy(sourceApp = "com.garanti.cepsubesi", merchant = "Şok", rawText = "b")

    @Test
    fun `ayni islemin iki kanali eslesiyor`() {
        assertTrue(Ledger.isDuplicate(sms, app))
        assertTrue(Ledger.isDuplicate(app, sms))
        assertTrue("isyeri okunamadiysa tutar yeter", Ledger.isDuplicate(sms, app.copy(merchant = null)))
    }

    @Test
    fun `gercekten ayri islemler eslesmiyor`() {
        val late = sms.occurredAt + Ledger.CROSS_SOURCE_WINDOW_MILLIS + 1
        assertFalse("tutar", Ledger.isDuplicate(sms, app.copy(amountMinor = 24_591)))
        assertFalse("para birimi", Ledger.isDuplicate(sms, app.copy(currency = "USD")))
        assertFalse("iade", Ledger.isDuplicate(sms, app.copy(kind = TxKind.REFUND)))
        assertFalse("isyeri", Ledger.isDuplicate(sms, app.copy(merchant = "Migros")))
        assertFalse("zaman", Ledger.isDuplicate(sms, app.copy(occurredAt = late)))
        assertFalse("elle giris", Ledger.isDuplicate(sms, app.copy(sourceApp = Ledger.MANUAL_SOURCE)))
        assertFalse("ayni kaynak, farkli metin", Ledger.isDuplicate(sms, sms.copy(rawText = "c")))
        assertFalse("iki ayri banka", Ledger.isDuplicate(app, app.copy(sourceApp = "com.ykb.android")))
    }

    @Test
    fun `isyeri adi olmayan harcama hala kaydediliyor`() {
        assertNull(match("GARANTI", "Kartınızdan 45,00 TL tutarında ödeme yapılmıştır.").merchant)
    }
}
