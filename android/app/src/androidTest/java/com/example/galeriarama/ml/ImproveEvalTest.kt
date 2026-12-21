package com.example.galeriarama.ml

import android.Manifest
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.example.galeriarama.data.IndexedPhoto
import com.example.galeriarama.data.MediaStoreReader
import org.junit.Test

// Doğru cevap bulma iyileştirmelerinin karşılaştırması (etiket: GaleriImprove). Aynı 369 fotoğraf, aynı 38 "var" sorgusu
// (assets/sorgular.tsv; doğru cevap = fotoğrafın 5 açıklamasından birinde anahtar kelimeler). Varyantlar:
//   TR = yalnızca Türkçe şablon (eski), EN = yalnızca İngilizce, TR+EN = ortalama; geri bildirimli (Rocchio) sıralama denendi ve mAP'yi düşürdüğü için koddan çıkarıldı (docs).
class ImproveEvalTest {
    private class Q(val tr: String, val groups: List<List<Regex>>)
    private fun parse(spec: String) = spec.split("+").map { g -> g.split("|").map { Regex("\\b${Regex.escape(it)}\\b") } }

    @Test
    fun karsilastir() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        inst.uiAutomation.grantRuntimePermission(ctx.packageName, Manifest.permission.READ_MEDIA_IMAGES)
        val captions = HashMap<String, List<String>>()
        inst.context.assets.open("captions.tsv").bufferedReader().readLines().filter { it.isNotBlank() }.forEach {
            val (f, c) = it.split("\t"); captions[f] = c.split(" ; ")
        }
        val queries = inst.context.assets.open("sorgular.tsv").bufferedReader().readLines().filter { it.isNotBlank() }
            .map { val (tr, spec) = it.split("\t"); Q(tr, parse(spec)) }
        val photos = MediaStoreReader.readAll(ctx).filter { it.name in captions }
        val items = ImageEncoder(ctx).use { enc ->
            photos.map { p -> val v = ImagePrep.decodeWithTiles(ctx, p.uri).map { enc.encode(it) }; IndexedPhoto(p.id, p.name, v[0], v.drop(1)) }
        }
        fun relevant(q: Q) = items.filter { item -> captions.getValue(item.name).any { cap -> q.groups.all { g -> g.any { it.containsMatchIn(cap) } } } }.map { it.id }.toSet()
        val present = queries.filter { relevant(it).isNotEmpty() }
        Log.i("GaleriImprove", "foto=${items.size} sorgu=${present.size}")

        TextEncoder(ctx).use { te ->
            val tr = present.associate { it.tr to te.encode(QueryPrompt.build(it.tr)) }
            val en = present.associate { it.tr to EnglishQuery.translate(it.tr)?.let { s -> te.encode("a photo of $s") } }
            Log.i("GaleriImprove", "İngilizce karşılığı olan sorgu: ${en.values.count { it != null }}/${present.size}; örnek: " +
                present.take(8).joinToString(" | ") { "${it.tr}=${EnglishQuery.translate(it.tr)}" })

            fun mix(q: String, wTr: Float, wEn: Float): FloatArray {
                val e = en[q] ?: return tr.getValue(q)
                val t = tr.getValue(q)
                return Vectors.normalize(FloatArray(t.size) { wTr * t[it] + wEn * e[it] })
            }
            fun eval(name: String, vec: (String) -> FloatArray) {
                var hit1 = 0; var ap = 0.0; var p5 = 0.0; var zF1 = 0.0
                val per = StringBuilder()
                for (q in present) {
                    val rel = relevant(q)
                    val v = vec(q.tr)
                    val ranked = Search.rank(v, items, top = items.size)
                    if (ranked.first().id in rel) hit1++
                    p5 += ranked.take(5).count { it.id in rel } / 5.0
                    var found = 0; var sum = 0.0
                    ranked.forEachIndexed { i, h -> if (h.id in rel) { found++; sum += found.toDouble() / (i + 1) } }
                    val a = sum / rel.size; ap += a
                    per.append("${q.tr}=%.2f ".format(a))
                    val sc = ranked.map { it.score }; val m = sc.average(); val sd = Math.sqrt(sc.map { (it - m) * (it - m) }.average())
                    val shown = ranked.filter { (it.score - m) / sd >= 2.5 }
                    if (shown.isNotEmpty()) { val tp = shown.count { it.id in rel }; val p = tp.toDouble() / shown.size; val r = tp.toDouble() / rel.size; if (p + r > 0) zF1 += 2 * p * r / (p + r) }
                }
                val n = present.size
                Log.i("GaleriImprove", "%-34s Hit@1=%2d/%d  P@5=%.3f  mAP=%.3f  F1(z2.5)=%.3f".format(name, hit1, n, p5 / n, ap / n, zF1 / n))
                if (name.startsWith("TR+EN w1") || name == "TR  (eski)") Log.i("GaleriImprove", "   AP: $per")
            }
            eval("TR  (eski)", { tr.getValue(it) })
            eval("EN yalnızca", { en[it] ?: tr.getValue(it) })
            eval("TR+EN w0.5", { mix(it, 1f, 0.5f) })
            eval("TR+EN w1", { mix(it, 1f, 1f) })
            eval("TR+EN w2", { mix(it, 1f, 2f) })
        }
    }
}
