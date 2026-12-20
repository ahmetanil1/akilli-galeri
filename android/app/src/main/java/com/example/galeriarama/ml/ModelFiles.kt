package com.example.galeriarama.ml

import android.content.Context
import java.io.File

// Model dosyaları uygulamanın içine (assets) paketli, ama ONNX Runtime'a bir DOSYA YOLU vermek istiyoruz:
// 130 MB'lık modeli ByteArray olarak belleğe almak, Android'in uygulamaya verdiği bellek sınırını aşıyor (OutOfMemory).
// Çözüm: asset'i bir kez cihazın "cache" klasörüne kopyala, sonraki açılışlarda tekrar kopyalama.
object ModelFiles {

    fun path(context: Context, assetName: String): String {
        val target = File(context.cacheDir, assetName)
        val size = context.assets.openFd(assetName).use { it.length } // asset sıkıştırılmadığı için bu çalışır
        if (!target.exists() || target.length() != size) { // yoksa ya da yarım kalmışsa kopyala
            context.assets.open(assetName).use { input ->
                target.outputStream().use { output -> input.copyTo(output) } // parça parça, belleği şişirmez
            }
        }
        return target.absolutePath
    }
}
