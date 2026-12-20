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

    @Test fun puanlar_birbirine_cok_yakinsa_hicbiri_ayrismaz_None() {
        val ranked = hits(*FloatArray(100) { 0.25f + (it % 7) * 0.0005f })
        assertTrue(ResultFilter.decide(ranked) is ResultFilter.Outcome.None)
    }

    @Test fun hepsi_ayniysa_None() {
        assertTrue(ResultFilter.decide(hits(*FloatArray(50) { 0.3f })) is ResultFilter.Outcome.None)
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
        assertEquals(1, out.hits.size)
    }

    @Test fun orta_kontrast_Found_olanı_Near_yapar() =
        assertTrue(ResultFilter.decide(strong, contrast = -0.027f) is ResultFilter.Outcome.Near)

    @Test fun iyi_kontrast_Found_kalir() =
        assertTrue(ResultFilter.decide(strong, contrast = 0.01f) is ResultFilter.Outcome.Found)
}
