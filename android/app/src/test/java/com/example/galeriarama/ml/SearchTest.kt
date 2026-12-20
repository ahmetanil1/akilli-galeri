package com.example.galeriarama.ml

import com.example.galeriarama.data.IndexedPhoto
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTest {
    @Test
    fun en_benzer_fotograf_basa_gelir_ve_top_siniri_uygulanir() {
        val items = listOf(
            IndexedPhoto(1, "a", floatArrayOf(1f, 0f)),
            IndexedPhoto(2, "b", floatArrayOf(0f, 1f)),
            IndexedPhoto(3, "c", floatArrayOf(0.6f, 0.8f)),
        )
        val hits = Search.rank(floatArrayOf(0f, 1f), items, top = 2)
        assertEquals(listOf(2L, 3L), hits.map { it.id })
    }
}
