package com.bildirimbutce.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.app.ui.motion.Motion
import com.bildirimbutce.app.ui.motion.countingMinor
import com.bildirimbutce.app.ui.motion.drawIn
import com.bildirimbutce.app.ui.motion.pressClick
import com.bildirimbutce.app.ui.motion.reduceMotion
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.ui.theme.LIRA
import com.bildirimbutce.app.ui.theme.icon
import com.bildirimbutce.app.ui.theme.liraText
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.Money
import com.bildirimbutce.parser.TrTime
import com.bildirimbutce.parser.TxKind
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/*
 * Tasarim v3'un ortak parcalari. Ekranlar kartini, rozetini, cubugunu buradan
 * alir; ayni oge iki ekranda iki farkli gorunmesin diye tek yerde duruyor.
 */

internal val TURKISH = Locale("tr", "TR")

// ---- Kart zemini -----------------------------------------------------------

/**
 * Yumusak golgeli, yuvarlak koseli kart zemini.
 *
 * Koyu temada golge gorunmez; kartin zeminden ayrilmasini ince bir kenarlik
 * tasir. Golge rengi sicak ve cok soluk - kart "yuzuyor" hissi versin, cerceve
 * gibi durmasin.
 */
fun Modifier.softCard(
    shape: Shape,
    color: Color? = null,
    elevation: Dp = 16.dp
): Modifier = composed {
    val colors = AppTheme.colors
    val fill = color ?: MaterialTheme.colorScheme.surface
    val outer = if (colors.isDark) {
        border(1.dp, MaterialTheme.colorScheme.outline, shape)
    } else {
        shadow(elevation, shape, clip = false, ambientColor = colors.shadow, spotColor = colors.shadow)
    }
    outer.clip(shape).background(fill)
}

val CardShape = RoundedCornerShape(AppRadius.lg)

// ---- Dev rakam -------------------------------------------------------------

/**
 * Buyuk tutarin yazimi: simge ve kurus kucuk ve yukarida, lira kismi dev.
 * "₺760⁰⁰" - kurus her zaman iki hane, hicbir sey yuvarlanmaz.
 *
 * ₺ sistem fontuna dusuyor (bkz. `Lira.kt`); rakamlar tabular kaliyor ki
 * sayarken titremesin.
 */
fun heroAmountText(minor: Long): AnnotatedString = buildAnnotatedString {
    val formatted = Money.format(abs(minor))
    if (minor < 0) append("−")
    withStyle(
        SpanStyle(
            fontSize = 0.44.em,
            baselineShift = BaselineShift(0.36f),
            fontFamily = FontFamily.Default,
            letterSpacing = 0.em
        )
    ) { append(LIRA) }
    // Binlik noktasi tabular genislikten cikarilir: `tnum` noktayi da rakam
    // genisligine cektigi icin "8 . 842" gibi acik duruyordu.
    formatted.substringBefore(',').forEach { ch ->
        if (ch == '.') withStyle(SpanStyle(fontFeatureSettings = "pnum")) { append(ch) } else append(ch)
    }
    withStyle(SpanStyle(fontSize = 0.38.em, baselineShift = BaselineShift(0.43f), letterSpacing = 0.em)) {
        append(formatted.substringAfter(','))
    }
}

/** Sayarak degisen, tek satira sigan dev tutar. */
@Composable
fun HeroAmount(
    minor: Long,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val shown = countingMinor(minor)
    FitText(
        text = heroAmountText(shown),
        style = style,
        color = color,
        modifier = modifier.semantics { contentDescription = "${Money.format(minor)} lira" }
    )
}

// ---- Kucuk parcalar --------------------------------------------------------

/** Aralikli, buyuk harfli kucuk etiket: "HARCANABİLİR TUTAR". */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, color: Color = AppTheme.colors.onBackgroundMuted) {
    Text(text.uppercase(TURKISH), style = AppText.kicker, color = color, modifier = modifier, maxLines = 1)
}

@Composable
fun Badge(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(13.dp))
        Text(text, style = AppText.badge, color = content, maxLines = 1, softWrap = false)
    }
}

