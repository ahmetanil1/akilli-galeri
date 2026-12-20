package com.example.galeriarama.ml

import com.example.galeriarama.data.IndexedPhoto

// Bir arama sonucu: hangi fotoğraf, cümleye ne kadar benziyor (-1..1 arası; yüksek = daha iyi).
// best = puanı veren vektör (bütün fotoğraf ya da en iyi eşleşen parça); "kıyaslama" (contrast) için gerekir.
class Hit(val id: Long, val name: String, val score: Float, val best: FloatArray? = null)

object Search {

    // Aramanın tamamı bu fonksiyon: sorgu vektörü ile fotoğrafın vektörlerinin iç çarpımını al, EN İYİSİNİ puan say,
    // büyükten küçüğe sırala. Fotoğraflar TEKRAR analiz edilmez; hazır vektörler kullanılır.
    // Parçalar sayesinde köşedeki küçük bir nesne ("dur levhası") de kendi parçasında yüksek puan alır.
    // PART_PENALTY: parçalar bağlamdan kopuk olduğundan rastgele yüksek puan alabilir; bu yüzden parça puanından
    // küçük bir pay düşülür (ölçümle seçildi, docs/OLCUM.md).
    const val PART_PENALTY = 0.02f

    fun rank(query: FloatArray, items: List<IndexedPhoto>, top: Int = 30, useParts: Boolean = true, penalty: Float = PART_PENALTY): List<Hit> =
        items
            .map { score(query, it, useParts, penalty) }
            .sortedByDescending { it.score }
            .take(top)

    // Tek fotoğrafın puanı: bütün fotoğraf ile (cezalı) parçaların en iyisi.
    fun score(query: FloatArray, p: IndexedPhoto, useParts: Boolean = true, penalty: Float = PART_PENALTY): Hit {
        var best = p.vector
        var score = Vectors.dot(query, p.vector)
        if (useParts) for (v in p.parts) {
            val s = Vectors.dot(query, v) - penalty
            if (s > score) { score = s; best = v }
        }
        return Hit(p.id, p.name, score, best)
    }
}
