package com.example.galeriarama.ui

import android.graphics.Bitmap
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.galeriarama.data.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Tek bir fotoğrafın küçük karesi. Fotoğraf arka planda yüklenir; yüklenene kadar gri kare görünür.
@Composable
fun Thumbnail(photo: Photo, modifier: Modifier = Modifier, sizePx: Int = 360) {
    val context = LocalContext.current
    // produceState = arka planda bir değer üretip State olarak sunar; hazır olunca ekran güncellenir.
    val bitmap by produceState<Bitmap?>(initialValue = null, photo.uri) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(photo.uri, Size(sizePx, sizePx), null) }
                .getOrNull() // hata olursa null; uygulama çökmesin
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = photo.name,
            contentScale = ContentScale.Crop,
            modifier = modifier.aspectRatio(1f),
        )
    } else {
        Box(modifier.aspectRatio(1f).background(Color.LightGray))
    }
}
