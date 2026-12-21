package com.example.galeriarama.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultFilterTest {
    private fun hits(vararg scores: Float) =
        scores.sortedDescending().mapIndexed { i, s -> Hit(i.toLong(), "f$i", s) }

    @Test fun belirgin_tek_ayrisan_foto_Found_ve_sadece_o_gosterilir() {
        val ranked = hits(*(FloatArray(99) { 0.20f + (it % 5) * 0.001f } + 0.40f))
        val out = ResultFilter.decide(ranked)
        assertTrue(out is ResultFilter.Outcome.Found)
        assertEquals(1, out.hits.size)
    }

    // Hiçbir fotoğraf ayrışmasa da "bulunamadı" denmez: en yakın NEAREST_SHOWN fotoğraf Near olarak gösterilir.
    @Test fun puanlar_birbirine_cok_yakinsa_en_yakinlar_Near() {
        val ranked = hits(*FloatArray(100) { 0.25f + (it % 7) * 0.0005f })
        val out = ResultFilter.decide(ranked)
        assertTrue(out is ResultFilter.Outcome.Near)
        assertEquals(ResultFilter.NEAREST_SHOWN, out.hits.size)
        assertEquals(ranked.take(ResultFilter.NEAREST_SHOWN), out.hits)
    }

    @Test fun hepsi_ayniysa_Near() {
        val out = ResultFilter.decide(hits(*FloatArray(50) { 0.3f }))
        assertTrue(out is ResultFilter.Outcome.Near)
        assertEquals(ResultFilter.NEAREST_SHOWN, out.hits.size)
    }

    @Test fun kucuk_galeride_ilk_12_gosterilir() {
        val out = ResultFilter.decide(hits(*FloatArray(15) { 0.2f + it * 0.01f }))
        assertTrue(out is ResultFilter.Outcome.Found)
        assertEquals(12, out.hits.size)
    }

    @Test fun bos_galeri_None() = assertTrue(ResultFilter.decide(emptyList()) is ResultFilter.Outcome.None)

    private val strong = hits(*(FloatArray(99) { 0.20f + (it % 5) * 0.001f } + 0.40f))

    // Kontrast tek başına "bulunamadı" demez: çok düşük bile olsa fotoğraflar "en yakın sonuçlar" olarak gösterilir.
    @Test fun cok_dusuk_kontrast_None_yapmaz_Near_yapar() {
        val out = ResultFilter.decide(strong, contrast = -0.06f)
        assertTrue(out is ResultFilter.Outcome.Near)
        assertEquals(ResultFilter.NEAREST_SHOWN, out.hits.size) // 1 fotoğraf eşiği geçti, liste 15'e tamamlanır
        assertEquals(strong.first(), out.hits.first())
    }

    @Test fun orta_kontrast_Found_olanı_Near_yapar() =
        assertTrue(ResultFilter.decide(strong, contrast = -0.027f) is ResultFilter.Outcome.Near)

    @Test fun iyi_kontrast_Found_kalir() =
        assertTrue(ResultFilter.decide(strong, contrast = 0.01f) is ResultFilter.Outcome.Found)
}
