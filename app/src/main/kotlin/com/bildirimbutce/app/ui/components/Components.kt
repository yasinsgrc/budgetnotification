package com.bildirimbutce.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.bildirimbutce.app.ui.motion.Motion
import com.bildirimbutce.app.ui.motion.reduceMotion
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.ui.theme.LIRA
import com.bildirimbutce.app.ui.theme.withLiraFallback
import com.bildirimbutce.parser.Money

/**
 * Tek satira sigana kadar kuculen metin.
 *
 * Buyuk tutarlar ("1.400,90") buyuk yazi ayarinda iki satira kiriliyordu;
 * bir tutar asla bolunmemeli. Sigmadiginda yazi boyutu kademeli olarak iner.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    // Anahtar uzunluk: sayan tutar her karede degisir ama uzunlugu ayni kalir,
    // boylece olcek her karede sifirlanip titremez.
    var scale by remember(text.length, style) { mutableFloatStateOf(1f) }
    Text(
        text = text,
        style = style.copy(fontSize = style.fontSize * scale),
        color = color,
        maxLines = 1,
        softWrap = false,
        onTextLayout = { if (it.didOverflowWidth && scale > MIN_FIT_SCALE) scale *= 0.92f },
        modifier = modifier
    )
}

private const val MIN_FIT_SCALE = 0.4f

// ---- Butce limiti ----------------------------------------------------------

enum class BudgetLevel { OK, NEAR, OVER }

/** Limitin %80'inden itibaren "yaklasiyor". Tam sayi hesabi: kurus kaybi yok. */
const val BUDGET_NEAR_PERCENT = 80

fun budgetLevel(spentMinor: Long, limitMinor: Long): BudgetLevel = when {
    limitMinor <= 0 -> BudgetLevel.OK
    spentMinor > limitMinor -> BudgetLevel.OVER
    spentMinor * 100 >= limitMinor * BUDGET_NEAR_PERCENT -> BudgetLevel.NEAR
    else -> BudgetLevel.OK
}

/**
 * Aylik limit cubugu. Doluluk ve renk yumusak gecer: yesil -> uyari -> asim.
 * Renk tek basina bilgi tasimaz; durum alttaki metinde de yazar.
 */
@Composable
fun BudgetBar(spentMinor: Long, limitMinor: Long, modifier: Modifier = Modifier) {
    val level = budgetLevel(spentMinor, limitMinor)
    val ratio = (spentMinor.coerceAtLeast(0).toFloat() / limitMinor).coerceIn(0f, 1f)
    val still = reduceMotion()
    val fill by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(if (still) 0 else Motion.SLOW, easing = Motion.Emphasized),
        label = "budgetFill"
    )
    val color by animateColorAsState(
        targetValue = when (level) {
            BudgetLevel.OK -> AppTheme.colors.brandBright
            BudgetLevel.NEAR -> AppTheme.colors.warningBright
            BudgetLevel.OVER -> AppTheme.colors.danger
        },
        animationSpec = tween(if (still) 0 else Motion.SLOW),
        label = "budgetColor"
    )
    val status = when (level) {
        BudgetLevel.OVER -> "${Money.format(spentMinor - limitMinor)} $LIRA aşıldı"
        BudgetLevel.NEAR -> "limite yaklaştın · ${Money.format(limitMinor - spentMinor)} $LIRA kaldı"
        BudgetLevel.OK -> "${Money.format(limitMinor - spentMinor)} $LIRA kaldı"
    }

    Column(modifier.semantics(mergeDescendants = true) {}) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(AppSpace.s2)
                .clip(RoundedCornerShape(AppRadius.xs))
                .background(AppTheme.colors.surfaceMuted)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fill)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(AppRadius.xs))
                    .background(color)
            )
        }
        Spacer(Modifier.height(AppSpace.s2))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSpace.s2)) {
            Text(
                withLiraFallback(status),
                style = AppText.metaMono,
                color = if (level == BudgetLevel.OK) AppTheme.colors.onBackgroundMuted else color,
                modifier = Modifier.weight(1f)
            )
            Text(
                withLiraFallback("limit ${Money.format(limitMinor)} $LIRA"),
                style = AppText.metaMono,
                color = AppTheme.colors.onBackgroundMuted
            )
        }
    }
}

// ---- "Eklendi" rozeti ------------------------------------------------------

