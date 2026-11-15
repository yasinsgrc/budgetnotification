@file:OptIn(ExperimentalMaterial3Api::class)

package com.bildirimbutce.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.ui.theme.LIRA
import com.bildirimbutce.app.ui.theme.withLiraFallback
import com.bildirimbutce.parser.Money

/**
 * Tutar girilen alt sayfa: aylik butce ve kategori limitleri ayni sayfayi
 * kullanir.
 *
 * Tutar [Money.toMinor] ile okunur - banka bildirimleriyle ayni ayristirici;
 * "12.500" ve "12500,50" ikisi de kabul. Cozulemeyen tutarda "Kaydet" soluk
 * kalir: sessizce hicbir sey yapmayan bir buton kullaniciyi yaniltirdi.
 *
 * [onSave] 0 ile cagrilirsa limit kaldirilir.
 */
@Composable
fun AmountSheet(
    title: String,
    description: String,
    currentMinor: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    // Mevcut tutar secili acilir: yazilan rakam eskisinin sonuna eklenmez,
    // yerine gecer ("2.300" + "2300" = 23.002.300 olmasin).
    var field by remember {
        val initial = if (currentMinor > 0) Money.format(currentMinor).removeSuffix(",00") else ""
        mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length)))
    }
    val parsed = Money.toMinor(field.text)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = androidx.compose.ui.unit.Dp(0f),
        shape = RoundedCornerShape(topStart = AppRadius.sheet, topEnd = AppRadius.sheet)
    ) {
        Column(
            Modifier
                .padding(horizontal = AppSpace.s5)
                .padding(bottom = AppSpace.s5)
                .navigationBarsPadding()
        ) {
            Text(title, style = AppText.titleCard, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(AppSpace.s2))
            Text(description, style = AppText.bodySmall, color = AppTheme.colors.onBackgroundMuted)
            Spacer(Modifier.height(AppSpace.s4))
            TextField(
                value = field,
                onValueChange = { field = it },
                singleLine = true,
                textStyle = AppText.amountMedium,
                placeholder = {
                    Text("0", style = AppText.amountMedium, color = AppTheme.colors.onBackgroundMuted.copy(alpha = 0.5f))
                },
                prefix = {
                    Text(withLiraFallback(LIRA), style = AppText.amountMedium, color = AppTheme.colors.onBackgroundMuted)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(AppRadius.md),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = AppTheme.colors.surfaceMuted,
                    unfocusedContainerColor = AppTheme.colors.surfaceMuted,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = AppTheme.colors.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
            )
            Spacer(Modifier.height(AppSpace.s4))
            Row(horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)) {
                if (currentMinor > 0) {
                    QuietButton("Kaldır", onClick = { onSave(0L) }, color = AppTheme.colors.danger)
                }
                PrimaryButton(
                    "Kaydet",
                    onClick = { parsed?.let(onSave) },
                    enabled = parsed != null,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