/** Yuvarlak koseli kutu icinde ikon: kategori ikonlari, ayar satirlari. */
@Composable
fun IconBubble(
    icon: ImageVector,
    tint: Color,
    background: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** Beyaz, yuvarlak, hafif golgeli ikon dugmesi: tema, geri, kapat. */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier
            .size(44.dp)
            .softCard(CircleShape, elevation = 8.dp)
            .pressClick(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 0.85f else 0.25f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Alt ekranlarin ust cubugu: geri + baslik. */
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpace.screen, vertical = AppSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Geri", onBack)
        Text(
            title,
            style = AppText.sectionTitle,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing()
    }
}

/** Birincil eylem: vurgu renginde dolu buton. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val colors = AppTheme.colors
    Row(
        modifier
            .clip(RoundedCornerShape(AppRadius.md))
            .background(if (enabled) colors.accent else colors.surfaceMuted)
            .pressClick(enabled = enabled, haptic = true, onClick = onClick)
            .padding(horizontal = AppSpace.s5, vertical = AppSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s2, Alignment.CenterHorizontally)
    ) {
        val content = if (enabled) colors.onAccent else colors.onBackgroundMuted
        if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(text, style = AppText.labelButton, color = content, maxLines = 1)
    }
}

/** Ikincil eylem: zemine yakin, sakin buton. */
@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified
) {
    Box(
        modifier
            .clip(RoundedCornerShape(AppRadius.md))
            .background(AppTheme.colors.surfaceMuted)
            .pressClick(onClick = onClick)
            .padding(horizontal = AppSpace.s5, vertical = AppSpace.s4),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = AppText.labelButton,
            color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onBackground else color,
            maxLines = 1
        )
    }
}

// ---- Cubuklar --------------------------------------------------------------

/**
 * Tek renkli ilerleme cubugu. Soldan dolarak gelir; renk degisince (limite
 * yaklasma) yumusakca gecer.
 */
@Composable
fun ProgressTrack(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    track: Color = AppTheme.colors.surfaceMuted,
    height: Dp = 10.dp
) {
    val still = reduceMotion()
    val reveal = drawIn()
    val fill by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(if (still) 0 else Motion.SLOW, easing = Motion.Emphasized),
        label = "fill"
    )
    val shown by animateColorAsState(color, tween(if (still) 0 else Motion.SLOW), label = "fillColor")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxWidth((fill * reveal).coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .background(shown)
        )
    }
}

/** Bolmeli cubugun bir dilimi: renk + butunun icindeki payi (0..1). */
data class BarSegment(val color: Color, val fraction: Float)

/**
 * Kategorilere bolunmus tek cubuk. Dilimlerin toplami 1'den kucukse kalan
 * kisim soluk zeminle cizilir ("harcanmamis butce").
 *
 * Canvas'ta ciziliyor: agirlikli `Row` cok kucuk dilimleri sifira yuvarliyor,
 * burada her dilime en az bir "gorunur" genislik verilebiliyor.
 */
@Composable
fun SegmentedBar(
    segments: List<BarSegment>,
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    revealKey: Any? = Unit
) {
    val reveal = drawIn(revealKey, durationMillis = Motion.SLOW + 200)
    val track = AppTheme.colors.surfaceMuted
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .clearAndSetSemantics { }
    ) {
        val gap = 3.dp.toPx()
        val radius = CornerRadius(size.height * 0.38f)
        val minWidth = size.height * 0.8f
        val visible = segments.filter { it.fraction > 0f }
        val used = visible.sumOf { it.fraction.toDouble() }.toFloat().coerceAtMost(1f)
        val hasRest = used < 0.995f
        val gaps = gap * ((visible.size + if (hasRest) 1 else 0) - 1).coerceAtLeast(0)
        val drawable = (size.width - gaps).coerceAtLeast(0f)
        // Once ham genislikler; minimumun altinda kalanlar yukari cekilir,
        // fazlalik en genis dilimden alinir ki toplam tasmasin.
        val widths = visible
            .map { (it.fraction.coerceAtMost(1f) * drawable).coerceAtLeast(minWidth) }
            .toMutableList()
        val rest = if (hasRest) ((1f - used) * drawable).coerceAtLeast(minWidth) else 0f
        val overflow = widths.sum() + rest - drawable
        if (overflow > 0f && widths.isNotEmpty()) {
            val widest = widths.indices.maxByOrNull { widths[it] }!!
            widths[widest] = (widths[widest] - overflow).coerceAtLeast(minWidth)
        }
        clipRect(right = size.width * reveal) {
            var x = 0f
            visible.forEachIndexed { index, segment ->
                drawRoundRect(segment.color, Offset(x, 0f), Size(widths[index], size.height), radius)
                x += widths[index] + gap
            }
            if (hasRest) {
                drawRoundRect(track, Offset(x, 0f), Size((size.width - x).coerceAtLeast(0f), size.height), radius)
            }
        }
    }
}

