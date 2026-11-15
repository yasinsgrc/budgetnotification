package com.bildirimbutce.app.ui.summary

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.app.ui.HomeUiState
import com.bildirimbutce.app.ui.HomeViewModel
import com.bildirimbutce.app.ui.MonthChange
import com.bildirimbutce.app.ui.MonthCursor
import com.bildirimbutce.app.ui.NewItemTracker
import com.bildirimbutce.app.ui.budget.BudgetLimits
import com.bildirimbutce.app.ui.budget.ThemeButton
import com.bildirimbutce.app.ui.components.AddedPill
import com.bildirimbutce.app.ui.components.AmountSheet
import com.bildirimbutce.app.ui.components.Badge
import com.bildirimbutce.app.ui.components.BudgetLevel
import com.bildirimbutce.app.ui.components.CardShape
import com.bildirimbutce.app.ui.components.EmptyBlock
import com.bildirimbutce.app.ui.components.ExpenseListRow
import com.bildirimbutce.app.ui.components.HeroAmount
import com.bildirimbutce.app.ui.components.Kicker
import com.bildirimbutce.app.ui.components.PrimaryButton
import com.bildirimbutce.app.ui.components.ProgressTrack
import com.bildirimbutce.app.ui.components.QuietButton
import com.bildirimbutce.app.ui.components.budgetLevel
import com.bildirimbutce.app.ui.components.softCard
import com.bildirimbutce.app.ui.motion.pressClick
import com.bildirimbutce.app.ui.signedMinor
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.ui.theme.lira
import com.bildirimbutce.app.ui.theme.liraText
import com.bildirimbutce.app.ui.theme.withLiraFallback
import com.bildirimbutce.app.util.NotificationAccess
import com.bildirimbutce.parser.TrTime
import kotlinx.coroutines.delay
import java.util.Calendar

/** Ozette gosterilen son hareket sayisi; tamami "Tümünü gör" ile acilir. */
private const val RECENT_COUNT = 5

private const val ADDED_PILL_MILLIS = 1800L

/**
 * Ozet - uygulamanin acilis sekmesi. Her zaman icinde bulunulan aya bakar:
 * siyah kartta bu ay harcanan, altinda butce durumu ve son hareketler.
 */
@Composable
fun SummaryScreen(
    viewModel: HomeViewModel,
    permissionGranted: Boolean,
    onAddExpense: () -> Unit,
    onAllTransactions: () -> Unit,
    onEdit: (ExpenseEntity) -> Unit
) {
    val state by viewModel.current.collectAsStateWithLifecycle()
    val month by viewModel.thisMonth.collectAsStateWithLifecycle()
    val limits by viewModel.limits.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editingBudget by remember { mutableStateOf(false) }

    // Canli yakalanan harcama: satir yukaridan yaylanarak gelir, ustte kisa
    // bir onay belirir. Ilk yukleme "yeni" sayilmaz.
    val tracker = remember(month) { NewItemTracker() }
    val freshIds = tracker.update(state.expenses.map { it.id })
    var showAdded by remember { mutableStateOf(false) }
    val view = LocalView.current
    LaunchedEffect(tracker.generation) {
        if (tracker.generation == 0) return@LaunchedEffect
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        showAdded = true
        delay(ADDED_PILL_MILLIS)
        showAdded = false
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Menu + yuzen "+" butonu: liste sonuna kaydirildiginda son
                // satirin tutari butonun altinda kalmasin.
                .padding(bottom = AppSpace.navClearance + 64.dp)
        ) {
            Header()
            Column(
                Modifier.padding(horizontal = AppSpace.screen),
                verticalArrangement = Arrangement.spacedBy(AppSpace.s4)
            ) {
                HeroCard(state, month)
                if (!permissionGranted) {
                    PermissionCard(onGrant = { context.startActivity(NotificationAccess.settingsIntent()) })
                }
                BudgetCard(state, month, limits, onSetBudget = { editingBudget = true })
                RecentActivity(
                    expenses = state.expenses,
                    freshIds = freshIds,
                    permissionGranted = permissionGranted,
                    onAll = onAllTransactions,
                    onEdit = onEdit,
                    onAdd = onAddExpense
                )
            }
        }

        AddButton(
            onClick = onAddExpense,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = AppSpace.screen, bottom = AppSpace.navClearance - AppSpace.s2)
        )

        AddedPill(
            visible = showAdded,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = AppSpace.s3)
        )
    }

    if (editingBudget) {
        AmountSheet(
            title = "Aylık bütçe",
            description = "Bir ayda harcamak istediğin toplam tutar. Kalan tutar ve uyarılar buna göre hesaplanır.",
            currentMinor = limits.monthlyMinor,
            onDismiss = { editingBudget = false },
            onSave = { viewModel.setMonthlyLimit(it); editingBudget = false }
        )
    }
}

