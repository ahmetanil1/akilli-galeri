package com.example.galeriarama.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.LongBuffer

// Türkçe cümle -> 512 sayılık vektör. Fotoğraf vektörleriyle AYNI "anlam uzayında" olduğu için
// ikisi arasındaki iç çarpım "bu cümle bu fotoğrafı ne kadar anlatıyor"u verir.
//
// Üç aşama:
//   1) tokenizer:      "kırmızı otobüs" -> [101, ..., 102]      (sayı listesi)
//   2) metin modeli:   her sayı için 768'lik vektör (N x 768)   (clip_text.onnx)
//   3) ortalama + dense: N vektörün ortalaması (768) -> dense.bin ile 512'ye indir -> uzunluğu 1 yap
class TextEncoder(context: Context) : AutoCloseable {

    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession =
        env.createSession(ModelFiles.path(context, "clip_text.onnx"))

    private val tokenizer = WordPieceTokenizer(
        context.assets.open("vocab.txt").bufferedReader().readLines()
    )

    // dense.bin: 512 x 768 float (satır satır). Satır j, çıktının j. sayısını üreten 768 ağırlık.
    private val dense: FloatArray = run {
        val bytes = context.assets.open("dense.bin").use { it.readBytes() }
        FloatArray(DENSE_OUT * DENSE_IN).also {
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(it)
        }
    }

    fun encode(text: String): FloatArray {
        val ids = tokenizer.encode(text)
        val n = ids.size.toLong()
        val inputIds = LongArray(ids.size) { ids[it].toLong() }
        val mask = LongArray(ids.size) { 1L } // tek cümle, doldurma yok: hepsi "gerçek token"

        OnnxTensor.createTensor(env, LongBuffer.wrap(inputIds), longArrayOf(1, n)).use { idsT ->
            OnnxTensor.createTensor(env, LongBuffer.wrap(mask), longArrayOf(1, n)).use { maskT ->
                session.run(mapOf("input_ids" to idsT, "attention_mask" to maskT)).use { result ->
                    @Suppress("UNCHECKED_CAST")
                    val hidden = (result[0].value as Array<Array<FloatArray>>)[0] // [N][768]
                    return normalizeDense(meanPool(hidden))
                }
            }
        }
    }

    // N tane 768'lik vektörün sayı sayı ortalaması.
    private fun meanPool(hidden: Array<FloatArray>): FloatArray {
        val mean = FloatArray(DENSE_IN)
        for (row in hidden) for (i in 0 until DENSE_IN) mean[i] += row[i]
        for (i in 0 until DENSE_IN) mean[i] /= hidden.size
        return mean
    }

    // 768 -> 512: matris çarpımı. out[j] = satır_j . mean. Sonra uzunluğu 1'e getir.
    private fun normalizeDense(mean: FloatArray): FloatArray {
        val out = FloatArray(DENSE_OUT)
        for (j in 0 until DENSE_OUT) {
            var s = 0f
            val base = j * DENSE_IN
            for (i in 0 until DENSE_IN) s += dense[base + i] * mean[i]
            out[j] = s
        }
        return Vectors.normalize(out)
    }

    override fun close() = session.close()

    private companion object {
        const val DENSE_IN = 768
        const val DENSE_OUT = 512
    }
}
