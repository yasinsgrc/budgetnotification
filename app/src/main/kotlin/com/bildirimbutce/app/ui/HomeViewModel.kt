package com.bildirimbutce.app.ui

import android.app.Application
import com.bildirimbutce.app.widget.BudgetWidgets
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bildirimbutce.app.data.ExpenseRepository
import com.bildirimbutce.app.data.StoredProAccess
import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.app.ui.pro.ProLimits
import com.bildirimbutce.app.util.Prefs
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.Ledger
import com.bildirimbutce.parser.TxKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
    val change: MonthChange? = null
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
    val grouped = rows.groupBy { Category.from(it.category) }
        .map { (category, items) -> category to items.sumOf { it.signedMinor() } }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
    val manual = rows.filter { it.sourceApp == Ledger.MANUAL_SOURCE }

    val totalMinor = rows.sumOf { it.signedMinor() }
    val previous = cursor.previous()
    // Acik ay bitmediyse onceki aydan da yalnizca ayni gune kadari sayiliyor.
    val comparedDays = if (MonthCursor.of(now) == cursor) MonthCursor.dayOf(now) else null
    val previousTotalMinor = filter { row ->
        MonthCursor.of(row.occurredAt) == previous &&
            (comparedDays == null || MonthCursor.dayOf(row.occurredAt) <= comparedDays)
    }.sumOf { it.signedMinor() }

    return HomeUiState(
        expenses = rows,
        totalMinor = totalMinor,
        byCategory = grouped,
        manualExpenses = manual,
        manualTotalMinor = manual.sumOf { it.signedMinor() },
        previousTotalMinor = previousTotalMinor,
        change = monthChange(totalMinor, previousTotalMinor, previous, comparedDays)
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
 * Bir onceki aya gecisin ucretsiz surumde kapali oldugu durum.
 *
 * [now] disaridan geliyor: ViewModel'in disinda durmasinin sebebi de bu -
 * sabit bir "simdi" verilmeden ay sinirini test etmenin yolu yok
 * ([toUiState] ile ayni gerekce). Uretimde her cagrida yeniden okunuyor, boylece
 * uygulama ay doneminde acik kalirsa pencere kendiliginden kayiyor.
 */
internal fun MonthCursor.atHistoryLimit(now: MonthCursor, isPro: Boolean): Boolean =
    !ProLimits.canOpen(previous(), now, isPro)

/**
 * Bir onceki aya gecis denemesi. Sinir asiliyorsa imlec **yerinde kaliyor**;
 * ekran o durumda oku soluk cizip dokunusu paywall'a gonderiyor.
 */
internal fun MonthCursor.steppedBack(now: MonthCursor, isPro: Boolean): MonthCursor {
    val target = previous()
    return if (ProLimits.canOpen(target, now, isPro)) target else this
}

/**
 * Iade negatif sayilir. `internal`: rapor ekrani da ayni kurali kullaniyor ve
 * kuralin iki kopyasi olsaydi biri degisip digeri kalabilirdi.
 */
internal fun ExpenseEntity.signedMinor(): Long =
    if (kind == TxKind.REFUND.name) -amountMinor else amountMinor

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = ExpenseRepository(app)

    /**
     * Yetki bayrak olarak degil arayuz olarak okunuyor: satin alma yolu
     * baglandiginda degisecek olan `StoredProAccess`, burasi degil.
     */
    private val prefs = Prefs(app)
    private val proAccess = StoredProAccess(prefs)

    /** Aylik limit (kurus, 0 = yok). Ayarlardan donuste [refreshPro] ile tazelenir. */
    private val _limitMinor = MutableStateFlow(prefs.monthlyLimitMinor)
    val limitMinor: StateFlow<Long> = _limitMinor.asStateFlow()

    val isPro: StateFlow<Boolean> = proAccess.isPro

    private val _cursor = MutableStateFlow(MonthCursor.now())
    val cursor: StateFlow<MonthCursor> = _cursor.asStateFlow()

    /**
     * Ucretsiz surumde bir onceki aya artik gecilemedigi an.
     *
     * Baslangic degeri akistan beklenmiyor, ayni fonksiyonla pesin
     * hesaplaniyor: `false` ile baslasaydi ok ilk karede acik gorunur, bir
     * kare sonra solardi.
     */
    val atHistoryLimit: StateFlow<Boolean> =
        combine(_cursor, isPro) { cursor, pro -> cursor.atHistoryLimit(MonthCursor.now(), pro) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                _cursor.value.atHistoryLimit(MonthCursor.now(), proAccess.isPro.value)
            )

    val state: StateFlow<HomeUiState> = _cursor
        .flatMapLatest { cursor ->
            repository.observeMonths(cursor.year, cursor.month, HOME_MONTH_COUNT)
                .map { rows -> rows.toUiState(cursor, System.currentTimeMillis()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /**
     * Ucretsiz surumde sinirin otesine gecmiyor.
     *
     * Sessizce durmasi yeterli degildi: ekran ayni kurali [atHistoryLimit]
     * uzerinden okuyup oku soluk ciziyor ve dokunusu paywall'a gonderiyor.
     * Aksi halde 9. maddede kaldirilan olu tiklamalardan birini geri koymus
     * olurduk - dokunulan ama hicbir sey olmayan bir ok.
     */
    fun previousMonth() {
        _cursor.value = _cursor.value.steppedBack(MonthCursor.now(), isPro.value)
    }

    fun nextMonth() { _cursor.value = _cursor.value.next() }

    /**
     * Yetkiyi kaynagindan tekrar okur; ekran her one ciktiginda cagriliyor.
     *
     * Satin alma uygulamanin disinda (Play Store'da) tamamlanir, bu yuzden
     * donuste sorulmasi gerekiyor - izin durumunun `ON_RESUME`'da yeniden
     * okunmasiyla ayni gerekce.
     */
    fun refreshPro() {
        proAccess.refresh()
        _limitMinor.value = prefs.monthlyLimitMinor
        BudgetWidgets.refreshAll(getApplication())
    }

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
