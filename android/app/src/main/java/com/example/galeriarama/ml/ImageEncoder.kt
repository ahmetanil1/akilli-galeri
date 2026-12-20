package com.example.galeriarama.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.nio.FloatBuffer



// Fotoğraf -> 512 sayılık "anlam vektörü" (CLIP görüntü modeli).
// Model dosyası ml/models/clip_vision.onnx, uygulamanın assets klasörüne paketlenir.
class ImageEncoder(context: Context) : AutoCloseable {

    private val env = OrtEnvironment.getEnvironment()
    // "Session" = yüklenmiş model. Yüklemesi pahalı (~1 sn), o yüzden bir kez yapılır, hep tekrar kullanılır.
    private val session: OrtSession =
        env.createSession(ModelFiles.path(context, "clip_vision.onnx"))

    fun encode(bitmap: Bitmap): FloatArray {
        val size = ImagePrep.SIZE
        val n = size * size
        val pixels = IntArray(n)
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size) // her piksel tek bir Int: 0xAARRGGBB

        // Modelin istediği düzen: [1, 3, 224, 224] = (1 fotoğraf, 3 kanal [R,G,B], yükseklik, genişlik).
        // Önce tüm kırmızılar, sonra tüm yeşiller, sonra tüm maviler. Her değer: (piksel/255 - ortalama) / sapma
        val data = FloatArray(3 * n)
        for (i in 0 until n) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            data[i] = (r - MEAN[0]) / STD[0]
            data[n + i] = (g - MEAN[1]) / STD[1]
            data[2 * n + i] = (b - MEAN[2]) / STD[2]
        }

        val tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(data), longArrayOf(1, 3, size.toLong(), size.toLong()))
        tensor.use { input ->
            session.run(mapOf("pixel_values" to input)).use { result ->
                @Suppress("UNCHECKED_CAST")
                val embedding = (result[0].value as Array<FloatArray>)[0] // [1][512] -> 512
                return Vectors.normalize(embedding)
            }
        }
    }

    override fun close() = session.close()

    private companion object {
        // CLIP'in eğitildiği verinin kanal ortalamaları ve standart sapmaları (modelin "alışkanlığı").
        val MEAN = floatArrayOf(0.48145466f, 0.4578275f, 0.40821073f)
        val STD = floatArrayOf(0.26862954f, 0.26130258f, 0.27577711f)
    }
}
