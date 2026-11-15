package com.bildirimbutce.app.ui.budget

import com.bildirimbutce.app.ui.components.BudgetLevel
import com.bildirimbutce.app.ui.components.budgetLevel
import com.bildirimbutce.parser.Category

/**
 * Butce ekraninin hesaplari. Compose'un ve Android'in disinda: yuzdeler ve
 * "kalan" kullanicinin karar verdigi sayilar, test edilebilir olmalilar.
 *
 * Butun aritmetik kurus (Long) uzerinde; kayan nokta yalnizca cubugun cizim
 * oraninda var, hicbir tutar ondan turemiyor.
 */

/** Kullanicinin koydugu limitler. 0 / eksik = limit yok. */
data class BudgetLimits(
    val monthlyMinor: Long = 0,
    val byCategory: Map<Category, Long> = emptyMap()
) {
    fun of(category: Category): Long = byCategory[category] ?: 0L
}

/** "Para nereye gitti" kartinin verisi. */
data class CategoryBudgetRow(
    val category: Category,
    val spentMinor: Long,
    /** 0 = bu kategoriye limit konmamis. */
    val limitMinor: Long,
    /** Harcamanin yuzde kaci bu kategoride. */
    val sharePercent: Int,
    /** Limitin yuzde kaci doldu; limit yoksa null. */
    val limitPercent: Int?
) {
    val level: BudgetLevel get() = budgetLevel(spentMinor, limitMinor)

    /** Limit tam doldu ya da asildi: "DOLDU" rozeti. */
    val maxed: Boolean get() = limitMinor > 0 && spentMinor >= limitMinor
}

data class BudgetOverview(
    val spentMinor: Long = 0,
    val limitMinor: Long = 0,
    val rows: List<CategoryBudgetRow> = emptyList(),
    /** Bolmeli cubuk: kategori + butunun icindeki payi (0..1). */
    val segments: List<Pair<Category, Float>> = emptyList()
) {
    val hasLimit: Boolean get() = limitMinor > 0

    /** Harcanabilir tutar; limit asildiysa negatif. */
    val leftMinor: Long get() = limitMinor - spentMinor

    val level: BudgetLevel get() = budgetLevel(spentMinor, limitMinor)
}

/**
 * [part]'in [whole] icindeki yuzdesi, en yakin tam sayiya (yarim yukari).
 * Tam sayi aritmetigi: 31,5 -> 32, kayan nokta sapmasi yok.
 */
internal fun percentOf(part: Long, whole: Long): Int =
    if (part <= 0 || whole <= 0) 0 else ((part * 200 + whole) / (2 * whole)).toInt()

/**
 * Ayin kategori toplamlarini ve limitleri ekran durumuna cevirir.
 *
 * [byCategory] yalnizca net pozitif kategorileri tasir (iade agirlikli
 * kategoriler ana ekran durumunda zaten elenmis). Paylar bu pozitif toplam
 * uzerinden hesaplanir ki yuzdeler 100'e toplansin; "kalan" ise [totalMinor]
 * (iadeler dusulmus net) uzerinden - kullanicinin gercekten harcadigi o.
 *
 * Limiti olup bu ay harcamasi olmayan kategoriler de listelenir: kullanici
 * koydugu limiti gormeli.
 */
internal fun budgetOverview(
    byCategory: List<Pair<Category, Long>>,
    totalMinor: Long,
    limits: BudgetLimits
): BudgetOverview {
    val positive = byCategory.filter { it.second > 0 }
    val gross = positive.sumOf { it.second }

    val spentRows = positive.map { (category, spent) ->
        val limit = limits.of(category)
        CategoryBudgetRow(
            category = category,
            spentMinor = spent,
            limitMinor = limit,
            sharePercent = percentOf(spent, gross),
            limitPercent = if (limit > 0) percentOf(spent, limit) else null
        )
    }
    val spentCategories = positive.map { it.first }.toSet()
    val idleRows = Category.entries
        .filter { it !in spentCategories && limits.of(it) > 0 }
        .map { CategoryBudgetRow(it, 0, limits.of(it), sharePercent = 0, limitPercent = 0) }

    // Cubugun tamami: limit varsa ve asilmadiysa limit, yoksa harcamanin kendisi.
    val base = maxOf(limits.monthlyMinor, gross)
    val segments = if (base <= 0) emptyList() else positive.map { (category, spent) ->
        category to (spent.toDouble() / base).toFloat()
    }

    return BudgetOverview(
        spentMinor = totalMinor,
        limitMinor = limits.monthlyMinor,
        rows = spentRows + idleRows,
        segments = segments
    )
}
