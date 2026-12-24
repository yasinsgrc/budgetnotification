package com.bildirimbutce.parser

import java.util.Locale

/**
 * "Alici ben miyim?" - kisinin kendi hesaplari arasindaki transfer harcama degildir.
 *
 * Ilk ve son kelime karsilastirilir: banka ikinci adi yazmayabilir
 * ("YASIN SIGIRCI" / "Yasin Ali Sığırcı"). Maskeli yazimda ("Ya*** Si***")
 * gorunen harfler yeter, ama en az iki harf gorunmeli.
 */
object OwnerName {

    fun matches(owner: String, recipient: String?): Boolean {
        val mine = tokens(owner)
        val other = tokens(recipient.orEmpty())
        // Tek kelimeyle karar verilmez: "Yasin" yazan kullanicinin adasina
        // gonderdigi para sessizce kaybolurdu.
        if (mine.size < 2 || other.size < 2) return false
        return same(mine.first(), other.first()) && same(mine.last(), other.last())
    }

    /** Ayarlarda kaydedilebilir mi: ad ve soyad gerekli. */
    fun isComplete(owner: String): Boolean = tokens(owner).size >= 2

    private fun same(mine: String, other: String): Boolean {
        val star = other.indexOf('*')
        if (star < 0) return mine == other
        return star >= 2 && mine.startsWith(other.take(star))
    }

    private fun tokens(name: String): List<String> =
        foldTr(name).lowercase(Locale.ROOT)
            .split(Regex("""[^\p{L}*]+"""))
            .filter { t -> t.any { it.isLetter() } }
}
