package com.example.galeriarama.ml

import java.util.Locale

// Türkçe sorgunun İngilizce karşılığı. Neden?
// Metin modeli (clip-ViT-B-32-multilingual-v1) çok dilli bir "öğrenci": İngilizce cümlelerde CLIP'in kendi metin
// vektörünü birebir taklit etmeyi öğrenmiş (öğretmen dil), Türkçede ise daha zayıf (bazı sözcükler yanlış anlaşılır).
// Çözüm: sorgu hem Türkçe hem (çevrilebiliyorsa) İngilizce kodlanır, iki vektörün ortalaması aranır (QueryEncoder).
// Sözlük, uygulamanın bildiği ifade listesindeki (Suggestions) sözcüklerden kuruldu; bilinmeyen sözcük olduğu gibi kalır.
object EnglishQuery {
    private val TR = Locale.forLanguageTag("tr")

    // Önce bu ifadeler (sözcük sözcük çeviri anlamsız kalır), uzun olan önce.
    private val PHRASES = listOf(
        "dur levhası" to "stop sign", "dur tabelası" to "stop sign", "dur işareti" to "stop sign", "trafik levhası" to "traffic sign",
        "trafik lambası" to "traffic light", "trafik ışığı" to "traffic light", "gün batımı" to "sunset",
        "çift katlı otobüs" to "double decker bus", "tek katlı ev" to "single story house", "doğum günü pastası" to "birthday cake",
        "itfaiye aracı" to "fire truck", "tuvalet kabı" to "toilet", "sosisli sandviç" to "hot dog", "sırt çantası" to "backpack",
        "oyuncak ayı" to "teddy bear", "saat kulesi" to "clock tower", "yangın musluğu" to "fire hydrant", "park sayacı" to "parking meter",
        "cep telefonu" to "cell phone", "dizüstü bilgisayar" to "laptop", "bilgisayar faresi" to "computer mouse",
        "bilgisayar ekranı" to "computer monitor", "uzaktan kumanda" to "remote control", "saksı bitkisi" to "potted plant",
        "oturma odası" to "living room", "yatak odası" to "bedroom", "tren istasyonu" to "train station", "elektrik direği" to "utility pole",
        "telefon kulübesi" to "phone booth", "posta kutusu" to "mailbox", "köpek yavrusu" to "puppy", "kedi yavrusu" to "kitten",
        "ata binen insan" to "person riding a horse", "ata binen adam" to "man riding a horse", "kayak yapan insan" to "person skiing",
        "kayak yapan adam" to "man skiing", "sörf yapan insan" to "person surfing", "sörf yapan adam" to "man surfing",
        "tenis oynayan insan" to "person playing tennis", "tenis oynayan adam" to "man playing tennis",
        "bisiklet süren insan" to "person riding a bicycle", "bisiklet süren adam" to "man riding a bicycle",
        "kaykay yapan insan" to "person skateboarding", "yemek yiyen insan" to "person eating food", "yemek yiyen adam" to "man eating food",
        "uçurtma uçuran insan" to "person flying a kite", "beyzbol oynayan insan" to "person playing baseball",
        "çimende koşan köpek" to "dog running on grass", "uçan uçak" to "flying airplane", "yaya geçidi" to "crosswalk",
        "sörf tahtası" to "surfboard", "spor salonu" to "gym", "mikrodalga fırın" to "microwave oven", "ağaç gövdesi" to "tree trunk",
        "tost makinesi" to "toaster", "kayak pisti" to "ski slope", "bebek arabası" to "stroller", "polis arabası" to "police car",
        "yük gemisi" to "cargo ship", "uçak kanadı" to "airplane wing", "çocuk oyuncağı" to "toy", "masa lambası" to "desk lamp",
        "banyo lavabosu" to "bathroom sink", "mutfak tezgahı" to "kitchen counter", "tabak çanak" to "dishes", "köprü korkuluğu" to "bridge railing",
    ).sortedByDescending { it.first.length }

