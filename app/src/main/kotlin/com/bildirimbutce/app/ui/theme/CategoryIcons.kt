package com.bildirimbutce.app.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalMall
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.ui.graphics.vector.ImageVector
import com.bildirimbutce.parser.Category

/**
 * Kategori ikonu - uygulamanin her yerinde ayni kategori ayni ikonla gorunur.
 *
 * `:parser` saf Kotlin oldugu icin Compose ikonunu tasiyamaz; esleme burada.
 * `when` tam: yeni kategori eklenince derleme burada durur, ikonsuz kategori
 * sessizce cikmaz.
 */
val Category.icon: ImageVector
    get() = when (this) {
        Category.MARKET -> Icons.Rounded.ShoppingCart
        Category.YEME_ICME -> Icons.Rounded.LocalCafe
        Category.ULASIM -> Icons.Rounded.DirectionsCar
        Category.FATURA -> Icons.Rounded.ReceiptLong
        Category.ALISVERIS -> Icons.Rounded.LocalMall
        Category.SAGLIK -> Icons.Rounded.Favorite
        Category.EGLENCE -> Icons.Rounded.Theaters
        Category.TRANSFER -> Icons.Rounded.SwapHoriz
        Category.DIGER -> Icons.Rounded.MoreHoriz
    }
