package com.bildirimbutce.app.widget

import com.bildirimbutce.app.ui.HomeUiState
import com.bildirimbutce.app.ui.MonthCursor
import com.bildirimbutce.app.ui.components.BudgetLevel
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.TrTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.Calendar

class BudgetWidgetSnapshotTest {

    private val november = MonthCursor(2026, 10)

    @Test
    fun `limit icindeyken kalan tutar ve limit yazar`() {
        val snapshot = HomeUiState(totalMinor = 140_090).budgetSnapshot(november, limitMinor = 1_000_000)
        assertEquals("KASIM BÜTÇESİ", snapshot.kicker)
        assertEquals("1.400,90 ₺", snapshot.amount)
        assertEquals("8.599,10 ₺ kaldı · limit 10.000,00 ₺", snapshot.status)
        assertEquals(BudgetLevel.OK, snapshot.level)
    }

    @Test
    fun `asimda asilan tutar yazar ve cubuk tam dolar`() {
        val snapshot = HomeUiState(totalMinor = 150_001).budgetSnapshot(november, limitMinor = 150_000)
        assertEquals("0,01 ₺ aşıldı", snapshot.status)
        assertEquals(BudgetLevel.OVER, snapshot.level)
        assertEquals(1f, snapshot.fill, 0f)
    }

    @Test
    fun `limit yokken cubuk bos ve yonlendirme metni var`() {
        val snapshot = HomeUiState(totalMinor = 140_090).budgetSnapshot(november, limitMinor = 0)
        assertEquals(0f, snapshot.fill, 0f)
        assertEquals("Limit yok · belirlemek için dokun", snapshot.status)
    }

    @Test
    fun `gizliyken hicbir alanda rakam kalmaz`() {
        val snapshot = HomeUiState(totalMinor = 140_090).budgetSnapshot(november, limitMinor = 150_000, hideAmounts = true)
        assertEquals("•••• ₺", snapshot.amount)
        assertEquals("limite yaklaştın", snapshot.status)
        assertFalse((snapshot.amount + snapshot.status).any { it.isDigit() })
    }

    @Test
    fun `genis widget gizliyken kategori tutarlarini da saklar`() {
        val state = HomeUiState(totalMinor = 140_090, byCategory = listOf(Category.MARKET to 20_090L))
        val snapshot = state.wideSnapshot(november, hideAmounts = true)
        assertEquals("•••• ₺", snapshot.amount)
        assertEquals("••••", snapshot.rows.single().amount)
    }

    @Test
    fun `gece yarisi alarmi Turkiye saatiyle ertesi gunun basina kurulur`() {
        // 30 Kasim 2026 23:59 (TR) -> 1 Aralik 00:00:05 (TR)
        val now = TrTime.calendar().apply { clear(); set(2026, 10, 30, 23, 59, 0) }.timeInMillis
        val next = TrTime.calendar().apply { timeInMillis = WidgetRefreshReceiver.nextMidnight(now) }
        assertEquals(11, next.get(Calendar.MONTH))
        assertEquals(1, next.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, next.get(Calendar.HOUR_OF_DAY))
        assertEquals(65_000L, next.timeInMillis - now)
    }
}
