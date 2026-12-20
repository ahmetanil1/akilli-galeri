package com.example.galeriarama.ml

// Tokenizer = cümleyi, modelin anlayacağı SAYI listesine çeviren parça.
// Model "kedi" kelimesini bilmez; sözlükteki (vocab.txt) numaraları bilir.
//
// Örnek: "kırmızı otobüs"
//   1) boşluk ve noktalamaya göre kelimelere ayır:  ["kırmızı", "otobüs"]
//   2) her kelimeyi sözlükteki EN UZUN parçalara böl (WordPiece):
//        "kırmızı" -> "kırmı" + "##zı"    ("##" = "önceki parçanın devamı")
//        "otobüs"  -> "otobüs"
//   3) başa [CLS], sona [SEP] özel işaretlerini ekle ve her parçanın numarasını yaz:
//        [101, 51330, 10418, 38349, 102]   (sayılar örnek)
//
// Bu sınıf saf Kotlin: Android'e bağımlı değil, bu yüzden bilgisayarda hızlı birim testi yazılabiliyor.
class WordPieceTokenizer(vocabLines: List<String>) {

    // Sözlük: parça -> numara. Numara = vocab.txt'deki satır numarası (0'dan başlar).
    private val vocab: Map<String, Int> = vocabLines.withIndex().associate { (i, token) -> token to i }

    private val unk = vocab.getValue("[UNK]")
    private val cls = vocab.getValue("[CLS]")
    private val sep = vocab.getValue("[SEP]")

    fun encode(text: String): IntArray {
        val ids = ArrayList<Int>()
        ids += cls
        for (word in splitWords(text)) {
            ids += wordPiece(word)
            if (ids.size >= MAX_LEN - 1) break // çok uzun cümleyi kes
        }
        val body = if (ids.size > MAX_LEN - 1) ids.subList(0, MAX_LEN - 1) else ids
        return (body + sep).toIntArray()
    }

    // 1. adım: metni kelimelere ayır. Boşluk ayırıcıdır; noktalama işareti kendi başına bir kelime olur.
    // Büyük/küçük harf KORUNUR (bu model "cased"): "Köpek" ile "köpek" farklı parçalanabilir.
    private fun splitWords(text: String): List<String> {
        val words = ArrayList<String>()
        val current = StringBuilder()
        fun flush() { if (current.isNotEmpty()) { words += current.toString(); current.setLength(0) } }

        for (ch in text) {
            when {
                ch.isWhitespace() -> flush()
                Character.isISOControl(ch) -> {}      // görünmez kontrol karakterlerini at
                isPunctuation(ch) -> { flush(); words += ch.toString() }
                else -> current.append(ch)
            }
        }
        flush()
        return words
    }

    // 2. adım: tek bir kelimeyi sözlük parçalarına böl ("en uzun eşleşme önce").
    private fun wordPiece(word: String): List<Int> {
        if (word.length > MAX_WORD_LEN) return listOf(unk)
        val pieces = ArrayList<Int>()
        var start = 0
        while (start < word.length) {
            var end = word.length
            var found = -1
            // Sondan başlayıp kısalta: önce tüm kalan kelimeyi dene, yoksa bir harf kısalt, ...
            while (start < end) {
                val piece = (if (start > 0) "##" else "") + word.substring(start, end)
                val id = vocab[piece]
                if (id != null) { found = id; break }
                end--
            }
            if (found == -1) return listOf(unk) // hiç eşleşmedi: bütün kelime bilinmiyor
            pieces += found
            start = end
        }
        return pieces
    }

    // BERT'in noktalama tanımı: ASCII noktalama + Unicode "P" (punctuation) kategorileri.
    private fun isPunctuation(ch: Char): Boolean {
        val c = ch.code
        if (c in 33..47 || c in 58..64 || c in 91..96 || c in 123..126) return true
        return when (Character.getType(ch).toByte()) {
            Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION,
            Character.END_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION,
            Character.FINAL_QUOTE_PUNCTUATION, Character.OTHER_PUNCTUATION -> true
            else -> false
        }
    }

    private companion object {
        const val MAX_LEN = 128      // modelin kabul ettiği en uzun dizi (sentence_bert_config.json)
        const val MAX_WORD_LEN = 100 // BERT kuralı: bundan uzun "kelime" bilinmeyen sayılır
    }
}
