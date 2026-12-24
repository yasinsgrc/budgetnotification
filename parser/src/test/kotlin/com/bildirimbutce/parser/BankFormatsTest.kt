package com.bildirimbutce.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bankalarin mesaj kaliplari.
 *
 * "Gorulen" kaliplar gercek SMS'lerden (kullanici ekran goruntuleri ve herkese
 * acik sikayet/forum kayitlari); ad, tutar ve numaralar degistirildi.
 * "Turetilen" kaliplar ayni bilginin olasi yazimlaridir - gercek ornek
 * bulunamayan bankalar icin guvence degil, tahmindir.
 */
class BankFormatsTest {

    private val parser: BankNotificationParser by lazy {
        val json = requireNotNull(javaClass.getResourceAsStream("/patterns.json")).bufferedReader().readText()
        BankNotificationParser(PatternSet.fromJson(json))
    }

    private fun describe(text: String): String = when (val r = parser.parse(text)) {
        is ParseResult.Ignored -> "IGNORE"
        ParseResult.NoMatch -> "NONE"
        is ParseResult.Match -> with(r.transaction) {
            val type = if (isTransfer) "TRANSFER" else "CARD"
            "$type $kind $amountMinor $currency ${merchant ?: "-"}"
        }
    }

    private fun check(vararg cases: Pair<String, String>) {
        val failures = cases.mapNotNull { (text, expected) ->
            val got = describe(text)
            if (got == expected) null else "beklenen [$expected] gelen [$got]\n    $text"
        }
        assertTrue(failures.joinToString("\n", prefix = "\n"), failures.isEmpty())
    }

    // --- Giden transfer ---

    @Test
    fun `giden transferler - gorulen kaliplar`() = check(
        // Kuveyt Turk
        "Degerli musterimiz, 12345678 - 1 numarali hesabinizdan FAST ile para gonderildi. Tutar: 2.000,00 TL Alici: ayse yilmaz Alici Hesap No: TR00********************02 Aciklama: Islem Zamani: 21.12.2026 13:37:36 B002"
            to "TRANSFER EXPENSE 200000 TL Ayse Yilmaz",
        // Akbank
        "Alıcısı Ayşe Yılmaz olan 608 TL tutarındaki para transferi-FAST işleminizi gerçekleştirdik."
            to "TRANSFER EXPENSE 60800 TL Ayşe Yılmaz",
        // DenizBank
        "Sayın ALI VELI, 25.03.2026 13:18 tarihinde kredi kartınızdan AYSE NUR YILMAZ alıcısına 489,00 TRY EFT işlemi gerçekleştirilmiştir."
            to "TRANSFER EXPENSE 48900 TL Ayse Nur Yilmaz",
        // Yapi Kredi
        "YAPIKREDI: Hesabınızdan 5.000 TL EFT yapıldı." to "TRANSFER EXPENSE 500000 TL -"
    )