// ---- Secmeli kontrol -------------------------------------------------------

/** "Hafta / Ay / Yıl" gibi secmeli kontrol; secili kutu kayarak gecer. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    BoxWithConstraints(
        modifier
            .height(38.dp)
            .clip(RoundedCornerShape(AppRadius.sm))
            .background(AppTheme.colors.surfaceMuted)
            .padding(3.dp)
    ) {
        val cell = maxWidth / options.size
        val x by animateDpAsState(
            cell * selected,
            spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
            label = "segment"
        )
        Box(
            Modifier
                .offset(x = x)
                .width(cell)
                .fillMaxHeight()
                .softCard(RoundedCornerShape(AppRadius.sm - 3.dp), elevation = 3.dp)
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val active = index == selected
                val color by animateColorAsState(
                    if (active) MaterialTheme.colorScheme.onBackground else AppTheme.colors.onBackgroundMuted,
                    label = "segmentText"
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!active) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSelect(index)
                            }
                        }
                        .semantics { role = Role.Tab; this.selected = active },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, style = AppText.labelChip, color = color, maxLines = 1)
                }
            }
        }
    }
}

// ---- Yuzen alt menu --------------------------------------------------------

data class NavItem(val icon: ImageVector, val label: String)

/**
 * Yuzen, yuvarlak koseli alt menu. Secili sekme vurgu renginde dolgulu bir
 * kare icinde; kare bir sekmeden digerine yaylanarak kayar.
 */
@Composable
fun FloatingNavBar(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val colors = AppTheme.colors
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(72.dp)
            .softCard(RoundedCornerShape(AppRadius.xl), elevation = 20.dp)
            .padding(horizontal = 10.dp)
    ) {
        val cell = maxWidth / items.size
        val pill = 52.dp
        val x by animateDpAsState(
            cell * selected + (cell - pill) / 2,
            spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
            label = "navPill"
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = x)
                .size(pill)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.accent)
        )
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                val active = index == selected
                val tint by animateColorAsState(
                    if (active) colors.onAccent else colors.onBackgroundMuted,
                    tween(Motion.MEDIUM),
                    label = "navTint"
                )
                val scale by animateFloatAsState(
                    if (active) 1.08f else 1f,
                    spring(Spring.DampingRatioMediumBouncy),
                    label = "navScale"
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!active) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSelect(index)
                            }
                        }
                        .semantics {
                            role = Role.Tab
                            this.selected = active
                            contentDescription = item.label
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        item.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                    )
                }
            }
        }
    }
}

// ---- Form parcalari --------------------------------------------------------

/**
 * Kategori secim cipi. Secili cip kategorinin kendi renginde dolar; boylece
 * formda secilen renk, listede gorulecek renkle ayni olur.
 */
@Composable
fun CategoryChip(category: Category, selected: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val fill by animateColorAsState(
        if (selected) colors.categoryColor(category) else colors.surfaceMuted,
        tween(Motion.MEDIUM),
        label = "chipFill"
    )
    val content by animateColorAsState(
        if (selected) Color.White else MaterialTheme.colorScheme.onBackground,
        tween(Motion.MEDIUM),
        label = "chipContent"
    )
    Row(
        Modifier
            .clip(CircleShape)
            .background(fill)
            .pressClick(haptic = true, onClick = onClick)
            .semantics { role = Role.RadioButton; this.selected = selected }
            .padding(start = AppSpace.s3, end = AppSpace.s4, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            category.icon,
            contentDescription = null,
            tint = if (selected) Color.White else colors.categoryColor(category),
            modifier = Modifier.size(18.dp)
        )
        Text(category.label, style = AppText.labelChip, color = content, maxLines = 1)
    }
}

/** Formlardaki metin kutularinin ortak renkleri: soluk dolgu, cizgisiz. */
@Composable
fun appFieldColors() = androidx.compose.material3.TextFieldDefaults.colors(
    focusedContainerColor = AppTheme.colors.surfaceMuted,
    unfocusedContainerColor = AppTheme.colors.surfaceMuted,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    cursorColor = AppTheme.colors.accent
)

// ---- Sirali giris ----------------------------------------------------------

