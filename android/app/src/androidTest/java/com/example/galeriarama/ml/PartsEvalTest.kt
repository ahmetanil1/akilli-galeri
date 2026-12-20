package com.example.galeriarama.ml

import android.Manifest
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.galeriarama.data.IndexedPhoto
import com.example.galeriarama.data.MediaStoreReader
import org.junit.Test
import org.junit.runner.RunWith

// "Fotoğrafın köşesindeki küçük nesne de bulunuyor mu?" ölçümü. Etiket: GaleriParts
// Doğru cevaplar COCO'nun elle çizilmiş nesne kutularından (assets/objects.tsv: dosya<TAB>kategori:alan oranı;...).
// Küçük nesne = fotoğrafın %0.5 ile %6'sını kaplayan nesne (ve fotoğrafta o kategoriden daha büyüğü yok).
// Konfigürasyonlar: G = sadece bütün fotoğraf (eski yöntem), P0/P2/P4 = bütün + parçalar (parça puanından 0 / 0.02 / 0.04 düşülür).
@RunWith(AndroidJUnit4::class)
class PartsEvalTest {

    private val tr = mapOf( // Türkçe sorgu -> COCO kategorisi
        "dur levhası" to "stop sign", "trafik ışığı" to "traffic light", "saat" to "clock", "şemsiye" to "umbrella",
        "şişe" to "bottle", "fincan" to "cup", "kitap" to "book", "vazo" to "vase", "araba" to "car", "insan" to "person",
        "bank" to "bench", "sandalye" to "chair", "kuş" to "bird", "dizüstü bilgisayar" to "laptop", "cep telefonu" to "cell phone",
        "televizyon" to "tv", "kravat" to "tie", "bisiklet" to "bicycle", "tekne" to "boat", "yangın musluğu" to "fire hydrant",
        "köpek" to "dog", "kedi" to "cat", "saksı bitkisi" to "potted plant", "çatal" to "fork", "bıçak" to "knife",
    )

    @Test
    fun olc() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        inst.uiAutomation.grantRuntimePermission(ctx.packageName, Manifest.permission.READ_MEDIA_IMAGES)

        val objects = HashMap<String, Map<String, Float>>() // dosya -> (kategori -> en büyük alan oranı)
        inst.context.assets.open("objects.tsv").bufferedReader().readLines().filter { it.isNotBlank() }.forEach { line ->
            val (f, o) = line.split("\t"); objects[f] = o.split(";").associate { val (c, r) = it.split(":"); c to r.toFloat() }
        }
        val captions = HashMap<String, List<String>>()
        inst.context.assets.open("captions.tsv").bufferedReader().readLines().filter { it.isNotBlank() }.forEach {
            val (f, c) = it.split("\t"); captions[f] = c.split(" ; ")
        }
        val queries = inst.context.assets.open("sorgular.tsv").bufferedReader().readLines().filter { it.isNotBlank() }
            .map { val (t, spec) = it.split("\t"); t to spec.split("+").map { g -> g.split("|").map { w -> Regex("\\b${Regex.escape(w)}\\b") } } }

        val photos = MediaStoreReader.readAll(ctx).filter { it.name in objects }
        val t0 = System.nanoTime()
        val items = ImageEncoder(ctx).use { enc ->
            photos.map { p ->
                val v = ImagePrep.decodeWithTiles(ctx, p.uri).map { enc.encode(it) }
                IndexedPhoto(p.id, p.name, v[0], v.drop(1))
            }
        }
        Log.i("GaleriParts", "indeks: ${items.size} foto, ${(System.nanoTime() - t0) / 1_000_000} ms, foto başına ort. ${items.sumOf { 1 + it.parts.size } / items.size} vektör")

        val configs = listOf("G" to (false to 0f), "P0" to (true to 0f), "P2" to (true to 0.02f), "P4" to (true to 0.04f))
        TextEncoder(ctx).use { te ->
            val small = StringBuilder(); val apSum = DoubleArray(configs.size); val rSum = DoubleArray(configs.size); var nCat = 0
            for ((q, cat) in tr) {
                val truth = items.filter { objects.getValue(it.name)[cat]?.let { r -> r in 0.005f..0.06f } == true }.map { it.id }.toSet()
                if (truth.size < 4) { Log.i("GaleriParts", "atlandı (küçük örnek <4): $q n=${truth.size}"); continue }
                val bigIds = items.filter { (objects.getValue(it.name)[cat] ?: 0f) > 0.06f }.map { it.id }.toSet() // büyük olanlar nötr
                nCat++
                val qv = te.encode(QueryPrompt.build(q))
                small.append("%-18s n=%2d ".format(q, truth.size))
                configs.forEachIndexed { ci, (name, cfg) ->
                    val ranked = Search.rank(qv, items, top = items.size, useParts = cfg.first, penalty = cfg.second).filter { it.id !in bigIds }
                    var found = 0; var sum = 0.0
                    ranked.forEachIndexed { i, h -> if (h.id in truth) { found++; sum += found.toDouble() / (i + 1) } }
                    val ap = sum / truth.size
                    val r21 = ranked.take(21).count { it.id in truth }.toDouble() / minOf(21, truth.size)
                    apSum[ci] += ap; rSum[ci] += r21
                    small.append("$name AP=%.2f R=%.2f | ".format(ap, r21))
                }
                small.append("\n")
            }
            Log.i("GaleriParts", "KÜÇÜK NESNE (kategori başına AP ve ilk-21 duyarlılığı):\n$small")
            configs.forEachIndexed { ci, (name, _) -> Log.i("GaleriParts", "KÜÇÜK NESNE ORTALAMA  $name: mAP=%.3f  R@21=%.3f  (%d kategori)".format(apSum[ci] / nCat, rSum[ci] / nCat, nCat)) }

            // Ana nesne (cümle/kelime) kalitesi bozuldu mu? 44 sorgu, açıklama tabanlı doğru cevaplar.
            fun relevant(g: List<List<Regex>>) = items.filter { captions[it.name]?.any { cap -> g.all { x -> x.any { it.containsMatchIn(cap) } } } == true }.map { it.id }.toSet()
            configs.forEach { (name, cfg) ->
                var n = 0; var hit1 = 0; var ap = 0.0; var p5 = 0.0; var f1 = 0.0
                for ((q, g) in queries) {
                    val rel = relevant(g); if (rel.isEmpty()) continue; n++
                    val ranked = Search.rank(te.encode(QueryPrompt.build(q)), items, top = items.size, useParts = cfg.first, penalty = cfg.second)
                    if (ranked.first().id in rel) hit1++
                    p5 += ranked.take(5).count { it.id in rel } / 5.0
                    var found = 0; var s = 0.0
                    ranked.forEachIndexed { i, h -> if (h.id in rel) { found++; s += found.toDouble() / (i + 1) } }
                    ap += s / rel.size
                    val scores = ranked.map { it.score }; val mean = scores.average().toFloat()
                    val std = Math.sqrt(scores.map { (it - mean) * (it - mean).toDouble() }.average()).toFloat()
                    val shown = ranked.filter { (it.score - mean) / std >= 2.5f }
                    val tp = shown.count { it.id in rel }
                    val p = if (shown.isEmpty()) 0f else tp.toFloat() / shown.size; val r = tp.toFloat() / rel.size
                    f1 += if (p + r == 0f) 0f else 2 * p * r / (p + r)
                }
                Log.i("GaleriParts", "ANA NESNE $name: sorgu=$n Hit@1=$hit1/$n P@5=%.3f mAP=%.3f F1(z>=2.5)=%.3f".format(p5 / n, ap / n, f1 / n))
            }
        }
    }
}
