package com.example.galeriarama.data

import java.nio.ByteBuffer
import java.nio.ByteOrder

// Veritabanı bir sayı listesini (FloatArray) doğrudan saklayamaz; "BLOB" (ham bayt dizisi) saklar.
// Bu yüzden FloatArray <-> ByteArray dönüşümü yapıyoruz. Bir float = 4 bayt.
// 512 sayılık vektör = 512 * 4 = 2048 bayt.
object VectorCodec {

    fun toBytes(v: FloatArray): ByteArray {
        val buf = ByteBuffer.allocate(v.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        buf.asFloatBuffer().put(v) // tüm float'ları arka arkaya yaz
        return buf.array()
    }

    fun toFloats(b: ByteArray): FloatArray {
        val out = FloatArray(b.size / 4)
        ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(out)
        return out
    }
}
