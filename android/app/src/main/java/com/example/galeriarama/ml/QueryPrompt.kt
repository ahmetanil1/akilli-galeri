package com.example.galeriarama.ml

import java.util.Locale

// Kullanıcının yazdığı kısa sorguyu, modelin daha iyi anladığı bir cümleye çevirir.
// "pizza" -> "bir pizza fotoğrafı"
//
// Neden? CLIP, eğitiminde "bir ... fotoğrafı" gibi tam cümlelerle (alt yazılarla) karşılaşmıştır; tek kelime verince
// zayıf kalır. 12 kategori x 7 şablonla ölçtük (docs/OLCUM.md): ham kelime mAP 0.717, bu şablon mAP 0.879.
object QueryPrompt {
    private val TR = Locale.forLanguageTag("tr")

    // Çok dilli metin modeli bazı Türkçe sözcükleri zayıf biliyor. Ölçüm: "dur levhası" -> köşedeki dur levhası fotoğrafı
    // 27. sırada (z=1.4), ama "stop tabelası" -> 1. sırada (z=5.5), "dur işareti" -> 1. sırada (z=4.6) (docs/OLCUM.md).
    // Bu yüzden bilinen zayıf ifadeler, aynı anlama gelen ve modelin iyi bildiği biçime çevrilir. Önce tam ifadeler, sonra sözcükler.
    private val PHRASES = listOf(
        "dur levhası" to "stop tabelası", "dur tabelası" to "stop tabelası", "dur işareti" to "stop tabelası",
        "trafik lambası" to "trafik ışığı",
    )
    private val WORDS = mapOf("levhası" to "tabelası", "levha" to "tabela", "levhalar" to "tabelalar", "muz" to "banana", "muzlar" to "bananas")

    fun normalize(userText: String): String {
        var text = TurkishFold.restore(userText.trim().lowercase(TR)) // "kirmizi otobus" -> "kırmızı otobüs"
        for ((from, to) in PHRASES) text = text.replace(from, to)
        return text.split(" ").joinToString(" ") { WORDS[it] ?: it }
    }

    fun build(userText: String): String {
        // Küçük harfe çevir: model büyük/küçük harfe duyarlı ("Pizza" ve "pizza" farklı parçalanır),
        // klavyeler ilk harfi kendiliğinden büyütebilir. Türkçe kuralıyla: I -> ı, İ -> i.
        return "bir ${normalize(userText)} fotoğrafı"
    }
}
