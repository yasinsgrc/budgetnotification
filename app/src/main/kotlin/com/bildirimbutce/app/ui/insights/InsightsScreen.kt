package com.bildirimbutce.app.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bildirimbutce.app.ui.components.CardShape
import com.bildirimbutce.app.ui.components.EmptyBlock
import com.bildirimbutce.app.ui.components.HeroAmount
import com.bildirimbutce.app.ui.components.IconBubble
import com.bildirimbutce.app.ui.components.Kicker
import com.bildirimbutce.app.ui.components.SegmentedControl
import com.bildirimbutce.app.ui.components.liraCompact
import com.bildirimbutce.app.ui.components.softCard
import com.bildirimbutce.app.ui.motion.Motion
import com.bildirimbutce.app.ui.motion.drawIn
import com.bildirimbutce.app.ui.report.MerchantRow
import com.bildirimbutce.app.ui.summary.ChangeBadge
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.ui.theme.icon
import com.bildirimbutce.app.ui.theme.lira
import com.bildirimbutce.app.ui.theme.liraText
import com.bildirimbutce.app.ui.theme.withLiraFallback

private val CHART_HEIGHT = 132.dp

/**
 * Icgoruler: bu ay harcanan ve gidisati, gecen aya gore durum, hafta/ay/yil
 * cubuk grafigi, en cok harcanan kategori ve gunluk ortalama.
 */
@Composable
fun InsightsScreen(viewModel: InsightsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var rangeIndex by rememberSaveable { mutableStateOf(0) }
    val range = InsightRange.entries[rangeIndex]

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = AppSpace.navClearance)
    ) {
        Text(
            "İçgörüler",
            style = AppText.screenTitle,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = AppSpace.screen, vertical = AppSpace.s4)
        )
        Column(
            Modifier.padding(horizontal = AppSpace.screen),
            verticalArrangement = Arrangement.spacedBy(AppSpace.s4)
        ) {
            SpentCard(state)
            MessageCard(state)
            ChartCard(
                bars = state.bars[range].orEmpty(),
                range = range,
                rangeIndex = rangeIndex,
                onRange = { rangeIndex = it }
            )
            Row(
                Modifier.height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
            ) {
                TopCategoryCard(state, Modifier.weight(1f).fillMaxHeight())
                DailyAverageCard(state, Modifier.weight(1f).fillMaxHeight())
            }
            if (state.topMerchants.isNotEmpty()) TopMerchants(state.topMerchants)
            if (state.isEmpty) {
                EmptyBlock(
                    title = "İçgörüler harcamayla dolar",
                    message = "İlk harcamaların yakalandıkça grafikler ve karşılaştırmalar burada canlanacak.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpace.s5)
                )
            }
        }
    }
}

/** Siyah kart: bu ay harcanan, degisim rozeti ve biriken harcamanin cizgisi. */
@Composable
private fun SpentCard(state: InsightsUiState) {
    val colors = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .softCard(RoundedCornerShape(AppRadius.xl), color = colors.hero, elevation = 18.dp)
    ) {
        Column(Modifier.padding(start = AppSpace.s5, end = AppSpace.s5, top = AppSpace.s5)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Kicker("Bu ay harcanan", color = colors.onHeroMuted, modifier = Modifier.weight(1f))
                state.change?.let { ChangeBadge(it) }
            }
            Spacer(Modifier.height(AppSpace.s2))
            HeroAmount(state.totalMinor, AppText.displayCard, colors.onHero)
        }
        Sparkline(
            values = state.sparkline,
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .clip(RoundedCornerShape(bottomStart = AppRadius.xl, bottomEnd = AppRadius.xl))
        )
    }
}

/**
 * Biriken harcamanin dalgali cizgisi. Soldan saga cizilerek gelir; altinda
 * asagi dogru sonen bir dolgu, ucunda "bugun" noktasi.
 */
