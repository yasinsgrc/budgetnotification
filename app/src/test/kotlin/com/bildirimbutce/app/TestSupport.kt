package com.bildirimbutce.app

import android.content.Context
import com.bildirimbutce.parser.TrTime
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bildirimbutce.app.data.db.AppDatabase
import com.bildirimbutce.app.data.db.ExpenseEntity
import com.bildirimbutce.parser.Category
import com.bildirimbutce.parser.Ledger
import com.bildirimbutce.parser.ParsedTransaction
import com.bildirimbutce.parser.TxKind
import java.util.Calendar

/**
 * Testler icin ortak yardimcilar.
 *
 * Veritabani bellekte kuruluyor: her test temiz bir sema ile basliyor ve
 * emulator gerekmiyor - Robolectric gercek SQLite'i JVM uzerinde calistirir.
 */
internal fun testContext(): Context = ApplicationProvider.getApplicationContext()

internal fun inMemoryDb(): AppDatabase =
    Room.inMemoryDatabaseBuilder(testContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()

/** Saat kovasinin basi. Tekrar korumasi kova bazli oldugu icin testler buna gore kurulur. */
internal fun hourBucketStart(millis: Long): Long =
    millis / Ledger.HOUR_MILLIS * Ledger.HOUR_MILLIS

/**
 * Belirli bir takvim anini zaman damgasina cevirir; [month] 0-tabanli.
 *
 * Rapor testleri "hangi gune, hangi aya, haftanin hangi gunune dustu"
 * sorularina bakiyor. Varsayilan yerel saat dilimi kullaniliyor cunku uretim
 * kodu da (`Ledger.monthRange`, `MonthCursor.of`) onu kullaniyor.
 */
internal fun millisAt(year: Int, month: Int, day: Int, hour: Int = 12): Long =
    TrTime.calendar().apply { clear(); set(year, month, day, hour, 0, 0) }.timeInMillis

internal fun parsedTx(
    merchant: String? = "MIGROS",
    amountMinor: Long = 24_590,
    kind: TxKind = TxKind.EXPENSE,
    rawText: String = "1234 kartiniz ile $merchant isyerinde harcama yapilmistir.",
    patternId: String = "test",
    confidence: Float = 0.9f,
    currency: String = "TL"
) = ParsedTransaction(
    kind = kind,
    amountMinor = amountMinor,
    currency = currency,
    merchant = merchant,
    patternId = patternId,
    confidence = confidence,
    rawText = rawText
)

internal fun expenseEntity(
    merchant: String? = "MIGROS",
    amountMinor: Long = 24_590,
    kind: TxKind = TxKind.EXPENSE,
    category: Category = Category.MARKET,
    occurredAt: Long = 0L,
    sourceKey: String = "key-$merchant-$occurredAt-$amountMinor-${kind.name}",
    userEdited: Boolean = false,
    /** Elle girilenler [Ledger.MANUAL_SOURCE] tasir; ekranlar listeyi buna gore ayirir. */
    sourceApp: String = "test.app",
    currency: String = "TL"
) = ExpenseEntity(
    amountMinor = amountMinor,
    currency = currency,
    merchant = merchant,
    category = category.name,
    kind = kind.name,
    occurredAt = occurredAt,
    sourceApp = sourceApp,
    patternId = "test",
    confidence = 0.9f,
    rawText = "test",
    sourceKey = sourceKey,
    userEdited = userEdited
)
