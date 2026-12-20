package com.example.galeriarama.ml

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// Emülatörde: Kotlin'in ürettiği cümle vektörü, Python referansıyla neredeyse birebir aynı olmalı.
// (Burada küçültme gibi bir yaklaşıklık yok, o yüzden eşik yüksek: 0.999.)
@RunWith(AndroidJUnit4::class)
class TextEncoderTest {
    @Test
    fun kotlin_cumle_vektoru_python_referansina_esit() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val lines = inst.context.assets.open("golden_text.tsv").bufferedReader().readLines().filter { it.isNotBlank() }
        TextEncoder(inst.targetContext).use { encoder ->
            for (line in lines) {
                val (query, _, vecText) = line.split("\t")
                val golden = vecText.split(" ").map { it.toFloat() }.toFloatArray()
                val t0 = System.nanoTime()
                val vec = encoder.encode(query)
                val ms = (System.nanoTime() - t0) / 1_000_000
                val cos = Vectors.dot(vec, golden)
                Log.i("GaleriTest", "\"$query\" benzerlik=$cos süre=${ms}ms")
                assertEquals(512, vec.size)
                assertTrue("benzerlik düşük ($query): $cos", cos > 0.999f)
            }
        }
    }
}
