package com.bildirimbutce.app.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import com.bildirimbutce.app.service.NotificationService

/** Bildirim erisimi izninin durumu ve sistem ayarina yonlendirme. */
object NotificationAccess {

    fun isGranted(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver, "enabled_notification_listeners"
        ) ?: return false
        val target = ComponentName(context, NotificationService::class.java)
        return enabled.split(":").any {
            val cn = ComponentName.unflattenFromString(it)
            cn != null && cn.packageName == target.packageName
        }
    }

    fun component(context: Context) = ComponentName(context, NotificationService::class.java)

    /** Izin acik ama servis bagli degilse sistemden baglantiyi yeniden ister. */
    fun ensureConnected(context: Context) {
        if (isGranted(context) && !NotificationService.connected.value) {
            NotificationListenerService.requestRebind(component(context))
        }
    }

    /**
     * Kullanici "yeniden baglan" dediginde: bileseni kapatip acmak sistemi
     * dinleyiciyi bastan baglamaya zorlar. Izin korunur.
     */
    fun forceReconnect(context: Context) {
        val pm = context.packageManager
        listOf(
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        ).forEach { pm.setComponentEnabledSetting(component(context), it, PackageManager.DONT_KILL_APP) }
        NotificationListenerService.requestRebind(component(context))
    }

    fun settingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