    private val WORDS = mapOf(
        "adam" to "man", "ambulans" to "ambulance", "apartman" to "apartment building", "araba" to "car", "arabası" to "car", "aracı" to "vehicle",
        "at" to "horse", "ata" to "horse", "atı" to "horse", "ayakkabı" to "shoe", "ayna" to "mirror", "ayı" to "bear", "ağacı" to "tree",
        "ağaç" to "tree", "bahçe" to "garden", "balon" to "balloon", "bank" to "bench", "banyo" to "bathroom", "bardak" to "glass",
        "battaniye" to "blanket", "bebek" to "baby", "beyaz" to "white", "beyzbol" to "baseball", "bilgisayar" to "computer", "bina" to "building",
        "binen" to "riding", "bira" to "beer", "bisiklet" to "bicycle", "bitkisi" to "plant", "brokoli" to "broccoli", "buketi" to "bouquet",
        "bulut" to "cloud", "buzdolabı" to "refrigerator", "bıçak" to "knife", "ceket" to "jacket", "dalga" to "wave", "dalgası" to "wave",
        "dağ" to "mountain", "demeti" to "bunch", "deniz" to "sea", "dilimi" to "slice", "direği" to "pole", "dondurma" to "ice cream",
        "donut" to "donut", "duş" to "shower", "ekmek" to "bread", "elbise" to "dress", "eldiveni" to "glove", "elma" to "apple",
        "erkek" to "man", "ev" to "house", "fil" to "elephant", "fincan" to "cup", "frizbi" to "frisbee", "futbol" to "soccer", "fırın" to "oven",
        "gece" to "night", "gemisi" to "ship", "gri" to "gray", "gökdelen" to "skyscraper", "gökyüzü" to "sky", "göl" to "lake",
        "gövdesi" to "trunk", "gözlük" to "glasses", "gözlüklü" to "wearing glasses", "gül" to "rose", "gülümseyen" to "smiling",
        "halı" to "carpet", "hamburger" to "hamburger", "havaalanı" to "airport", "havuç" to "carrot", "hediye" to "gift", "helikopter" to "helicopter",
        "heykel" to "statue", "inek" to "cow", "insan" to "person", "kabuğu" to "peel", "kadehi" to "glass", "kadın" to "woman",
        "kahve" to "coffee", "kahverengi" to "brown", "kalabalık" to "crowd", "kale" to "castle", "kamyon" to "truck", "kanepe" to "couch",
        "kapı" to "door", "kar" to "snow", "kase" to "bowl", "kayak" to "ski", "kaykay" to "skateboard", "kaşık" to "spoon", "kedi" to "cat",
        "kek" to "cake", "kilise" to "church", "kitap" to "book", "kitaplık" to "bookshelf", "klavye" to "keyboard", "korkuluğu" to "railing",
        "kortu" to "court", "koyun" to "sheep", "koşan" to "running", "kravat" to "tie", "kravatlı" to "wearing a tie", "kule" to "tower",
        "kulesi" to "tower", "kum" to "sand", "kutusu" to "box", "kuş" to "bird", "köpek" to "dog", "köprü" to "bridge", "küvet" to "bathtub",
        "kırmızı" to "red", "lamba" to "lamp", "lambası" to "lamp", "lavabo" to "sink", "lavabosu" to "sink", "levhası" to "sign",
        "makas" to "scissors", "martı" to "seagull", "masa" to "table", "mavi" to "blue", "mayo" to "swimsuit", "meyve" to "fruit",
        "motosiklet" to "motorcycle", "mum" to "candle", "mutfak" to "kitchen", "muz" to "banana", "nehir" to "river", "orman" to "forest",
        "otobüs" to "bus", "otoyol" to "highway", "oynayan" to "playing", "oyuncak" to "toy", "papatya" to "daisy", "park" to "park",
        "parkı" to "park", "pasta" to "cake", "pastası" to "cake", "pembe" to "pink", "pencere" to "window", "perde" to "curtain",
        "peynir" to "cheese", "pist" to "runway", "pizza" to "pizza", "plaj" to "beach", "polis" to "police", "portakal" to "orange",
        "raketi" to "racket", "raylar" to "rails", "saat" to "clock", "sahası" to "field", "salata" to "salad", "sandalye" to "chair",
        "sandviç" to "sandwich", "sarı" to "yellow", "sebze" to "vegetables", "siyah" to "black", "snowboard" to "snowboard",
        "sokak" to "street", "sokağı" to "street", "sopası" to "bat", "suyu" to "juice", "sörf" to "surf", "süren" to "riding",
        "sürüsü" to "herd", "tabak" to "plate", "tabağı" to "plate", "tabela" to "sign", "tahtası" to "board", "taksi" to "taxi",
        "takım" to "suit", "tekne" to "boat", "telefon" to "phone", "telefonu" to "phone", "televizyon" to "television", "tencere" to "pot",
        "tenis" to "tennis", "top" to "ball", "tren" to "train", "turuncu" to "orange", "tuvalet" to "toilet", "uyuyan" to "sleeping",
        "uçak" to "airplane", "uçuran" to "flying", "uçurtma" to "kite", "vagonu" to "train car", "valiz" to "suitcase", "vazo" to "vase",
        "yaprak" to "leaf", "yarış" to "racing", "yastık" to "pillow", "yatak" to "bed", "yağmur" to "rain", "yelkenli" to "sailboat",
        "yemek" to "food", "yeşil" to "green", "yiyen" to "eating", "yol" to "road", "yolu" to "road", "yumurta" to "egg", "zebra" to "zebra",
        "zürafa" to "giraffe", "çanta" to "bag", "çantası" to "bag", "çatal" to "fork", "çatı" to "roof", "çay" to "tea", "çeşme" to "fountain",
        "çiftlik" to "farm", "çikolata" to "chocolate", "çimende" to "on grass", "çimenlik" to "grass", "çit" to "fence", "çizgisi" to "line",
        "çizgileri" to "lines", "çiçek" to "flower", "çiçekler" to "flowers", "çocuk" to "child", "çocuklar" to "children", "çorba" to "soup",
        "ördek" to "duck", "ışığı" to "light", "şapka" to "hat", "şapkalı" to "wearing a hat", "şarap" to "wine", "şehir" to "city",
        "şemsiye" to "umbrella", "şişe" to "bottle", "ve" to "and", "kitaplar" to "books", "arabalar" to "cars", "köpekler" to "dogs",
        "kediler" to "cats", "insanlar" to "people", "kuşlar" to "birds", "ağaçlar" to "trees", "uçaklar" to "airplanes", "trenler" to "trains",
        "otobüsler" to "buses", "bisikletler" to "bicycles", "atlar" to "horses", "muzlar" to "bananas", "fotoğraf" to "photo",
        "sevimli" to "cute", "büyük" to "big", "küçük" to "small", "mutlu" to "happy", "kırmızılı" to "red",
    )

    // null = hiçbir sözcük çevrilemedi (tamamen bilinmeyen sorgu): o zaman yalnızca Türkçe vektör kullanılır.
    fun translate(userText: String): String? {
        var text = TurkishFold.restore(userText.trim().lowercase(TR)).replace(Regex("\\s+"), " ")
        var changed = false
        for ((from, to) in PHRASES) if (text.contains(from)) { text = text.replace(from, to); changed = true }
        val out = text.split(" ").filter { it.isNotEmpty() }.joinToString(" ") { w -> WORDS[w]?.also { changed = true } ?: w }
        return if (changed) out else null
    }
}
