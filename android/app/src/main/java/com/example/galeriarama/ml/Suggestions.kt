package com.example.galeriarama.ml

import com.example.galeriarama.data.IndexedPhoto
import kotlin.math.sqrt

// "Bunu mu demek istediniz?" ve "Galerinde bunları bulabilirsin" önerileri.
//
// Fikir: hazır bir ifade listesi (renk x nesne, sahneler, eylemler) var. Her ifadeyi galeride ARATIRIZ; galeride gerçekten
// güçlü bir karşılığı olanlar "desteklenen" sayılır. Kullanıcı bir şey yazıp sonuç bulamazsa, yazdığına anlamca en yakın
// DESTEKLENEN ifadeleri öneririz. (Arama yine serbest metindir; liste sadece öneri içindir, aramayı sınırlamaz.)
object Suggestions {

    private val COLORS = listOf("kırmızı", "mavi", "sarı", "yeşil", "siyah", "beyaz", "turuncu", "kahverengi", "pembe", "gri")
    private val OBJECTS = listOf(
        "otobüs", "tren", "uçak", "araba", "kamyon", "bisiklet", "motosiklet", "tekne", "at", "köpek", "kedi", "fil",
        "zürafa", "inek", "koyun", "kuş", "ayı", "oyuncak ayı", "şemsiye", "masa", "sandalye", "kanepe", "pizza", "pasta",
        "sandviç", "muz", "elma", "portakal", "çiçek", "saat", "bina", "valiz",
    )
    private val SCENES = listOf(
        "plaj", "kar", "mutfak", "banyo", "tuvalet", "oturma odası", "yatak odası", "şehir sokağı", "deniz", "dağ", "çimenlik",
        "gökyüzü", "saat kulesi", "trafik ışığı", "havaalanı", "tren istasyonu", "park", "dizüstü bilgisayar", "televizyon",
    )
    private val ACTIONS = listOf(
        "tenis oynayan insan", "kayak yapan insan", "sörf yapan insan", "ata binen insan", "bisiklet süren insan",
        "kaykay yapan insan", "yemek yiyen insan", "uçurtma uçuran insan", "beyzbol oynayan insan", "çimende koşan köpek",
    )

    // Etiketler için ek ifadeler: fotoğrafın KÖŞESİNDEKİ küçük şeyleri de yakalamak için (dur levhası, şişe, kitap...).
    private val EXTRA = listOf(
        "insan", "kadın", "erkek", "çocuk", "bebek", "kalabalık", "yaya geçidi", "yol", "otoyol", "köprü", "tabela",
        "dur levhası", "trafik levhası", "yangın musluğu", "park sayacı", "bank", "ağaç", "ev", "gökdelen", "kule", "kilise",
        "çatı", "pencere", "kapı", "çit", "şişe", "fincan", "bardak", "tabak", "kase", "çatal", "bıçak", "kaşık",
        "şarap kadehi", "yemek", "sebze", "brokoli", "havuç", "sosisli sandviç", "hamburger", "donut", "cep telefonu", "klavye",
        "bilgisayar faresi", "uzaktan kumanda", "kitap", "vazo", "makas", "saksı bitkisi", "çanta", "sırt çantası", "kravat",
        "şapka", "gözlük", "frizbi", "kayak", "snowboard", "top", "beyzbol sopası", "beyzbol eldiveni", "tenis raketi",
        "kaykay", "sörf tahtası", "yatak", "buzdolabı", "fırın", "mikrodalga fırın", "lavabo", "tost makinesi", "zebra",
        "dalga", "kum", "göl", "nehir", "orman", "bulut", "gün batımı", "gece", "yağmur", "ayna", "lamba", "halı", "kitaplık",
        // daha özel ifadeler (etiketle yazdıkça arama için)
        "muz kabuğu", "muz demeti", "yeşil muz", "sarı muz", "elma ağacı", "portakal suyu", "meyve tabağı", "salata", "peynir",
        "ekmek", "çorba", "kahve", "çay", "bira", "şarap", "dondurma", "çikolata", "pizza dilimi", "kek dilimi", "yumurta",
        "köpek yavrusu", "kedi yavrusu", "uyuyan kedi", "uyuyan köpek", "koşan at", "yarış atı", "kuş sürüsü", "martı", "ördek",
        "inek sürüsü", "koyun sürüsü", "çiftlik", "bahçe", "çiçek buketi", "gül", "papatya", "ağaç gövdesi", "yaprak",
        "tek katlı ev", "apartman", "tren yolu", "raylar", "tren vagonu", "çift katlı otobüs", "otobüs durağı", "taksi", "polis arabası",
        "itfaiye aracı", "ambulans", "yük gemisi", "yelkenli", "uçak kanadı", "pist", "helikopter", "balon", "uçurtma",
        "yaya geçidi çizgileri", "yol çizgisi", "sokak lambası", "elektrik direği", "telefon kulübesi", "posta kutusu",
        "gülümseyen insan", "çocuk oyuncağı", "bebek arabası", "doğum günü pastası", "mum", "hediye", "balon demeti",
        "gözlüklü adam", "şapkalı kadın", "kravatlı adam", "takım elbise", "elbise", "mayo", "ceket", "ayakkabı",
        "tenis kortu", "futbol sahası", "beyzbol sahası", "kayak pisti", "sörf dalgası", "kaykay parkı", "spor salonu",
        "bilgisayar ekranı", "masa lambası", "yastık", "battaniye", "perde", "mutfak tezgahı", "tencere", "tabak çanak",
        "tuvalet kabı", "banyo lavabosu", "duş", "küvet", "saat kulesi", "heykel", "çeşme", "kale", "köprü korkuluğu",
    )

