package com.example.galeriarama.ml

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.galeriarama.data.IndexDb
import com.example.galeriarama.ml.Suggestions.tagsFor
import org.junit.Test
import org.junit.runner.RunWith

// Hızlı sorgu denemesi: uygulamanın ZATEN kurulu indeksini okur (yeniden indekslemez), sorguları ve karar kuralını ölçer.
// assets/probe.tsv: sorgu<TAB>COCO kategorisi (doğru cevap = o kategoriden nesne içeren, alanı >= %0.5 olan fotoğraflar). Etiket: GaleriProbe
@RunWith(AndroidJUnit4::class)
class QueryProbeTest {
    @Test
    fun dene() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val objects = HashMap<String, Map<String, Float>>()
        inst.context.assets.open("objects.tsv").bufferedReader().readLines().filter { it.isNotBlank() }.forEach { line ->
            val (f, o) = line.split("\t"); objects[f] = o.split(";").associate { val (c, r) = it.split(":"); c to r.toFloat() }
        }
        val probes = inst.context.assets.open("probe.tsv").bufferedReader().readLines().filter { it.isNotBlank() }.map { it.split("\t") }
        val items = IndexDb(ctx).loadAll()
        Log.i("GaleriProbe", "indeks: ${items.size} foto, foto başına ort. ${items.sumOf { 1 + it.parts.size } / items.size} vektör")
        TextEncoder(ctx).use { te ->
            val vocab = Suggestions.build(te, items)
            // Etiket denemesi: farklı eşiklerle bazı fotoğrafların etiketleri
            for (name in listOf("000000232646.jpg", "000000104198.jpg", "000000101420.jpg", "000000139.jpg".padStart(16, '0'), "000000001532.jpg", "000000006040.jpg")) {
                val item = items.firstOrNull { it.name == name } ?: continue
                Log.i("GaleriProbe", "ETİKET $name: " + vocab.tagsFor(item).joinToString(", "))
            }
            for ((q, cat) in probes) {
                val truth = items.filter { (objects[it.name]?.get(cat) ?: 0f) >= 0.005f }.map { it.id }.toSet()
                val ranked = Search.rank(te.encode(QueryPrompt.build(q)), items, top = items.size)
                val scores = ranked.map { it.score }; val mean = scores.average().toFloat()
                val std = Math.sqrt(scores.map { (it - mean) * (it - mean).toDouble() }.average()).toFloat()
                val contrast = vocab.contrast(q, ranked.take(3).map { it.score to it.best!! })
                val decision = ResultFilter.decide(ranked, contrast)
                val bestTruthRank = ranked.indexOfFirst { it.id in truth }
                val inTop21 = ranked.take(21).count { it.id in truth }
                val tz = if (bestTruthRank >= 0) (ranked[bestTruthRank].score - mean) / std else 0f
                Log.i("GaleriProbe", "%-22s doğru=%2d  ilk doğru sırası=%3d (z=%.1f)  ilk21'de=%d  en iyi z=%.1f  fark=%+.3f  karar=%s(%d)".format(
                    q, truth.size, bestTruthRank + 1, tz, inTop21, (ranked[0].score - mean) / std, contrast, decision::class.simpleName, decision.hits.size))
            }
        }
    }
}
