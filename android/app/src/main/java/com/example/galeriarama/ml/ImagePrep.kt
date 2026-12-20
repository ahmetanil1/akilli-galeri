package com.example.galeriarama.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Fotoğrafı CLIP'in beklediği şekle getirir: kısa kenar 224 piksel olacak şekilde küçült,
// sonra ortadan 224x224'lük kare kes ("center crop").
object ImagePrep {
    const val SIZE = 224

    fun fromUri(context: Context, uri: Uri): Bitmap =
        decode(ImageDecoder.createSource(context.contentResolver, uri))

    // Fotoğrafı "bütün + parçalar" olarak verir. Neden? CLIP bir fotoğraf için TEK vektör üretir ve bu vektör baskın nesneyi
    // anlatır; köşedeki küçük bir dur levhası kaybolur. Çözüm: fotoğrafı bir de küçük karelere bölüp her kareyi ayrı vektörlemek.
    // [0] = bütün (eskisi gibi, ortadan kare), sonrakiler = kısa kenarı 448'e getirilmiş fotoğrafın 224'lük kareleri (üst üste biner).
    fun decodeWithTiles(context: Context, uri: Uri): List<Bitmap> =
        decodeWithTiles(ImageDecoder.createSource(context.contentResolver, uri))

    fun decodeWithTiles(source: ImageDecoder.Source): List<Bitmap> {
        val scaled = decodeScaled(source)
        val whole = centerCrop(scaled)
        val k = (2 * SIZE).toFloat() / min(scaled.width, scaled.height)
        val big = Bitmap.createScaledBitmap(scaled, max(2 * SIZE, (scaled.width * k).roundToInt()), max(2 * SIZE, (scaled.height * k).roundToInt()), true)
        return listOf(whole) + tiles(big)
    }

    // 448 kısa kenarlı görüntüden 224'lük kareler: kısa kenarda 2, uzun kenarda ceil(uzun/224) (en çok 4) konum, eşit aralıklı.
    private fun tiles(big: Bitmap): List<Bitmap> {
        val landscape = big.width >= big.height
        val long = if (landscape) big.width else big.height
        val across = min(MAX_ALONG, (long + SIZE - 1) / SIZE)
        fun pos(i: Int, n: Int, len: Int) = if (n == 1) 0 else (i * (len - SIZE)) / (n - 1)
        val out = mutableListOf<Bitmap>()
        for (a in 0 until across) for (b in 0 until 2) {
            val x = if (landscape) pos(a, across, big.width) else pos(b, 2, big.width)
            val y = if (landscape) pos(b, 2, big.height) else pos(a, across, big.height)
            out += Bitmap.createBitmap(big, x, y, SIZE, SIZE)
        }
        return out
    }

    fun decode(source: ImageDecoder.Source): Bitmap = centerCrop(decodeScaled(source))

    private const val MAX_ALONG = 4

    private fun decodeScaled(source: ImageDecoder.Source): Bitmap =
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // piksellerini okuyabilmek için
            // Dev bir fotoğrafı (12 MP) tam boyutta belleğe almayız: hedefin 2 katı (kısa kenar 448) büyüklükte decode ederiz.
            val scale = (2 * SIZE).toFloat() / min(info.size.width, info.size.height)
            if (scale < 1f) {
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt(),
                    (info.size.height * scale).roundToInt(),
                )
            }
        }

    // Yumuşak (filtreli) şekilde kısa kenar = 224'e indir, sonra ortadan 224x224 kes. İki aşamalı küçültme,
    // tek seferde sert küçültmeye göre daha az detay kaybeder.
    private fun centerCrop(scaled: Bitmap): Bitmap {
        val k = SIZE.toFloat() / min(scaled.width, scaled.height)
        val resized = Bitmap.createScaledBitmap(
            scaled,
            max(SIZE, (scaled.width * k).roundToInt()),
            max(SIZE, (scaled.height * k).roundToInt()),
            true,
        )
        val x = (resized.width - SIZE) / 2
        val y = (resized.height - SIZE) / 2
        return Bitmap.createBitmap(resized, x, y, SIZE, SIZE)
    }
}
