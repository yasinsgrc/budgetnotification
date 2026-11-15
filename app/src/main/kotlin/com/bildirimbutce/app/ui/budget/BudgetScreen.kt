package com.bildirimbutce.app.ui.budget

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bildirimbutce.app.ui.HomeUiState
import com.bildirimbutce.app.ui.HomeViewModel
import com.bildirimbutce.app.ui.MonthCursor
import com.bildirimbutce.app.ui.components.AmountSheet
import com.bildirimbutce.app.ui.components.Badge
import com.bildirimbutce.app.ui.components.BarSegment
import com.bildirimbutce.app.ui.components.BudgetLevel
import com.bildirimbutce.app.ui.components.CircleIconButton
import com.bildirimbutce.app.ui.components.EmptyBlock
import com.bildirimbutce.app.ui.components.HeroAmount
import com.bildirimbutce.app.ui.components.IconBubble
import com.bildirimbutce.app.ui.components.Kicker
import com.bildirimbutce.app.ui.components.PrimaryButton
import com.bildirimbutce.app.ui.components.ProgressTrack
import com.bildirimbutce.app.ui.components.SegmentedBar
import com.bildirimbutce.app.ui.components.StaggerIn
import com.bildirimbutce.app.ui.components.softCard
import com.bildirimbutce.app.ui.motion.Motion
import com.bildirimbutce.app.ui.motion.pressClick
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.ui.theme.ThemeMode
import com.bildirimbutce.app.ui.theme.ThemeState
import com.bildirimbutce.app.ui.theme.icon
import com.bildirimbutce.app.ui.theme.lira
import com.bildirimbutce.app.ui.theme.liraText
import com.bildirimbutce.app.ui.theme.withLiraFallback
import com.bildirimbutce.app.util.Prefs
import com.bildirimbutce.parser.Category
import kotlin.math.abs

/**
 * Butce - ana ekran. "Ne kadar harcayabilirim" ve "para nereye gitti".
 *
 * Ay buradan degistirilir; icerik ayin yonune gore kayar (onceki ay soldan,
 * sonraki ay sagdan gelir).
 */
@Composable
fun BudgetScreen(viewModel: HomeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cursor by viewModel.cursor.collectAsStateWithLifecycle()
    val thisMonth by viewModel.thisMonth.collectAsStateWithLifecycle()
    val limits by viewModel.limits.collectAsStateWithLifecycle()

    var editingMonthly by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = AppSpace.navClearance)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpace.screen, vertical = AppSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpace.s2)
        ) {
            Text(
                "Bütçe",
                style = AppText.screenTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            MonthPill(
                label = monthLabel(cursor, thisMonth),
                canGoNext = cursor.ordinal < thisMonth.ordinal,
                onPrevious = viewModel::previousMonth,
                onNext = viewModel::nextMonth
            )
            ThemeButton()
        }

        AnimatedContent(
            targetState = state,
            contentKey = { it.month },
            transitionSpec = {
                val forward = targetState.month.ordinal > initialState.month.ordinal
                val spec = tween<androidx.compose.ui.unit.IntOffset>(Motion.MEDIUM + 80, easing = Motion.Emphasized)
                (slideInHorizontally(spec) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(Motion.MEDIUM))) togetherWith
                    (slideOutHorizontally(spec) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(Motion.FAST)))
            },
            label = "month"
        ) { shown ->
            MonthContent(
                state = shown,
                overview = budgetOverview(shown.byCategory, shown.totalMinor, limits),
                onEditMonthly = { editingMonthly = true },
                onEditCategory = { editingCategory = it }
            )
        }
    }

    if (editingMonthly) {
        AmountSheet(
            title = "Aylık bütçe",
            description = "Bir ayda harcamak istediğin toplam tutar. Harcanabilir tutar buna göre hesaplanır; " +
                "yüzde 80'ine gelince renkler seni uyarır.",
            currentMinor = limits.monthlyMinor,
            onDismiss = { editingMonthly = false },
            onSave = { viewModel.setMonthlyLimit(it); editingMonthly = false }
        )
    }
    editingCategory?.let { category ->
        AmountSheet(
            title = "${category.label} limiti",
            description = "Bu kategori için aylık üst sınır. Dolduğunda kartta “DOLDU” rozeti görünür.",
            currentMinor = limits.of(category),
            onDismiss = { editingCategory = null },
            onSave = { viewModel.setCategoryLimit(category, it); editingCategory = null }
        )
    }
}

