package com.example.galeriarama.ml

import android.Manifest
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.galeriarama.data.IndexedPhoto
import com.example.galeriarama.data.MediaStoreReader
import org.junit.Test
import org.junit.runner.RunWith

// Cümle/kelime sorguları + eşik kalibrasyonu. ~370 fotoğraf, ~43 Türkçe sorgu (assets/sorgular.tsv).
// Doğru cevaplar: fotoğrafın 5 İngilizce açıklamasından BİRİ sorgunun anahtar kelimelerini içeriyorsa (assets/captions.tsv).
// Anahtar kelime formatı: "a+b|c" = (a) VE (b ya da c). Etiket: GaleriEval
@RunWith(AndroidJUnit4::class)
class SentenceEvalTest {

    private class Q(val tr: String, val groups: List<List<Regex>>)

    private fun parse(spec: String) = spec.split("+").map { g -> g.split("|").map { Regex("\\b${Regex.escape(it)}\\b") } }

    @Test
    fun olc() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        inst.uiAutomation.grantRuntimePermission(ctx.packageName, Manifest.permission.READ_MEDIA_IMAGES)

        val captions = HashMap<String, List<String>>() // dosya -> 5 açıklama
        inst.context.assets.open("captions.tsv").bufferedReader().readLines().filter { it.isNotBlank() }.forEach {
            val (f, c) = it.split("\t"); captions[f] = c.split(" ; ")
        }
        val queries = inst.context.assets.open("sorgular.tsv").bufferedReader().readLines().filter { it.isNotBlank() }
            .map { val (tr, spec) = it.split("\t"); Q(tr, parse(spec)) }

        val photos = MediaStoreReader.readAll(ctx).filter { it.name in captions }
        val items = ImageEncoder(ctx).use { enc ->
            photos.map { p ->
                val v = ImagePrep.decodeWithTiles(ctx, p.uri).map { enc.encode(it) } // bütün + parçalar (üretimdeki gibi)
                IndexedPhoto(p.id, p.name, v[0], v.drop(1))
            }
        }
        Log.i("GaleriEval", "foto sayısı: ${items.size}, sorgu sayısı: ${queries.size}")

        // Her sorgunun doğru cevap kümesi
        fun relevant(q: Q): Set<Long> = items.filter { item ->
            captions.getValue(item.name).any { cap -> q.groups.all { g -> g.any { it.containsMatchIn(cap) } } }
        }.map { it.id }.toSet()

