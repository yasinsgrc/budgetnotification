package com.bildirimbutce.app

import android.app.Application
import com.bildirimbutce.app.widget.WidgetRefreshReceiver
import com.bildirimbutce.app.data.PatternProvider

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // Desenleri onceden derle: ilk bildirim geldiginde gecikme olmasin.
        PatternProvider.parser(this)
        // Gece yarisi widget yenilemesi; yeniden baslatmadan sonra da kurulu olsun.
        WidgetRefreshReceiver.scheduleNextMidnight(this)
    }
}
