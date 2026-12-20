package com.example.galeriarama.ml

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Bilgisayarda çalışır. Gerçek vocab.txt ile, Python'un (HuggingFace) ürettiği token numaralarıyla karşılaştırır.
class WordPieceTokenizerTest {
    // Gradle testleri modül klasöründen (android/app) çalıştırır.
    private val tokenizer = WordPieceTokenizer(File("../../ml/models/vocab.txt").readLines())
    private val golden = File("src/androidTest/assets/golden_text.tsv").readLines().filter { it.isNotBlank() }

    @Test
    fun token_numaralari_python_ile_ayni() {
        assertTrue("golden dosyası boş", golden.isNotEmpty())
        for (line in golden) {
            val (query, idsText) = line.split("\t")
            val expected = idsText.split(",").map { it.toInt() }.toIntArray()
            assertArrayEquals("cümle: $query", expected, tokenizer.encode(query))
        }
    }

    @Test
    fun cok_uzun_cumle_128_ile_sinirlanir_ve_SEP_ile_biter() {
        val ids = tokenizer.encode("kedi ".repeat(500))
        assertTrue(ids.size <= 128)
        assertTrue(ids.first() == 101 && ids.last() == 102)
    }
}
