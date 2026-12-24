package com.bildirimbutce.parser

import java.util.Locale

/**
 * Regex'in yakaladigi ham magaza metnini insana gosterilebilir hale getirir.
 *
 * Kritik nokta: on ekler ZINCIRLENIR ("1234 kartiniz ile MIGROS...").
 * Tek gecislik temizlik "ile MIGROS" birakir; bu yuzden sabit noktaya
 * ulasana kadar donguye alinir.
 */
object MerchantCleaner {

    private val TR: Locale = Locale.forLanguageTag("tr-TR")

    private const val MAX_PREFIX_PASSES = 6

    private val PREFIXES = listOf(
        // Banka adi ya da gonderen "kartinizla"dan once gelebilir; isyeri hep sonrasindadir.
        Regex("""(?iu)^.*(?:^|[\s\-])kart[ıi]n[ıi]z(?:la|dan|\s+ile)\s+"""),
        Regex("""(?iu)^(?:sayın|sayin|sn\.?|değerli)\s+(?:müşterimiz|musterimiz)?,?\s*"""),
        Regex("""(?iu)^\d{4}\s+"""),
        Regex("""(?iu)^(?:nolu|no'?lu)\s+"""),
        Regex("""(?iu)^(?:kredi|banka|world|bonus|maximum|axess|paraf|advantage|troy|ticari|sanal)\s+"""),
        Regex("""(?iu)^(?:kartınız(?:la|dan|ın)?|kartiniz(?:la|dan)?|kartınıza)\s+"""),
        // "13:51:17'de iyzico/..." -> saatin son parcasi isyerine yapisir
        Regex("""(?iu)^\d{1,2}['’]?\s*(?:de|da|te|ta)\s+"""),
        // Odeme araci isyeri degildir: "iyzico/Zara" -> "Zara"
        Regex("""(?iu)^(?:iyzico|moka\s+u(?:nited)?|paytr|sipay|paycell|craftgate)\s*[/*\-]\s*(?=\p{L})"""),
        Regex("""(?iu)^(?:ile|üzerinden|tarihinde|adlı|olan|nolu)\s+""")
    )

    /** Fiil / dolgu kelimeleri: bunlar magaza adi degil, regex kaymasidir. */
    private val STOPWORDS = setOf(
        "yapilmistir", "yapılmıştır", "yapildi", "yapıldı", "gerceklesti", "gerçekleşti",
        "gerceklestirilmistir", "gerçekleştirilmiştir", "olusmustur", "oluşmuştur",
        "tutarinda", "tutarında", "harcama", "islem", "işlem", "odeme", "ödeme",
        "kartiniz", "kartınız", "hesabiniz", "hesabınız", "bilgilerinize", "musterimiz", "müşterimiz", "tarafindan", "tarafından"
    )

    fun clean(raw: String?, brandTokens: Set<String> = emptySet()): String? {
        if (raw == null) return null
        var s = raw.trim()

        // Sabit noktaya kadar: on ekler zincirlenebilir.
        // (repeat + return@repeat yalnizca iterasyonu atlar, donguyu kirmaz.)
        for (i in 0 until MAX_PREFIX_PASSES) {
            val before = s
            for (p in PREFIXES) s = p.replace(s, "")
            s = s.trim()
            if (s == before) break
        }

        s = s.replace(Regex("""\b\d{2}[./]\d{2}[./]\d{4}\b"""), "")
        s = s.replace(Regex("""(?iu)\s*(?:tarihinde|saat \d{2}[:.]\d{2})\s*"""), " ")
        s = s.replace(Regex("""[*]+"""), " ")
        s = s.replace(Regex("""\s{2,}"""), " ").trim()
        s = s.replace(Regex("""(?iu)[\s,.;:'’\-]+$"""), "")

        if (s.isBlank() || s.length < 2) return null
        if (s.lowercase(TR) in STOPWORDS) return null
        // En az iki harf, YA DA bir harf + en az bir rakam.
        //
        // Onceki kural "en az iki HARF" idi ve "A101"i eliyordu: tek harf +
        // uc rakam, harf sayisi 1. A101 gercek bir zincir, bildirimde en sik
        // gecen isyerlerinden biri - kayitlari isyeri adi olmadan dusuyordu.
        // Yalnizca alfanumerik saymak da olmaz: on ek suzgecinden kacan bir
        // kart numarasi artigi ("1234") magaza adina donusurdu. Rakamin
        // sayilabilmesi icin yaninda en az bir harf sart.
        val letterCount = s.count { it.isLetter() }
        val digitCount = s.count { it.isDigit() }
        if (letterCount == 0 || (letterCount == 1 && digitCount == 0)) return null

        return titleCase(s, brandTokens)
    }

    /**
     * "MIGROS TICARET" -> "Migros Ticaret", "A101"/"BIM" bozulmadan kalir.
     *
     * DIKKAT - Turkce locale tuzagi: "MIGROS".lowercase(tr) = "mıgros" (noktasiz i).
     * Bankalar marka adlarini ASCII buyuk harfle yazar, dolayisiyla GORUNTULEME icin
     * ROOT locale dogrudur. Stopword karsilastirmasinda ise TR locale kullaniyoruz,
     * cunku orada gercek Turkce kelimeler ("YAPILMISTIR") esleştirilir.
     */
    /**
     * Bir kelime oldugu gibi mi kalmali?
     *
     * Onceki kural "4 harften kisa ve tamami buyuk harf" idi; bu cok genisti:
     * "SOK MARKETLER" -> "SOK Marketler", "BURGER KING" -> "Burger KING".
     * Artik yalnizca rakam iceren (A101, N11) veya patterns.json'daki
     * brandTokens listesinde bulunan (BIM, IKEA, LC, A.S) kelimeler korunur.
     * Liste desen dosyasindan guncellenebilir.
     */
    private fun isBrandToken(word: String, brandTokens: Set<String>): Boolean {
        if (word.any { it.isDigit() }) return true
        return word.uppercase(Locale.ROOT) in brandTokens
    }

    private fun titleCase(s: String, brandTokens: Set<String>): String = s.split(" ")
        .filter { it.isNotEmpty() }
        .joinToString(" ") { word ->
            if (isBrandToken(word, brandTokens)) {
                word
            } else {
                val head = word.first().uppercaseChar()
                val tail = word.drop(1)
                    .lowercase(Locale.ROOT)
                    .replace("i\u0307", "i") // ROOT locale 'İ' -> "i" + birlesik nokta
                head + tail
            }
        }
}
