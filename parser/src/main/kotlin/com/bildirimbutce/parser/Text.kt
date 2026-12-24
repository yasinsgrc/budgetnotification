package com.bildirimbutce.parser

/**
 * Turkce harfleri ASCII karsiligina katlar; metnin UZUNLUGU DEGISMEZ.
 *
 * Bankalarin yarisi "yapilmistir", yarisi "yapılmıştır" yaziyor. Desenler ve
 * metin ayni katlamadan gecince tek yazim yetiyor. Uzunluk korundugu icin
 * katlanmis metinde bulunan konum asil metinde de gecerli. Ayrica "ı/İ"nin
 * buyuk-kucuk eslesmesi JVM ile Android'de (ICU) farkli; katlama farki kaldirir.
 */
internal fun foldTr(s: String): String {
    val out = CharArray(s.length)
    for (i in s.indices) out[i] = when (val c = s[i]) {
        'ç' -> 'c'; 'Ç' -> 'C'
        'ğ' -> 'g'; 'Ğ' -> 'G'
        'ı', 'î' -> 'i'; 'İ', 'Î' -> 'I'
        'ö' -> 'o'; 'Ö' -> 'O'
        'ş' -> 's'; 'Ş' -> 'S'
        'ü', 'û' -> 'u'; 'Ü', 'Û' -> 'U'
        'â' -> 'a'; 'Â' -> 'A'
        '’', '‘', '`' -> '\''
        else -> c
    }
    return String(out)
}
