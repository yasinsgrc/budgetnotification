package com.bildirimbutce.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bildirimbutce.parser.Category

/**
 * Tasarim token'lari (v3 - aydinlik kimlik).
 *
 * Ana kimlik aydinlik tema: kirik beyaz zemin, beyaz kartlar, tek sicak vurgu
 * (mercan). Koyu tema ayni rolleri koyu zeminle tasir.
 *
 * DIKKAT - dynamicColor kasitli olarak YOK.
 * Android 12+ cihazlarda dinamik renk acik olsaydi asagidaki paletin hicbiri
 * gorunmezdi; sistem duvar kagidindan renk uretirdi. Marka kimligi ve kategori
 * renkleri bu uygulamanin okunabilirliginin parcasi oldugu icin devre disi.
 */

// --- Vurgu (iki temada da ayni) ---
private val Accent = Color(0xFFFF6A45)
private val OnAccent = Color(0xFFFFFFFF)

// --- Acik tema ---
private val BackgroundLight = Color(0xFFF5F4F1)
private val SurfaceLight = Color(0xFFFFFFFF)
private val SurfaceMutedLight = Color(0xFFECEAE5)
private val OnBackgroundLight = Color(0xFF0F0F11)
private val OnBackgroundMutedLight = Color(0xFF7D7A73)
private val OutlineLight = Color(0xFFE6E3DD)

// --- Koyu tema ---
private val BackgroundDark = Color(0xFF0E0E10)
private val SurfaceDark = Color(0xFF1A1A1D)
private val SurfaceMutedDark = Color(0xFF28282C)
private val OnBackgroundDark = Color(0xFFF5F4F1)
private val OnBackgroundMutedDark = Color(0xFF9B988F)
private val OutlineDark = Color(0x1FF5F4F1)
private val ScrimDark = Color(0x8C000000)

/**
 * Material 3 semasinda karsiligi olmayan, uygulamaya ozgu roller.
 */
data class AppColors(
    /** Tek vurgu rengi: secili sekme, one cikan cubuk, birincil buton. */
    val accent: Color,
    val onAccent: Color,
    /** Vurgunun soluk zemini: motive edici mesaj karti, yumusak rozetler. */
    val accentSoft: Color,
    val surfaceMuted: Color,
    val onBackgroundMuted: Color,
    /** Siyah kahraman kart (bakiye, "bu ay harcanan"). Iki temada da koyu. */
    val hero: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val refund: Color,
    val warning: Color,
    val warningBright: Color,
    val onWarningBright: Color,
    val danger: Color,
    /** Kartlarin yumusak golgesi; koyu temada golge gorunmedigi icin seffaf. */
    val shadow: Color,
    val isDark: Boolean
) {
    /** Kategori rengi - iki temada da ayni, her ekranda ayni. */
    fun categoryColor(category: Category): Color = Color(category.colorArgb)

    /** Kategori renginin soluk zemini: ikon kutulari, islem satirlari. */
    fun categoryTint(category: Category): Color =
        categoryColor(category).copy(alpha = if (isDark) 0.22f else 0.14f)

    fun categoryTintBorder(category: Category): Color = categoryColor(category).copy(alpha = 0.22f)
}

private val LightAppColors = AppColors(
    accent = Accent,
    onAccent = OnAccent,
    accentSoft = Color(0xFFFFE6DE),
    surfaceMuted = SurfaceMutedLight,
    onBackgroundMuted = OnBackgroundMutedLight,
    hero = Color(0xFF0B0B0D),
    onHero = Color(0xFFFFFFFF),
    onHeroMuted = Color(0xB3FFFFFF),
    refund = Color(0xFF12996B),
    warning = Color(0xFFB8730A),
    warningBright = Color(0xFFF5A524),
    onWarningBright = Color(0xFF2B1A00),
    danger = Color(0xFFD9342B),
    shadow = Color(0x14201A12),
    isDark = false
)

