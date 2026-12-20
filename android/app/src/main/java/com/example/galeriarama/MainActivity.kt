package com.example.galeriarama

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.galeriarama.ui.GalleryScreen
import com.example.galeriarama.ui.theme.GaleriAramaTheme

// Uygulamanın giriş noktası (web'deki index.html + main.jsx gibi).
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // içerik durum çubuğunun altına kadar uzansın
        setContent {       // buradan sonrası Compose ile çizilen arayüz
            GaleriAramaTheme {
                // Scaffold = üst/alt çubuk boşluklarını hesaplayan iskelet; innerPadding bu boşluk
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    GalleryScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}
