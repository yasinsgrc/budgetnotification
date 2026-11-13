package com.bildirimbutce.app.ui

import com.bildirimbutce.app.ui.components.BudgetLevel
import com.bildirimbutce.app.ui.components.budgetLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class HomePolishTest {

    // ---- Butce seviyesi ----

    @Test
    fun `limit yoksa seviye her zaman normal`() {
        assertEquals(BudgetLevel.OK, budgetLevel(spentMinor = 9_999_999, limitMinor = 0))
    }

    @Test
    fun `yuzde seksenin bir kurus alti normal, tam seksen yaklasiyor`() {
        val limit = 1_000_000L // 10.000,00
        assertEquals(BudgetLevel.OK, budgetLevel(799_999, limit))
        assertEquals(BudgetLevel.NEAR, budgetLevel(800_000, limit))
    }

    @Test
    fun `limite tam esit asim degil, bir kurus fazlasi asim`() {
        val limit = 1_000_000L
        assertEquals(BudgetLevel.NEAR, budgetLevel(1_000_000, limit))
        assertEquals(BudgetLevel.OVER, budgetLevel(1_000_001, limit))
    }

    @Test
    fun `iadeler toplami eksiye cekse de seviye normal kalir`() {
        assertEquals(BudgetLevel.OK, budgetLevel(-4_500, 1_000_000))
    }

    // ---- Yeni kayit ayirici ----

    @Test
    fun `acilistaki ilk yukleme yeni sayilmaz`() {
        var now = 0L
        val tracker = NewItemTracker(settleMillis = 700, clock = { now })
        tracker.update(emptyList())
        now = 200
        assertEquals(emptySet<Long>(), tracker.update(listOf(1, 2, 3)))
        assertEquals(0, tracker.generation)
    }

    @Test
    fun `yerlesme suresinden sonra gelen kayit yenidir`() {
        var now = 0L
        val tracker = NewItemTracker(settleMillis = 700, clock = { now })
        tracker.update(listOf(1, 2))
        now = 5_000
        assertEquals(setOf(3L), tracker.update(listOf(3, 1, 2)))
        assertEquals(1, tracker.generation)
    }

    @Test
    fun `ayni liste tekrar verilince sayac artmaz`() {
        var now = 0L
        val tracker = NewItemTracker(settleMillis = 700, clock = { now })
        tracker.update(listOf(1))
        now = 5_000
        tracker.update(listOf(2, 1))
        tracker.update(listOf(2, 1))
        assertEquals(1, tracker.generation)
    }

    @Test
    fun `silme yeni kayit uretmez`() {
        var now = 0L
        val tracker = NewItemTracker(settleMillis = 700, clock = { now })
        tracker.update(listOf(1, 2))
        now = 5_000
        assertEquals(emptySet<Long>(), tracker.update(listOf(1)))
        assertEquals(0, tracker.generation)
    }
}
