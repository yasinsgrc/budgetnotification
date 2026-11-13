package com.bildirimbutce.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.bildirimbutce.app.R
import com.bildirimbutce.app.ui.HomeUiState
import com.bildirimbutce.app.ui.MonthCursor
import com.bildirimbutce.app.ui.components.BudgetLevel
import com.bildirimbutce.app.ui.components.budgetLevel
import com.bildirimbutce.app.ui.theme.LIRA
import com.bildirimbutce.app.ui.theme.liraSpanned
import com.bildirimbutce.app.util.Prefs
import com.bildirimbutce.parser.Money
import kotlinx.coroutines.launch

/** Orta boy widget'in cizilecek hali; emulatorsuz test edilebilsin diye ayri. */
internal data class BudgetWidgetSnapshot(
    val kicker: String,
    val amount: String,
    val status: String,
    val level: BudgetLevel,
    /** Cubugun dolulugu, 0..1. Limit yoksa 0. */
    val fill: Float
)

/**
 * Uygulamadaki limit cubuguyla ayni kural ([budgetLevel]) ve ayni toplam
 * ([HomeUiState.totalMinor]); widget ile ana ekran ayri hesap yapmaz.
 */
internal fun HomeUiState.budgetSnapshot(
    cursor: MonthCursor,
    limitMinor: Long,
    hideAmounts: Boolean = false
): BudgetWidgetSnapshot {
    val level = budgetLevel(totalMinor, limitMinor)
    val status = when {
        limitMinor <= 0 -> "Limit yok · belirlemek için dokun"
        hideAmounts -> when (level) {
            BudgetLevel.OVER -> "limit aşıldı"
            BudgetLevel.NEAR -> "limite yaklaştın"
            BudgetLevel.OK -> "limit içinde"
        }
        level == BudgetLevel.OVER -> "${Money.format(totalMinor - limitMinor)} $LIRA aşıldı"
        else -> "${Money.format(limitMinor - totalMinor)} $LIRA kaldı · limit ${Money.format(limitMinor)} $LIRA"
    }
    return BudgetWidgetSnapshot(
        kicker = "${cursor.upperLabel} BÜTÇESİ",
        amount = BudgetWidgets.amountText(totalMinor, hideAmounts),
        status = status,
        level = level,
        fill = if (limitMinor > 0) (totalMinor.coerceAtLeast(0).toFloat() / limitMinor).coerceIn(0f, 1f) else 0f
    )
}

/** 3x2 butce durumu: bu ayki toplam, limit cubugu ve kalan tutar. */
class MediumBudgetWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        render(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        internal fun renderAll(context: Context, manager: AppWidgetManager) {
            val ids = BudgetWidgets.idsOf(context, manager, MediumBudgetWidget::class.java)
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            BudgetWidgets.scope.launch {
                val (cursor, state) = BudgetWidgets.currentMonth(context)
                val prefs = Prefs(context)
                val snapshot = state.budgetSnapshot(cursor, prefs.monthlyLimitMinor, prefs.hideWidgetAmounts)
                val accent = ContextCompat.getColor(
                    context,
                    when (snapshot.level) {
                        BudgetLevel.OK -> R.color.widget_positive
                        BudgetLevel.NEAR -> R.color.widget_warning
                        BudgetLevel.OVER -> R.color.widget_danger
                    }
                )
                val views = RemoteViews(context.packageName, R.layout.widget_budget_medium).apply {
                    setTextViewText(R.id.widget_medium_kicker, snapshot.kicker)
                    setTextViewText(R.id.widget_medium_amount, liraSpanned(snapshot.amount))
                    setTextViewText(R.id.widget_medium_status, liraSpanned(snapshot.status))
                    setTextColor(
                        R.id.widget_medium_status,
                        if (snapshot.level == BudgetLevel.OK) ContextCompat.getColor(context, R.color.widget_ink_muted) else accent
                    )
                    setImageViewBitmap(
                        R.id.widget_medium_bar,
                        barBitmap(snapshot.fill, accent, ContextCompat.getColor(context, R.color.widget_border))
                    )
                    setOnClickPendingIntent(R.id.widget_medium_root, BudgetWidgets.openApp(context))
                }
                ids.forEach { manager.updateAppWidget(it, views) }
            }
        }

        /** Yuvarlak uclu ilerleme cubugu; RemoteViews'ta oranli genislik icin bitmap. */
        private fun barBitmap(fill: Float, accent: Int, track: Int): Bitmap {
            val width = 600
            val height = 21
            val radius = height / 2f
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = track
            canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)
            if (fill > 0f) {
                paint.color = accent
                val end = (width * fill).coerceAtLeast(height.toFloat())
                canvas.drawRoundRect(RectF(0f, 0f, end, height.toFloat()), radius, radius, paint)
            }
            return bitmap
        }
    }
}
