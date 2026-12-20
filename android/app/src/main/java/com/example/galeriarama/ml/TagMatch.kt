package com.example.galeriarama.ml

import java.util.Locale

// Etiket eşleştirme ("yazdıkça ara"): kullanıcının yazdığı metin, bir etiketin İÇİNDE aynen ve art arda geçiyorsa eşleşir.
//   "m" -> "muz", "kamyon", "masa"...   "mu" -> "muz", "mutfak"...   "muz k" -> "muz kabuğu"   "levh" -> "dur levhası"
// Büyük/küçük harf ve Türkçe karakter farkı gözetilmez ("kirmizi" = "kırmızı").
object TagMatch {
    private val TR = Locale.forLanguageTag("tr")

    private fun norm(s: String) = TurkishFold.fold(s.trim().lowercase(TR)).replace(Regex("\\s+"), " ")

    fun matches(query: String, tag: String): Boolean {
        val q = norm(query)
        return q.isNotEmpty() && norm(tag).contains(q)
    }

    fun matchesAny(query: String, tags: List<String>) = tags.any { matches(query, it) }

    // Fotoğrafın etiketleri güçlüden zayıfa sıralı: eşleşen ilk etiketin sırası (küçük = daha güçlü). Eşleşme yoksa null.
    fun rank(query: String, tags: List<String>): Int? = tags.indexOfFirst { matches(query, it) }.takeIf { it >= 0 }
}
