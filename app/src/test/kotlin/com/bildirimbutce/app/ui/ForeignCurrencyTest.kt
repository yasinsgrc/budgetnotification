package com.bildirimbutce.app.ui

import com.bildirimbutce.app.expenseEntity
import com.bildirimbutce.app.millisAt
import com.bildirimbutce.app.ui.insights.InsightRange
import com.bildirimbutce.app.ui.insights.toInsightsState
import com.bildirimbutce.app.ui.report.toReportState
import com.bildirimbutce.app.ui.summary.todayTotalMinor
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.TxKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 9,99 USD, 9,99 TL degildir: doviz listede durur, hicbir TL toplamina girmez. */
class ForeignCurrencyTest {

    private val now = millisAt(2026, 11, 24)
    private val aralik = MonthCursor(2026, 11)

    private val migros = expenseEntity(merchant = "Migros", amountMinor = 24_590, occurredAt = now)
    private val netflix = expenseEntity(
        merchant = "Netflix", amountMinor = 999, category = Category.EGLENCE, occurredAt = now, currency = "USD"
    )
    private val rows = listOf(migros, netflix)

    @Test
    fun `ozet toplami ve kategoriler yalnizca TL`() {
        val state = rows.toUiState(aralik, now)

        assertEquals(24_590L, state.totalMinor)
        assertEquals(listOf(Category.MARKET to 24_590L), state.byCategory)
        assertEquals("doviz satiri listeden dusmemeli", 2, state.expenses.size)
        assertEquals(24_590L, rows.todayTotalMinor(now))
    }

    @Test
    fun `doviz birim basina ayri toplaniyor ve iade dusuluyor`() {
        val state = listOf(
            netflix,
            netflix.copy(amountMinor = 200, kind = TxKind.REFUND.name),
            netflix.copy(amountMinor = 1_250, currency = "EUR"),
            migros
        ).toUiState(aralik, now)

        assertEquals(listOf("EUR" to 1_250L, "USD" to 799L), state.foreignTotals)
    }

    @Test
    fun `gecen ayin dovizi degisim rozetini etkilemiyor`() {
        val gecenAy = netflix.copy(occurredAt = millisAt(2026, 10, 5))

        assertNull(listOf(migros, gecenAy).toUiState(aralik, now).change)
    }

    @Test
    fun `icgoruler ve rapor dovizi saymiyor`() {
        val insights = rows.toInsightsState(now)

        assertEquals(24_590L, insights.totalMinor)
        assertEquals(24_590L, insights.sparkline.last())
        InsightRange.entries.forEach { range ->
            assertEquals(range.name, 24_590L, insights.bars.getValue(range).sumOf { it.totalMinor })
        }
        assertTrue(insights.topMerchants.none { it.name == "Netflix" })
        assertEquals(24_590L, rows.toReportState(aralik, now).totalMinor)
    }
}