private val DarkAppColors = AppColors(
    accent = Accent,
    onAccent = OnAccent,
    accentSoft = Color(0xFF3A211A),
    surfaceMuted = SurfaceMutedDark,
    onBackgroundMuted = OnBackgroundMutedDark,
    // Koyu zeminde saf siyah kart kaybolurdu; bir kademe acik ve kenarlikli.
    hero = Color(0xFF202024),
    onHero = Color(0xFFFFFFFF),
    onHeroMuted = Color(0xB3FFFFFF),
    refund = Color(0xFF3DD9A0),
    warning = Color(0xFFFFB020),
    warningBright = Color(0xFFF5A524),
    onWarningBright = Color(0xFF2B1A00),
    danger = Color(0xFFFF6B5A),
    shadow = Color.Transparent,
    isDark = true
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

/**
 * Container renkleri acikca geciliyor: varsayilan birakilsalardi M3'un mor
 * baseline'i sizardi.
 */
private val LightScheme = lightColorScheme(
    primary = Accent,
    onPrimary = OnAccent,
    primaryContainer = Color(0xFFFFE6DE),
    onPrimaryContainer = Color(0xFF3A1206),
    secondary = OnBackgroundLight,
    onSecondary = SurfaceLight,
    secondaryContainer = SurfaceMutedLight,
    onSecondaryContainer = OnBackgroundLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnBackgroundLight,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = OnBackgroundMutedLight,
    surfaceContainer = SurfaceLight,
    surfaceContainerHigh = SurfaceLight,
    surfaceContainerLow = SurfaceLight,
    outline = OutlineLight,
    outlineVariant = OutlineLight,
    inverseSurface = OnBackgroundLight,
    inverseOnSurface = BackgroundLight,
    error = Color(0xFFD9342B),
    onError = Color(0xFFFFFFFF)
)

private val DarkScheme = darkColorScheme(
    primary = Accent,
    onPrimary = OnAccent,
    primaryContainer = Color(0xFF3A211A),
    onPrimaryContainer = Color(0xFFFFD9CE),
    secondary = OnBackgroundDark,
    onSecondary = BackgroundDark,
    secondaryContainer = SurfaceMutedDark,
    onSecondaryContainer = OnBackgroundDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnBackgroundDark,
    surfaceVariant = SurfaceMutedDark,
    onSurfaceVariant = OnBackgroundMutedDark,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = SurfaceDark,
    surfaceContainerLow = SurfaceDark,
    outline = OutlineDark,
    outlineVariant = OutlineDark,
    inverseSurface = OnBackgroundDark,
    inverseOnSurface = BackgroundDark,
    scrim = ScrimDark,
    error = Color(0xFFFF6B5A),
    onError = Color(0xFF2B0703)
)

/** Kose yaricaplari. Kartlar belirgin yuvarlak: tasarimin sicakligi buradan. */
object AppRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 30.dp
    val sheet = 32.dp
}

/** Aralik olcegi. s5 (20dp) ekran kenar boslugudur. */
object AppSpace {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 26.dp
    val s8 = 34.dp

    /** Ekran kenar boslugu. */
    val screen = 20.dp

    /** Yuzen alt menunun kapladigi yukseklik; listelerin alt dolgusu. */
    val navClearance = 112.dp
}

/**
 * Kesikli kenarlik. Compose'un `border` modifier'i yalnizca duz cizgi cizer;
 * tasarimdaki tek `1px dashed` ogesi (bos durum karti) bu yuzden Canvas'a
 * dusuyor.
 *
 * Cizgi ICERI yaslaniyor. `Stroke` yolun uzerine ORTALANIR: kaydirilmasaydi
 * yarisi disarida kalirdi ve ustteki `clip` onu keserdi - kenarlik yer yer
 * yariya inmis gibi gorunurdu. Yaricap da ayni miktarda kuculuyor, yoksa kose
 * kaydirilmis dikdortgenle es merkezli olmaz, cizgi kosede kalinlasirdi.
 *
 * Cizgi/bosluk uzunlugu tasarimdan GELMIYOR: CSS'te `dashed` deseninin olcusu
 * tanimsizdir, tarayiciya birakilmistir - aktarilacak bir sayi yok. Cizgi
 * bosluktan uzun secildi; esit olsalardi 1dp kalinlikta noktali kenarliktan
 * ayirt edilemezdi.
 */
fun Modifier.dashedBorder(
    color: Color,
    cornerRadius: Dp,
    width: Dp = 1.dp,
    dash: Dp = 6.dp,
    gap: Dp = 4.dp
): Modifier = drawBehind {
    val stroke = width.toPx()
    val radius = insetCornerRadius(cornerRadius.toPx(), stroke)
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx()))
        )
    )
}

/**
 * Yaricap, cizgi iceri yaslandiginda ayni miktarda kuculur. Negatife dusemez:
 * kalin cizgi + kucuk yaricap birlesiminde `drawRoundRect` negatif yaricapla
 * cizim yapardi.
 */
internal fun insetCornerRadius(cornerRadiusPx: Float, strokePx: Float): Float =
    (cornerRadiusPx - strokePx / 2f).coerceAtLeast(0f)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(AppRadius.xs),
    small = RoundedCornerShape(AppRadius.sm),
    medium = RoundedCornerShape(AppRadius.md),
    large = RoundedCornerShape(AppRadius.lg),
    extraLarge = RoundedCornerShape(AppRadius.xl)
)

/** Kullanicinin tema tercihi; "sistem" varsayilan. */
enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun from(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/**
 * Tema tercihinin uygulama ici tek kaynagi.
 *
 * Compose durumu olarak duruyor ki tema butonuna basildiginda butun agac
 * aninda yeniden boyansin. Kalici kopyasi `Prefs.themeMode`; acilista
 * `MainActivity` oradan yukluyor.
 */
object ThemeState {
    var mode by mutableStateOf(ThemeMode.SYSTEM)
}

/** Tercih ve sistem ayarindan koyu temanin acik olup olmadigi. */
@Composable
@ReadOnlyComposable
fun isAppInDarkTheme(): Boolean = when (ThemeState.mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun BildirimButceTheme(
    darkTheme: Boolean = isAppInDarkTheme(),
    content: @Composable () -> Unit
) {
    val appColors = if (darkTheme) DarkAppColors else LightAppColors
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

/** Tema disi renklere erisim: `AppTheme.colors.refund` */
object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
}
