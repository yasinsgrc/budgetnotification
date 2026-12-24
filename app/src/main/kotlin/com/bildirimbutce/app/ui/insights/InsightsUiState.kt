package com.bildirimbutce.app.ui.insights

import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.app.ui.MonthChange
import com.bildirimbutce.app.ui.MonthCursor
import com.bildirimbutce.app.ui.budget.percentOf
import com.bildirimbutce.app.ui.report.MerchantRow
import com.bildirimbutce.app.ui.report.WeekdayPeak
import com.bildirimbutce.app.ui.report.toReportState
import com.bildirimbutce.app.ui.isHomeCurrency
import com.bildirimbutce.app.ui.signedMinor
import com.bildirimbutce.app.ui.toUiState
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.TrTime
import java.util.Calendar

/**
 * Icgoruler ekraninin durumu.
 *
 * Yeni bir hesap kurali getirmiyor: ayin toplami ve degisim rozeti ana ekranla
 * ayni fonksiyondan ([toUiState]), gun ortalamasi ve "en cok giden yerler"
 * rapor hesabindan ([toReportState]) geliyor. Burada eklenen yalnizca grafik
 * serileri. Iki ekran ayni sayiyi iki ayri kuralla hesaplasaydi bir gun
 * birbirini tutmazdi.
 */

/** Cekilen pencere: icinde bulunulan ay dahil geriye 12 ay ("Yil" grafigi). */
const val INSIGHTS_MONTH_COUNT = 12

enum class InsightRange(val tab: String, val title: String) {
    WEEK("Hafta", "Bu hafta"),
    MONTH("Ay", "Bu ay"),
    YEAR("Yıl", "Son 12 ay")
}

/** Grafikteki tek cubuk. [isPeak] dizinin en yuksegi (vurgu renginde). */
data class ChartBar(val label: String, val totalMinor: Long, val isPeak: Boolean)

data class InsightsUiState(
    val cursor: MonthCursor = MonthCursor(1970, 0),
    val totalMinor: Long = 0,
    val change: MonthChange? = null,
    /**
     * Gecen aya gore fark: pozitifse o kadar AZ harcandi. Karsilastirilacak
     * bir onceki ay yoksa null.
     */
    val savedMinor: Long? = null,
    /** Ayin ilk gununden bugune, gun gun biriken harcama (cizgi grafik). */
    val sparkline: List<Long> = emptyList(),
    val bars: Map<InsightRange, List<ChartBar>> = emptyMap(),
    val topCategory: Category? = null,
    val topCategoryMinor: Long = 0,
    val topCategoryPercent: Int = 0,
    val dailyAverageMinor: Long = 0,
    val daysCounted: Int = 0,
    val topMerchants: List<MerchantRow> = emptyList(),
    val weekdayPeak: WeekdayPeak? = null,
    /** Pencerenin tamaminda hic kayit yok. */
    val isEmpty: Boolean = true
)

private val WEEKDAYS = listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")

/**
 * [INSIGHTS_MONTH_COUNT] aylik pencereyi ekran durumuna cevirir. "Bu ay",
 * "bu hafta" [now]'a gore ve Turkiye saatiyle belirlenir.
 */
internal fun List<ExpenseEntity>.toInsightsState(now: Long): InsightsUiState {
    val cursor = MonthCursor.of(now)
    val home = toUiState(cursor, now)
    val report = toReportState(cursor, now)
    // Grafikler TL ekseninde; doviz satirlari toplamlarda oldugu gibi burada da yok.
    val lira = filter { it.isHomeCurrency }
    val monthRows = home.expenses.filter { it.isHomeCurrency }
    val top = home.byCategory.firstOrNull()
    val gross = home.byCategory.sumOf { it.second }

    return InsightsUiState(
        cursor = cursor,
        totalMinor = home.totalMinor,
        change = home.change,
        savedMinor = if (home.previousTotalMinor > 0) home.previousTotalMinor - home.totalMinor else null,
        sparkline = monthRows.cumulativeByDay(MonthCursor.dayOf(now)),
        bars = mapOf(
            InsightRange.WEEK to lira.weekBars(now),
            InsightRange.MONTH to monthRows.monthBars(cursor),
            InsightRange.YEAR to lira.yearBars(cursor)
        ),
        topCategory = top?.first,
        topCategoryMinor = top?.second ?: 0,
        topCategoryPercent = top?.let { percentOf(it.second, gross) } ?: 0,
        dailyAverageMinor = report.dailyAverageMinor,
        daysCounted = report.daysCounted,
        topMerchants = report.topMerchants,
        weekdayPeak = report.weekdayPeak,
        isEmpty = isEmpty()
    )
}

/** Ayin 1'inden [today]'e kadar her gunun sonunda biriken net harcama. */
private fun List<ExpenseEntity>.cumulativeByDay(today: Int): List<Long> {
    val perDay = LongArray(today + 1)
    forEach { row ->
        val day = MonthCursor.dayOf(row.occurredAt)
        if (day in 1..today) perDay[day] += row.signedMinor()
    }
    var running = 0L
    return (1..today).map { day -> running += perDay[day]; running }
}

/** Pazartesiden pazara icinde bulunulan hafta, gun gun. */
private fun List<ExpenseEntity>.weekBars(now: Long): List<ChartBar> {
    val monday = TrTime.calendar().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, -((get(Calendar.DAY_OF_WEEK) + 5) % 7))
    }
    val byDay = groupBy { TrTime.calendar().apply { timeInMillis = it.occurredAt }.dayKey() }
    val sums = WEEKDAYS.indices.map { offset ->
        val day = (monday.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
        byDay[day.dayKey()].orEmpty().sumOf { it.signedMinor() }
    }
    return bars(WEEKDAYS, sums)
}

/** Ayin haftalari: 1-7, 8-14, 15-21, 22-28 ve varsa kalan gunler. */
private fun List<ExpenseEntity>.monthBars(cursor: MonthCursor): List<ChartBar> {
    val daysInMonth = TrTime.calendar()
        .apply { clear(); set(cursor.year, cursor.month, 1) }
        .getActualMaximum(Calendar.DAY_OF_MONTH)
    val bucketCount = (daysInMonth + 6) / 7
    val sums = LongArray(bucketCount)
    forEach { sums[(MonthCursor.dayOf(it.occurredAt) - 1) / 7] += it.signedMinor() }
    val labels = (0 until bucketCount).map { index ->
        val first = index * 7 + 1
        val last = minOf(first + 6, daysInMonth)
        if (first == last) "$first" else "$first–$last"
    }
    return bars(labels, sums.toList())
}

/** [cursor]'da biten son 12 ay. */
private fun List<ExpenseEntity>.yearBars(cursor: MonthCursor): List<ChartBar> {
    val byMonth = groupBy { MonthCursor.of(it.occurredAt) }
    val months = (INSIGHTS_MONTH_COUNT - 1 downTo 0).map { cursor.minus(it) }
    return bars(
        months.map { it.shortLabel },
        months.map { month -> byMonth[month].orEmpty().sumOf { it.signedMinor() } }
    )
}

/** En yuksek pozitif deger tepe sayilir; hepsi sifir/negatifse tepe yok. */
private fun bars(labels: List<String>, sums: List<Long>): List<ChartBar> {
    val peak = sums.indices.maxByOrNull { sums[it] }?.takeIf { sums[it] > 0 }
    return labels.mapIndexed { index, label -> ChartBar(label, sums[index], index == peak) }
}

private fun Calendar.dayKey(): Int = get(Calendar.YEAR) * 1000 + get(Calendar.DAY_OF_YEAR)