/** Yeni harcama yakalandiginda ustten yaylanarak inen kisa onay. */
@Composable
fun AddedPill(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) { -it } +
            scaleIn(spring(Spring.DampingRatioMediumBouncy), initialScale = 0.85f) + fadeIn(),
        exit = slideOutVertically(tween(Motion.MEDIUM)) { -it } + fadeOut(tween(Motion.MEDIUM))
    ) {
        Row(
            Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.inverseSurface)
                .padding(start = AppSpace.s2, end = AppSpace.s4, top = AppSpace.s2, bottom = AppSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpace.s2)
        ) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(AppTheme.colors.brandBright),
                contentAlignment = Alignment.Center
            ) {
                Text("✓", style = AppText.labelChip, color = Color(0xFF042219))
            }
            Text("Harcama eklendi", style = AppText.labelChip, color = MaterialTheme.colorScheme.inverseOnSurface)
        }
    }
}

// ---- Bos durum illustrasyonu -----------------------------------------------

/**
 * Bos ekranlarin cizimi: bir bildirim karti ve nabiz gibi atan zil.
 *
 * Varlik dosyasi yok, tema renkleriyle cizilir; iki temada da uyumlu kalir.
 * [muted] izin kapaliyken: zil uyari renginde ve nabiz atmaz.
 */
@Composable
fun EmptyIllustration(modifier: Modifier = Modifier, muted: Boolean = false) {
    val accent = if (muted) AppTheme.colors.warningBright else AppTheme.colors.brandBright
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline
    val ink = MaterialTheme.colorScheme.onBackground
    val still = reduceMotion()

    val loop = rememberInfiniteTransition(label = "empty")
    val pulse by loop.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = LinearOutSlowInEasing)), label = "pulse"
    )
    val drift by loop.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift"
    )

    Canvas(modifier.size(132.dp).clearAndSetSemantics { }) {
        val u = size.width / 132f
        val dy = if (still) 0f else drift * 3f * u
        fun bar(color: Color, x: Float, y: Float, w: Float, h: Float, origin: Offset) = drawRoundRect(
            color, origin + Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(h * u / 2)
        )

        drawCircle(accent.copy(alpha = 0.10f), radius = size.width * 0.47f)

        // Arkadaki kart: hafif donuk, derinlik hissi.
        rotate(-7f) {
            drawRoundRect(
                surface.copy(alpha = 0.75f), Offset(30 * u, 40 * u - dy * 0.4f), Size(74 * u, 50 * u),
                CornerRadius(11 * u)
            )
            drawRoundRect(
                outline, Offset(30 * u, 40 * u - dy * 0.4f), Size(74 * u, 50 * u),
                CornerRadius(11 * u), style = Stroke(1.2f * u)
            )
        }

        // Ondeki bildirim karti.
        val origin = Offset(24 * u, 48 * u + dy)
        val card = Size(84 * u, 52 * u)
        drawRoundRect(surface, origin, card, CornerRadius(12 * u))
        drawRoundRect(outline, origin, card, CornerRadius(12 * u), style = Stroke(1.5f * u))
        drawRoundRect(
            accent.copy(alpha = 0.2f), origin + Offset(10 * u, 10 * u), Size(15 * u, 15 * u), CornerRadius(4.5f * u)
        )
        bar(ink.copy(alpha = 0.24f), 32f, 11f, 36f, 5f, origin)
        bar(ink.copy(alpha = 0.12f), 32f, 20f, 24f, 4f, origin)
        bar(accent, 10f, 35f, 40f, 7f, origin)
        bar(ink.copy(alpha = 0.12f), 56f, 36.5f, 18f, 4f, origin)

        // Zil rozeti ve nabiz halkasi.
        val bell = Offset(103 * u, 46 * u + dy)
        if (!still && !muted) {
            drawCircle(accent.copy(alpha = (1f - pulse) * 0.35f), radius = (12f + pulse * 13f) * u, center = bell)
        }
        drawCircle(accent, radius = 12 * u, center = bell)
        drawCircle(surface, radius = 3.4f * u, center = bell)
    }
}

/** Bos durum blogu: cizim + baslik + yonlendiren kisa metin. */
@Composable
fun EmptyBlock(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false
) {
    Column(
        modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EmptyIllustration(muted = muted)
        Spacer(Modifier.height(AppSpace.s4))
        Text(title, style = AppText.titleCard, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(AppSpace.s2))
        Text(
            message,
            style = AppText.bodySmall,
            color = AppTheme.colors.onBackgroundMuted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = AppSpace.s4)
        )
    }
}