@Composable
private fun MonthContent(
    state: HomeUiState,
    overview: BudgetOverview,
    onEditMonthly: () -> Unit,
    onEditCategory: (Category) -> Unit
) {
    val colors = AppTheme.colors
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = AppSpace.screen)) {
            Spacer(Modifier.height(AppSpace.s3))
            val over = overview.hasLimit && overview.leftMinor < 0
            Kicker(
                when {
                    !overview.hasLimit -> "Bu ay harcanan"
                    over -> "Bütçe aşıldı"
                    else -> "Harcanabilir tutar"
                },
                color = if (over) colors.danger else colors.onBackgroundMuted
            )
            Spacer(Modifier.height(AppSpace.s1))
            // Limite yaklasinca rakamin rengi yumusakca uyari tonuna gecer.
            val heroColor by animateColorAsState(
                when (overview.level) {
                    BudgetLevel.OK -> MaterialTheme.colorScheme.onBackground
                    BudgetLevel.NEAR -> colors.warning
                    BudgetLevel.OVER -> colors.danger
                },
                tween(Motion.SLOW),
                label = "heroColor"
            )
            Row(verticalAlignment = Alignment.Bottom) {
                HeroAmount(
                    minor = if (overview.hasLimit) abs(overview.leftMinor) else overview.spentMinor,
                    style = AppText.displayAmount,
                    color = heroColor,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(AppSpace.s3))
                if (overview.hasLimit) {
                    Column(
                        Modifier
                            .pressClick(onClick = onEditMonthly)
                            .semantics { contentDescription = "Aylık bütçeyi değiştir" }
                            .padding(bottom = AppSpace.s2),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            liraText(overview.spentMinor),
                            style = AppText.amountCard,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        Text(
                            withLiraFallback("/ ${lira(overview.limitMinor)} harcandı"),
                            style = AppText.bodySmall,
                            color = colors.onBackgroundMuted,
                            maxLines = 1
                        )
                    }
                } else {
                    PrimaryButton(
                        "Bütçe belirle",
                        onClick = onEditMonthly,
                        modifier = Modifier.padding(bottom = AppSpace.s2)
                    )
                }
            }
            Spacer(Modifier.height(AppSpace.s4))
            SegmentedBar(
                segments = overview.segments.map { (category, fraction) ->
                    BarSegment(colors.categoryColor(category), fraction)
                },
                revealKey = state.month
            )
            Spacer(Modifier.height(AppSpace.s6))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Para nereye gitti",
                    style = AppText.sectionTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                if (overview.rows.isNotEmpty()) {
                    Text(
                        "${overview.rows.size} kategori",
                        style = AppText.bodySmall,
                        color = colors.onBackgroundMuted
                    )
                }
            }
            Spacer(Modifier.height(AppSpace.s3))
        }

        if (overview.rows.isEmpty()) {
            EmptyBlock(
                title = "Bu ay henüz harcama yok",
                message = "Kartını kullandığında harcaman kategorisiyle birlikte burada belirecek.",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpace.screen, vertical = AppSpace.s6)
            )
        } else {
            Column(
                Modifier.padding(horizontal = AppSpace.screen),
                verticalArrangement = Arrangement.spacedBy(AppSpace.s3)
            ) {
                overview.rows.forEachIndexed { index, row ->
                    StaggerIn(index = index, key = state.month) {
                        CategoryCard(row, onClick = { onEditCategory(row.category) })
                    }
                }
            }
        }
    }
}