        TextEncoder(ctx).use { te ->
            // --- "VAR mı YOK mu?" ayrım tablosu: z ve "kelime dağarcığına göre fark" ---
            val vocabObj = Suggestions.build(te, items)
            Log.i("GaleriEval", "dağarcık: ${vocabObj.entries.size} ifade (kontrast için ${vocabObj.entries.count { it.forContrast }})")
            val rowsP = ArrayList<String>(); val rowsA = ArrayList<String>()
            val outcomes = HashMap<String, Int>() // "VAR->Found" gibi sayaçlar
            for (q in queries) {
                val rel = relevant(q)
                val qv = QueryEncoder.encode(te, q.tr)
                val ranked = Search.rank(qv, items, top = items.size)
                val topZ = ResultFilter.topZ(ranked)
                // üretimdeki gibi: ilk 3 sonucun, puanı veren vektör üzerinden dağarcık farkı
                val fark3 = vocabObj.contrast(q.tr, ranked.take(3).map { it.score to it.best!! })
                val fark1 = vocabObj.contrast(q.tr, ranked.take(3).map { it.score to it.best!! }, excludeRelated = false) // eski kural, karşılaştırma için
                val decision = ResultFilter.decide(ranked, fark3)
                val key = (if (rel.isEmpty()) "YOK" else "VAR") + "->" + decision::class.simpleName
                outcomes[key] = (outcomes[key] ?: 0) + 1
                val row = "%-26s doğru=%2d z=%.1f gösterilen=%2d eski=%+.3f yeni=%+.3f karar=%s".format(q.tr, rel.size, topZ, decision.hits.size, fark1, fark3, decision::class.simpleName)
                (if (rel.isEmpty()) rowsA else rowsP) += row
            }
            Log.i("GaleriEval", "KARAR ÖZETİ: " + outcomes.toSortedMap().entries.joinToString("  ") { "${it.key}=${it.value}" })
            rowsP.forEach { Log.i("GaleriEval", "VAR  $it") }
            rowsA.forEach { Log.i("GaleriEval", "YOK  $it") }
            for ((mode, encode) in listOf<Pair<String, (String) -> FloatArray>>(
                "ham sorgu" to { s -> te.encode(s) }, "üretim (TR şablon + EN)" to { s -> QueryEncoder.encode(te, s) })) {
                var hit1 = 0; var n = 0; var ap = 0.0; var p5 = 0.0
                val present = ArrayList<Float>(); val absent = ArrayList<Float>()
                val perQuery = StringBuilder()
                val margins = listOf(0.01f, 0.02f, 0.03f, 0.04f, 0.05f, 0.06f, 0.08f)
                val prec = FloatArray(margins.size); val rec = FloatArray(margins.size); val f1 = FloatArray(margins.size)
                val kept = FloatArray(margins.size)
                val zs = listOf(2f, 2.5f, 3f, 3.5f, 4f, 5f)
                val zp = FloatArray(zs.size); val zr = FloatArray(zs.size); val zf = FloatArray(zs.size); val zk = FloatArray(zs.size)
                val zPresent = ArrayList<Float>(); val zAbsent = ArrayList<Float>()
                for (q in queries) {
                    val rel = relevant(q)
                    val ranked = Search.rank(encode(q.tr), items, top = items.size)
                    val top = ranked.first().score
                    val all = ranked.map { it.score }
                    val mean = all.average().toFloat()
                    val std = Math.sqrt(all.map { (it - mean) * (it - mean).toDouble() }.average()).toFloat()
                    val z = { v: Float -> (v - mean) / std }
                    if (rel.isEmpty()) { absent += top; zAbsent += z(top); perQuery.append("${q.tr}[yok]=%.3f ".format(top)); continue }
                    present += top; zPresent += z(top); n++
                    if (ranked.first().id in rel) hit1++
                    p5 += ranked.take(5).count { it.id in rel } / 5.0
                    var found = 0; var sum = 0.0
                    ranked.forEachIndexed { i, h -> if (h.id in rel) { found++; sum += found.toDouble() / (i + 1) } }
                    ap += sum / rel.size
                    perQuery.append("${q.tr}(${rel.size})=%.2f/%.3f ".format(sum / rel.size, top))
                    zs.forEachIndexed { zi, t ->
                        val shown = ranked.filter { z(it.score) >= t }
                        if (shown.isEmpty()) { zk[zi] += 0f; return@forEachIndexed } // hiçbir şey gösterilmedi: kesinlik/duyarlılık 0 sayılır
                        val tp = shown.count { it.id in rel }
                        val p = tp.toFloat() / shown.size; val r = tp.toFloat() / rel.size
                        zp[zi] += p; zr[zi] += r; zf[zi] += if (p + r == 0f) 0f else 2 * p * r / (p + r)
                        zk[zi] += shown.size.toFloat()
                    }
                    margins.forEachIndexed { mi, m ->
                        val shown = ranked.filter { it.score >= top - m }
                        val tp = shown.count { it.id in rel }
                        val p = tp.toFloat() / shown.size; val r = tp.toFloat() / rel.size
                        prec[mi] += p; rec[mi] += r; f1[mi] += if (p + r == 0f) 0f else 2 * p * r / (p + r)
                        kept[mi] += shown.size.toFloat()
                    }
                }
                Log.i("GaleriEval", "=== $mode: sorgu=$n  Hit@1=$hit1/$n  P@5=%.3f  mAP=%.3f".format(p5 / n, ap / n))
                Log.i("GaleriEval", "   (sorgu(doğru sayısı)=AP/en yüksek puan) $perQuery")
                margins.forEachIndexed { mi, m ->
                    Log.i("GaleriEval", "   marj=%.2f  kesinlik=%.3f  duyarlılık=%.3f  F1=%.3f  ort.gösterilen=%.1f".format(m, prec[mi] / n, rec[mi] / n, f1[mi] / n, kept[mi] / n))
                }
                zs.forEachIndexed { zi, t ->
                    Log.i("GaleriEval", "   z>=%.1f  kesinlik=%.3f  duyarlılık=%.3f  F1=%.3f  ort.gösterilen=%.1f".format(t, zp[zi] / n, zr[zi] / n, zf[zi] / n, zk[zi] / n))
                }
                zPresent.sort(); zAbsent.sort()
                Log.i("GaleriEval", "   VAR olan sorguların en yüksek z'leri: ${zPresent.joinToString(" ") { "%.1f".format(it) }}")
                Log.i("GaleriEval", "   YOK olan sorguların en yüksek z'leri: ${zAbsent.joinToString(" ") { "%.1f".format(it) }}")
                present.sort(); absent.sort()
                Log.i("GaleriEval", "   VAR olan sorguların en yüksek puanları (sıralı): ${present.joinToString(" ") { "%.3f".format(it) }}")
                Log.i("GaleriEval", "   YOK olan sorguların en yüksek puanları (sıralı): ${absent.joinToString(" ") { "%.3f".format(it) }}")
            }
        }
    }
}