    private val BASE = OBJECTS + SCENES                 // "kontrast" kıyaslamasında kullanılan çekirdek liste (docs/OLCUM.md'de ayarlandı)
    private val SIMPLE = BASE + EXTRA
    private val CORE = (BASE + ACTIONS + COLORS.flatMap { c -> OBJECTS.map { "$c $it" } }).distinct()
    val ALL = (CORE + EXTRA).distinct()
    private val CORE_SET = CORE.toSet()

    const val TAG_Z = 3.0f       // bir ifade fotoğrafta en az bu z ile eşleşiyorsa o fotoğrafın "etiketi" sayılır
    const val TAG_WEAK_Z = 2.5f  // renkli birleşik etiketin ("mavi muz") nesnesi bu z'yi geçmiyorsa birleşik etiket uydurma sayılır
    const val MIN_TAGS = 3
    const val MAX_TAGS = 8

    const val SUPPORT_Z = 3.5f // bir ifade galeride en az bu z ile eşleşiyorsa "var" sayılır

    // mean/std: bu ifadenin galerideki TÜM fotoğraflardaki puan ortalaması ve sapması (bir fotoğrafın z'sini bulmak için).
    class Entry(
        val phrase: String, val vector: FloatArray, val topZ: Float, val simple: Boolean,
        val mean: Float = 0f, val std: Float = 1f, val forContrast: Boolean = true,
    ) {
        val supported get() = topZ >= SUPPORT_Z // galeride gerçekten karşılığı var mı?
    }

    // Tüm ifadelerin vektörleri + galerideki en iyi eşleşme gücü. İki işe yarar:
    //  1) önerileri (sadece galeride olanlar), 2) "sorgu gerçek bir eşleşme mi?" kıyaslaması (contrast).
    class Vocab(val entries: List<Entry>) {
        val supported: List<Entry> get() = entries.filter { it.supported }

        // Sorgu puanı, aynı fotoğrafın bilinen ifadelerden EN İYİSİNE göre ne kadar iyi? (sorgunun kendisi hariç)
        // Gerçek eşleşmede fark 0 civarı ya da pozitif; galeride olmayan bir şeyde (ör. "uzay roketi" için gökyüzü fotoğrafı)
        // fotoğraf başka bir ifadeye ("gökyüzü") daha çok benzediği için fark negatif olur.
        // top: en iyi birkaç sonucun (sorgu puanı, fotoğraf vektörü) çifti.
        // excludeRelated: sorguyla AYNI kavramın daha özel/genel hali kıyaslamaya katılmaz ("köpek" için "beyaz köpek" rakip sayılmaz;
        // aksi halde köpek fotoğrafı "köpek"ten çok "kahverengi köpek"e benzediği için gerçek eşleşme "zayıf" görünür).
        fun contrast(queryText: String, top: List<Pair<Float, FloatArray>>, excludeRelated: Boolean = true): Float {
            if (top.isEmpty()) return 0f
            val qWords = words(queryText)
            val skip = entries.map { e -> !e.forContrast || e.phrase.equals(queryText.trim(), ignoreCase = true) ||
                (excludeRelated && words(e.phrase).let { w -> w.containsAll(qWords) || qWords.containsAll(w) }) }
            var sum = 0f
            for ((score, photo) in top) {
                var best = -Float.MAX_VALUE
                for ((i, e) in entries.withIndex()) {
                    if (skip[i]) continue
                    val d = Vectors.dot(photo, e.vector)
                    if (d > best) best = d
                }
                sum += score - best
            }
            return sum / top.size
        }
    }

