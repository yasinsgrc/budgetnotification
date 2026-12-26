package com.bildirimbutce.parser

/**
 * Banka bildirim metinlerini yapisal islemlere cevirir.
 *
 * Tamamen saf Kotlin: Android bagimliligi yok, JVM unit testinde emulator
 * olmadan calisir. Desenler [PatternSet] icinden gelir; koda gomulu degildir,
 * boylece Play surumu beklemeden guncellenebilir.
 */
class BankNotificationParser(patternSet: PatternSet) {

    private fun compile(source: String, macros: Map<String, String>) = Regex(foldTr(expand(source, macros)))
    private fun compileAll(sources: List<String>, macros: Map<String, String>) = sources.map { compile(it, macros) }

    private val secretRegex: List<Regex> = compileAll(patternSet.secret, patternSet.macros)
    private val noteRegex: List<Regex> = compileAll(patternSet.note, patternSet.macros)
    private val ignoreRegex: List<Regex> = compileAll(patternSet.ignore, patternSet.macros)
    private val incomingRegex: List<Regex> = compileAll(patternSet.incoming, patternSet.macros)
    private val ownRegex: List<Regex> = compileAll(patternSet.own, patternSet.macros)
    private val infoRegex: List<Regex> = compileAll(patternSet.infoIgnore, patternSet.macros)
    private val stripRegex: List<Regex> = compileAll(patternSet.strip, patternSet.macros)
    private val completedRegex: List<Regex> = compileAll(patternSet.completed, patternSet.macros)

    private val compiled: List<Pair<BankPattern, Regex>> = patternSet.patterns
        .sortedBy { it.priority }
        .mapNotNull { p ->
            runCatching { p to compile(p.regex, patternSet.macros) }
                .onFailure { System.err.println("Gecersiz regex '${p.id}': ${it.message}") }
                .getOrNull()
        }

    /** Bu paketten gelen bildirimler dinlenmeli mi? Bos liste = hepsi. */
    private val sources: Set<String> = patternSet.sources.toSet()

    private val brandTokens: Set<String> = patternSet.brandTokens

    fun isKnownSource(packageName: String): Boolean =
        sources.isEmpty() || packageName in sources

    /**
     * Baslikli bildirim. Baslik SMS'te gonderenin adi ya da numarasidir;
     * govdeye yapistirilirsa isyeri adina karisir ("555-1002 ... Netflix").
     * Bu yuzden islem govdeden okunur. Baslik iki yerde ise yarar: "Onay kodu"
     * gibi bir baslik bildirimi eler, govde tek basina yetmezse tamamlar.
     */
    fun parse(title: String?, body: String): ParseResult {
        if (title.isNullOrBlank()) return parse(body)
        val combined = parse("$title $body")
        if (combined is ParseResult.Ignored) return combined
        val alone = parse(body)
        return if (alone is ParseResult.NoMatch) combined else alone
    }

    fun parse(text: String): ParseResult {
        val full = normalize(text)
        if (full.isBlank()) return ParseResult.NoMatch

        val fullFolded = foldTr(full)
        secretRegex.forEachIndexed { i, r ->
            if (r.containsMatchIn(fullFolded)) return ParseResult.Ignored("secret[$i]")
        }

        val normalized = remove(noteRegex, full)
        val folded = foldTr(normalized)
        ignoreRegex.forEachIndexed { i, r ->
            if (r.containsMatchIn(folded)) return ParseResult.Ignored("ignore[$i]")
        }
        incomingRegex.forEachIndexed { i, r ->
            if (r.containsMatchIn(folded)) return ParseResult.Ignored("incoming[$i]")
        }
        ownRegex.forEachIndexed { i, r ->
            if (r.containsMatchIn(folded)) return ParseResult.Ignored("own[$i]")
        }

        // Limit/bakiye cumlesi harcamayi golgelemesin, tutari da harcama sanilmasin.
        val body = remove(stripRegex, normalized)
        val bodyFolded = foldTr(body)
        val info = infoRegex.indexOfFirst { it.containsMatchIn(folded) }
        if (info >= 0 && completedRegex.none { it.containsMatchIn(bodyFolded) }) {
            return ParseResult.Ignored("info[$info]")
        }

        for ((pattern, regex) in compiled) {
            val m = regex.find(bodyFolded) ?: continue
            val amountMinor = Money.toMinor(group(m, "amount", body) ?: continue) ?: continue
            val currency = (group(m, "currency", body) ?: "TL").normalizeCurrency()
            val rawName = NAME_GROUPS.firstNotNullOfOrNull { group(m, it, body) }
            val merchant = MerchantCleaner.clean(rawName, brandTokens) ?: pattern.label
            val isTransfer = pattern.kind.startsWith("TRANSFER", ignoreCase = true)

            return ParseResult.Match(
                ParsedTransaction(
                    kind = if (pattern.kind.endsWith("REFUND", true)) TxKind.REFUND else TxKind.EXPENSE,
                    amountMinor = amountMinor,
                    currency = currency,
                    merchant = merchant,
                    patternId = pattern.id,
                    confidence = if (merchant == null) 0.5f else 0.9f,
                    rawText = text,
                    isTransfer = isTransfer,
                    recipientRaw = rawName.takeIf { isTransfer }
                )
            )
        }
        return if (info >= 0) ParseResult.Ignored("info[$info]") else ParseResult.NoMatch
    }

    /** Eslesen parcalari metinden cikarir; arama harf katlanmis kopyada yapilir. */
    private fun remove(regexes: List<Regex>, text: String): String = regexes.fold(text) { acc, r ->
        val out = StringBuilder()
        var from = 0
        for (m in r.findAll(foldTr(acc))) {
            if (m.value.isEmpty()) continue
            out.append(acc, from, m.range.first).append(' ')
            from = m.range.last + 1
        }
        out.append(acc, from, acc.length)
        normalize(out.toString())
    }

    /**
     * Fallback desenlerinde "merchant" grubu hic tanimli olmayabilir. Deger
     * katlanmis kopyadan degil [source]'tan alinir: "Şok" ekranda "Sok" olmasin.
     */
    private fun group(m: MatchResult, name: String, source: String): String? =
        runCatching { m.groups[name]?.let { source.substring(it.range) } }.getOrNull()

    /**
     * patterns.json icindeki {amount} {cur} {merchant} makrolarini gercek
     * regex parcalariyla degistirir. Tekrar eden uzun gruplari her desende
     * yazmamak icin - desen dosyasi okunabilir kalir.
     */
    private fun expand(regex: String, macros: Map<String, String>): String {
        var out = regex
        for ((name, replacement) in macros) {
            out = out.replace("{$name}", replacement)
        }
        return out
    }

    private fun normalize(text: String): String = text
        .replace('\u00A0', ' ')
        .replace(Regex("""\s+"""), " ")
        // "₺245,90" -> "245,90 ₺": desenler tutari once, birimi sonra bekliyor.
        .replace(Regex("""(?<!\d)(?<!\d )([₺$€£]) ?(\d(?:[\d.,]*\d)?)"""), "$2 $1")
        .trim()

    private companion object {
        /** Ayni desende alici adinin durabilecegi farkli yerler; ilk dolu olan kazanir. */
        val NAME_GROUPS = listOf("merchant", "merchant2", "merchant3", "merchant4")
    }

    private fun String.normalizeCurrency(): String = when (uppercase()) {
        "₺", "TRL", "TRY" -> "TL"
        "$" -> "USD"
        "€" -> "EUR"
        "£" -> "GBP"
        else -> uppercase()
    }
}
