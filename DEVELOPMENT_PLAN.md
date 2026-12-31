# CODE LLM PRO — Plan de dezvoltare

Aplicație Android cu LLM offline pentru coding. Acest fișier este jurnalul de bord al proiectului.

## Reguli de lucru

1. Se lucrează etapizat; nu se începe o etapă nouă fără aprobarea lui Mihai.
2. O etapă este DONE numai după CI verde și test pe telefon confirmat de Mihai.
3. Separăm clar: implementat, CI verde și testat pe dispozitiv.
4. Modelul GGUF nu este inclus în APK; se descarcă separat și se verifică prin SHA-256.
5. Nu se face merge în main și nu se publică versiune finală fără aprobarea explicită a lui Mihai.

## Etapa 1 — Scheletul aplicației (DONE)

- [x] Proiect Kotlin + Jetpack Compose + Material 3, SDK 36, minSdk 26, JDK 17.
- [x] Ecran de chat și temă dark titanium cu accente turcoaz.
- [x] Descărcare Qwen2.5-Coder-1.5B-Instruct GGUF Q4_K_M cu progres, reluare și verificare SHA-256.
- [x] APK instalat de Mihai; modelul descărcat și disponibil pe dispozitiv.
- [x] CI Android verde; artefact APK debug generat.

## Etapa 2 — Motor local Rust + llama.cpp (IN PROGRESS)

### 2.1 Fundația Rust/JNI (IMPLEMENTATĂ; CI VERDE)

- [x] Crate Rust `cdylib` și metodă JNI de diagnostic.
- [x] Încărcarea bibliotecii `codellm_core` din Kotlin.
- [x] Build Android ARM64 prin cargo-ndk în GitHub Actions.
- [x] Teste unitare Rust și build/test Android.
- [ ] Test pe telefon pentru încărcarea efectivă a bibliotecii Rust — încă neconfirmat.

Ultima validare CI: run 52970051887, Android CI, concluzie SUCCESS. Job-ul a trecut prin build Rust Android, teste Rust, assembleDebug, testDebugUnitTest și upload APK.

### 2.2 Integrarea llama.cpp (URMĂTORUL SUBPAS)

- [ ] Fixarea unei versiuni/tag llama.cpp și verificarea licenței/dependințelor.
- [ ] Build nativ Android prin NDK/CMake pentru arm64-v8a.
- [ ] Legarea backend-ului la nucleul Rust/JNI, fără a declara inferența disponibilă prematur.
- [ ] Test de încărcare a fișierului GGUF existent.
- [ ] Primul prompt real și răspuns generat local.
- [ ] Gestionarea erorilor de model, memorie și inițializare.

### 2.3 Streaming și control

- [ ] Generare token cu token în interfață.
- [ ] Oprirea generării.
- [ ] Parametri siguri: context, temperatură și număr de fire.
- [ ] Prompt de sistem pentru coding, cu răspunsuri în română.

## Etapa 3 — Experiență de coding (PENDING)

- Evidențiere sintaxă, copiere cod, istoric local și prompturi presetate.

## Etapa 4 — Testare și optimizare pe telefon (PENDING)

- Viteză tokeni/secundă, RAM, baterie, temperatură și gestionarea limitelor dispozitivului.

## Etapa 5 — Extensii opționale (PENDING; numai la cererea lui Mihai)

- Model alternativ/mai mare, RAG local și extensii suplimentare.

## Decizii tehnice

- Model: Qwen2.5-Coder-1.5B-Instruct GGUF Q4_K_M.
- Fișier: `qwen2.5-coder-1.5b-instruct-q4_k_m.gguf`.
- SHA-256: `cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046`.
- Arhitectură: Kotlin + Jetpack Compose + Rust + llama.cpp + GGUF.
- Țintă inițială nativă: Android arm64-v8a.

## Lucru în paralel

- `codellmpro-development`: motor Rust/JNI, llama.cpp, încărcarea GGUF și inferență.
- `codellmpro-muse`: interfață, editor și organizarea conversațiilor.
- Ramurile rămân separate; integrarea se face prin Pull Request către development, după verificare. Main rămâne neatins.

## Jurnal

- 2026-12-31: Etapa 1 verificată de utilizator; APK instalat și model descărcat.
- 2026-12-31: Rust/JNI integrat pe codellmpro-development.
- 2026-12-31: CI run 52970051887 SUCCESS; build Rust ARM64, teste Rust, build APK și teste Android trecute.
- 2026-12-31: ramura codellmpro-muse confirmată; separare de responsabilități pentru lucru în paralel.
