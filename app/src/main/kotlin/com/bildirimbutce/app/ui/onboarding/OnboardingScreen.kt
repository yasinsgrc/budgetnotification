package com.bildirimbutce.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.bildirimbutce.app.data.PatternProvider
import com.bildirimbutce.app.ui.components.CardShape
import com.bildirimbutce.app.ui.components.IconBubble
import com.bildirimbutce.app.ui.components.Kicker
import com.bildirimbutce.app.ui.components.PrimaryButton
import com.bildirimbutce.app.ui.components.softCard
import com.bildirimbutce.app.ui.motion.Motion
import com.bildirimbutce.app.ui.motion.pressClick
import com.bildirimbutce.app.ui.theme.AppRadius
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.ui.theme.AppText
import com.bildirimbutce.app.ui.theme.AppTheme
import com.bildirimbutce.app.ui.theme.icon
import com.bildirimbutce.app.ui.theme.liraText
import com.bildirimbutce.app.util.NotificationAccess
import com.bildirimbutce.parser.Category
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Ilk acilis akisi: tanisma, izin, hazir.
 *
 * Akisin isi izin istemek degil, izni **anlasilir** kilmak: Android'in "tum
 * bildirimleri okuyabilecek" uyarisi ilk kez gorenin elini titretiyor. Ikinci
 * sayfa o diyalogu onceden gosterip yaninda uc somut sozu siraliyor, boylece
 * kullanici sistem ekranina hazirliksiz dusmuyor.
 *
 * Buradaki her soz kodda karsiligi olan bir sey; olmayan hicbir sey vaat
 * edilmiyor.
 *
 * [onFinish] her cikista cagriliyor - izin verildiginde de "simdilik elle
 * girerim" dendiginde de. Izin verilmediyse hatirlatmayi Ozet'teki izin karti
 * surduruyor; akisi her acilista tekrarlamanin anlami yok.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf(OnboardingPage.INTRO) }
    var permissionGranted by remember { mutableStateOf(NotificationAccess.isGranted(context)) }

    // Izin sistem ayarindan veriliyor; donuste durumu kendimiz okuyoruz.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = NotificationAccess.isGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(permissionGranted, page) {
        if (permissionGranted && page == OnboardingPage.PERMISSION) {
            page = OnboardingPage.READY
        }
    }

    BackHandler(enabled = page != OnboardingPage.INTRO) {
        when (page) {
            OnboardingPage.PERMISSION -> page = OnboardingPage.INTRO
            // Kurulum bitti. Geri tusuyla izin sayfasina donmek, kullaniciyi
            // verdigi izni bir daha gozden gecirmeye zorlamak olurdu.
            OnboardingPage.READY -> onFinish()
            OnboardingPage.INTRO -> Unit
        }
    }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            val spec = tween<IntOffset>(Motion.MEDIUM + 80, easing = Motion.Emphasized)
            (slideInHorizontally(spec) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(Motion.MEDIUM))) togetherWith
                (slideOutHorizontally(spec) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(Motion.FAST)))
        },
        label = "onboarding"
    ) { shown ->
        when (shown) {
            OnboardingPage.INTRO -> IntroPage(onNext = { page = OnboardingPage.PERMISSION })
            OnboardingPage.PERMISSION -> PermissionPage(
                onOpenSettings = { context.startActivity(NotificationAccess.settingsIntent()) },
                onSkip = onFinish
            )
            OnboardingPage.READY -> ReadyPage(onFinish = onFinish)
        }
    }
}

/**
 * Uc sayfanin ortak iskeleti: govde kayar, alttaki dugmeler sabit kalir.
 * Kucuk ekranda ve buyuk yazi boyutunda dugmeler disari tasmasin diye.
 */
@Composable
private fun OnboardingPageScaffold(
    content: @Composable ColumnScope.() -> Unit,
    footer: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = AppSpace.screen)
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(AppSpace.s6))
            content()
            Spacer(Modifier.height(AppSpace.s5))
        }
        Column(Modifier.padding(bottom = AppSpace.s5), content = footer)
    }
}

// --- 1: tanisma -----------------------------------------------------------

