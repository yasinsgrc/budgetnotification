package com.bildirimbutce.app.util

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("bildirim_butce", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = sp.getBoolean(KEY_ONBOARDING, false)
        set(v) = sp.edit().putBoolean(KEY_ONBOARDING, v).apply()

    /**
     * Kullanicinin dinlenmesini istedigi kaynaklar (ayarlar > F2).
     *
     * `null` = hic secim yapilmadi, desen setindeki tum kaynaklar dinlenir.
     * Bos kume = kullanici hepsini kapatti, hicbiri dinlenmez.
     *
     * Ayrim sart: "bos kume = hepsi" olsaydi son anahtari da kapatan kullanici
     * sessizce **tum** bankalari geri acmis olurdu. `null` ayrica desen setine
     * sonradan eklenen bankanin kendiliginden dinlenmesini saglar - hicbir
     * secim yapmamis kullanici icin yeni banka da listenin parcasidir.
     */
    var enabledSources: Set<String>?
        get() = sp.getStringSet(KEY_SOURCES, null)
        set(v) {
            val editor = sp.edit()
            if (v == null) editor.remove(KEY_SOURCES) else editor.putStringSet(KEY_SOURCES, v)
            editor.apply()
        }

    var patternVersion: Int
        get() = sp.getInt(KEY_PATTERN_VERSION, 0)
        set(v) = sp.edit().putInt(KEY_PATTERN_VERSION, v).apply()

    /** Aylik harcama limiti, kurus. 0 = limit yok. */
    var monthlyLimitMinor: Long
        get() = sp.getLong(KEY_MONTHLY_LIMIT, 0L)
        set(v) = sp.edit().putLong(KEY_MONTHLY_LIMIT, v.coerceAtLeast(0L)).apply()

    /** Widget'larda rakam yerine nokta goster (ana ekran herkesin gozu onunde). */
    var hideWidgetAmounts: Boolean
        get() = sp.getBoolean(KEY_HIDE_WIDGET_AMOUNTS, false)
        set(v) = sp.edit().putBoolean(KEY_HIDE_WIDGET_AMOUNTS, v).apply()

    /**
     * Kategori basina aylik limit, kurus. 0 = limit yok.
     *
     * Anahtar kategorinin enum adi: ad degismedigi surece limit kaybolmaz.
     */
    fun categoryLimitMinor(categoryName: String): Long =
        sp.getLong(KEY_CATEGORY_LIMIT + categoryName, 0L)

    fun setCategoryLimitMinor(categoryName: String, minor: Long) =
        sp.edit().putLong(KEY_CATEGORY_LIMIT + categoryName, minor.coerceAtLeast(0L)).apply()

    /**
     * Kullanicinin adi soyadi; kendi hesaplari arasindaki transferi harcamadan
     * ayirmak icin. Bos = ayrim yapilmaz. Cihazdan cikmaz.
     */
    var ownerName: String
        get() = sp.getString(KEY_OWNER_NAME, "").orEmpty()
        set(v) = sp.edit().putString(KEY_OWNER_NAME, v.trim()).apply()

    /** Tema tercihi: "SYSTEM" | "LIGHT" | "DARK". Bilinmeyen deger sistem sayilir. */
    var themeMode: String
        get() = sp.getString(KEY_THEME, "SYSTEM") ?: "SYSTEM"
        set(v) = sp.edit().putString(KEY_THEME, v).apply()

    private companion object {
        const val KEY_ONBOARDING = "onboarding_done"
        const val KEY_SOURCES = "enabled_sources"
        const val KEY_PATTERN_VERSION = "pattern_version"
        const val KEY_HIDE_WIDGET_AMOUNTS = "hide_widget_amounts"
        const val KEY_MONTHLY_LIMIT = "monthly_limit_minor"
        const val KEY_CATEGORY_LIMIT = "category_limit_minor_"
        const val KEY_OWNER_NAME = "owner_name"
        const val KEY_THEME = "theme_mode"
    }
}