@Composable
private fun Header() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpace.screen, vertical = AppSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(AppTheme.colors.accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Wallet, contentDescription = null, tint = AppTheme.colors.onAccent, modifier = Modifier.size(22.dp))
        }
        Text(
            "Bildirim Bütçe",
            style = AppText.sectionTitle.copy(fontSize = AppText.titleCard.fontSize),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        ThemeButton()
    }
}

/** Siyah kahraman kart: bu ay harcanan, gecen aya gore degisim, bugun. */
@Composable
private fun HeroCard(state: HomeUiState, month: MonthCursor) {
    val colors = AppTheme.colors
    val now = System.currentTimeMillis()
    val todayMinor = remember(state.expenses) { state.expenses.todayTotalMinor(now) }

    Column(
        Modifier
            .fillMaxWidth()
            .softCard(RoundedCornerShape(AppRadius.xl), color = colors.hero, elevation = 18.dp)
            .padding(AppSpace.s5)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Kicker("Bu ay harcanan", color = colors.onHeroMuted, modifier = Modifier.weight(1f))
            Badge(
                MonthCursor.MONTHS[month.month],
                container = colors.onHero.copy(alpha = 0.14f),
                content = colors.onHero
            )
        }
        Spacer(Modifier.height(AppSpace.s3))
        HeroAmount(state.totalMinor, AppText.displayAmount.copy(fontSize = AppText.displayAmount.fontSize * 0.88f), colors.onHero)
        Spacer(Modifier.height(AppSpace.s2))
        state.change?.let { ChangeBadge(it) }
        Spacer(Modifier.height(AppSpace.s5))
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)) {
            HeroStat("Bugün", lira(todayMinor), Modifier.weight(1f))
            HeroStat("İşlem", "${state.expenses.size}", Modifier.weight(1f))
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(AppRadius.md))
            .background(colors.onHero.copy(alpha = 0.10f))
            .padding(horizontal = AppSpace.s4, vertical = AppSpace.s3)
    ) {
        Text(label, style = AppText.bodySmall, color = colors.onHeroMuted, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(withLiraFallback(value), style = AppText.amountCard, color = colors.onHero, maxLines = 1)
    }
}

/**
 * "↓ %12 geçen aya göre". Karsilastirma, ay bitmemisken gecen ayin ayni
 * gunune kadar kisilidir; tam cumleyi ekran okuyucu soyler.
 */
@Composable
fun ChangeBadge(change: MonthChange, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val direction = if (change.increased) "daha fazla" else "daha az"
    val reference = change.comparedDays?.let { "geçen ayın ilk $it gününe" } ?: "geçen aya"
    Badge(
        text = "%${change.percent} geçen aya göre",
        container = colors.onHero.copy(alpha = 0.14f),
        content = colors.onHero,
        icon = if (change.increased) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
        modifier = modifier.semantics {
            contentDescription = "$reference göre %${change.percent} $direction harcadın"
        }
    )
}

