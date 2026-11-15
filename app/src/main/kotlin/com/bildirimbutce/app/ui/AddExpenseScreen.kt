@file:OptIn(ExperimentalLayoutApi::class)

package com.bildirimbutce.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bildirimbutce.app.ui.components.CardShape
import com.bildirimbutce.app.ui.components.CategoryChip
import com.bildirimbutce.app.ui.components.CircleIconButton
import com.bildirimbutce.app.ui.components.Kicker
import com.bildirimbutce.app.ui.components.PrimaryButton
import com.bildirimbutce.app.ui.components.appFieldColors
import com.bildirimbutce.app.ui.components.softCard
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.ui.theme.LIRA
import com.bildirimbutce.app.ui.theme.withLiraFallback
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.TrTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Elle harcama girisi.
 *
 * Bu ekran estetik bir ek degil, yedek yol: bildirim erisimi verilmezse elde
 * calisan bir butce defteri kalmasi gerekiyor.
 *
 * Tek zorunlu alan tutar. Isyeri bos birakilabilir (liste "Bilinmeyen isyeri"
 * gosterir), kategori bos birakilirsa isyeri adindan tahmin edilir.
 */
@Composable
fun AddExpenseScreen(
    onDone: () -> Unit,
    viewModel: AddExpenseViewModel = viewModel()
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val amountFocus = remember { FocusRequester() }
    val colors = AppTheme.colors
    // Yazilan tutarda virgul geciyor; tabular ozellik onu genislettigi icin kapali.
    val amountStyle = AppText.displayCard.copy(fontFeatureSettings = null)

    // Ekran tek is icin aciliyor; klavye hazir gelsin, kullanici once tutari yazar.
    LaunchedEffect(Unit) { amountFocus.requestFocus() }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpace.screen, vertical = AppSpace.s3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Harcama ekle",
                style = AppText.screenTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            CircleIconButton(Icons.Rounded.Close, "Kapat", onDone)
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpace.screen),
            verticalArrangement = Arrangement.spacedBy(AppSpace.s4)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .softCard(CardShape)
                    .padding(AppSpace.s5)
            ) {
                Kicker("Tutar")
                Spacer(Modifier.height(AppSpace.s2))
                TextField(
                    value = draft.amountText,
                    onValueChange = viewModel::setAmount,
                    placeholder = {
                        Text("0,00", style = amountStyle, color = colors.onBackgroundMuted.copy(alpha = 0.4f))
                    },
                    prefix = {
                        Text(withLiraFallback(LIRA), style = amountStyle, color = colors.onBackgroundMuted)
                    },
                    singleLine = true,
                    textStyle = amountStyle,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(AppRadius.md),
                    colors = appFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(amountFocus)
                )
                Spacer(Modifier.height(AppSpace.s4))
                Kicker("İşyeri")
                Spacer(Modifier.height(AppSpace.s2))
                TextField(
                    value = draft.merchant,
                    onValueChange = viewModel::setMerchant,
                    placeholder = {
                        Text("İsteğe bağlı", style = AppText.bodyLarge, color = colors.onBackgroundMuted)
                    },
                    singleLine = true,
                    textStyle = AppText.bodyLarge,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = RoundedCornerShape(AppRadius.md),
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .softCard(CardShape)
                    .padding(AppSpace.s5)
            ) {
                Kicker("Kategori")
                Spacer(Modifier.height(AppSpace.s3))
                val selected = draft.effectiveCategory
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AppSpace.s2),
                    verticalArrangement = Arrangement.spacedBy(AppSpace.s2)
                ) {
                    Category.entries.forEach { category ->
                        CategoryChip(category, selected = category == selected) { viewModel.setCategory(category) }
                    }
                }
                if (draft.category == null) {
                    Spacer(Modifier.height(AppSpace.s3))
                    Text(
                        "İşyeri adından tahmin edildi; yanlışsa dokun, düzelt.",
                        style = AppText.bodySmall,
                        color = colors.onBackgroundMuted
                    )
                }
            }

            Text(
                "Tarih: ${dateTimeFormat.format(Date())}",
                style = AppText.bodySmall,
                color = colors.onBackgroundMuted
            )
            Spacer(Modifier.height(AppSpace.s2))
        }

        // Tutar cozulemedigi surece buton soluk ve tiklanamaz. Dokununca
        // sessizce hicbir sey yapmayan bir buton, kaydedildi sanilirdi.
        PrimaryButton(
            "Kaydet",
            onClick = { viewModel.save(onDone) },
            enabled = draft.canSave,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpace.screen, vertical = AppSpace.s4)
        )
    }
}

private val dateTimeFormat = SimpleDateFormat("d MMMM HH:mm", Locale("tr", "TR")).apply { timeZone = TrTime.ZONE }
