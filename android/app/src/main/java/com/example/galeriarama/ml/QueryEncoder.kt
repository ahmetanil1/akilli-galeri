package com.example.galeriarama.ml

// Sorgu metni -> arama vektörü (üretimdeki tek yol: SearchScreen ve Suggestions bunu kullanır).
// Türkçe vektör ("bir X fotoğrafı") + çevrilebiliyorsa İngilizce vektör ("a photo of X") toplanıp uzunluğu 1'e getirilir.
object QueryEncoder {
    const val EN_WEIGHT = 1f // İngilizce vektörün ağırlığı (Türkçe = 1)

    fun encode(te: TextEncoder, text: String, enWeight: Float = EN_WEIGHT): FloatArray {
        val tr = te.encode(QueryPrompt.build(text))
        val en = EnglishQuery.translate(text) ?: return tr
        val e = te.encode("a photo of $en")
        return Vectors.normalize(FloatArray(tr.size) { tr[it] + enWeight * e[it] })
    }
}
