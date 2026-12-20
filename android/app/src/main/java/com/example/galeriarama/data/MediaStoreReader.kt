package com.example.galeriarama.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore

// Android'in "medya veritabanı"ndan (MediaStore) fotoğraf listesini okur.
// "object": tek örneği olan sınıf (singleton). Çağırırken MediaStoreReader.readAll(...) yazılır.
object MediaStoreReader {

    fun readAll(context: Context): List<Photo> {
        val photos = mutableListOf<Photo>() // boş, sonradan büyüyen liste (JS'teki [])
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI // "images tablosu"nun adresi
        val projection = arrayOf(                                     // SELECT'te hangi sütunlar
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
        )
        val sort = "${MediaStore.Images.Media.DISPLAY_NAME} ASC"      // ORDER BY ad

        // query = SQL'deki SELECT. use { } = iş bitince cursor'u otomatik kapatır (try/finally).
        context.contentResolver.query(collection, projection, null, null, sort)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            while (cursor.moveToNext()) { // satır satır ilerle
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id) // adres + id = tek fotoğrafın adresi
                photos += Photo(id, uri, cursor.getString(nameCol))
            }
        }
        return photos
    }
}