    @Test
    fun `giden transferler - turetilen kaliplar`() = check(
        "24.12.2026 tarihinde saat 23:00'de 5001 nolu hesabinizdan AYSE YILMAZ adli kisiye FAST ile 3.000,00 TL gonderilmistir B001"
            to "TRANSFER EXPENSE 300000 TL Ayse Yilmaz",
        "24.12.2026 tarihinde saat 23:00'de 5001 nolu hesabinizdan AYSE YILMAZ hesabina FAST ile 3.000,00 TL gonderilmistir B001"
            to "TRANSFER EXPENSE 300000 TL Ayse Yilmaz",
        "Hesabınızdan AYŞE YILMAZ'a 1.250,50 TL havale yapılmıştır." to "TRANSFER EXPENSE 125050 TL Ayşe Yilmaz",
        "Hesabınızdan 1.250,50 TL AYSE YILMAZ alıcısına gönderildi." to "TRANSFER EXPENSE 125050 TL Ayse Yilmaz",
        "1234 nolu hesabınızdan 750 TL tutarında FAST işlemi gerçekleşmiştir." to "TRANSFER EXPENSE 75000 TL -",
        "Ayşe Yılmaz'a 300,00 TL gönderdiniz." to "TRANSFER EXPENSE 30000 TL Ayşe Yılmaz",
        "Hesabınızdan 500,00 TL para transferi yapıldı. Alıcı Adı Soyadı: AYSE YILMAZ, IBAN: TR00 0000" to
            "TRANSFER EXPENSE 50000 TL Ayse Yilmaz",
        "FAST işleminiz gerçekleşti. Tutar: ₺1.500,00 Alıcı: Ayşe Yılmaz" to "TRANSFER EXPENSE 150000 TL Ayşe Yılmaz",
        "Hesabınızdan AYSE YILMAZ'ın hesabına 100 TL aktarıldı. Kullanılabilir bakiyeniz 4.500,00 TL." to
            "TRANSFER EXPENSE 10000 TL Ayse Yilmaz",
        "Hesabınızdan 500,00 TL FAST ile gönderildi. İşlem ücreti 6,09 TL" to "TRANSFER EXPENSE 50000 TL -"
    )

    @Test
    fun `aciklamadaki kelimeler transferi gizlemiyor`() = check(
        *listOf("hediye", "borc", "kira talimat", "iptal edilmistir", "harcama icin", "").map { note ->
            "Hesabinizdan FAST ile para gonderildi. Tutar: 2.000,00 TL Alici: Ayse Yilmaz Aciklama: $note Islem Zamani: 21.12.2026 13:37:36 B002" to
                "TRANSFER EXPENSE 200000 TL Ayse Yilmaz"
        }.toTypedArray()
    )

    @Test
    fun `gelen para ve kendi hesaplari arasi harcama degil`() = check(
        // Ziraat (gorulen)
        "24.12.2026 tarihinde saat 23:00'de 5001 nolu hesabiniza ALI VELI tarafindan FAST ile 3.000,00 TL gonderilmistir B001" to "IGNORE",
        "Hesabınıza AYSE YILMAZ'dan 500,00 TL FAST geldi." to "IGNORE",
        "Hesabınıza 25.000,00 TL maaş ödemesi yatırılmıştır." to "IGNORE",
        "Gelen FAST: 500,00 TL Gönderen: AYSE YILMAZ" to "IGNORE",
        "Ayşe Yılmaz size 500 TL gönderdi." to "IGNORE",
        "ATM'den hesabınıza 1.000,00 TL yatırılmıştır." to "IGNORE",
        "Vadesiz hesabınızdan vadeli hesabınıza 1.000,00 TL aktarılmıştır." to "IGNORE",
        "Hesabınızdan 1.000,00 TL virman yapılmıştır." to "IGNORE",
        "Hesaplarınız arası 1.000,00 TL transfer gerçekleşti." to "IGNORE"
    )

    @Test
    fun `gerceklesmeyen transfer kaydedilmiyor`() = check(
        // Akbank (gorulen)
        "Ayşe Yılmaz alıcısına gönderilen 100 TL tutarındaki fast ödemesi gerçekleşmemiştir. Ret/Hesap ödemelere açık değil B002" to "IGNORE",
        "Hesabınızdan 100 TL FAST gönderilemedi." to "IGNORE",
        "Hesabınızdan 100 TL FAST işlemi reddedildi." to "IGNORE",
        "Yarın hesabınızdan 100 TL EFT gönderilecektir." to "IGNORE",
        "500,00 TL FAST işleminiz için şifre: 123456. Alıcı: Ayşe Yılmaz" to "IGNORE",
        "Hesabınızdan 500,00 TL FAST gönderildi. Açıklama: onay kodu 123456" to "IGNORE"
    )

    @Test
    fun `iade edilen transfer dusuluyor`() = check(
        "Gönderdiğiniz 500,00 TL tutarındaki FAST işlemi iade edilmiştir." to "TRANSFER REFUND 50000 TL -"
    )

