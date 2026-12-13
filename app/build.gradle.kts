import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Push notification butuh app/google-services.json dari Firebase Console. Kalau filenya belum ada
// (mis. anggota tim baru, GitHub Actions), app tetap bisa di-build, hanya tanpa push.
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "com.sempatapps"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Harus sama dengan package di google-services.json (Firebase). Nama paket kodenya tetap com.sempatapps.
        applicationId = "com.sempat"
        minSdk = 27
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Alamat server API. Default 10.0.2.2 = laptop sendiri kalau dijalankan dari emulator.
        // Ganti tanpa ubah kode: tambahkan baris ini di local.properties
        //   sempat.apiUrl=https://api.domainkamu.com/
        buildConfigField("String", "API_URL", "\"${apiUrl()}\"")
        // Kunci Gemini sengaja TIDAK ada di sini: isi APK bisa dibongkar siapa saja.
        // App memanggil server (POST /ai/cek-pangan), kuncinya di environment variable server.
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Model dimuat dengan memory-map (KtpDetector), jadi tidak boleh dikompresi di dalam APK.
    androidResources {
        noCompress += "tflite"
    }

    // Di unit test, fungsi Android (Log, SystemClock) mengembalikan 0/null, bukan error.
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.compose.foundation)
    // Inti
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Lifecycle, ViewModel, navigasi
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Coroutines & serialisasi
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // Penyimpanan lokal
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    // Gambar
    implementation(libs.coil.compose)

    // Jaringan & peta
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.maplibre)
    implementation(libs.play.services.location)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.exifinterface)

    // Kamera
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // AI: deteksi kolom KTP (LiteRT) + baca teks (ML Kit, model ikut di APK, jalan offline)
    implementation(libs.litert)
    implementation(libs.mlkit.text.recognition)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

fun apiUrl(): String {
    val local = Properties()
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(local::load)
    // Urutan: local.properties, lalu -Psempat.apiUrl=... (dipakai GitHub Actions), lalu default emulator.
    return local.getProperty("sempat.apiUrl")
        ?: providers.gradleProperty("sempat.apiUrl").orNull
        ?: "http://10.0.2.2:8080/"
}