@Composable
private fun Sparkline(values: List<Long>, modifier: Modifier = Modifier) {
    val line = AppTheme.colors.onHero
    val reveal = drawIn(values, durationMillis = Motion.SLOW + 400)
    Canvas(modifier.clearAndSetSemantics { }) {
        if (values.size < 2) {
            drawLine(
                line.copy(alpha = 0.3f),
                Offset(20.dp.toPx(), size.height * 0.6f),
                Offset(size.width - 20.dp.toPx(), size.height * 0.6f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            return@Canvas
        }
        val min = values.min().coerceAtMost(0)
        val span = (values.max() - min).coerceAtLeast(1)
        val top = 14.dp.toPx()
        val bottom = size.height - 18.dp.toPx()
        val right = size.width - 20.dp.toPx()
        val points = values.mapIndexed { index, value ->
            Offset(
                x = right * index / (values.size - 1),
                y = bottom - (bottom - top) * ((value - min).toFloat() / span)
            )
        }
        // Noktalar arasi yumusak egri: kontrol noktalari iki ucun orta x'inde.
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val a = points[i - 1]
                val b = points[i]
                val midX = (a.x + b.x) / 2f
                cubicTo(midX, a.y, midX, b.y, b.x, b.y)
            }
        }
        val fill = Path().apply {
            addPath(path)
            lineTo(points.last().x, size.height)
            lineTo(0f, size.height)
            close()
        }
        clipRect(right = size.width * reveal) {
            drawPath(fill, Brush.verticalGradient(listOf(line.copy(alpha = 0.22f), Color.Transparent)))
            drawPath(
                path,
                line,
                style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        if (reveal > 0.97f) {
            drawCircle(line, radius = 4.5.dp.toPx(), center = points.last())
        }
    }
}

/** Vurgu tonlu mesaj karti: gecen aya gore durum, kisa ve motive edici. */
@Composable
private fun MessageCard(state: InsightsUiState) {
    val colors = AppTheme.colors
    val saved = state.savedMinor
    val message = when {
        state.isEmpty -> "Harcamaların biriktikçe burada sana özel notlar göreceksin ✨"
        saved == null -> "İlk ayın! Gelecek ay burada geçen ayla karşılaştırmanı göreceksin ✨"
        saved > 0 -> "Geçen aydan ${lira(saved)} az harcadın, böyle devam 👏"
        saved < 0 -> "Geçen aydan ${lira(-saved)} fazla harcadın. Küçük adımlarla dengeleyebilirsin 💪"
        else -> "Geçen ayla tam aynı tempodasın. İstikrar güzel şey 🙌"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.accentSoft)
            .padding(AppSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(20.dp))
        }
        Text(
            withLiraFallback(message),
            style = AppText.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ChartCard(
    bars: List<ChartBar>,
    range: InsightRange,
    rangeIndex: Int,
    onRange: (Int) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .softCard(CardShape)
            .padding(AppSpace.s5)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                range.title,
                style = AppText.bodyLarge,
                color = AppTheme.colors.accent,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            SegmentedControl(
                options = InsightRange.entries.map { it.tab },
                selected = rangeIndex,
                onSelect = onRange,
                modifier = Modifier.width(156.dp)
            )
        }
        Spacer(Modifier.height(AppSpace.s4))
        BarChart(bars, range)
    }
}

/**
 * Cubuk grafik. Cubuklar alttan, soldan saga sirayla yukselir; en yuksek
 * cubuk vurgu renginde. Tutar etiketi yedi cubuga kadar hepsinde, daha
 * kalabalik dizilerde yalnizca tepede yazilir - on iki etiket birbirine girerdi.
 */
@Composable
private fun BarChart(bars: List<ChartBar>, range: InsightRange) {
    val colors = AppTheme.colors
    val max = bars.maxOfOrNull { it.totalMinor }?.coerceAtLeast(1L) ?: 1L
    val labelAll = bars.size <= 7
    Row(
        Modifier
            .fillMaxWidth()
            .height(CHART_HEIGHT + 44.dp),
        horizontalArrangement = Arrangement.spacedBy(if (labelAll) AppSpace.s2 else AppSpace.s1),
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEachIndexed { index, bar ->
            val grow = drawIn(range, delayMillis = 45 * index, durationMillis = Motion.SLOW)
            val ratio = (bar.totalMinor.toFloat() / max).coerceIn(0f, 1f)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(1f))
                if (labelAll || bar.isPeak) {
                    Text(
                        withLiraFallback(liraCompact(bar.totalMinor)),
                        style = AppText.badge,
                        color = if (bar.isPeak) colors.accent else colors.onBackgroundMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible
                    )
                    Spacer(Modifier.height(AppSpace.s1))
                }
                Box(
                    Modifier
                        .widthIn(max = 30.dp)
                        .fillMaxWidth()
                        // Sifir da bir cevaptir: cubuk tamamen kaybolmaz.
                        .height((CHART_HEIGHT * ratio * grow).coerceAtLeast(8.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (bar.isPeak) colors.accent else colors.surfaceMuted)
                )
                Spacer(Modifier.height(AppSpace.s2))
                Text(
                    bar.label,
                    style = if (labelAll) AppText.labelChip else AppText.metaMono.copy(letterSpacing = AppText.badge.letterSpacing),
                    color = if (bar.isPeak) MaterialTheme.colorScheme.onBackground else colors.onBackgroundMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible
                )
            }
        }
    }
}

