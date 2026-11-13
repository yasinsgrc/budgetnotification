package com.bildirimbutce.app.ui.motion

import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.navigation.NavBackStackEntry
import kotlin.math.roundToLong

/**
 * Uygulamanin hareket dili: sureler, egriler ve tekrar kullanilan parcalar.
 *
 * Kural: hareket bilgi tasir (nereden geldim, ne degisti), susleme yapmaz.
 * Sureler kisa, egri "hizli basla, yumusak dur". Sistemde animasyonlar
 * kapaliysa ([reduceMotion]) her sey aninda son haline gecer.
 */
object Motion {
    const val FAST = 140
    const val MEDIUM = 260
    const val SLOW = 620

    /** Hizli cikis, yumusak inis. */
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Basilan ogenin kuculdugu oran; satirlar icin [PRESS_SCALE_ROW]. */
    const val PRESS_SCALE = 0.96f
    const val PRESS_SCALE_ROW = 0.985f
}

/** Kullanici sistem ayarindan animasyonlari kapattiysa true. */
@Composable
fun reduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

// ---- Ekran gecisleri -------------------------------------------------------

private typealias Scope = AnimatedContentTransitionScope<NavBackStackEntry>

/** Ileri gidis: yeni ekran sagdan gelir, eskisi hafifce sola cekilir. */
val pushEnter: Scope.() -> EnterTransition = {
    slideInHorizontally(tween(Motion.MEDIUM, easing = Motion.Emphasized)) { it / 5 } +
        fadeIn(tween(Motion.MEDIUM))
}
val pushExit: Scope.() -> ExitTransition = {
    slideOutHorizontally(tween(Motion.MEDIUM, easing = Motion.Emphasized)) { -it / 8 } +
        fadeOut(tween(Motion.FAST))
}

/** Geri donus: ayni hareketin tersi; kullanici geldigi yone dondugunu hisseder. */
val popEnter: Scope.() -> EnterTransition = {
    slideInHorizontally(tween(Motion.MEDIUM, easing = Motion.Emphasized)) { -it / 8 } +
        fadeIn(tween(Motion.MEDIUM))
}
val popExit: Scope.() -> ExitTransition = {
    slideOutHorizontally(tween(Motion.MEDIUM, easing = Motion.Emphasized)) { it / 5 } +
        fadeOut(tween(Motion.FAST))
}

/** Gecici gorevler (elle ekle, Pro): asagidan yukselir, asagiya iner. */
val sheetEnter: Scope.() -> EnterTransition = {
    slideInVertically(tween(Motion.MEDIUM + 60, easing = Motion.Emphasized)) { it / 6 } +
        fadeIn(tween(Motion.MEDIUM))
}
val sheetExit: Scope.() -> ExitTransition = {
    slideOutVertically(tween(Motion.MEDIUM, easing = Motion.Emphasized)) { it / 6 } +
        fadeOut(tween(Motion.FAST))
}

/** Altindaki ekran, ustune bir gorev acilirken yerinde kalip hafifce solar. */
val holdExit: Scope.() -> ExitTransition = { fadeOut(tween(Motion.MEDIUM), targetAlpha = 0.6f) }
val holdEnter: Scope.() -> EnterTransition = { fadeIn(tween(Motion.MEDIUM), initialAlpha = 0.6f) }

// ---- Sayan tutar -----------------------------------------------------------

/**
 * [target] kurusa dogru sayarak ilerleyen deger.
 *
 * Ara kareler gosterim icindir; animasyon bittiginde donen deger her zaman
 * tam olarak [target]'tir, yuvarlama birikmez.
 */
@Composable
fun countingMinor(target: Long): Long {
    if (reduceMotion()) return target
    val progress = remember { Animatable(1f) }
    var from by remember { mutableLongStateOf(0L) }
    var to by remember { mutableLongStateOf(0L) }

    LaunchedEffect(target) {
        from = from + ((to - from) * progress.value.toDouble()).roundToLong()
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, tween(Motion.SLOW, easing = Motion.Emphasized))
    }
    return if (progress.value >= 1f) to else from + ((to - from) * progress.value.toDouble()).roundToLong()
}

/**
 * Ekran acilirken (ya da [key] degisince) 0'dan 1'e bir kez ilerleyen oran.
 * Grafik cubuklari ve seritler bununla "cizilerek" gelir.
 */
@Composable
fun drawIn(key: Any? = Unit, delayMillis: Int = 0, durationMillis: Int = Motion.SLOW): Float {
    if (reduceMotion()) return 1f
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        progress.animateTo(1f, tween(durationMillis, delayMillis, Motion.Emphasized))
    }
    return progress.value
}

// ---- Dokunma tepkisi -------------------------------------------------------

/**
 * Basilma hissi veren `clickable`: oge basiliyken hafifce kuculur, birakinca
 * yaylanarak doner. [haptic] verilirse dokunusta kisa bir titresim olur -
 * yalnizca bir seyi degistiren eylemlerde (kaydet, sil, sec) kullan.
 */
fun Modifier.pressClick(
    enabled: Boolean = true,
    haptic: Boolean = false,
    scale: Float = Motion.PRESS_SCALE,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val view = LocalView.current
    val current by animateFloatAsState(
        targetValue = if (pressed && enabled) scale else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "press"
    )
    this
        .graphicsLayer { scaleX = current; scaleY = current }
        .clickable(
            interactionSource = source,
            indication = LocalIndication.current,
            enabled = enabled
        ) {
            if (haptic) view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            onClick()
        }
}
