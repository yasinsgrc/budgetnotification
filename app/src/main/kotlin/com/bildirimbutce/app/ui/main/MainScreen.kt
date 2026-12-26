package com.bildirimbutce.app.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.app.ui.ExpenseEditor
import com.bildirimbutce.app.ui.HomeViewModel
import com.bildirimbutce.app.ui.budget.BudgetScreen
import com.bildirimbutce.app.ui.components.FloatingNavBar
import com.bildirimbutce.app.ui.components.NavItem
import com.bildirimbutce.app.ui.insights.InsightsScreen
import com.bildirimbutce.app.ui.insights.InsightsViewModel
import com.bildirimbutce.app.ui.motion.Motion
import com.bildirimbutce.app.ui.settings.SettingsScreen
import com.bildirimbutce.app.ui.settings.SettingsViewModel
import com.bildirimbutce.app.ui.summary.SummaryScreen
import com.bildirimbutce.app.ui.theme.AppSpace
import com.bildirimbutce.app.util.NotificationAccess

/** Sekmeler; sira alt menudeki sirayla ayni. */
private val TABS = listOf(
    NavItem(Icons.Rounded.Home, "Özet"),
    NavItem(Icons.Rounded.DonutLarge, "Bütçe"),
    NavItem(Icons.Rounded.Insights, "İçgörüler"),
    NavItem(Icons.Rounded.Settings, "Ayarlar")
)

/**
 * Uygulamanin kabugu: dort sekme ve altta yuzen menu.
 *
 * Sekmeler NavHost rotasi degil, bu ekranin durumu: sekme degisimi bir "ileri
 * gitme" degil, ayni duzeyde yer degistirme. Geri tusu once Ozet'e doner,
 * oradan uygulamadan cikar.
 */
@Composable
fun MainScreen(
    homeViewModel: HomeViewModel,
    settingsViewModel: SettingsViewModel,
    onAddExpense: () -> Unit,
    onAllTransactions: () -> Unit,
    onSources: () -> Unit,
    onRules: () -> Unit,
    onPrivacy: () -> Unit,
    onTracking: () -> Unit,
    insightsViewModel: InsightsViewModel = viewModel()
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<ExpenseEntity?>(null) }

    // Izin ve "bugun" uygulamanin disinda degisir (sistem ayari, gece yarisi);
    // ekran her one geldiginde kaynagindan yeniden okunur.
    val context = LocalContext.current
    var permissionGranted by remember { mutableStateOf(NotificationAccess.isGranted(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = NotificationAccess.isGranted(context)
                NotificationAccess.ensureConnected(context)
                homeViewModel.refresh()
                insightsViewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = tab != 0) { tab = 0 }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                // Sekme, menudeki yonune dogru hafifce kayar.
                val forward = targetState > initialState
                val spec = tween<IntOffset>(Motion.MEDIUM + 60, easing = Motion.Emphasized)
                (slideInHorizontally(spec) { if (forward) it / 10 else -it / 10 } + fadeIn(tween(Motion.MEDIUM))) togetherWith
                    (slideOutHorizontally(spec) { if (forward) -it / 10 else it / 10 } + fadeOut(tween(Motion.FAST)))
            },
            label = "tab"
        ) { shown ->
            when (shown) {
                0 -> SummaryScreen(
                    viewModel = homeViewModel,
                    permissionGranted = permissionGranted,
                    onAddExpense = onAddExpense,
                    onAllTransactions = onAllTransactions,
                    onTracking = onTracking,
                    onEdit = { editing = it }
                )
                1 -> BudgetScreen(homeViewModel)
                2 -> InsightsScreen(insightsViewModel)
                else -> SettingsScreen(
                    viewModel = settingsViewModel,
                    homeViewModel = homeViewModel,
                    permissionGranted = permissionGranted,
                    onSources = onSources,
                    onRules = onRules,
                    onPrivacy = onPrivacy,
                    onTracking = onTracking
                )
            }
        }

        // Icerik menunun arkasinda birden kesilmesin: zemine dogru yumusak gecis.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(AppSpace.navClearance)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.55f to MaterialTheme.colorScheme.background
                    )
                )
        )
        FloatingNavBar(
            items = TABS,
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = AppSpace.screen)
                .padding(bottom = AppSpace.s3)
        )
    }

    ExpenseEditor(homeViewModel, editing, onDone = { editing = null })
}