@Composable
private fun TopCategoryCard(state: InsightsUiState, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val category = state.topCategory
    StatCard(
        modifier = modifier,
        icon = {
            if (category != null) {
                IconBubble(category.icon, colors.categoryColor(category), colors.categoryTint(category), size = 38.dp)
            } else {
                IconBubble(Icons.Rounded.AutoAwesome, colors.onBackgroundMuted, colors.surfaceMuted, size = 38.dp)
            }
        },
        label = "En çok harcanan",
        value = category?.label ?: "—",
        valueColor = category?.let { colors.categoryColor(it) } ?: MaterialTheme.colorScheme.onBackground,
        sub = if (category != null) "${lira(state.topCategoryMinor)} · %${state.topCategoryPercent}" else "henüz veri yok"
    )
}

@Composable
private fun DailyAverageCard(state: InsightsUiState, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    StatCard(
        modifier = modifier,
        icon = { IconBubble(Icons.Rounded.Bolt, Color(0xFF8468F5), Color(0xFF8468F5).copy(alpha = 0.16f), size = 38.dp) },
        label = "Günlük ortalama",
        value = lira(state.dailyAverageMinor),
        valueColor = MaterialTheme.colorScheme.onBackground,
        sub = if (state.daysCounted > 0) "${state.daysCounted} günün ortalaması" else "henüz veri yok"
    )
}

@Composable
private fun StatCard(
    icon: @Composable () -> Unit,
    label: String,
    value: String,
    valueColor: Color,
    sub: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .softCard(CardShape)
            .padding(AppSpace.s4)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpace.s2)) {
            icon()
            Text(label, style = AppText.bodySmall, color = AppTheme.colors.onBackgroundMuted)
        }
        Spacer(Modifier.height(AppSpace.s3))
        Text(
            withLiraFallback(value),
            style = AppText.amountCard,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(withLiraFallback(sub), style = AppText.bodySmall, color = AppTheme.colors.onBackgroundMuted)
    }
}

@Composable
private fun TopMerchants(rows: List<MerchantRow>) {
    val colors = AppTheme.colors
    Column {
        Text(
            "En çok giden yerler",
            style = AppText.sectionTitle,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(vertical = AppSpace.s2)
        )
        Column(
            Modifier
                .fillMaxWidth()
                .softCard(CardShape)
                .padding(vertical = AppSpace.s2)
        ) {
            rows.forEach { row ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpace.s4, vertical = AppSpace.s3),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBubble(row.category.icon, colors.categoryColor(row.category), colors.categoryTint(row.category))
                    Spacer(Modifier.width(AppSpace.s3))
                    Column(Modifier.weight(1f)) {
                        Text(
                            row.name,
                            style = AppText.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${row.category.label} · ${row.count} işlem",
                            style = AppText.bodySmall,
                            color = colors.onBackgroundMuted,
                            maxLines = 1
                        )
                    }
                    Text(
                        liraText(row.totalMinor),
                        style = AppText.amountRow,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
