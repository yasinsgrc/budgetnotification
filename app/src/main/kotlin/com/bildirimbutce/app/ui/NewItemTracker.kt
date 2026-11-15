package com.bildirimbutce.app.ui

/**
 * Listeye sonradan eklenen kayitlari ayirir.
 *
 * Acilistaki ilk yukleme de "bos listeden dolu listeye" gecistir; onu yeni
 * harcama sanmamak icin [settleMillis] icindeki degisiklikler sayilmaz.
 */
internal class NewItemTracker(
    private val settleMillis: Long = 700,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val createdAt = clock()
    private var known: Set<Long> = emptySet()

    var fresh: Set<Long> = emptySet()
        private set

    /** Her yeni yakalamada bir artar; onay rozetini tetikler. */
    var generation: Int = 0
        private set

    fun update(ids: List<Long>): Set<Long> {
        val current = ids.toSet()
        if (current == known) return fresh
        val settling = clock() - createdAt < settleMillis
        fresh = if (settling) emptySet() else current - known
        if (fresh.isNotEmpty()) generation++
        known = current
        return fresh
    }
}