/** Bu ayin butce karti: durum rozeti, ilerleme cubugu, kalan tutar. */
@Composable
private fun BudgetCard(
    state: HomeUiState,
    month: MonthCursor,
    limits: BudgetLimits,
    onSetBudget: () -> Unit
) {
    val colors = AppTheme.colors
    val limit = limits.monthlyMinor
    val spent = state.totalMinor
    Column(
        Modifier
            .fillMaxWidth()
            .softCard(CardShape)
            .pressClick(onClick = onSetBudget)
            .padding(AppSpace.s5)
    ) {
        if (limit <= 0) {
            Text(
                "${MonthCursor.MONTHS[month.month]} bütçesi",
                style = AppText.bodyLarge,
                color = colors.onBackgroundMuted
            )
            Spacer(Modifier.height(AppSpace.s2))
            Text(
                "Aylık bir bütçe belirle; ne kadar harcayabileceğini her an gör.",
                style = AppText.body,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(AppSpace.s4))
            PrimaryButton("Bütçe belirle", onClick = onSetBudget)
            return@Column
        }

        val level = budgetLevel(spent, limit)
        // Limite yaklasinca cubuk ve rozet yumusakca uyari tonuna gecer.
        val tone by animateColorAsState(
            when (level) {
                BudgetLevel.OK -> colors.accent
                BudgetLevel.NEAR -> colors.warningBright
                BudgetLevel.OVER -> colors.danger
            },
            tween(600),
            label = "budgetTone"
        )
        val badgeTone by animateColorAsState(
            when (level) {
                BudgetLevel.OK -> colors.refund
                BudgetLevel.NEAR -> colors.warning
                BudgetLevel.OVER -> colors.danger
            },
            tween(600),
            label = "badgeTone"
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${MonthCursor.MONTHS[month.month]} bütçesi",
                style = AppText.bodyLarge,
                color = colors.onBackgroundMuted,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Badge(
                when (level) {
                    BudgetLevel.OK -> "Yolunda"
                    BudgetLevel.NEAR -> "Dikkat"
                    BudgetLevel.OVER -> "Aşıldı"
                },
                container = badgeTone.copy(alpha = 0.14f),
                content = badgeTone
            )
        }
        Spacer(Modifier.height(AppSpace.s3))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                liraText(spent),
                style = AppText.amountMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Spacer(Modifier.width(AppSpace.s2))
            Text(
                withLiraFallback("/ ${lira(limit)}"),
                style = AppText.body,
                color = colors.onBackgroundMuted,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text(
                withLiraFallback(
                    if (spent > limit) "${lira(spent - limit)} aşıldı" else "${lira(limit - spent)} kaldı"
                ),
                style = AppText.labelChip,
                color = if (level == BudgetLevel.OVER) colors.danger else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }
        Spacer(Modifier.height(AppSpace.s3))
        ProgressTrack(fraction = spent.coerceAtLeast(0).toFloat() / limit, color = tone)
    }
}

@Composable
private fun RecentActivity(
    expenses: List<ExpenseEntity>,
    freshIds: Set<Long>,
    permissionGranted: Boolean,
    onAll: () -> Unit,
    onEdit: (ExpenseEntity) -> Unit,
    onAdd: () -> Unit
) {
    Column {
        Row(Modifier.padding(vertical = AppSpace.s1), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Son hareketler",
                style = AppText.sectionTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (expenses.isNotEmpty()) {
                Text(
                    "Tümünü gör",
                    style = AppText.labelChip,
                    color = AppTheme.colors.accent,
                    modifier = Modifier
                        .pressClick(onClick = onAll)
                        .padding(vertical = AppSpace.s2)
                )
            }
        }
        Spacer(Modifier.height(AppSpace.s2))
        if (expenses.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .softCard(CardShape)
                    .padding(horizontal = AppSpace.s5, vertical = AppSpace.s6),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyBlock(
                    title = if (permissionGranted) "İlk harcamanı bekliyorum" else "Henüz kayıt yok",
                    message = if (permissionGranted) {
                        "Kartını kullandığında harcaman saniyeler içinde burada belirecek. Beklemek istemezsen elle de ekleyebilirsin."
                    } else {
                        "Bildirim erişimi verince harcamaların kendiliğinden listelenir. O zamana kadar elle ekleyebilirsin."
                    },
                    muted = !permissionGranted
                )
                Spacer(Modifier.height(AppSpace.s4))
                QuietButton("Elle harcama ekle", onClick = onAdd)
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .softCard(CardShape)
                    .padding(vertical = AppSpace.s2)
            ) {
                expenses.take(RECENT_COUNT).forEach { expense ->
                    key(expense.id) {
                        FreshRow(isNew = expense.id in freshIds) {
                            ExpenseListRow(expense, onClick = { onEdit(expense) })
                        }
                    }
                }
            }
        }
    }
}

/** Yeni yakalanan satir yukaridan yaylanarak iner, zemini bir an vurguyla parlar. */
@Composable
private fun FreshRow(isNew: Boolean, content: @Composable () -> Unit) {
    val appear = remember { Animatable(if (isNew) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (appear.value < 1f) appear.animateTo(1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow))
    }
    val flash = AppTheme.colors.accent
    Box(
        Modifier
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * -28.dp.toPx()
            }
            .background(flash.copy(alpha = (1f - appear.value).coerceIn(0f, 1f) * 0.16f))
    ) { content() }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .softCard(CardShape, color = colors.warningBright.copy(alpha = if (colors.isDark) 0.16f else 0.18f), elevation = 0.dp)
            .padding(AppSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.warningBright),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = colors.onWarningBright, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("Bildirim erişimi kapalı", style = AppText.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(
                "Harcamalar otomatik yakalanamıyor.",
                style = AppText.bodySmall,
                color = colors.onBackgroundMuted
            )
        }
        Box(
            Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onBackground)
                .pressClick(onClick = onGrant)
                .padding(horizontal = AppSpace.s4, vertical = AppSpace.s3)
        ) {
            Text("İzin ver", style = AppText.labelChip, color = MaterialTheme.colorScheme.background, maxLines = 1)
        }
    }
}

/** Elle harcama ekleme: menunun hemen ustunde yuzen yuvarlak buton. */
@Composable
private fun AddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(56.dp)
            .softCard(RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.onBackground, elevation = 14.dp)
            .pressClick(haptic = true, onClick = onClick)
            .semantics { contentDescription = "Elle harcama ekle" },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.background, modifier = Modifier.size(26.dp))
    }
}

/** Bugunun (Turkiye saati) net harcamasi; iade dusulur. */
internal fun List<ExpenseEntity>.todayTotalMinor(now: Long): Long {
    fun dayKey(millis: Long) = TrTime.calendar().apply { timeInMillis = millis }
        .let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }
    val today = dayKey(now)
    return filter { dayKey(it.occurredAt) == today }.sumOf { it.signedMinor() }
}
