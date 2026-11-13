package com.bildirimbutce.parser

import java.util.Calendar
import java.util.TimeZone

/**
 * Uygulamanin tek takvim kaynagi: Turkiye saati.
 *
 * Bankalar islemi Turkiye saatiyle bildirir. Telefonun saat dilimi baska bir
 * yere ayarliysa (yurt disi seyahati) `Calendar.getInstance()` ay ve gun
 * sinirini kaydirir; 31'i gece 23:30'da yapilan harcama ertesi aya duser.
 * Ay/gun hesabi yapan her yer takvimi buradan alir.
 */
object TrTime {
    val ZONE: TimeZone = TimeZone.getTimeZone("Europe/Istanbul")

    fun calendar(): Calendar = Calendar.getInstance(ZONE)
}
