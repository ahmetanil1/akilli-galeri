package com.example.galeriarama.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

// Emülatörde çalışır: gerçek SQLite'a yazıp okur. dbName=null -> bellekte geçici DB, gerçek indekse dokunmaz.
@RunWith(AndroidJUnit4::class)
class IndexDbTest {
    @Test
    fun yaz_oku_ayni_vektor_gelir() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = IndexDb(ctx, dbName = null)
        val v = FloatArray(512) { it / 512f }

        db.put(7L, "deneme.jpg", v)

        assertEquals(setOf(7L), db.indexedIds())
        assertEquals(1, db.count())
        assertArrayEquals(v, db.loadAll().single().vector, 0f)
        db.close()
    }

    @Test
    fun bütun_ve_parca_vektorleri_birlikte_saklanir() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = IndexDb(ctx, dbName = null)
        val whole = FloatArray(512) { 1f }
        val parts = List(6) { i -> FloatArray(512) { (i + 2).toFloat() } }

        db.put(1L, "a.jpg", listOf(whole) + parts)

        val row = db.loadAll().single()
        assertArrayEquals(whole, row.vector, 0f)
        assertEquals(6, row.parts.size)
        assertArrayEquals(parts[5], row.parts[5], 0f)
        db.close()
    }

    @Test
    fun galeriden_silinen_fotograf_indeksten_de_atilir() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = IndexDb(ctx, dbName = null)
        for (id in 1L..3L) db.put(id, "f$id.jpg", FloatArray(512))

        db.retainOnly(setOf(1L, 3L))

        assertEquals(setOf(1L, 3L), db.indexedIds())
        db.close()
    }
}
