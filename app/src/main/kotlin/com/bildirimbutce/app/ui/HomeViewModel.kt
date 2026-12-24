package com.bildirimbutce.app.ui

import android.app.Application
import com.bildirimbutce.app.widget.BudgetWidgets
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bildirimbutce.app.data.ExpenseRepository
import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.app.ui.budget.BudgetLimits
import com.bildirimbutce.app.util.Prefs
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.Ledger
import com.bildirimbutce.parser.TxKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Ana ekranin cektigi pencere: acik ay + karsilastirilacak onceki ay.
 *
 * Iki ay tek sorguyla okunuyor. Ay basina ayri sorgu acilsaydi aylar
 * birbirinden farkli anlik goruntulere dusebilir, rozet ekrandaki toplamla
 * tutmayan bir yuzde gosterebilirdi.
 */
const val HOME_MONTH_COUNT = 2

/**
 * Aylik degisim rozeti: "↓ %12 TEMMUZ".
 *
 * [percent] her zaman pozitif; yonu [increased] tasiyor. Ikisi tek bir isaretli
 * sayida birlesseydi ekran her yerde `abs()` cagirmak zorunda kalirdi.
 */
data class MonthChange(
    val percent: Int,
    val increased: Boolean,
    /** Karsilastirilan ayin adi: "TEMMUZ". */
    val previousLabel: String,
    /**
     * Karsilastirma onceki ayin ilk kac gunuyle sinirli; ay kapandiysa null.
     *
     * Icinde bulunulan ayin dokuzuncu gununde, kapanmis bir ayin tamamiyla
     * karsilastirma yapmak "↓ %70" gibi bir sayi uretirdi: kullanici ayin
     * ucte birinde durup "harcamalarim ucte bire dustu" derdi.
     */
    val comparedDays: Int?
)

data class HomeUiState(
    /**
     * Bu durumun ait oldugu ay. Ekran, ay degisince icerigi kaydirirken bunu
     * anahtar aliyor: imlec degil veri degistiginde kayar, boylece yeni ayin
     * basligi altinda bir an eski ayin rakamlari gorunmez.
     */
    val month: MonthCursor = MonthCursor(1970, 0),
    val expenses: List<ExpenseEntity> = emptyList(),
    val totalMinor: Long = 0,
    val byCategory: List<Pair<Category, Long>> = emptyList(),
    /** Yalnizca elle girilenler: izin kapaliyken (B3) gosterilen liste. */
    val manualExpenses: List<ExpenseEntity> = emptyList(),
    val manualTotalMinor: Long = 0,
    /**
     * Onceki ayin karsilastirilabilir toplami - rozetin boleni.
     *
     * [change] null oldugunda da dolu olabilir (yuzde sifira yuvarlandiysa ya
     * da bu ay iadeyle negatif kapandiysa rozet cizilmiyor); rozetin ciziliyor
     * olmasi ile karsilastirmanin yapilabilmis olmasi ayri seyler.
     */
    val previousTotalMinor: Long = 0,
    val change: MonthChange? = null,
    /** TL disi net harcamalar, birim basina. [totalMinor] ve kategorilere dahil degil. */
    val foreignTotals: List<Pair<String, Long>> = emptyList()
)

/**
 * Iki aylik pencereyi ekran durumuna cevirir.
 *
 * Liste [cursor] ayini ve ondan onceki ayi tasiyor (bkz. [HOME_MONTH_COUNT]);
 * ekranda gosterilen her sey yalnizca [cursor] ayindan, degisim rozetinin
 * boleni onceki aydan hesaplaniyor.
 *
 * Iade (REFUND) toplamdan dusulur; bu kural bozulursa kullanici ayin toplamina
 * guvenemez.
 *
 * [now] disaridan geliyor cunku acik olan ay henuz bitmemisse karsilastirma
 * onceki ayin ayni gunune kadar kisiliyor - sabit bir saate baglamadan bu
 * ayrimi test etmenin yolu yok.
 *
 * ViewModel'in disinda duruyor ki Android baglami olmadan test edilebilsin.
 */
internal fun List<ExpenseEntity>.toUiState(cursor: MonthCursor, now: Long): HomeUiState {
    val rows = filter { MonthCursor.of(it.occurredAt) == cursor }
    val (lira, foreign) = rows.partition { it.isHomeCurrency }
    val grouped = lira.groupBy { Category.from(it.category) }
        .map { (category, items) -> category to items.sumOf { it.signedMinor() } }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
    val manual = rows.filter { it.sourceApp == Ledger.MANUAL_SOURCE }

    val totalMinor = lira.sumOf { it.signedMinor() }
    val previous = cursor.previous()
    // Acik ay bitmediyse onceki aydan da yalnizca ayni gune kadari sayiliyor.
    val comparedDays = if (MonthCursor.of(now) == cursor) MonthCursor.dayOf(now) else null
    val previousTotalMinor = filter { row ->
        row.isHomeCurrency && MonthCursor.of(row.occurredAt) == previous &&
            (comparedDays == null || MonthCursor.dayOf(row.occurredAt) <= comparedDays)
    }.sumOf { it.signedMinor() }

    return HomeUiState(
        month = cursor,
        expenses = rows,
        totalMinor = totalMinor,
        byCategory = grouped,
        manualExpenses = manual,
        manualTotalMinor = manual.filter { it.isHomeCurrency }.sumOf { it.signedMinor() },
        previousTotalMinor = previousTotalMinor,
        change = monthChange(totalMinor, previousTotalMinor, previous, comparedDays),
        foreignTotals = foreign.groupBy { it.currency }
            .map { (currency, items) -> currency to items.sumOf { it.signedMinor() } }
            .filter { it.second != 0L }
            .sortedBy { it.first }
    )
}

