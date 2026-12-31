# CODE LLM PRO

Aplicație Android cu LLM **offline** pentru coding, direct pe telefon.
Fără cont, fără server: după descărcarea unică a modelului, totul rulează local.

## Stack

- **Kotlin + Jetpack Compose + Material 3**
- **Model:** Qwen2.5-Coder-1.5B-Instruct, cuantizare GGUF Q4_K_M (~1,1 GB),
  descărcat la prima pornire din repo-ul oficial Qwen de pe Hugging Face
  (licență Apache-2.0), cu verificare SHA-256.
- **Motor de inferență (etapa 2):** llama.cpp prin JNI.

## Stadiu

**Etapa 1 — scheletul (în lucru):**

- Structură Gradle completă, CI pe GitHub Actions (APK debug ca artifact).
- Ecran de chat Compose (mesaje, câmp de introducere, buton „Trimite").
- Descărcare reală a modelului, cu progres, reluare după întrerupere
  (HTTP Range) și verificare mărime + SHA-256.
- Răspunsurile din chat sunt deocamdată placeholder — generarea reală
  vine în etapa 2, odată cu integrarea llama.cpp.

Planul complet, pe etape, e în [DEVELOPMENT_PLAN.md](DEVELOPMENT_PLAN.md).

## Build

Necesită JDK 17 și Android SDK (platform 36, build-tools 36.0.0):

```bash
./gradlew assembleDebug testDebugUnitTest
```

APK-ul debug rezultă în `app/build/outputs/apk/debug/app-debug.apk`.
În CI, același APK e publicat ca artifact `code-llm-pro-debug-apk`.

## Cerințe telefon

- Android 8.0+ (minSdk 26)
- ~1,2 GB spațiu liber pentru model
- Recomandat 4 GB RAM sau mai mult (pentru etapa 2, inferența)
