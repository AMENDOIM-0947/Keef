// Conjunto de versões testado em conjunto (não misture com versões mais antigas/novas sem checar a tabela de compatibilidade):
//   Gradle 8.9  <->  AGP 8.5.2  <->  Kotlin 2.0.20 (+ plugin do Compose Compiler da MESMA versão)  <->  JDK 17
//   compileSdk/targetSdk 34 (Android 14)  <->  Compose BOM 2024.09.00 (Compose 1.7.x, Material3 1.3.x)
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.20" apply false
}