/**
 * Icerigi hafif gecikmeyle asagidan kaydirarak getirir; [index] buyudukce
 * gecikme artar, kartlar sirayla dizilir. [key] degisince yeniden oynar.
 */
@Composable
fun StaggerIn(
    index: Int,
    modifier: Modifier = Modifier,
    key: Any? = Unit,
    content: @Composable () -> Unit
) {
    val progress = drawIn(key, delayMillis = 55 * index.coerceAtMost(8), durationMillis = Motion.MEDIUM + 200)
    Box(
        modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 28.dp.toPx()
        }
    ) { content() }
}

// ---- Islem satiri ----------------------------------------------------------

/**
 * Bir harcama satiri: kategori ikonu, isyeri, "Market · 18:42", tutar.
 *
 * Iade arti isaretli ve yesil; harcama eksi isaretli. Isyeri okunamadiysa
 * satir "dokun ve düzelt" der - sessizce "Diger"e gomulmez.
 */
@Composable
fun ExpenseListRow(
    expense: ExpenseEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis()
) {
    val colors = AppTheme.colors
    val category = Category.from(expense.category)
    val isRefund = expense.kind == TxKind.REFUND.name
    val isUnknown = expense.merchant == null

    Row(
        modifier
            .fillMaxWidth()
            .pressClick(scale = Motion.PRESS_SCALE_ROW, onClick = onClick)
            .padding(horizontal = AppSpace.s4, vertical = AppSpace.s3),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(
            icon = category.icon,
            tint = if (isUnknown) colors.warning else colors.categoryColor(category),
            background = if (isUnknown) colors.warningBright.copy(alpha = 0.16f) else colors.categoryTint(category)
        )
        Spacer(Modifier.width(AppSpace.s3))
        Column(Modifier.weight(1f)) {
            Text(
                expense.merchant ?: "Bilinmeyen işyeri",
                style = AppText.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                (if (isUnknown) "Dokun ve düzelt" else category.label) + " · " + friendlyTime(expense.occurredAt, now),
                style = AppText.bodySmall,
                color = if (isUnknown) colors.warning else colors.onBackgroundMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(AppSpace.s2))
        Text(
            expenseAmountText(expense, isRefund),
            style = AppText.amountRow,
            color = if (isRefund) colors.refund else MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
    }
}

/** "−₺63,20", "+₺45,00"; TL disi kayitlarda para birimi oldugu gibi yazilir. */
private fun expenseAmountText(expense: ExpenseEntity, isRefund: Boolean): AnnotatedString =
    if (expense.currency == "TL") {
        if (isRefund) AnnotatedString("+") + liraText(expense.amountMinor, trimZero = false)
        else liraText(-expense.amountMinor, trimZero = false)
    } else {
        AnnotatedString((if (isRefund) "+" else "−") + Money.format(expense.amountMinor) + " " + expense.currency)
    }

/** "18:42" (bugun), "Dün", "12 Kas" - hepsi Turkiye saatiyle. */
internal fun friendlyTime(millis: Long, now: Long): String {
    fun Calendar.dayKey() = get(Calendar.YEAR) * 1000 + get(Calendar.DAY_OF_YEAR)
    val then = TrTime.calendar().apply { timeInMillis = millis }
    val today = TrTime.calendar().apply { timeInMillis = now }
    val yesterday = TrTime.calendar().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, -1) }
    return when (then.dayKey()) {
        today.dayKey() -> timeFormat.format(Date(millis))
        yesterday.dayKey() -> "Dün"
        else -> dayFormat.format(Date(millis))
    }
}

/** Grafik etiketi icin kisa tutar: "₺42", "₺1,2B". Yalnizca gorsel ozet. */
fun liraCompact(minor: Long): String {
    val whole = (abs(minor) + 50) / 100
    val sign = if (minor < 0) "−" else ""
    return when {
        whole >= 1_000_000 -> "$sign$LIRA${whole / 1_000_000},${(whole % 1_000_000) / 100_000}Mn"
        whole >= 10_000 -> "$sign$LIRA${(whole + 500) / 1000}B"
        whole >= 1_000 -> "$sign$LIRA${whole / 1000},${(whole % 1000) / 100}B"
        else -> "$sign$LIRA$whole"
    }
}

private val timeFormat = SimpleDateFormat("HH:mm", TURKISH).apply { timeZone = TrTime.ZONE }
private val dayFormat = SimpleDateFormat("d MMM", TURKISH).apply { timeZone = TrTime.ZONE }
