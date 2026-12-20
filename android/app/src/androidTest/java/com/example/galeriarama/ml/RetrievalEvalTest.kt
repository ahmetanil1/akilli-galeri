package com.example.galeriarama.ml

import android.Manifest
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.galeriarama.data.IndexedPhoto
import com.example.galeriarama.data.MediaStoreReader
import org.junit.Test
import org.junit.runner.RunWith

// Arama kalitesi ölçümü (rapor 1.1.3): 12 kategori, her biri için Türkçe sorgu, farklı cümle şablonları.
// Doğru cevaplar androidTest/assets/labels.tsv (COCO kategorileri). Sonuçlar Logcat'e (etiket GaleriEval) yazılır.
@RunWith(AndroidJUnit4::class)
class RetrievalEvalTest {

    private val queries = linkedMapOf(
        "dog" to "köpek", "cat" to "kedi", "horse" to "at", "pizza" to "pizza",
        "bicycle" to "bisiklet", "bus" to "otobüs", "airplane" to "uçak", "train" to "tren",
        "elephant" to "fil", "giraffe" to "zürafa", "teddy bear" to "oyuncak ayı", "banana" to "muz",
    )
    private val templates = listOf(
        "{q}", "{q} görüntüsü", "{q} fotoğrafı", "bir {q} fotoğrafı", "{q} resmi",
        "içinde {q} olan bir fotoğraf", "{q} var",
    )

    // Topluluk: birden çok şablonun vektörünü ortalayıp tekrar uzunluğu 1 yap.
    private val ensembles = linkedMapOf(
        "TOPLULUK-A (bir X fotoğrafı + içinde X olan bir fotoğraf)" to listOf("bir {q} fotoğrafı", "içinde {q} olan bir fotoğraf"),
        "TOPLULUK-B (A + X görüntüsü)" to listOf("bir {q} fotoğrafı", "içinde {q} olan bir fotoğraf", "{q} görüntüsü"),
        "TOPLULUK-C (hepsi)" to templates,
    )

    @Test
    fun olc() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        inst.uiAutomation.grantRuntimePermission(ctx.packageName, Manifest.permission.READ_MEDIA_IMAGES)

        // dosya adı -> kategoriler
        val labels = HashMap<String, MutableSet<String>>()
        inst.context.assets.open("labels.tsv").bufferedReader().readLines().filter { it.isNotBlank() }.forEach {
            val (file, cat) = it.split("\t"); labels.getOrPut(file) { mutableSetOf() } += cat
        }

        val photos = MediaStoreReader.readAll(ctx).filter { it.name in labels }
        val items = ImageEncoder(ctx).use { enc ->
            photos.map { IndexedPhoto(it.id, it.name, enc.encode(ImagePrep.fromUri(ctx, it.uri))) }
        }
        Log.i("GaleriEval", "foto sayısı: ${items.size}")

        TextEncoder(ctx).use { te ->
            val all: List<Pair<String, List<String>>> = templates.map { it to listOf(it) } + ensembles.map { it.key to it.value }
            for ((template, parts) in all) {
                var hit1 = 0; var p5 = 0.0; var ap = 0.0
                val perQuery = StringBuilder()
                for ((cat, tr) in queries) {
                    val relevant = items.filter { cat in labels.getValue(it.name) }.map { it.id }.toSet()
                    val sum512 = FloatArray(512)
                    for (t in parts) te.encode(t.replace("{q}", tr)).forEachIndexed { i, v -> sum512[i] += v }
                    val ranked = Search.rank(Vectors.normalize(sum512), items, top = items.size)
                    if (ranked.first().id in relevant) hit1++
                    p5 += ranked.take(5).count { it.id in relevant } / 5.0
                    var found = 0; var sum = 0.0
                    ranked.forEachIndexed { i, h -> if (h.id in relevant) { found++; sum += found.toDouble() / (i + 1) } }
                    val q = sum / relevant.size
                    ap += q
                    perQuery.append("$tr=%.2f ".format(q))
                }
                val n = queries.size
                Log.i("GaleriEval", "ŞABLON \"$template\"  Hit@1=%d/%d  P@5=%.3f  mAP=%.3f".format(hit1, n, p5 / n, ap / n))
                Log.i("GaleriEval", "   AP: $perQuery")
            }
        }
    }
}
