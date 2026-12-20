package com.example.galeriarama.ml

import android.graphics.ImageDecoder
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// Doğruluk testi: aynı fotoğrafı Python (referans) ve bizim Kotlin kodumuz modelden geçirince
// çıkan vektörler neredeyse aynı olmalı (benzerlik > 0.93). Referanslar androidTest/assets/golden_*.txt.
@RunWith(AndroidJUnit4::class)
class ImageEncoderTest {
    @Test
    fun kotlin_vektoru_python_referansina_esit() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val testAssets = inst.context.assets // test paketinin kendi asset'leri (fotoğraf + referans)
        ImageEncoder(inst.targetContext).use { encoder ->
            for (n in listOf("000000000776", "000000001584")) {
                val bmp = ImagePrep.decode(ImageDecoder.createSource(testAssets, "$n.jpg"))
                val t0 = System.nanoTime()
                val vec = encoder.encode(bmp)
                val ms = (System.nanoTime() - t0) / 1_000_000
                val golden = testAssets.open("golden_$n.txt").bufferedReader().readLines()
                    .map { it.toFloat() }.toFloatArray()

                val cos = Vectors.dot(vec, golden)
                Log.i("GaleriTest", "$n benzerlik=$cos süre=${ms}ms")
                assertEquals(512, vec.size)
                assertTrue("benzerlik düşük: $cos", cos > 0.93f)
            }
        }
    }
}
