package com.bildirimbutce.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.app.ui.budget.MonthPill
import com.bildirimbutce.app.ui.budget.monthLabel
import com.bildirimbutce.app.ui.components.BackTopBar
import com.bildirimbutce.app.ui.components.EmptyBlock
import com.bildirimbutce.app.ui.components.ExpenseListRow
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace

/**
 * Hareketler: acik ayin tum kayitlari. Ozetteki "Tümünü gör" buraya gelir.
 * Ay, Butce ekraniyla ortak ([HomeViewModel.cursor]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(viewModel: HomeViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cursor by viewModel.cursor.collectAsStateWithLifecycle()
    val thisMonth by viewModel.thisMonth.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ExpenseEntity?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        BackTopBar("Hareketler", onBack) {
            MonthPill(
                label = monthLabel(cursor, thisMonth),
                canGoNext = cursor.ordinal < thisMonth.ordinal,
                onPrevious = viewModel::previousMonth,
                onNext = viewModel::nextMonth
            )
        }
        if (state.expenses.isEmpty()) {
            EmptyBlock(
                title = "Bu ayda kayıt yok",
                message = "Yukarıdaki oklarla başka bir aya geçebilirsin.",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpace.screen, vertical = AppSpace.s8)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = AppSpace.screen,
                    end = AppSpace.screen,
                    top = AppSpace.s2,
                    bottom = AppSpace.s8
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpace.s2)
            ) {
                items(state.expenses, key = { it.id }) { expense ->
                    ExpenseListRow(
                        expense,
                        onClick = { editing = expense },
                        modifier = Modifier
                            .animateItemPlacement()
                            .clip(RoundedCornerShape(AppRadius.md))
                            .background(MaterialTheme.colorScheme.surface)
                    )
                }
            }
        }
    }

    ExpenseEditor(viewModel, editing, onDone = { editing = null })
}

/** Duzeltme sayfasini ViewModel'e baglar; Ozet ve Hareketler ayni yolu kullanir. */
@Composable
fun ExpenseEditor(viewModel: HomeViewModel, expense: ExpenseEntity?, onDone: () -> Unit) {
    if (expense == null) return
    EditExpenseSheet(
        expense = expense,
        onDismiss = onDone,
        onCategory = { viewModel.setCategory(expense, it); onDone() },
        onMerchant = { viewModel.setMerchant(expense, it); onDone() },
        onDelete = { viewModel.delete(expense); onDone() }
    )
}
