package com.example.galeriarama.data

import android.net.Uri

// Galerideki tek bir fotoğrafı temsil eder.
// "data class": Kotlin'in hazır "sadece veri taşıyan sınıf" şablonu (web'deki bir JSON nesnesi gibi).
// val = sonradan değiştirilemeyen alan (JS'teki const gibi).
data class Photo(
    val id: Long,     // MediaStore'un verdiği benzersiz numara
    val uri: Uri,     // fotoğrafın "adresi" (content://media/external/images/media/123)
    val name: String, // dosya adı
)
