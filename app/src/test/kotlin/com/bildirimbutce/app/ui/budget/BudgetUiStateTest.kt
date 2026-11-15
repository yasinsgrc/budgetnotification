package com.bildirimbutce.app.ui.budget

import com.bildirimbutce.app.ui.components.BudgetLevel
import com.bildirimbutce.parser.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Butce ekraninin aritmetigi.
 *
 * "Harcanabilir tutar" ve "limitin %69'u" kullanicinin karar verdigi sayilar;
 * yanlis yuvarlanan bir yuzde ya da kaybolan bir limit satiri dogrudan yanlis
 * karar demek. Android baglami gerekmiyor: [budgetOverview] saf bir donusum.
 */
class BudgetUiStateTest {

    // --- percentOf ---

    @Test
    fun `yuzde yarimda yukari yuvarlaniyor`() {
        assertEquals(32, percentOf(315, 1000))
        assertEquals(31, percentOf(314, 1000))
        assertEquals(100, percentOf(380, 380))
    }

    @Test
    fun `sifir ya da negatif girdide yuzde sifir`() {
        assertEquals(0, percentOf(0, 1000))
        assertEquals(0, percentOf(500, 0))
        assertEquals(0, percentOf(-500, 1000))
    }

    @Test
    fun `limit asildiginda yuzde yuzu geciyor`() {
        assertEquals(150, percentOf(1500, 1000))
    }

    // --- Satirlar ---

    @Test
    fun `paylar pozitif toplam uzerinden hesaplaniyor`() {
        val overview = budgetOverview(
            byCategory = listOf(Category.FATURA to 6_000L, Category.MARKET to 3_000L, Category.ULASIM to 1_000L),
            totalMinor = 10_000,
            limits = BudgetLimits()
        )

        assertEquals(listOf(60, 30, 10), overview.rows.map { it.sharePercent })
        assertTrue(overview.rows.all { it.limitPercent == null && it.limitMinor == 0L })
    }

    @Test
    fun `kategori limiti doluluk yuzdesini veriyor`() {
        val overview = budgetOverview(
            byCategory = listOf(Category.YEME_ICME to 31_200L),
            totalMinor = 31_200,
            limits = BudgetLimits(byCategory = mapOf(Category.YEME_ICME to 45_000L))
        )
        val row = overview.rows.single()

        assertEquals(69, row.limitPercent)
        assertEquals(45_000L, row.limitMinor)
        assertFalse(row.maxed)
    }

    @Test
    fun `limit tam dolunca maxed, asilinca OVER`() {
        val limits = BudgetLimits(byCategory = mapOf(Category.FATURA to 38_000L))

        val full = budgetOverview(listOf(Category.FATURA to 38_000L), 38_000, limits).rows.single()
        assertTrue(full.maxed)
        assertEquals(100, full.limitPercent)

        val over = budgetOverview(listOf(Category.FATURA to 40_000L), 40_000, limits).rows.single()
        assertTrue(over.maxed)
        assertEquals(BudgetLevel.OVER, over.level)
    }

    @Test
    fun `limiti olup harcamasi olmayan kategori de listeleniyor`() {
        val overview = budgetOverview(
            byCategory = listOf(Category.MARKET to 5_000L),
            totalMinor = 5_000,
            limits = BudgetLimits(byCategory = mapOf(Category.EGLENCE to 20_000L))
        )

        assertEquals(listOf(Category.MARKET, Category.EGLENCE), overview.rows.map { it.category })
        val idle = overview.rows.last()
        assertEquals(0L, idle.spentMinor)
        assertEquals(0, idle.limitPercent)
        assertEquals(20_000L, idle.limitMinor)
    }

    @Test
    fun `net negatif kategori satir ve dilim olmuyor`() {
        val overview = budgetOverview(
            byCategory = listOf(Category.MARKET to 5_000L, Category.ALISVERIS to -2_000L),
            totalMinor = 3_000,
            limits = BudgetLimits()
        )

        assertEquals(listOf(Category.MARKET), overview.rows.map { it.category })
        assertEquals(100, overview.rows.single().sharePercent)
        assertEquals(1, overview.segments.size)
    }

    // --- Ozet ve bolmeli cubuk ---

    @Test
    fun `kalan tutar net toplamdan hesaplaniyor`() {
        val overview = budgetOverview(
            byCategory = listOf(Category.MARKET to 124_000L),
            totalMinor = 124_000,
            limits = BudgetLimits(monthlyMinor = 200_000)
        )

        assertTrue(overview.hasLimit)
        assertEquals(76_000L, overview.leftMinor)
        assertEquals(BudgetLevel.OK, overview.level)
    }

    @Test
    fun `limit asilinca kalan negatif`() {
        val overview = budgetOverview(
            byCategory = listOf(Category.MARKET to 250_000L),
            totalMinor = 250_000,
            limits = BudgetLimits(monthlyMinor = 200_000)
        )

        assertEquals(-50_000L, overview.leftMinor)
        assertEquals(BudgetLevel.OVER, overview.level)
    }

    @Test
    fun `limit yokken ozet limitsiz`() {
        val overview = budgetOverview(listOf(Category.MARKET to 1_000L), 1_000, BudgetLimits())

        assertFalse(overview.hasLimit)
        assertEquals(BudgetLevel.OK, overview.level)
    }

    @Test
    fun `cubuk limit varken limite, asilinca harcamaya oranlaniyor`() {
        val spent = listOf(Category.MARKET to 50_000L, Category.FATURA to 50_000L)

        val within = budgetOverview(spent, 100_000, BudgetLimits(monthlyMinor = 200_000))
        assertEquals(listOf(0.25f, 0.25f), within.segments.map { it.second })

        val over = budgetOverview(spent, 100_000, BudgetLimits(monthlyMinor = 80_000))
        assertEquals(listOf(0.5f, 0.5f), over.segments.map { it.second })
    }

    @Test
    fun `harcama da limit de yokken dilim ve satir yok`() {
        val overview = budgetOverview(emptyList(), 0, BudgetLimits())

        assertTrue(overview.segments.isEmpty())
        assertTrue(overview.rows.isEmpty())
    }
}
