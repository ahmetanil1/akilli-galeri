package com.example.galeriarama.ml

import java.util.Locale

// Türkçe karakter olmadan yazılan kelimeleri düzeltir: "kirmizi otobus" -> "kırmızı otobüs".
// Yöntem: uygulamanın bildiği kelimelerden (ifade listesi) bir "sadeleştirilmiş -> gerçek" sözlüğü kurulur
// (ı->i, ğ->g, ü->u, ş->s, ö->o, ç->c). Kullanıcının kelimesi zaten bilinen bir kelimeyse dokunulmaz;
// bilinmiyorsa ve sadeleştirilmişi TEK bir bilinen kelimeye karşılık geliyorsa o kelimeyle değiştirilir.
object TurkishFold {
    private val TR = Locale.forLanguageTag("tr")

    fun fold(s: String): String = buildString {
        for (c in s) append(when (c) { 'ı', 'İ', 'I' -> 'i'; 'ğ', 'Ğ' -> 'g'; 'ü', 'Ü' -> 'u'; 'ş', 'Ş' -> 's'; 'ö', 'Ö' -> 'o'; 'ç', 'Ç' -> 'c'; else -> c })
    }

    private fun words(s: String) = s.lowercase(TR).split(" ").filter { it.isNotEmpty() }

    // sadeleştirilmiş kelime -> o sadeleştirmeye uyan tüm gerçek kelimeler
    private val known: Set<String> by lazy { Suggestions.ALL.flatMap { words(it) }.toSet() }
    private val byFolded: Map<String, List<String>> by lazy { known.groupBy { fold(it) } }

    fun restore(text: String): String = words(text).joinToString(" ") { w ->
        if (w in known) w else byFolded[fold(w)]?.singleOrNull() ?: w
    }
}