    // --- Kart ---

    @Test
    fun `kart harcamalari - gorulen kaliplar`() = check(
        // Yapi Kredi
        "Sayin ALI VELI, 1234 ile biten Worldcard kartinizla 11.09.2026 saat 01:12 de,IYZICO-marti.tech isyerinden 0,19 TL islem yapilmistir. Islem size ait degilse bankamizla iletisime gecebilirsiniz. B001"
            to "CARD EXPENSE 19 TL Marti.tech",
        "B001 -kartiniz ile NETFLIX.COM firmasindan 23.12.2026 tarihinde saat 06:27'de 16.09 USD harcama yapilmistir."
            to "CARD EXPENSE 1609 USD Netflix.com",
        // Garanti BBVA
        "9034 ile biten kartınızla yapılan 26999.00 TL Apple online store işlemi size ait değilse 4440333'ü arayarak kartınızın kapatılıp yenilenmesini talep ediniz. B002"
            to "CARD EXPENSE 2699900 TL Apple Online Store",
        "5383 ile biten kartınızla yapılan 200,00 TL MIGROS işlemi size ait değilse lütfen 4440333'ü arayın" to "CARD EXPENSE 20000 TL Migros",
        "2015 ile biten kartınızla yapılan 4821,50 AED Booking.com Hotel işlemi size ait değilse lütfen arayın" to
            "CARD EXPENSE 482150 AED Booking.com Hotel",
        "9028 ile biten kartınızla yapılan 400,16 EUR (13.873,05 TL) Twitter online ads işlemi size ait değilse lütfen arayın" to
            "CARD EXPENSE 1387305 TL Twitter Online Ads",
        // VakifBank
        "Değerli müşterimiz, 5521****0000 numaralı kartla 19/11/2026 13:51:17'de iyzico/ZARA GIYIM'de 75,140.00 TL harcama yaptınız. 08502220724 B002"
            to "CARD EXPENSE 7514000 TL Zara Giyim",
        // QNB
        "6964 ile biten kredi kartınızla MIGROS firmasından yapılan 29674 TL tutarındaki işleminiz gerçekleşmiştir." to
            "CARD EXPENSE 2967400 TL Migros",
        "kartınızdan 2809 USD alışveriş yapılmıştır" to "CARD EXPENSE 280900 USD -",
        "kartınızla 19687.08TL tutarında işlem yapılmıştır." to "CARD EXPENSE 1968708 TL -",
        "Hesabınızdan 43.000 TL tutarında işlem yapılmıştır." to "CARD EXPENSE 4300000 TL -"
    )

    @Test
    fun `kart harcamalari - etiketli kalip`() = check(
        "Degerli musterimiz, 1234 ile biten kartinizla harcama yapildi. Tutar: 250,00 TL Isyeri: MIGROS TICARET Islem Zamani: 21.12.2026 13:37:36 B002"
            to "CARD EXPENSE 25000 TL Migros Ticaret",
        "Kart harcaması. İşyeri: ŞOK MARKET, Tutar: 89,90 TL" to "CARD EXPENSE 8990 TL Şok Market",
        "İade işlemi. İşyeri: ZARA, Tutar: 899,00 TL" to "CARD REFUND 89900 TL Zara",
        "Kartınızla MIGROS işyerinde ₺245,90 harcama yapıldı." to "CARD EXPENSE 24590 TL Migros"
    )

