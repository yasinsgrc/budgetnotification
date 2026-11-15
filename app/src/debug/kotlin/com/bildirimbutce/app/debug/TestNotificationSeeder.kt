package com.bildirimbutce.app.debug

import android.content.Context
import com.bildirimbutce.app.data.ExpenseRepository
import com.bildirimbutce.app.data.PatternProvider
import com.bildirimbutce.app.widget.BudgetWidgets
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.ParseResult
import com.bildirimbutce.parser.TrTime
import java.util.Calendar

/**
 * Sadece debug derlemesinde derlenir (app/src/debug). Gercek bir banka
 * bildirimi beklemeden NotificationService'in izledigi ayni yolu
 * (parse -> ExpenseRepository.record -> widget refresh) tetikler.
 */
object TestNotificationSeeder {

    private const val SOURCE_APP = "debug.test.seed"

    val SAMPLE_TEXTS = listOf(
        "Garanti BBVA: 1234 kartiniz ile MIGROS isyerinde 245,90 TL tutarinda harcama yapilmistir.",
        "Garanti BBVA: 1234 kartiniz ile SHELL PETROL isyerinde 1.200,00 TL tutarinda harcama yapilmistir.",
        "MIGROS isyerinden 45,00 TL iade yapılmıştır."
    )

    suspend fun seed(context: Context): Int {
        val parser = PatternProvider.parser(context)
        val repository = ExpenseRepository(context)
        var added = 0
        SAMPLE_TEXTS.forEach { text ->
            val postedAt = System.currentTimeMillis()
            when (val result = parser.parse(text)) {
                is ParseResult.Match -> {
                    if (repository.record(result.transaction, SOURCE_APP, postedAt)) {
                        added++
                        BudgetWidgets.refreshAll(context)
                    }
                }
                is ParseResult.Ignored, ParseResult.NoMatch -> Unit
            }
        }
        return added
    }

    /** Ornek veri satiri: kac gun once, saat, tutar (kurus), isyeri, kategori. */
    private data class Demo(val daysAgo: Int, val hour: Int, val minor: Long, val merchant: String, val category: Category)

    /**
     * Ekranlarin dolu halini gormek icin sentetik harcamalar: son uc aya
     * yayilmis, her kategoriden. Elle giris yoluyla yazilir (gercek kayit
     * yolu), bu yuzden her cagrida yeniden eklenir.
     */
    private val DEMO = listOf(
        Demo(0, 9, 8_400, "Kahve Dünyası", Category.YEME_ICME),
        Demo(0, 13, 31_250, "Migros", Category.MARKET),
        Demo(1, 19, 42_000, "Burger House", Category.YEME_ICME),
        Demo(1, 8, 6_000, "İstanbulkart", Category.ULASIM),
        Demo(2, 20, 129_990, "Trendyol", Category.ALISVERIS),
        Demo(3, 11, 185_000, "Enerjisa", Category.FATURA),
        Demo(3, 17, 22_475, "Şok Market", Category.MARKET),
        Demo(4, 21, 36_000, "Cinemaximum", Category.EGLENCE),
        Demo(5, 10, 54_000, "Eczane Şifa", Category.SAGLIK),
        Demo(6, 18, 95_000, "Opet", Category.ULASIM),
        Demo(7, 12, 27_800, "Simit Sarayı", Category.YEME_ICME),
        Demo(8, 16, 64_900, "A101", Category.MARKET),
        Demo(9, 9, 45_000, "Turkcell", Category.FATURA),
        Demo(10, 20, 74_950, "LC Waikiki", Category.ALISVERIS),
        Demo(11, 14, 18_500, "Starbucks", Category.YEME_ICME),
        Demo(12, 19, 22_900, "Spotify", Category.EGLENCE),
        // Onceki aylar: karsilastirma rozeti ve "Yil" grafigi icin.
        Demo(32, 12, 210_000, "Migros", Category.MARKET),
        Demo(35, 18, 160_000, "Shell", Category.ULASIM),
        Demo(38, 20, 99_000, "Pizza Locale", Category.YEME_ICME),
        Demo(41, 11, 240_000, "Enerjisa", Category.FATURA),
        Demo(44, 15, 189_900, "Hepsiburada", Category.ALISVERIS),
        Demo(47, 21, 48_000, "Biletix", Category.EGLENCE),
        Demo(64, 10, 320_000, "Carrefour", Category.MARKET),
        Demo(70, 19, 145_000, "Opet", Category.ULASIM),
        Demo(75, 13, 210_000, "Zara", Category.ALISVERIS),
        Demo(98, 12, 280_000, "Migros", Category.MARKET),
        Demo(130, 12, 190_000, "Migros", Category.MARKET),
        Demo(165, 12, 410_000, "Teknosa", Category.ALISVERIS)
    )

    suspend fun seedDemo(context: Context): Int {
        val repository = ExpenseRepository(context)
        val now = System.currentTimeMillis()
        DEMO.forEach { row ->
            val at = TrTime.calendar().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, -row.daysAgo)
                set(Calendar.HOUR_OF_DAY, row.hour)
                set(Calendar.MINUTE, (row.minor % 60).toInt())
            }.timeInMillis.coerceAtMost(now)
            repository.addManual(row.minor, row.merchant, row.category, at)
        }
        BudgetWidgets.refreshAll(context)
        return DEMO.size
    }
}
