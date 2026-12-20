package com.example.galeriarama.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.galeriarama.data.MediaStoreReader
import com.example.galeriarama.data.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Giriş ekranı: önce izin ister, izin verilince galeriyi okuyup SearchScreen'i gösterir.
// @Composable = "ekranda bir şey çizen fonksiyon" (React'teki bir component gibi).
// State (durum) değişince Compose bu fonksiyonu otomatik yeniden çalıştırır (React'teki re-render).
@Composable
fun GalleryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    // İstenecek izinler: Android 14+ (API 34) hem tam erişimi hem "yalnızca seçtiğim fotoğraflar" erişimini destekler,
    // Android 13 (33) yeni adı, daha eskiler eski adı kullanır.
    val permissions = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    fun has(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    // Okuma erişimi var mı? 34+ ise tam VEYA kısmi erişim yeter.
    fun hasAccess() = if (Build.VERSION.SDK_INT >= 34) {
        has(Manifest.permission.READ_MEDIA_IMAGES) || has(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    } else {
        permissions.all { has(it) }
    }

    var granted by remember { mutableStateOf(hasAccess()) }
    var photos by remember { mutableStateOf<List<Photo>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) } // artınca galeri yeniden okunur

    // İzin penceresini açan "başlatıcı". Kullanıcı cevap verince erişim durumunu yeniden kontrol eder.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasAccess()
    }

    // Uygulamaya her dönüşte (ayarlardan izin değişmiş ya da yeni fotoğraf çekilmiş olabilir) durumu tazele.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = hasAccess()
                refresh++
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    // Disk okuma ana (UI) iş parçacığını kilitlemesin diye Dispatchers.IO. Liste değişmediyse state'e dokunma
    // (değişirse SearchScreen yeni fotoğrafları indekslemeye başlar).
    LaunchedEffect(granted, refresh) {
        if (!granted) return@LaunchedEffect
        val fresh = withContext(Dispatchers.IO) { MediaStoreReader.readAll(context) }
        if (fresh != photos) photos = fresh
    }

    if (!granted) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Fotoğraflarını aramak için galeri iznine ihtiyacım var.")
            Button(onClick = { launcher.launch(permissions) }) { Text("İzin ver") }
            // İzin kalıcı reddedildiyse sistem penceresi artık açılmaz: ayarlardan verilmesi gerekir.
            OutlinedButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                )
            }) { Text("Ayarları aç") }
        }
    } else {
        SearchScreen(photos, modifier)
    }
}
