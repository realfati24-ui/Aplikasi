import java.util.Properties
import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Kredensial login dibaca dari credentials.properties (di root project, tidak ikut git).
val cred = Properties().apply {
    val f = rootProject.file("credentials.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun credential(key: String): String = (cred.getProperty(key) ?: "").trim()

// Host dan path App Link TikTok diambil dari TIKTOK_REDIRECT_URI (mis. https://domainkamu.com/auth/tiktok).
val tiktokUri = runCatching { URI(credential("TIKTOK_REDIRECT_URI")) }.getOrNull()
val tiktokHost = tiktokUri?.host ?: "tiktok-redirect.invalid"
val tiktokPath = tiktokUri?.path?.takeIf { path -> path.isNotBlank() } ?: "/auth/tiktok"

android {
    namespace = "com.jayden.motionstudio"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jayden.motionstudio"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.2-login-efek"

        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${credential("GOOGLE_WEB_CLIENT_ID")}\"")
        buildConfigField("String", "TIKTOK_CLIENT_KEY", "\"${credential("TIKTOK_CLIENT_KEY")}\"")
        buildConfigField("String", "TIKTOK_REDIRECT_URI", "\"${credential("TIKTOK_REDIRECT_URI")}\"")
        buildConfigField("String", "TIKTOK_EXCHANGE_URL", "\"${credential("TIKTOK_EXCHANGE_URL")}\"")
        manifestPlaceholders["tiktokHost"] = tiktokHost
        manifestPlaceholders["tiktokPath"] = tiktokPath
    }

    // Kunci tetap untuk dev (debug dan release memakai SHA-1 yang sama), lihat keystore/FINGERPRINTS.txt.
    // Untuk rilis Play Store, ganti dengan keystore milikmu sendiri.
    signingConfigs {
        create("jayden") {
            storeFile = rootProject.file("keystore/jayden-dev.p12")
            storeType = "pkcs12"
            storePassword = "jayden123"
            keyAlias = "jayden"
            keyPassword = "jayden123"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("jayden") }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("jayden")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Login Google (Credential Manager)
    implementation("androidx.credentials:credentials:1.2.2")
    implementation("androidx.credentials:credentials-play-services-auth:1.2.2")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
}
