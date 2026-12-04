// TEK SÜRÜM KAYNAĞI. versionCode/versionName/RELEASE_TAG üçü elle güncelleniyordu ve
// biri unutuluyordu (v0.1.49 çıkarken versionCode 48'de kaldı → yeni APK "aynı sürüm"
// sayılır, paket yükleyici güncellemeyi reddedebilir). Yeni sürüm = SADECE burayı değiştir.
val appVersion = "0.10.11"

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.gms.google-services")
}

android {
    namespace  = "com.evaitec.netmovies.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.evaitec.netmovies.tv"
        minSdk        = 26        // Android TV / Mi Box
        targetSdk     = 34
        // major*10000 + minor*100 + patch → sürüm adıyla birlikte monoton artar.
        versionCode   = appVersion.split(".").map(String::toInt)
            .let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }
        versionName   = appVersion

        // Stream taban URL — gradle.properties'ten okunur, yoksa public tunnel kullanılır.
        val baseUrl = (project.findProperty("NETMOVIES_BASE_URL") as String?)
            ?.takeIf { it.isNotBlank() } ?: "https://w.evaitec.com"
        buildConfigField("String", "BASE_URL", "\"$baseUrl\"")
        // Yerel (ev ağı) sunucu adayları — virgülle ayrık, sırayla değil PARALEL
        // yoklanır; ilk cevap veren kazanır, hiçbiri yoksa BASE_URL'e düşülür.
        // Ev 13 Eki 2026 itibarıyla tek ağ (192.168.0.x, MR200 DHCP rezervasyonu .186). Eski
        // iki ağ dönemi bitti; adres kayarsa /24 taraması bulur.
        val localUrl = (project.findProperty("NETMOVIES_LOCAL_URL") as String?)
            // Hızlı yol; listede yoksa ServerResolver /24 taramasıyla bulur.
            ?.takeIf { it.isNotBlank() } ?: "http://192.168.0.186:3310"
        buildConfigField("String", "LOCAL_URL", "\"$localUrl\"")
        // ZimaOS NIC (MR200 DHCP rezervasyonu 192.168.0.186): sunucu kapalıysa TV uyandırır.
        buildConfigField("String", "WOL_MAC", "\"38:14:28:35:9A:AE\"")
        // OTA: bu APK'nın yayınlandığı release tag'i. GitHub'daki en yeni release tag'i
        // bundan yeniyse "güncelleme mevcut" gösterilir. appVersion'dan türer.
        buildConfigField("String", "RELEASE_TAG", "\"v$appVersion-poc\"")
    }

    // Cikti adi OTA sozlesmesi: `app_update.py` hedefi onekten (`netmovies-tv-`),
    // surumu addaki `vX.Y.Z`den okuyor. `app-debug.apk` surum tasimadigi icin her
    // yayinda elle yeniden adlandirmak gerekiyordu (saat tarafinda ayni duzeltme).
    applicationVariants.all {
        outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl)
                .outputFileName = "NetMovies-TV-v$appVersion.apk"
        }
    }

    buildFeatures {
        compose     = true
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Küçültme DEBUG'da açık (yayınlanan APK debug imzalı, saatteki gibi): küçültmesiz
        // 42 MB classes.dex kurulumdan sonra ilk açılışta ana iş parçacığında işleniyor,
        // Mi Box her güncellemede ANR veriyordu (Dean, 23 Eki: "her güncellemede açılmıyor").
        debug {
            isMinifyEnabled   = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")

    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    // Vektör ikonlar (play/pause/Replay10/Forward10) — emoji yerine, renk kontrol edilir (sarı olmaz)
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Android TV (Compose for TV)
    implementation("androidx.tv:tv-material:1.0.0")

    // Media3 / ExoPlayer (HLS oynatma)
    implementation("androidx.media3:media3-exoplayer:1.11.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.0")
    implementation("androidx.media3:media3-ui:1.11.0")
    // Kumandanın medya tuşları + Asistan: oynatıcı sisteme MediaSession olarak görünür.
    implementation("androidx.media3:media3-session:1.11.0")
    // Oynatıcı istekleri OkHttp'den: BaseUrlInterceptor sunucu geçişinde segmenti yeni adrese taşır.
    implementation("androidx.media3:media3-datasource-okhttp:1.11.0")

    // Ağ (Retrofit + kotlinx.serialization)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:1.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Poster görselleri
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Cihaz üstü YZ: Gemini Nano (ML Kit GenAI Prompt API, AICore). Desteklemeyen
    // cihazda checkStatus UNAVAILABLE döner; model APK'ya girmez. Bkz. docs/YZ-PLAN.md.
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta4")

    // Uzaktan kill-switch (Remote Config). Yeni native bağımlılık: OTA yetmez, tam sürüm gerekir.
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-config")

    testImplementation("junit:junit:4.13.2")
    // org.json is an Android stub on the JVM; the real one for share/web tests.
    testImplementation("org.json:json:20240303")
    // Gövdesiz POST + query sözleşmesi ancak gerçek bir istek üretilerek doğrulanır.
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