/**
 * Rozetin kendisi. Susmasi gereken uc durum var; ucu de sayinin anlamsiz
 * oldugu yerler:
 *
 *  - onceki ay net sifir ya da negatifse bolen yok ("%sonsuz artti" denemez),
 *  - acik ay iadeyle negatife dustuyse yuzde artik harcamayi anlatmiyor,
 *  - fark yuzde yarimin altindaysa rozet "↓ %0" yazardi.
 */
private fun monthChange(
    totalMinor: Long,
    previousTotalMinor: Long,
    previous: MonthCursor,
    comparedDays: Int?
): MonthChange? {
    if (previousTotalMinor <= 0 || totalMinor < 0) return null
    val percent = ((totalMinor - previousTotalMinor) * 100.0 / previousTotalMinor).roundToInt()
    if (percent == 0) return null
    return MonthChange(
        percent = abs(percent),
        increased = percent > 0,
        previousLabel = previous.upperLabel,
        comparedDays = comparedDays
    )
}

/**
 * Iade negatif sayilir. `internal`: rapor ekrani da ayni kurali kullaniyor ve
 * kuralin iki kopyasi olsaydi biri degisip digeri kalabilirdi.
 */
internal fun ExpenseEntity.signedMinor(): Long =
    if (kind == TxKind.REFUND.name) -amountMinor else amountMinor

/** Farkli para birimleri toplanamaz: 9,99 USD, 9,99 TL degildir. Her toplam once buna bakar. */
internal val ExpenseEntity.isHomeCurrency: Boolean get() = currency == Ledger.HOME_CURRENCY

/**
 * Ozet, Butce ve Hareketler ekranlarinin ortak ViewModel'i.
 *
 * Activity'ye bagli tek ornek: uc ekran ayni ayi ve ayni limitleri gosteriyor.
 * Ekran basina ayri ornek olsaydi Butce'de degisen limit Ozet'e donuldugunde
 * eski haliyle gorunurdu.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = ExpenseRepository(app)
    private val prefs = Prefs(app)

    private val _limits = MutableStateFlow(readLimits())

    /** Aylik butce ve kategori limitleri. */
    val limits: StateFlow<BudgetLimits> = _limits.asStateFlow()

    /** Butce ve Hareketler ekranlarinda acik olan ay. */
    private val _cursor = MutableStateFlow(MonthCursor.now())
    val cursor: StateFlow<MonthCursor> = _cursor.asStateFlow()

    /**
     * Icinde bulunulan ay. Ozet her zaman buna bakar; ekran one geldiginde
     * [refresh] ile yeniden okunur, boylece uygulama ay doneminde acik kalirsa
     * Ozet eski ayda takilmaz.
     */
    private val _thisMonth = MutableStateFlow(MonthCursor.now())
    val thisMonth: StateFlow<MonthCursor> = _thisMonth.asStateFlow()

    val state: StateFlow<HomeUiState> = _cursor.monthState()

    /** Icinde bulunulan ayin durumu (Ozet). */
    val current: StateFlow<HomeUiState> = _thisMonth.monthState()

    private fun StateFlow<MonthCursor>.monthState(): StateFlow<HomeUiState> =
        flatMapLatest { cursor ->
            repository.observeMonths(cursor.year, cursor.month, HOME_MONTH_COUNT)
                .map { rows -> rows.toUiState(cursor, System.currentTimeMillis()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun previousMonth() { _cursor.value = _cursor.value.previous() }

    /** Gelecek aylara gecilmez: orada gosterilecek bir harcama olamaz. */
    fun nextMonth() {
        if (_cursor.value.ordinal < MonthCursor.now().ordinal) _cursor.value = _cursor.value.next()
    }

    /** Ekran her one ciktiginda: ay ve limitler kaynagindan yeniden okunur. */
    fun refresh() {
        _thisMonth.value = MonthCursor.now()
        _limits.value = readLimits()
        BudgetWidgets.refreshAll(getApplication())
    }

    fun setMonthlyLimit(minor: Long) {
        prefs.monthlyLimitMinor = minor
        refresh()
    }

    fun setCategoryLimit(category: Category, minor: Long) {
        prefs.setCategoryLimitMinor(category.name, minor)
        refresh()
    }

    private fun readLimits() = BudgetLimits(
        monthlyMinor = prefs.monthlyLimitMinor,
        byCategory = Category.entries
            .associateWith { prefs.categoryLimitMinor(it.name) }
            .filterValues { it > 0 }
    )

    fun setCategory(expense: ExpenseEntity, category: Category) = viewModelScope.launch {
        repository.correctCategory(expense, category)
        BudgetWidgets.refreshAll(getApplication())
    }

    fun setMerchant(expense: ExpenseEntity, merchant: String) = viewModelScope.launch {
        repository.update(expense.copy(merchant = merchant.trim().ifBlank { null }, userEdited = true))
        BudgetWidgets.refreshAll(getApplication())
    }

    fun delete(expense: ExpenseEntity) = viewModelScope.launch {
        repository.delete(expense)
        BudgetWidgets.refreshAll(getApplication())
    }
}
