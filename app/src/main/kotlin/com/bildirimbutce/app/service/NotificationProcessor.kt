package com.bildirimbutce.app.service

import com.bildirimbutce.app.data.ExpenseRepository
import com.bildirimbutce.app.data.TrackingOutcome
import com.bildirimbutce.parser.BankNotificationParser
import com.bildirimbutce.parser.OwnerName
import com.bildirimbutce.parser.ParseResult

/** Tek bildirimi ayristirip kaydeder ve sonucu soyler; parayla ilgisi yoksa null. Servisten ayri: test edilebilsin. */
internal class NotificationProcessor(
    private val parser: BankNotificationParser,
    private val repository: ExpenseRepository
) {
    suspend fun process(
        packageName: String,
        title: String?,
        body: String,
        at: Long,
        ownerName: String,
        hiddenText: String? = null
    ): TrackingOutcome? {
        if (hiddenText != null && body == hiddenText) return TrackingOutcome.HIDDEN
        val result = if (body.isBlank()) parser.parse(title.orEmpty()) else parser.parse(title, body)
        return when (result) {
            is ParseResult.Match -> {
                val tx = result.transaction
                when {
                    tx.isTransfer && OwnerName.matches(ownerName, tx.recipientRaw) -> TrackingOutcome.OWN_TRANSFER
                    repository.record(tx, packageName, at, ownerName) -> TrackingOutcome.RECORDED
                    else -> TrackingOutcome.DUPLICATE
                }
            }
            is ParseResult.Ignored -> when (result.reason.substringBefore('[')) {
                "secret" -> TrackingOutcome.SECRET
                "incoming" -> TrackingOutcome.INCOMING
                "own" -> TrackingOutcome.OWN_TRANSFER
                else -> TrackingOutcome.NOT_EXPENSE
            }
            // Tutar yoksa banka mesaji degildir: kisisel mesajin izi bile tutulmaz.
            ParseResult.NoMatch -> TrackingOutcome.UNKNOWN.takeIf { MONEY.containsMatchIn(body) }
        }
    }

    private companion object {
        val MONEY = Regex("""(?i)\d\s*(?:TL|TRY|₺|USD|EUR|GBP)(?!\p{L})|[₺$€£]\s*\d""")
    }
}
