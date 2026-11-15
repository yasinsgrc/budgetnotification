package com.bildirimbutce.app.ui.insights

import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.app.expenseEntity
import com.bildirimbutce.app.millisAt
import com.bildirimbutce.app.ui.MonthCursor
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.TxKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Icgoruler ekraninin grafik serileri.
 *
 * Toplam, degisim ve gun ortalamasi baska testlerde sabit (ana ekran ve rapor
 * hesabi); burada yalnizca bu dosyanin ekledigi seyler sinaniyor: hafta / ay /
 * yil cubuklari, biriken cizgi ve "gecen aya gore fark".
 *
 * Takvim sabitleri: 1 Kasim 2026 pazardir; 9 Kasim pazartesi, 12 Kasim
 * persembe. Kasim 30 gun ceker.
 */
class InsightsUiStateTest {

    /** 12 Kasim 2026 persembe, ogle. */
    private val now = millisAt(2026, 10, 12)
    private val kasim = MonthCursor(2026, 10)

    private fun harcama(
        gun: Int,
        tutar: Long,
        ay: Int = 10,
        yil: Int = 2026,
        kind: TxKind = TxKind.EXPENSE,
        category: Category = Category.MARKET
    ): ExpenseEntity = expenseEntity(
        amountMinor = tutar,
        kind = kind,
        category = category,
        occurredAt = millisAt(yil, ay, gun)
    )

    private fun List<ExpenseEntity>.bars(range: InsightRange) = toInsightsState(now).bars.getValue(range)

    // --- Bos durum ---

    @Test
    fun `kayit yokken seriler sifirla dolu ve tepe yok`() {
        val state = emptyList<ExpenseEntity>().toInsightsState(now)

        assertTrue(state.isEmpty)
        assertEquals(kasim, state.cursor)
        assertEquals(7, state.bars.getValue(InsightRange.WEEK).size)
        assertEquals(5, state.bars.getValue(InsightRange.MONTH).size)
        assertEquals(INSIGHTS_MONTH_COUNT, state.bars.getValue(InsightRange.YEAR).size)
        assertTrue(state.bars.values.flatten().none { it.isPeak || it.totalMinor != 0L })
        assertEquals(List(12) { 0L }, state.sparkline)
        assertNull(state.savedMinor)
        assertNull(state.topCategory)
    }

    // --- Hafta ---

    @Test
    fun `hafta pazartesiden pazara ve yalnizca bu haftayi sayiyor`() {
        val bars = listOf(
            harcama(gun = 8, tutar = 99_900),  // onceki haftanin pazari
            harcama(gun = 9, tutar = 10_000),  // pazartesi
            harcama(gun = 12, tutar = 30_000)  // persembe
        ).bars(InsightRange.WEEK)

        assertEquals(listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz"), bars.map { it.label })
        assertEquals(listOf(10_000L, 0L, 0L, 30_000L, 0L, 0L, 0L), bars.map { it.totalMinor })
        assertEquals(listOf("Pe"), bars.filter { it.isPeak }.map { it.label })
    }

    @Test
    fun `iade gunun cubugunu dusuruyor`() {
        val bars = listOf(
            harcama(gun = 9, tutar = 50_000),
            harcama(gun = 9, tutar = 20_000, kind = TxKind.REFUND)
        ).bars(InsightRange.WEEK)

        assertEquals(30_000L, bars.first().totalMinor)
    }

    @Test
    fun `hafta ay sinirini asabiliyor`() {
        // 1 Aralik 2026 sali; haftanin pazartesisi 30 Kasim.
        val aralikBasi = millisAt(2026, 11, 1)
        val bars = listOf(harcama(gun = 30, tutar = 7_000))
            .toInsightsState(aralikBasi).bars.getValue(InsightRange.WEEK)

        assertEquals(7_000L, bars.first().totalMinor)
    }

    // --- Ay ---

    @Test
    fun `ay yedi gunluk kovalara bolunuyor`() {
        val bars = listOf(
            harcama(gun = 7, tutar = 1_000),
            harcama(gun = 8, tutar = 2_000),
            harcama(gun = 12, tutar = 4_000)
        ).bars(InsightRange.MONTH)

        assertEquals(listOf("1–7", "8–14", "15–21", "22–28", "29–30"), bars.map { it.label })
        assertEquals(listOf(1_000L, 6_000L, 0L, 0L, 0L), bars.map { it.totalMinor })
        assertEquals(listOf("8–14"), bars.filter { it.isPeak }.map { it.label })
    }

    // --- Yil ---

    @Test
    fun `yil icinde bulunulan ayda biten on iki ay`() {
        val bars = listOf(
            harcama(gun = 5, tutar = 9_000, ay = 10, yil = 2025), // 12 ay once: pencere disi
            harcama(gun = 5, tutar = 3_000, ay = 11, yil = 2025), // pencerenin ilk ayi
            harcama(gun = 5, tutar = 8_000, ay = 9),              // Ekim
            harcama(gun = 5, tutar = 5_000)                       // Kasim
        ).bars(InsightRange.YEAR)

        assertEquals(kasim.minus(11).shortLabel, bars.first().label)
        assertEquals(kasim.shortLabel, bars.last().label)
        assertEquals(3_000L, bars.first().totalMinor)
        assertEquals(8_000L, bars[10].totalMinor)
        assertEquals(5_000L, bars.last().totalMinor)
        assertEquals(16_000L, bars.sumOf { it.totalMinor })
        assertTrue(bars[10].isPeak)
    }

    // --- Biriken cizgi ---

    @Test
    fun `cizgi ayin birinden bugune birikiyor`() {
        val line = listOf(
            harcama(gun = 2, tutar = 10_000),
            harcama(gun = 5, tutar = 5_000),
            harcama(gun = 5, tutar = 2_000, kind = TxKind.REFUND),
            harcama(gun = 20, tutar = 8_000, ay = 9) // gecen ay: cizgiye girmez
        ).toInsightsState(now).sparkline

        assertEquals(12, line.size)
        assertEquals(0L, line[0])
        assertEquals(10_000L, line[1])
        assertEquals(13_000L, line[4])
        assertEquals(13_000L, line.last())
    }

    // --- Gecen aya gore fark ---

    @Test
    fun `gecen aydan az harcaninca fark pozitif`() {
        val state = listOf(
            harcama(gun = 10, tutar = 100_000, ay = 9),
            harcama(gun = 10, tutar = 60_000)
        ).toInsightsState(now)

        assertEquals(40_000L, state.savedMinor)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `gecen aydan fazla harcaninca fark negatif`() {
        val state = listOf(
            harcama(gun = 10, tutar = 60_000, ay = 9),
            harcama(gun = 10, tutar = 100_000)
        ).toInsightsState(now)

        assertEquals(-40_000L, state.savedMinor)
    }

    @Test
    fun `gecen ay bosken fark yok`() {
        val state = listOf(harcama(gun = 10, tutar = 60_000)).toInsightsState(now)

        assertNull(state.savedMinor)
    }

    // --- En cok harcanan kategori ---

    @Test
    fun `en cok harcanan kategori ve payi`() {
        val state = listOf(
            harcama(gun = 3, tutar = 7_500, category = Category.FATURA),
            harcama(gun = 4, tutar = 2_500, category = Category.MARKET)
        ).toInsightsState(now)

        assertEquals(Category.FATURA, state.topCategory)
        assertEquals(7_500L, state.topCategoryMinor)
        assertEquals(75, state.topCategoryPercent)
    }
}
