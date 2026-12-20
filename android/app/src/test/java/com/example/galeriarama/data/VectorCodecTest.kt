package com.example.galeriarama.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

// Bilgisayarda (emülatörsüz) çalışan hızlı birim testi.
class VectorCodecTest {
    @Test
    fun floatListesi_bayta_cevrilip_geri_ayni_gelir() {
        val v = floatArrayOf(0.5f, -1.25f, 3.0f, 0.0f)
        val geri = VectorCodec.toFloats(VectorCodec.toBytes(v))
        assertArrayEquals(v, geri, 0f)
    }

    @Test
    fun bayt_boyutu_float_sayisinin_4_kati() {
        assertEquals(2048, VectorCodec.toBytes(FloatArray(512)).size)
    }
}
