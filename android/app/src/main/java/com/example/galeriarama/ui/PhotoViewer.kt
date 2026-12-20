package com.example.galeriarama.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.galeriarama.data.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable
import kotlin.math.max
import kotlin.math.roundToInt

// Fotoğrafa dokununca açılan tam ekran görünüm: büyük fotoğraf + altta "bunları yazarak bu fotoğrafı bulabilirsin" etiketleri.
// Sağa/sola kaydırarak (ya da ‹ › düğmeleriyle) sonuç listesindeki diğer fotoğraflara geçilir.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoViewer(
    photo: Photo,
    position: String,              // "3 / 21" gibi
    tags: List<String>,
    onTag: (String) -> Unit,       // etikete dokununca: o ifadeyi ara
    onPrev: (() -> Unit)?,         // null = önceki yok
    onNext: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    // Büyük görüntüyü ekran çözünürlüğünde (en çok ~1600 px) arka planda yükle; 12 MP'i tam boyutta belleğe almayız.
    val bitmap by produceState<Bitmap?>(initialValue = null, photo.uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, photo.uri)) { dec, info, _ ->
                    val k = 1600f / max(info.size.width, info.size.height)
                    if (k < 1f) dec.setTargetSize((info.size.width * k).roundToInt(), (info.size.height * k).roundToInt())
                }
            }.getOrNull()
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF101114)) {
            var drag = 0f
            Column(
                modifier = Modifier.fillMaxSize().pointerInput(onPrev, onNext) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragEnd = { if (drag > 120f) onPrev?.invoke() else if (drag < -120f) onNext?.invoke() },
                    ) { _, d -> drag += d }
                },
            ) {
                // Üst çubuk: konum + kapat
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(position, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.CenterStart))
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.14f), modifier = Modifier.align(Alignment.CenterEnd).clickable { onClose() }) {
                        Text("✕", color = Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }

                // Büyük fotoğraf
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val bmp = bitmap
                    if (bmp != null) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = photo.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    } else {
                        Text("Yükleniyor…", color = Color.White.copy(alpha = 0.6f))
                    }
                    if (onPrev != null) NavButton("‹", Alignment.CenterStart, onPrev)
                    if (onNext != null) NavButton("›", Alignment.CenterEnd, onNext)
                }

                // Alt panel: ad + etiketler
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                        Text(photo.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (tags.isEmpty()) "Bu fotoğrafta belirgin bir etiket bulunamadı. Yine de açıklayıcı bir cümleyle aramayı deneyebilirsin."
                            else "Bunlardan birini yazarak bu fotoğrafı bulabilirsin:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            tags.forEach { t -> SuggestionChip(onClick = { onTag(t) }, shape = CircleShape, label = { Text(t, style = MaterialTheme.typography.bodySmall) }) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.NavButton(label: String, align: Alignment, onClick: () -> Unit) {
    Surface(
        shape = CircleShape, color = Color.Black.copy(alpha = 0.35f),
        modifier = Modifier.align(align).padding(8.dp).clickable { onClick() },
    ) {
        Text(label, color = Color.White, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    }
}
