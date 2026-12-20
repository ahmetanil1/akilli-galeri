package com.example.galeriarama.ml

import kotlin.math.sqrt

// Vektör işlemleri. Vektör = bir sayı listesi (FloatArray), burada 512 sayı.
object Vectors {

    // Uzunluğu 1 yap: her sayıyı vektörün boyuna böl.
    // Neden? Uzunluğu 1 olan iki vektörün iç çarpımı = benzerlikleri (-1 ile 1 arası). Aramada bunu kullanacağız.
    fun normalize(v: FloatArray): FloatArray {
        var sum = 0f
        for (x in v) sum += x * x
        val len = sqrt(sum)
        return FloatArray(v.size) { v[it] / len }
    }

    // İç çarpım: karşılıklı sayıları çarpıp topla. Uzunluğu 1 olan vektörlerde "ne kadar benzer"i verir.
    fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }
}
