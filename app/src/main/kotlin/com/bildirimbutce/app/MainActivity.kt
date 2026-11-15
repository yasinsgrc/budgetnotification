package com.bildirimbutce.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.bildirimbutce.app.ui.nav.AppNavHost
import com.bildirimbutce.app.ui.theme.BildirimButceTheme
import com.bildirimbutce.app.ui.theme.ThemeMode
import com.bildirimbutce.app.ui.theme.ThemeState
import com.bildirimbutce.app.ui.theme.isAppInDarkTheme
import com.bildirimbutce.app.util.Prefs

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Tema tercihi ilk kareden once yukleniyor; sonra yuklenseydi koyu tema
        // secmis kullanici her acilista bir an aydinlik ekran gorurdu.
        ThemeState.mode = ThemeMode.from(Prefs(this).themeMode)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val dark = isAppInDarkTheme()
            // Sistem cubugu ikonlari UYGULAMANIN temasini izlemeli, cihazinkini
            // degil: kullanici uygulamada elle tema sectiginde saat ve sarj
            // gostergesi zeminle ayni renkte kalip kaybolurdu.
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            BildirimButceTheme(darkTheme = dark) {
                // [enableEdgeToEdge] icerigi sistem cubuklarinin ALTINA cizdiriyor.
                // Dolgu tek yerde duruyor - NavHost'un disinda - ki kural ekran
                // basina kopyalanmasin: yeni bir hedef eklendiginde unutulacak
                // bir adim olsaydi hata sessizce geri gelirdi.
                //
                // Zemin dolgunun DISINDA: iceride olsaydi cubuklarin arkasi
                // boyanmadan kalir ve XML'deki windowBackground gorunurdu.
                //
                // Klavye (ime) bilerek disarida: buradaki is cubuk ortusmesi.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    AppNavHost(
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.systemBars.union(WindowInsets.displayCutout)
                        )
                    )
                }
            }
        }
    }
}