/**
 * Kategorinin dolu renkli karti. Zemin kategori rengi, ustundeki her sey
 * beyaz; limit varsa altta ince bir doluluk cubugu.
 */
@Composable
private fun CategoryCard(row: CategoryBudgetRow, onClick: () -> Unit) {
    val fill = AppTheme.colors.categoryColor(row.category)
    val shape = RoundedCornerShape(AppRadius.lg)
    Column(
        Modifier
            .fillMaxWidth()
            .softCard(shape, color = fill, elevation = 10.dp)
            .pressClick(haptic = true, onClick = onClick)
            .padding(horizontal = AppSpace.s4, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(row.category.icon, tint = Color.White, background = Color.White.copy(alpha = 0.22f))
            Spacer(Modifier.width(AppSpace.s3))
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpace.s2)
                ) {
                    Text(
                        row.category.label,
                        style = AppText.titleCard,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (row.maxed) Badge("DOLDU", Color.White.copy(alpha = 0.26f), Color.White)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    buildString {
                        append("harcamanın %${row.sharePercent}'i")
                        row.limitPercent?.let { append(" · limitin %$it'i") }
                    },
                    style = AppText.bodySmall,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(AppSpace.s2))
            Column(horizontalAlignment = Alignment.End) {
                Text(liraText(row.spentMinor), style = AppText.amountCard, color = Color.White, maxLines = 1)
                Text(
                    if (row.limitMinor > 0) withLiraFallback("/ ${lira(row.limitMinor)}") else withLiraFallback("limit ekle"),
                    style = AppText.bodySmall,
                    color = Color.White.copy(alpha = 0.82f),
                    textAlign = TextAlign.End,
                    maxLines = 1
                )
            }
        }
        if (row.limitMinor > 0) {
            Spacer(Modifier.height(AppSpace.s3))
            ProgressTrack(
                fraction = row.spentMinor.toFloat() / row.limitMinor,
                color = Color.White,
                track = Color.White.copy(alpha = 0.26f),
                height = 5.dp
            )
        }
    }
}

/** "‹ Kasım ›" - ay secici. Gelecek aya gecilemez; ok o durumda solar. */
@Composable
fun MonthPill(
    label: String,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .height(44.dp)
            .softCard(CircleShape, elevation = 8.dp)
            .padding(horizontal = AppSpace.s1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillChevron(Icons.Rounded.ChevronLeft, "Önceki ay", enabled = true, onClick = onPrevious)
        AnimatedContent(
            targetState = label,
            transitionSpec = { fadeIn(tween(Motion.MEDIUM)) togetherWith fadeOut(tween(Motion.FAST)) },
            label = "monthLabel"
        ) { shown ->
            Text(
                shown,
                style = AppText.labelChip,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false
            )
        }
        PillChevron(Icons.Rounded.ChevronRight, "Sonraki ay", enabled = canGoNext, onClick = onNext)
    }
}

@Composable
private fun PillChevron(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(36.dp)
            .pressClick(enabled = enabled, haptic = true, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 0.7f else 0.2f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Ayni yil icinde yalnizca ay adi; baska yilda yil da yazilir. */
internal fun monthLabel(cursor: MonthCursor, thisMonth: MonthCursor): String =
    if (cursor.year == thisMonth.year) MonthCursor.MONTHS[cursor.month]
    else "${MonthCursor.MONTHS[cursor.month]} ${cursor.year}"

/** Tema butonu: aydinlik ve koyu arasinda gecer, tercihi kalici yazar. */
@Composable
fun ThemeButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dark = AppTheme.colors.isDark
    CircleIconButton(
        icon = if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
        description = if (dark) "Aydınlık temaya geç" else "Koyu temaya geç",
        onClick = {
            val next = if (dark) ThemeMode.LIGHT else ThemeMode.DARK
            ThemeState.mode = next
            Prefs(context).themeMode = next.name
        },
        modifier = modifier.background(Color.Transparent)
    )
}
