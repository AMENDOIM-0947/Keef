# SoundPad Studio

Player de música (YouTube / YouTube Music, sem chave de API) + soundboard de pads + voz ao vivo + EQ.

## Compilar
| Item | Versão |
|---|---|
| JDK | 17 |
| Gradle (wrapper incluso) | 8.9 |
| AGP | 8.5.2 |
| Kotlin + Compose Compiler | 2.0.20 |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 |
| Media3 (ExoPlayer + MediaSession) | 1.4.1 |
| NewPipeExtractor (JitPack) | v0.27.1 |
| OkHttp / Coil | 4.12.0 / 2.7.0 |

- Local: `./gradlew assembleDebug` -> `app/build/outputs/apk/debug/app-debug.apk` (precisa de `local.properties` com `sdk.dir` ou `ANDROID_HOME`).
- GitHub Actions: `.github/workflows/android.yml` já compila e publica o APK como artefato.
- A 1ª resolução do NewPipeExtractor faz o JitPack compilar a biblioteca (pode demorar/dar timeout): rode de novo.
- Desugaring de core library está ligado (`desugar_jdk_libs_nio`), obrigatório para o NewPipeExtractor com minSdk 26.
- R8 está desligado no release (Rhino/reflexão do extractor); regras prontas em `proguard-rules.pro`.

## Estrutura
- `music/` extração (YtClient), player (PlaybackService + MusicController), downloads (DownloadHub/Service), biblioteca local, EQ da música.
- `ui/music/` Início, Buscar, Biblioteca, mini-player, Tocando agora.
- `ui/main/` shell de navegação, Pads, Voz ao vivo, EQ/FX, Ajustes.
- `audio/` motor dos pads e da voz ao vivo.

Uso pessoal: respeite os direitos autorais e os Termos de Uso do YouTube.
