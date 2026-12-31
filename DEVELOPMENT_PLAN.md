# CODE LLM PRO — Plan de dezvoltare

Aplicație Android cu LLM offline pentru coding.
Acest fișier e jurnalul de bord al proiectului: etape, stare, decizii.

## Reguli de lucru

1. **Etapizat:** se lucrează câte o etapă pe rând, în ordinea de mai jos.
2. **Nu se trece la etapa următoare fără aprobarea lui Mihai.**
3. O etapă se marchează **DONE** doar după ce:
   - CI-ul (GitHub Actions) e verde, și
   - Mihai a testat pe telefon și a confirmat.
   Compilarea singură nu înseamnă etapă terminată.
4. Distincție clară în jurnal între: implementat / CI verde / testat pe telefon.
5. Modelul NU se include în APK; se descarcă la prima pornire și se verifică
   prin SHA-256. După descărcare, aplicația funcționează complet offline.

## Etape

### Etapa 1 — Scheletul aplicației (IN PROGRESS)

- [x] Structură Gradle (Kotlin 2.2.21, Compose BOM 2025.12.00,
      compileSdk/targetSdk 36, minSdk 26, JDK 17)
- [x] Ecran de chat Compose: listă de mesaje, câmp de introducere, „Trimite"
- [x] Descărcare model Qwen2.5-Coder-1.5B-Instruct Q4_K_M (~1,1 GB)
      de pe Hugging Face, cu progres, reluare (HTTP Range) și verificare
      mărime + SHA-256
- [x] Răspuns placeholder în chat (generarea reală e etapa 2)
- [x] Temă Material 3 premium „dark titanium + accente turcoaz"
      (`ui/theme/Theme.kt`): colorScheme dark complet, typography,
      shapes rotunjite; header cu logo și subtitlu, card de stare model,
      bule de chat turcoaz/surface, chips rapide, bară de introducere
      rotunjită cu buton circular de trimitere
- [x] CI GitHub Actions: `assembleDebug` + `testDebugUnitTest`,
      artifact `code-llm-pro-debug-apk`
- [ ] CI verde pe GitHub
- [ ] Test pe telefon: instalare APK, descărcare model completă,
      redeschidere aplicație (modelul rămâne „descărcat și verificat")

### Etapa 2 — Motorul llama.cpp (PENDING, necesită aprobarea lui Mihai)

- Integrare llama.cpp prin JNI (NDK, CMake), build pentru arm64-v8a
  (și eventual armeabi-v7a / x86_64 pentru emulator).
- Încărcarea modelului GGUF descărcat în etapa 1.
- Generare token cu token (streaming în UI), buton de oprire.
- Parametri: context, temperatură, număr de fire — valori sigure implicit.
- Prompt de sistem orientat pe coding (Kotlin/Rust), răspunsuri în română.

### Etapa 3 — Experiență de coding (PENDING)

- Evidențiere de sintaxă pentru blocurile de cod din răspunsuri.
- Buton de copiere pentru cod, istoric de conversații salvat local.
- Prompturi presetate: „Explică codul", „Corectează eroarea",
  „Scrie o funcție Kotlin…".

### Etapa 4 — Testare și optimizare pe telefon (PENDING)

- Măsurare viteză (tokeni/secundă), memorie, baterie, încălzire.
- Ajustare cuantizare/context/fire după rezultatele de pe telefonul lui Mihai.
- Gestionare erori: spațiu insuficient, model corupt, memorie insuficientă.

### Etapa 5 — Extensii opționale (PENDING, doar la cererea lui Mihai)

- Model mai mare (3B) pentru telefoane puternice, la alegere în setări.
- Fine-tuning LoRA pe codul lui Mihai.
- RAG pe proiectele lui (ex. RUST CAMERA PRO, site-ul de energie).

## Decizii tehnice

- **Model:** Qwen2.5-Coder-1.5B-Instruct GGUF Q4_K_M, din repo-ul oficial
  `Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF` (Apache-2.0).
  Fișier: `qwen2.5-coder-1.5b-instruct-q4_k_m.gguf`,
  1.117.320.768 bytes, SHA-256
  `cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046`
  (URL și mărime verificate la 31 decembrie 2026).
- **Motor:** llama.cpp prin JNI (etapa 2) — cel mai matur pentru GGUF pe Android.
- **Descărcare:** HttpURLConnection, fișier `.part` + reluare prin Range,
  redenumire în fișierul final doar după verificarea SHA-256.
- **Stack:** Kotlin + Jetpack Compose + Material 3, ca la RUST CAMERA PRO.
- **Design-țintă:** machetă premium „dark titanium + accente turcoaz"
  aprobată de Mihai la 31 decembrie 2026 („E super! Vreau și o temă
  material 3"). Tema Material 3 implementată în etapa 1; blocul de cod
  cu evidențiere de sintaxă și buton Copiază din machetă vin în etapa 3.

## Jurnal

- 2026-12-31: scheletul etapei 1 creat local (structură, chat, descărcare
  model, CI). Urmează: repo GitHub creat de Mihai, push, CI verde,
  test pe telefon.
- 2026-12-31: Mihai a aprobat macheta premium dark titanium + turcoaz și
  a cerut tema Material 3; tema implementată local în etapa 1
  (implementat, necompilat încă — urmează push, CI verde, test pe telefon).