    private fun words(text: String): Set<String> = text.trim().lowercase(java.util.Locale.forLanguageTag("tr")).split(" ").filter { it.isNotEmpty() }.toSet()

    // ~470 ifade x ~370 fotoğraf x ~7 vektör: birkaç saniye (asıl iş: ifadeleri kodlamak).
    fun build(encoder: TextEncoder, items: List<IndexedPhoto>): Vocab = Vocab(
        ALL.map { phrase ->
            val v = encoder.encode(QueryPrompt.build(phrase))
            val ranked = Search.rank(v, items, top = items.size)
            val scores = ranked.map { it.score }
            val mean = scores.average().toFloat()
            val std = sqrt(scores.map { (it - mean) * (it - mean) }.average().toFloat()).coerceAtLeast(1e-6f)
            Entry(phrase, v, ResultFilter.topZ(ranked), phrase in SIMPLE, mean, std, phrase in CORE_SET)
        }
    )

    // Bir fotoğrafın "etiketleri": bu fotoğrafta güçlü eşleşen ifadeler. Kullanıcıya "bunları yazarak bu fotoğrafı bulabilirsin"
    // diye gösterilir. Bütün + parça vektörlerinin en iyisi sayıldığı için köşedeki küçük şeyler de etiket olabilir.
    // Güçlü (z >= 3.0) etiketlerin hepsi, 3'ten azsa zayıf (z >= 2.5) adaylarla tamamlanır. Tekrarı azaltmak için: aynı nesne için en fazla bir "renk + nesne" ifadesi.
    fun Vocab.tagsFor(photo: IndexedPhoto, k: Int = MAX_TAGS): List<String> {
        val scored = entries.map { e -> e to (Search.score(e.vector, photo).score - e.mean) / e.std }
            .sortedByDescending { it.second } // eşik YOK: güçlü etiketi olmayan fotoğraf da en iyi adaylarla MIN_TAGS'e tamamlanır

        val out = ArrayList<String>(); val usedBase = HashSet<String>()
        val seen = scored.filter { it.second >= TAG_WEAK_Z }.map { it.first.phrase }.toSet() // z >= 2.5 olanlar
        val known = entries.map { it.phrase }.toSet()
        for ((e, z) in scored) {
            if (z < TAG_Z && out.size >= MIN_TAGS) break // zayıf adaylar yalnızca MIN_TAGS'e kadar tamamlar: her fotoğrafın en az 3 etiketi olur
            val words = e.phrase.split(" ")
            val base = if (words.size > 1 && words[0] in COLORS) words.drop(1).joinToString(" ") else null
            // "mavi muz" gibi renkli birleşik, nesnenin kendisi ("muz") bu fotoğrafta güçlü değilse uydurmadır (mavi dalga + muz sözcüğü)
            if (base != null && base in known && base !in seen) continue
            if (base != null && !usedBase.add(base)) continue // bu nesnenin başka bir renkli hali zaten var
            out += e.phrase
            if (out.size == k) break
        }
        return out
    }

    // Kullanıcının yazdığına en yakın, galeride var olan ifadeler.
    fun didYouMean(queryVector: FloatArray, queryText: String, supported: List<Entry>, k: Int = 3): List<String> =
        supported
            .filter { !it.phrase.equals(queryText.trim(), ignoreCase = true) }
            .sortedByDescending { Vectors.dot(queryVector, it.vector) }
            .take(k)
            .map { it.phrase }

    // Boş ekranda gösterilecek "bunları arayabilirsin": galerideki en belirgin basit nesne/sahneler.
    fun starters(supported: List<Entry>, k: Int = 10): List<String> =
        supported.filter { it.simple }.sortedByDescending { it.topZ }.take(k).map { it.phrase }
}
