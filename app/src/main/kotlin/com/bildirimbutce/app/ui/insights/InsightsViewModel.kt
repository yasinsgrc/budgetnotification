package com.bildirimbutce.app.ui.insights

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bildirimbutce.app.data.ExpenseRepository
import com.bildirimbutce.app.ui.MonthCursor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Icgoruler her zaman icinde bulunulan aya bakar. Ay, ekran one geldiginde
 * yeniden okunur ([refresh]): uygulama ay doneminde acik kaldiysa pencere
 * kendiliginden kayar.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class InsightsViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = ExpenseRepository(app)
    private val month = MutableStateFlow(MonthCursor.now())

    val state: StateFlow<InsightsUiState> = month
        .flatMapLatest { cursor ->
            repository.observeMonths(cursor.year, cursor.month, INSIGHTS_MONTH_COUNT)
                .map { rows -> rows.toInsightsState(System.currentTimeMillis()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())

    fun refresh() {
        month.value = MonthCursor.now()
    }
}