@Composable
private fun IntroPage(onNext: () -> Unit) {
    OnboardingPageScaffold(
        content = {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(AppTheme.colors.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Wallet, contentDescription = null, tint = AppTheme.colors.onAccent, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(AppSpace.s5))
            Text(
                "Harcamaların kendiliğinden listelensin.",
                style = AppText.headline,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(AppSpace.s3))
            Text(
                "Bankandan bildirim geldiği anda tutarı ve işyerini okur, bütçene işleriz. " +
                    "Fiş biriktirmene, tek tek yazmana gerek kalmaz.",
                style = AppText.body,
                color = AppTheme.colors.onBackgroundMuted
            )
            Spacer(Modifier.height(AppSpace.s6))
            SampleNotificationCard()
            Box(Modifier.fillMaxWidth().padding(vertical = AppSpace.s2), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    tint = AppTheme.colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            SampleExpenseRow()
        },
        footer = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PageDots(OnboardingPage.INTRO)
                PrimaryButton("Devam", onClick = onNext)
            }
        }
    )
}

/** Ornek banka bildirimi. Gercek bir kayit degil, ne olacaginin resmi. */
@Composable
private fun SampleNotificationCard() {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppTheme.colors.surfaceMuted)
            .padding(AppSpace.s4),
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.onBackground),
            contentAlignment = Alignment.Center
        ) {
            Text("B", style = AppText.labelChip, color = MaterialTheme.colorScheme.background)
        }
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Bankan", style = AppText.labelChip, color = MaterialTheme.colorScheme.onBackground)
                Text("şimdi", style = AppText.bodySmall, color = AppTheme.colors.onBackgroundMuted)
            }
            Spacer(Modifier.height(AppSpace.s1))
            Text(
                "MIGROS TICARET AS işyerinde 245,90 TL harcama yapılmıştır.",
                style = AppText.bodySmall,
                color = AppTheme.colors.onBackgroundMuted
            )
        }
    }
}

/** Bildirimin karsiligi: uygulamada gorunecek satir. */
@Composable
private fun SampleExpenseRow() {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .softCard(CardShape)
            .padding(AppSpace.s4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(Category.MARKET.icon, colors.categoryColor(Category.MARKET), colors.categoryTint(Category.MARKET))
        Spacer(Modifier.width(AppSpace.s3))
        Column(Modifier.weight(1f)) {
            Text("Migros", style = AppText.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Text("Market · şimdi", style = AppText.bodySmall, color = colors.onBackgroundMuted)
        }
        Text(liraText(-24_590, trimZero = false), style = AppText.amountRow, color = MaterialTheme.colorScheme.onBackground)
    }
}

// --- 2: izin --------------------------------------------------------------

@Composable
private fun PermissionPage(onOpenSettings: () -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    // Sayi elle yazilsaydi patterns.json'a banka eklendigi gun sessizce yalan
    // soylerdi; kaynagindan okunuyor.
    val sourceCount by produceState(initialValue = 0, context) {
        value = withContext(Dispatchers.IO) { PatternProvider.sourceCount(context) }
    }

    OnboardingPageScaffold(
        content = {
            Kicker("Bir izin gerekiyor", color = AppTheme.colors.accent)
            Spacer(Modifier.height(AppSpace.s3))
            Text(
                "Android birazdan senden bir izin isteyecek.",
                style = AppText.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(AppSpace.s3))
            Text(
                "Ekranda “bildirimlere erişim” yazacak. Kulağa büyük geliyor; " +
                    "ne anlama geldiğini önce biz anlatalım.",
                style = AppText.body,
                color = AppTheme.colors.onBackgroundMuted
            )
            Spacer(Modifier.height(AppSpace.s4))
            SystemDialogPreview()
            Spacer(Modifier.height(AppSpace.s4))
            Column(
                Modifier
                    .fillMaxWidth()
                    .softCard(CardShape)
                    .padding(horizontal = AppSpace.s4, vertical = AppSpace.s2)
            ) {
                PromiseRow(
                    "Yalnızca banka bildirimleri",
                    "$sourceCount tanımlı banka uygulamasının dışındaki bildirimler okunmadan atılır."
                )
                PromiseRow(
                    "Harcamaların telefonunda kalır",
                    "Okunan bilgiler bu cihazdaki veritabanına yazılır; hiçbir sunucuya gönderilmez."
                )
                PromiseRow(
                    "Kontrol sende",
                    "İzni sistem ayarlarından istediğin an kapatabilir, kayıtlarını Ayarlar'dan silebilirsin."
                )
            }
        },
        footer = {
            PrimaryButton("Anladım, izin ekranını aç", onClick = onOpenSettings, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(AppSpace.s2))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppRadius.md))
                    .pressClick(onClick = onSkip)
                    .padding(vertical = AppSpace.s3),
                contentAlignment = Alignment.Center
            ) {
                Text("Şimdilik elle girerim", style = AppText.labelButton, color = AppTheme.colors.onBackgroundMuted)
            }
        }
    )
}

