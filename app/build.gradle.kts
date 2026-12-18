plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.soundpad.studio"

    // Requer no SDK: "Android SDK Platform 34" + "Build-Tools 34.0.0" (já vêm nos runners ubuntu do GitHub Actions).
    compileSdk = 34

    defaultConfig {
        applicationId = "com.soundpad.studio"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "4.0"
    }

    buildTypes {
        debug { isMinifyEnabled = false }
        release {
            // R8 desligado de propósito: NewPipeExtractor usa Rhino (JavaScript) e reflexão; sem regras
            // específicas o R8 quebra a extração. Ligue só depois de testar com as regras de proguard-rules.pro.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // NewPipeExtractor usa APIs do Java 11+ (java.time, Optional, etc.): desugaring obrigatório com minSdk < 33
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }

    lint { checkReleaseBuilds = false }

    packaging {
        resources.excludes += listOf(
            "/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES", "META-INF/INDEX.LIST",
            "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/*.md", "META-INF/versions/**",
            "META-INF/proguard/**", "**/*.proto"
        )
    }
}

dependencies {
    // ---- UI (Compose) ----
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // ---- Música: extração do YouTube / YouTube Music sem chave de API ----
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.1")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.0.4")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // ---- Música: player em segundo plano + notificação/tela de bloqueio (MediaSession) ----
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")
    implementation("androidx.media3:media3-datasource:1.4.1")

    // ---- Capas (miniaturas remotas, com cache em memória e disco) ----
    implementation("io.coil-kt:coil-compose:2.7.0")
}