    @Test
    fun `gerceklesmeyen kart islemi kaydedilmiyor`() = check(
        // Ziraat, QNB, Yapi Kredi, Kuveyt Turk (gorulen)
        "Sn. VELI, son 4 hanesi 0000 olan Bankkartınız ile 264,99 TL tutarındaki işlem, bakiyeniz yetersiz olduğundan gerçekleştirilememiştir. B001" to "IGNORE",
        "Bilgi: 6964 ile biten kredi kartınızla Microsoft*Store firmasından yapılan 29674 TL tutarındaki işleminiz kartınız mail order işlemlerine kapalı olduğundan gerçekleştirilememiştir." to "IGNORE",
        "b001 -kartinizla 23.12.2026 saat 06:29 de,match.com isyerinden 39,43 usd islem denemesi yapilmistir." to "IGNORE",
        "41.500 TL kredi kartınızdan tahsil edilememiştir" to "IGNORE",
        "MIGROS iş yerinden 1.000,00 TL harcamanız için şifre 123456" to "IGNORE",
        "Sonu 4025 olan kartınızla 0 USD tutarlı kart doğrulama işlemi gerçekleştirildi." to "NONE"
    )

    // --- Hesaptan cikan diger para ---

    @Test
    fun `nakit cekim ve hesaptan odemeler`() = check(
        "Hesabınızdan ATM'den 1.000,00 TL para çekilmiştir." to "CARD EXPENSE 100000 TL Nakit çekim",
        "1234 nolu kartınız ile KADIKOY ATM'den 500 TL nakit çekim işlemi yapılmıştır." to "CARD EXPENSE 50000 TL Nakit çekim",
        "Hesabınızdan 450,00 TL IGDAS fatura ödemesi yapılmıştır." to "CARD EXPENSE 45000 TL Igdas",
        "Otomatik ödeme talimatınız ile hesabınızdan TURKCELL faturası 320,00 TL ödenmiştir." to "CARD EXPENSE 32000 TL Turkcell",
        "Hesabınızdan 6,09 TL EFT ücreti tahsil edilmiştir." to "CARD EXPENSE 609 TL -",
        "Hesabınızdan 3.000,00 TL kredi kartı borcu ödemesi yapılmıştır." to "IGNORE"
    )

    @Test
    fun `oltalama ve sohbet mesaji kaydedilmiyor`() {
        check(
            "Hesabınızdan 12.450 TL tutarında işlem yapıldı, iptal için tıklayın: sahte-banka.com" to "IGNORE",
            "Sana 500 TL gönderdim, alıcı Ayşe" to "IGNORE",
            "Yarın fast food yiyelim mi, 500 TL yeter" to "NONE"
        )
        assertFalse(parser.parse("Ahmet'e 500 TL gönderdin mi?") is ParseResult.Match)
    }

    @Test
    fun `HGS kargo mesaji kaydedilmiyor`() = check(
        "Degerli Musterimiz, 34ABC000 plakali araciniz icin talep etmis oldugunuz 1100000000 nolu HGS urununuz 2700000000000 gonderi numarasi ile 21.12.2026 tarihinde PTT kargoya teslim edilmistir. Iyi gunler dileriz. B001" to "NONE"
    )

    // --- Kendi adi ---

    @Test
    fun `kendi hesabina transfer taniniyor`() {
        val owner = "Ali Veli Şığırcı"
        listOf("ali sigirci", "ALI VELI SIGIRCI", "Ali Şığırcı", "Al*** Sı*****").forEach {
            assertTrue(it, OwnerName.matches(owner, it))
        }
        listOf("ayse sigirci", "Ali Yilmaz", "Ali", "A*** S***", "", null).forEach {
            assertFalse("$it", OwnerName.matches(owner, it))
        }
        assertFalse("tek kelime yetmez", OwnerName.matches("Ali", "Ali"))
        assertFalse(OwnerName.isComplete("Ali "))
        assertTrue(OwnerName.isComplete("Ali Şığırcı"))
    }

    @Test
    fun `katlama uzunlugu koruyor`() {
        val text = "İŞLEM ıiğüşöç ÂÎÛ âîû ’ ABC 123"
        assertEquals(text.length, foldTr(text).length)
        assertEquals("ISLEM iigusoc AIU aiu ' ABC 123", foldTr(text))
    }
}
