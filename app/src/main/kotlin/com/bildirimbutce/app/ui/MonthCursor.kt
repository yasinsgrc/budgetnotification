package com.bildirimbutce.app.ui

import com.bildirimbutce.parser.TrTime
import java.util.Calendar
import java.util.Locale

/** Ay adlarinin buyuk harfe cevrildigi yerel ayar; varsayilana birakilamaz. */
private val TURKISH = Locale("tr", "TR")

data class MonthCursor(val year: Int, val month: Int) {
    fun previous(): MonthCursor =
        if (month == 0) MonthCursor(year - 1, 11) else MonthCursor(year, month - 1)

    fun next(): MonthCursor =
        if (month == 11) MonthCursor(year + 1, 0) else MonthCursor(year, month + 1)

    /**
     * Aylarin dogru dizildigi tek sayi: yil * 12 + ay.
     *
     * Iki ayi karsilastirmanin baska yolu yok - `year`/`month` ciftini elle
     * karsilastirmak yil sinirini her seferinde ayri bir durum yapardi.
     * Ucretsiz surumun ay siniri ([com.bildirimbutce.app.ui.pro.ProLimits])
     * bu sirayi kullaniyor.
     */
    val ordinal: Int
        get() = year * 12 + month

    /**
     * [months] ay geri. Rapor penceresi ("son 6 ay") bunu kullaniyor.
     *
     * `previous()`'i tekrar tekrar cagirmak yerine 12 tabaninda hesaplaniyor:
     * negatif ay indeksi `floorMod` ile duzeldigi icin yil siniri ayri bir
     * durum olmaktan cikiyor.
     */
    fun minus(months: Int): MonthCursor {
        val total = ordinal - months
        return MonthCursor(Math.floorDiv(total, 12), Math.floorMod(total, 12))
    }

    val label: String
        get() = "${MONTHS[month]} $year"

    /** Grafik ekseni icin kisa ad: "AĞU". */
    val shortLabel: String
        get() = SHORT_MONTHS[month]

    /**
     * Degisim rozetindeki ay adi: "TEMMUZ".
     *
     * Yerel ayar acikca veriliyor: Turkce buyuk harf kurali "i"yi "İ" yapar,
     * varsayilan yerel ayarda "NISAN"/"EKIM" cikardi. Ust satirdaki ay basligi
     * da (`MonthTopBar`) ayni kurali kullaniyor.
     */
    val upperLabel: String
        get() = MONTHS[month].uppercase(TURKISH)

    companion object {
        val MONTHS = listOf(
            "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
            "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
        )

        /**
         * Kisa adlar elle yazildi, `MONTHS`'tan kesilmedi: Turkce buyuk harf
         * kurali "İ" ve "I"yi ayirir, `uppercase()` yanlis yerel ayarda
         * "NIS"/"EKI" uretirdi.
         */
        val SHORT_MONTHS = listOf(
            "OCA", "ŞUB", "MAR", "NİS", "MAY", "HAZ",
            "TEM", "AĞU", "EYL", "EKİ", "KAS", "ARA"
        )

        /** Bir zaman damgasinin dustugu ay; rapor kayitlari aylara bununla boluyor. */
        fun of(millis: Long): MonthCursor {
            val c = TrTime.calendar().apply { timeInMillis = millis }
            return MonthCursor(c.get(Calendar.YEAR), c.get(Calendar.MONTH))
        }

        /**
         * Zaman damgasinin ayin kacinci gunune dustugu.
         *
         * [of] ile ayni yerde duruyor: ikisi de ayni takvim yorumundan cikiyor
         * ve iki ekran birden kullaniyor (ana ekrandaki degisim rozeti, rapor
         * ekranindaki gun ortalamasi). Iki kopya olsaydi biri degisip digeri
         * kalabilirdi.
         */
        fun dayOf(millis: Long): Int =
            TrTime.calendar().apply { timeInMillis = millis }.get(Calendar.DAY_OF_MONTH)

        fun now(): MonthCursor = of(System.currentTimeMillis())
    }
}
