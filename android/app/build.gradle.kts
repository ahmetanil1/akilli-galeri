plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.galeriarama"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.galeriarama"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        // Telefonlar arm64; emülatör arm64 (Apple Silicon) ya da x86_64. Eski 32-bit mimarileri paketlemek APK'yı ~70 MB şişiriyordu.
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // Modeller ml/models klasöründe; kopyalamadan doğrudan uygulamanın "assets" klasörü gibi paketlenir.
    sourceSets.getByName("main").assets.directories.add("../../ml/models")
    // .onnx dosyalarını sıkıştırma (açılışta daha hızlı okunur)
    androidResources.noCompress += listOf("onnx", "bin")
    // ml/models içindeki dense.safetensors yalnızca model hazırlamada gerekir; uygulamada kullanılmaz (dense.bin kullanılır).
    androidResources.ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~:!*.safetensors"
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.onnxruntime.android)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}