# SoundPad Studio — build

## Requisitos (SDK / Gradle)
| Item | Versão | Observação |
|---|---|---|
| JDK | 17 | O JDK embutido do Android Studio (JBR 17) serve |
| Gradle | 8.9 | Baixado sozinho pelo `./gradlew` (wrapper incluso) |
| Android Gradle Plugin | 8.5.2 | Exige Gradle 8.5+ e JDK 17 |
| Kotlin + Compose Compiler | 2.0.20 | O plugin do Compose tem de ter a MESMA versão do Kotlin |
| compileSdk / targetSdk | 34 | Instale "Android SDK Platform 34" e "Build-Tools 34.0.0" no SDK Manager |
| minSdk | 26 | Android 8.0 |
| Compose BOM | 2024.09.00 | Fixa as versões de ui/foundation/material3/animation |

## Compilar
1. Diga onde está o SDK: abra o projeto no Android Studio (ele cria o `local.properties`) **ou** crie o arquivo
   `local.properties` na raiz com `sdk.dir=/caminho/do/Android/Sdk` (Windows: `sdk.dir=C\:\\Users\\voce\\AppData\\Local\\Android\\Sdk`),
   **ou** exporte a variável `ANDROID_HOME`.
2. `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`)
3. APK: `app/build/outputs/apk/debug/app-debug.apk`

## Notas
- Não há arquivos de áudio externos: o jingle e a música de fundo são gerados por código e ficam em cache em `files/synth/`.
- `res/raw` pode ficar vazia. Todos os nomes em `res/` usam só `a-z`, `0-9` e `_`.
