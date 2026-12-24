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
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.parser.OwnerName

/**
 * Ad soyad girilen alt sayfa. Tek kelime kabul edilmez: soyadsiz karsilastirma
 * adasa giden parayi da "kendi hesabi" sayardi. [onSave] bos metinle cagrilirsa
 * ad silinir.
 */
@Composable
fun NameSheet(
    title: String,
    description: String,
    current: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf(current) }
    val valid = OwnerName.isComplete(name)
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
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = AppText.bodyLarge,
                placeholder = {
                    Text("Ad Soyad", style = AppText.bodyLarge, color = AppTheme.colors.onBackgroundMuted.copy(alpha = 0.5f))
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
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
                if (current.isNotEmpty()) {
                    QuietButton("Kaldır", onClick = { onSave("") }, color = AppTheme.colors.danger)
                }
                PrimaryButton(
                    "Kaydet",
                    onClick = { onSave(name.trim()) },
                    enabled = valid,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