/**
 * Diyalog ornegi SISTEM FONTUYLA cizilir, marka fontuyla degil: uygulamanin
 * tipografisi degil, Android'in tipografisinin taklidi. Bu yuzden stiller
 * bilerek AppText'in disinda.
 */
private val SystemDialogTitle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 22.sp
)

private val SystemDialogBody = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Normal,
    fontSize = 12.5.sp,
    lineHeight = 18.sp
)

private val SystemDialogAction = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 14.sp
)

/**
 * Android'in izin diyalogunun ornegi.
 *
 * Birebir kopya degil, ozeti - Android surumden surume ifadeyi degistiriyor ve
 * birebir taklit, degistigi gun yaniltici olurdu.
 */
@Composable
private fun SystemDialogPreview() {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppTheme.colors.surfaceMuted)
            .padding(AppSpace.s4)
    ) {
        Text(
            "Bildirim Bütçe için bildirimlere erişim verilsin mi?",
            style = SystemDialogTitle,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(AppSpace.s2))
        Text(
            "Bildirim Bütçe tüm bildirimleri okuyabilecek. Kişiler ve mesajların " +
                "içeriği gibi kişisel bilgileri içerebilir.",
            style = SystemDialogBody,
            color = AppTheme.colors.onBackgroundMuted
        )
        Spacer(Modifier.height(AppSpace.s3))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpace.s4, Alignment.End)
        ) {
            Text("İzin verme", style = SystemDialogAction, color = AppTheme.colors.onBackgroundMuted)
            Text("İzin ver", style = SystemDialogAction, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
private fun PromiseRow(title: String, body: String) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = AppSpace.s3),
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(colors.refund.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.refund, modifier = Modifier.size(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = AppText.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(2.dp))
            Text(body, style = AppText.bodySmall, color = colors.onBackgroundMuted)
        }
    }
}

// --- 3: hazir -------------------------------------------------------------

@Composable
private fun ReadyPage(onFinish: () -> Unit) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    val counts by produceState(initialValue = 0 to 0, context) {
        value = withContext(Dispatchers.IO) {
            PatternProvider.sourceCount(context) to PatternProvider.patternCount(context)
        }
    }
    val (sourceCount, patternCount) = counts

    // Onay isareti yaylanarak belirir: kurulumun bittigini hissettiren tek an.
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }

    OnboardingPageScaffold(
        content = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(AppSpace.s8))
                Box(
                    Modifier
                        .size(104.dp)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                        .clip(CircleShape)
                        .background(colors.refund.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(colors.refund),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(34.dp))
                    }
                }
                Spacer(Modifier.height(AppSpace.s6))
                Text(
                    "Her şey hazır",
                    style = AppText.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(AppSpace.s3))
                Text(
                    "Bundan sonra bir şey yapmana gerek yok. Kartını kullandığında " +
                        "harcaman saniyeler içinde bütçende olacak.",
                    style = AppText.body,
                    color = colors.onBackgroundMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp)
                )
                Spacer(Modifier.height(AppSpace.s6))
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpace.s3)) {
                    ReadyStat("$sourceCount", "banka uygulaması")
                    ReadyStat("$patternCount", "bildirim deseni")
                }
            }
        },
        footer = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PageDots(OnboardingPage.READY)
                PrimaryButton("Başlayalım", onClick = onFinish)
            }
        }
    )
}

@Composable
private fun ReadyStat(value: String, label: String) {
    Column(
        Modifier
            .softCard(CardShape, elevation = 10.dp)
            .padding(horizontal = AppSpace.s5, vertical = AppSpace.s4),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = AppText.amountMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(2.dp))
        Text(label, style = AppText.bodySmall, color = AppTheme.colors.onBackgroundMuted)
    }
}

// --- Ortak parcalar -------------------------------------------------------

/** Kacinci sayfada olundugunu gosteren serit. */
@Composable
private fun PageDots(current: OnboardingPage) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AppSpace.s2),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OnboardingPage.entries.forEach { page ->
            val active = page == current
            Box(
                Modifier
                    .width(if (active) 24.dp else 8.dp)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(if (active) AppTheme.colors.accent else AppTheme.colors.surfaceMuted)
            )
        }
    }
}
