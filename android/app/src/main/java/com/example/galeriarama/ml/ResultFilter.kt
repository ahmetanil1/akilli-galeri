package com.example.galeriarama.ml

import kotlin.math.sqrt

// "Hangi sonuçlar gösterilmeye değer?" kararı.
//
// Sorun: iç çarpım puanları (0.2-0.3) tek başına anlamsız; her sorguda ölçek farklı, ve galeride olmayan bir şey aratınca
// bile en yüksek puan "gerçek eşleşme" kadar yüksek çıkabiliyor. Sabit eşik (ör. 0.26) bu yüzden güvenilmez (docs/OLCUM.md).
//
// Çözüm: puanı SORGUNUN KENDİ dağılımına göre değerlendir. Galerideki tüm fotoğrafların puanının ortalaması ve
// standart sapması hesaplanır; bir fotoğrafın "z" değeri = (puan - ortalama) / sapma = "sıradan fotoğraflardan kaç sapma yukarıda".
// Gerçek eşleşmeler kalabalıktan belirgin ayrılır (yüksek z), alakasız fotoğraflar kalabalığın içinde kalır (düşük z).
object ResultFilter {
    const val Z_SHOW = 2.5f        // bundan düşük z'li fotoğrafı hiç gösterme (ölçümde en iyi F1)
    const val Z_CONFIDENT = 3.0f   // en iyi sonucun z'si bunun altındaysa "tam eşleşme yok, en yakınlar" de
    const val MAX_SHOWN = 40
    // "Dağarcık farkı" (Suggestions.Vocab.contrast) eşiği; 44 sorguda ayarlandı (docs/OLCUM.md).
    // Fark bunun altındaysa sonuçlar "tam eşleşme" sayılmaz, "en yakın sonuçlar" olarak gösterilir.
    // DİKKAT: fark "bulunamadı" demek için KULLANILMAZ. Parçalı indeksle ölçüldü: galeride olan küçük nesneler (şişe, dur levhası)
    // ile olmayan sorgular (uzay roketi) aynı fark aralığına düşüyor; "yok" demek var olan fotoğrafı saklamak olurdu.
    const val CONTRAST_NEAR = -0.024f
    const val NEAREST_SHOWN = 15   // hiçbir fotoğraf eşiği geçmezse yine de gösterilen en yakın sonuç sayısı
    const val MIN_GALLERY = 20     // çok küçük galeride istatistik anlamsız: ilk 12'yi göster

    sealed interface Outcome {
        val hits: List<Hit>
        data class Found(override val hits: List<Hit>) : Outcome  // güvenle eşleşti
        data class Near(override val hits: List<Hit>) : Outcome   // zayıf: "en yakın sonuçlar"
        data object None : Outcome { override val hits: List<Hit> = emptyList() } // yalnızca boş galeri
    }

    // ranked: Search.rank ile TÜM galeri için, büyükten küçüğe sıralı.
    // contrast: Vocab.contrast sonucu (null = henüz hesaplanamadı, yalnızca z kuralı uygulanır).
    fun decide(ranked: List<Hit>, contrast: Float? = null): Outcome {
        if (ranked.isEmpty()) return Outcome.None
        if (ranked.size < MIN_GALLERY) return Outcome.Found(ranked.take(12))
        // Hiçbir şey eşiği geçmese bile "bulunamadı" ile bitirme: en yakın NEAREST_SHOWN fotoğrafı "en yakın sonuçlar" olarak göster.
        val stats = Stats.of(ranked.map { it.score }) ?: return Outcome.Near(ranked.take(NEAREST_SHOWN))
        val shown = ranked.filter { stats.z(it.score) >= Z_SHOW }.take(MAX_SHOWN)
        if (shown.isEmpty()) return Outcome.Near(ranked.take(NEAREST_SHOWN))
        val confident = stats.z(ranked.first().score) >= Z_CONFIDENT && (contrast == null || contrast >= CONTRAST_NEAR)
        // Tam eşleşme değilse (Near) liste en az NEAREST_SHOWN'a tamamlanır: kullanıcı "en yakın" sonuçların bir sayfasını görür.
        return if (confident) Outcome.Found(shown) else Outcome.Near(ranked.take(maxOf(shown.size, NEAREST_SHOWN)))
    }

    // En yüksek puanın z değeri (öneri listesinde "galeride bu gerçekten var mı?" sorusu için).
    fun topZ(ranked: List<Hit>): Float {
        val stats = Stats.of(ranked.map { it.score }) ?: return 0f
        return stats.z(ranked.first().score)
    }

    private class Stats(val mean: Float, val std: Float) {
        fun z(v: Float) = (v - mean) / std
        companion object {
            fun of(scores: List<Float>): Stats? {
                if (scores.isEmpty()) return null
                val mean = scores.average().toFloat()
                val variance = scores.map { (it - mean) * (it - mean) }.average().toFloat()
                val std = sqrt(variance)
                return if (std < 1e-6f) null else Stats(mean, std) // hepsi aynıysa ayırt edilecek bir şey yok
            }
        }
    }
}
