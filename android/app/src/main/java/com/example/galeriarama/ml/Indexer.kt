package com.example.galeriarama.ml

import android.content.Context
import android.util.Log
import com.example.galeriarama.data.IndexDb
import com.example.galeriarama.data.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// İndeksleme: galerideki her fotoğrafı bir kez vektöre çevirip veritabanına yazar.
// Daha önce indekslenmiş fotoğraflar atlanır; yeni fotoğraf eklenirse sadece o işlenir.
object Indexer {

    // "suspend" = bu fonksiyon uzun sürer, çağıran onu bekleyebilir ama ekranı DONDURMAZ (async/await gibi).
    suspend fun indexAll(
        context: Context,
        db: IndexDb,
        photos: List<Photo>,
        onProgress: (done: Int, total: Int) -> Unit,
    ) = withContext(Dispatchers.Default) { // ağır iş: arka plan iş parçacığında çalıştır
        db.retainOnly(photos.map { it.id }.toSet()) // galeriden silinenleri indeksten de at
        val already = db.indexedIds()
        val todo = photos.filter { it.id !in already }
        if (todo.isEmpty()) return@withContext // yapılacak iş yok: modeli yüklemeye bile gerek yok
        onProgress(0, todo.size)
        val t0 = System.nanoTime()
        ImageEncoder(context).use { encoder ->
            todo.forEachIndexed { i, photo ->
                // Bozuk tek bir fotoğraf tüm indekslemeyi durdurmasın: o fotoğraf atlanır, diğerleri sürer.
                runCatching {
                    val vectors = ImagePrep.decodeWithTiles(context, photo.uri).map { encoder.encode(it) } // bütün + parçalar
                    db.put(photo.id, photo.name, vectors)
                }.onFailure { Log.w("Galeri", "atlandı: ${photo.name}", it) }
                onProgress(i + 1, todo.size)
            }
        }
        val ms = (System.nanoTime() - t0) / 1_000_000
        Log.i("Galeri", "indekslendi: ${todo.size} foto, toplam ${ms} ms")
    }
}
