package com.example.galeriarama.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// Arama indeksi: her fotoğrafın 512 sayılık "anlam vektörü" burada saklanır.
// Fotoğraflar bir kez indekslenir, arama sırasında fotoğraf tekrar analiz EDİLMEZ (proje özgünlüğünün özü).
//
// SQLiteOpenHelper = Android'in hazır SQLite yöneticisi. İlk açılışta onCreate çalışıp tabloyu kurar.
class IndexDb(context: Context, dbName: String? = "index.db") :
    SQLiteOpenHelper(context, dbName, null, 3) { // dbName=null verilirse bellekte geçici DB (test için)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE photo (" +
                "id INTEGER PRIMARY KEY, " + // MediaStore'daki fotoğraf id'si
                "name TEXT NOT NULL, " +
                "vector BLOB NOT NULL)"      // bütün + parça vektörleri arka arkaya: n x 512 float (n x 2048 bayt)
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Vektörler yeniden üretilebilir bir ÖNBELLEK. Sürüm yükselince (ör. ön işleme değişti) eskileri at;
        // uygulama açılınca eksik fotoğrafları kendisi yeniden indeksler.
        db.execSQL("DROP TABLE IF EXISTS photo")
        onCreate(db)
    }

    // INSERT OR REPLACE: aynı id varsa üzerine yazar. vectors[0] = bütün fotoğraf, sonrakiler = parçalar.
    fun put(id: Long, name: String, vectors: List<FloatArray>) {
        val flat = FloatArray(vectors.sumOf { it.size })
        var at = 0
        for (v in vectors) { v.copyInto(flat, at); at += v.size }
        val values = ContentValues().apply {
            put("id", id)
            put("name", name)
            put("vector", VectorCodec.toBytes(flat))
        }
        writableDatabase.insertWithOnConflict("photo", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun put(id: Long, name: String, vector: FloatArray) = put(id, name, listOf(vector))

    // İndekste olup galeride artık bulunmayan (silinmiş) fotoğrafları temizler.
    fun retainOnly(ids: Set<Long>) {
        for (id in indexedIds() - ids) writableDatabase.delete("photo", "id = ?", arrayOf(id.toString()))
    }

    // Hangi fotoğraflar zaten indekslendi? (Tekrar işlememek için)
    fun indexedIds(): Set<Long> {
        val ids = mutableSetOf<Long>()
        readableDatabase.rawQuery("SELECT id FROM photo", null).use { c ->
            while (c.moveToNext()) ids += c.getLong(0)
        }
        return ids
    }

    // Arama için tüm kayıtları belleğe alır.
    fun loadAll(): List<IndexedPhoto> {
        val list = mutableListOf<IndexedPhoto>()
        readableDatabase.rawQuery("SELECT id, name, vector FROM photo", null).use { c ->
            while (c.moveToNext()) {
                val flat = VectorCodec.toFloats(c.getBlob(2))
                val n = if (flat.size % DIM == 0) flat.size / DIM else 1 // beklenmedik boyutta tek vektör say, çökme
                val all = if (n == 1) listOf(flat) else List(n) { flat.copyOfRange(it * DIM, (it + 1) * DIM) }
                list += IndexedPhoto(c.getLong(0), c.getString(1), all.first(), all.drop(1))
            }
        }
        return list
    }

    fun count(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM photo", null).use { c ->
            c.moveToFirst(); c.getInt(0)
        }

    fun clear() {
        writableDatabase.delete("photo", null, null)
    }
}

const val DIM = 512

// İndekste saklanan bir satır. vector = bütün fotoğrafın vektörü, parts = parça (kare) vektörleri.
class IndexedPhoto(val id: Long, val name: String, val vector: FloatArray, val parts: List<FloatArray> = emptyList()) {
    val all: List<FloatArray> get() = listOf(vector) + parts
}
