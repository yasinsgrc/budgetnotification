@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.bildirimbutce.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.app.ui.components.CategoryChip
import com.bildirimbutce.app.ui.components.FitText
import com.bildirimbutce.app.ui.components.Kicker
import com.bildirimbutce.app.ui.components.PrimaryButton
import com.bildirimbutce.app.ui.components.appFieldColors
import com.bildirimbutce.app.ui.components.heroAmountText
import com.bildirimbutce.app.ui.motion.pressClick
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.Money
import com.bildirimbutce.parser.TrTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Duzeltme sayfasi. Her kayit duzeltilebilir olmali: ayristirma asla %100
 * dogru olmayacak ve kullanicinin duzeltebildigi bir hata, guveni yikmaz.
 */
@Composable
fun EditExpenseSheet(
    expense: ExpenseEntity,
    onDismiss: () -> Unit,
    onCategory: (Category) -> Unit,
    onMerchant: (String) -> Unit,
    onDelete: () -> Unit
) {
    val colors = AppTheme.colors
    var merchant by remember { mutableStateOf(expense.merchant.orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        // M3 varsayilani zemine vurgu rengini karistirir; sayfa pembelesiyordu.
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = AppRadius.sheet, topEnd = AppRadius.sheet)
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpace.s5)
                .padding(bottom = AppSpace.s5)
                .navigationBarsPadding()
        ) {
            Kicker(if (expense.kind == "REFUND") "İade" else "Harcama")
            Spacer(Modifier.height(AppSpace.s1))
            if (expense.currency == "TL") {
                FitText(heroAmountText(expense.amountMinor), AppText.displayCard, MaterialTheme.colorScheme.onBackground)
            } else {
                FitText(
                    "${Money.format(expense.amountMinor)} ${expense.currency}",
                    AppText.displayCard.copy(fontFeatureSettings = null),
                    MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                dateTimeFormat.format(Date(expense.occurredAt)),
                style = AppText.bodySmall,
                color = colors.onBackgroundMuted
            )

            Spacer(Modifier.height(AppSpace.s5))
            Kicker("İşyeri")
            Spacer(Modifier.height(AppSpace.s2))
            TextField(
                value = merchant,
                onValueChange = { merchant = it },
                placeholder = {
                    Text("Bilinmeyen işyeri", style = AppText.bodyLarge, color = colors.onBackgroundMuted)
                },
                singleLine = true,
                textStyle = AppText.bodyLarge,
                shape = RoundedCornerShape(AppRadius.md),
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(AppSpace.s5))
            Kicker("Kategori")
            Spacer(Modifier.height(AppSpace.s3))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpace.s2),
                verticalArrangement = Arrangement.spacedBy(AppSpace.s2)
            ) {
                Category.entries.forEach { category ->
                    CategoryChip(category, selected = category.name == expense.category) { onCategory(category) }
                }
            }

            Spacer(Modifier.height(AppSpace.s4))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppRadius.md))
                    .background(colors.accentSoft)
                    .padding(AppSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpace.s2)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                Text(
                    "Kategoriyi değiştirirsen bu işyerini öğrenirim; bir daha sormam.",
                    style = AppText.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(Modifier.height(AppSpace.s3))
            // Kaydin nereden geldigi: seffaflik icin duruyor, sessiz ve kucuk.
            Text(
                "Kaynak: ${expense.sourceApp} · desen: ${expense.patternId} · güven: ${"%.2f".format(expense.confidence)}",
                style = AppText.metaMono,
                color = colors.onBackgroundMuted
            )

            Spacer(Modifier.height(AppSpace.s4))
            Row(horizontalArrangement = Arrangement.spacedBy(AppSpace.s3), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(AppRadius.md))
                        .background(colors.danger.copy(alpha = 0.12f))
                        .pressClick(haptic = true, onClick = onDelete)
                        .semantics { contentDescription = "Kaydı sil" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = colors.danger, modifier = Modifier.size(22.dp))
                }
                PrimaryButton("Kaydet", onClick = { onMerchant(merchant) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

private val dateTimeFormat = SimpleDateFormat("d MMMM, HH:mm", Locale("tr", "TR")).apply { timeZone = TrTime.ZONE }
