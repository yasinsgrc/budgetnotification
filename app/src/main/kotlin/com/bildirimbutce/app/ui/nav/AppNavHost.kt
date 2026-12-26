package com.bildirimbutce.app.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.bildirimbutce.app.ui.AddExpenseScreen
import com.bildirimbutce.app.ui.HomeViewModel
import com.bildirimbutce.app.ui.TransactionsScreen
import com.bildirimbutce.app.ui.main.MainScreen
import com.bildirimbutce.app.ui.motion.holdEnter
import com.bildirimbutce.app.ui.motion.holdExit
import com.bildirimbutce.app.ui.motion.popEnter
import com.bildirimbutce.app.ui.motion.popExit
import com.bildirimbutce.app.ui.motion.pushEnter
import com.bildirimbutce.app.ui.motion.pushExit
import com.bildirimbutce.app.ui.motion.sheetEnter
import com.bildirimbutce.app.ui.motion.sheetExit
import com.bildirimbutce.app.ui.onboarding.OnboardingScreen
import com.bildirimbutce.app.ui.settings.PrivacyScreen
import com.bildirimbutce.app.ui.settings.RulesScreen
import com.bildirimbutce.app.ui.settings.SettingsViewModel
import com.bildirimbutce.app.ui.settings.SourcesScreen
import com.bildirimbutce.app.ui.settings.TrackingScreen
import com.bildirimbutce.app.util.Prefs

/**
 * Uygulamanin rota adresleri. Tek yerde durmalari, yeni ekran eklerken
 * elle yazilmis dizgilerin birbirinden sapmasini engelliyor.
 */
object Route {
    const val ONBOARDING = "onboarding"

    /** Dort sekmeli kabuk: Ozet, Butce, Icgoruler, Ayarlar. */
    const val HOME = "home"

    /** Acik ayin tum kayitlari; Ozetteki "Tümünü gör". */
    const val TRANSACTIONS = "transactions"
    const val ADD_EXPENSE = "add-expense"

    /** Ayarlar sekmesinden acilan alt ekranlar. */
    const val SETTINGS_SOURCES = "settings/sources"
    const val SETTINGS_RULES = "settings/rules"
    const val SETTINGS_PRIVACY = "settings/privacy"
    const val TRACKING = "tracking"
}

/** Asagidan yukselen, gecici gorev ekranlari. */
private val SHEET_ROUTES = setOf(Route.ADD_EXPENSE)

/**
 * Ilk acilista onboarding, sonrakilerde dogrudan kabuk acilir.
 *
 * Ayri bir fonksiyon oldugu icin - Compose'a girmeden - test edilebiliyor.
 * Yanlis tarafa dusmesi ya kullaniciyi her acilista ayni uc sayfaya
 * hapsederdi ya da izni hic anlatmadan bos bir ekranda birakirdi.
 */
fun startDestination(onboardingDone: Boolean): String =
    if (onboardingDone) Route.HOME else Route.ONBOARDING

/**
 * Uygulamanin tek NavHost'u.
 *
 * Sekmeler rota degil ([MainScreen] icinde durum); buradaki hedefler kabugun
 * USTUNE acilan ekranlar: hareketler, elle harcama girisi, ayarlar alt
 * ekranlari. Bunlarda alt menu gorunmez - kullanici bir isin icindedir.
 *
 * `EditExpenseSheet` bilerek rota degil: modal alt sayfa olarak kendi geri
 * tusunu zaten yonetiyor ve yalnizca listedeki bir kayittan aciliyor.
 */
@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    // Karar bir kez veriliyor. Bayrak akis biterken degisiyor; baslangic hedefi
    // her bestede yeniden okunsaydi NavHost grafi kendini yeniden kurar ve
    // gecis yigini kullanicinin altindan cekilirdi.
    val start = remember { startDestination(prefs.onboardingDone) }

    // NavHost'un DISINDA cagriliyor: sahip Activity olur, ornekler butun
    // hedeflerde ortaktir. Ozet/Butce/Hareketler ayni ayi ve limitleri,
    // Ayarlar ve alt ekranlari ayni anahtar durumunu gorur - hedef basina ayri
    // ornek olsaydi bir ekranda degisen sey digerine donuste eski gorunurdu.
    val homeViewModel: HomeViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = start,
        modifier = modifier,
        enterTransition = pushEnter,
        exitTransition = pushExit,
        popEnterTransition = popEnter,
        popExitTransition = popExit
    ) {
        composable(Route.ONBOARDING) {
            OnboardingScreen(
                onFinish = {
                    // Bayrak burada yaziliyor: akistan cikisin tek kapisi bu -
                    // izin verilmis olsa da "simdilik elle girerim" denmis olsa da.
                    prefs.onboardingDone = true
                    navController.navigate(Route.HOME) {
                        // Yigindan silinsin: geri tusuyla kurulum akisina
                        // donmek anlamsiz olurdu.
                        popUpTo(Route.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }
        composable(
            Route.HOME,
            // Ustune bir gorev (elle ekle) acilirken kabuk kaymaz, yerinde solar.
            exitTransition = { if (targetState.destination.route in SHEET_ROUTES) holdExit() else pushExit() },
            popEnterTransition = { if (initialState.destination.route in SHEET_ROUTES) holdEnter() else popEnter() }
        ) {
            MainScreen(
                homeViewModel = homeViewModel,
                settingsViewModel = settingsViewModel,
                onAddExpense = { navController.navigate(Route.ADD_EXPENSE) },
                onAllTransactions = { navController.navigate(Route.TRANSACTIONS) },
                onSources = { navController.navigate(Route.SETTINGS_SOURCES) },
                onRules = { navController.navigate(Route.SETTINGS_RULES) },
                onPrivacy = { navController.navigate(Route.SETTINGS_PRIVACY) },
                onTracking = { navController.navigate(Route.TRACKING) }
            )
        }
        composable(Route.TRANSACTIONS) {
            TransactionsScreen(homeViewModel, onBack = { navController.popBackStack() })
        }
        composable(Route.ADD_EXPENSE, enterTransition = sheetEnter, popExitTransition = sheetExit) {
            // Kaydettikten sonra da vazgectikten sonra da ayni sey olur: geri
            // don. Liste Room'dan akisla okundugu icin yeni kayit kendiliginden
            // gorunur, elle yenileme gerekmiyor.
            AddExpenseScreen(onDone = { navController.popBackStack() })
        }
        composable(Route.SETTINGS_SOURCES) {
            SourcesScreen(viewModel = settingsViewModel, onBack = { navController.popBackStack() })
        }
        composable(Route.SETTINGS_RULES) {
            RulesScreen(viewModel = settingsViewModel, onBack = { navController.popBackStack() })
        }
        composable(Route.TRACKING) {
            TrackingScreen(onBack = { navController.popBackStack() })
        }
        composable(Route.SETTINGS_PRIVACY) {
            PrivacyScreen(viewModel = settingsViewModel, onBack = { navController.popBackStack() })
        }
    }
}
