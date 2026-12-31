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

### Etapa 1 — Scheletul aplicației (DONE)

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
- [x] CI verde pe GitHub (confirmat de Mihai la 31 decembrie 2026)
- [x] Test pe telefon: APK instalat, model descărcat și verificat
      (confirmat de Mihai la 31 decembrie 2026: „A compilat și acum
      descarcă modelul", apoi trecerea la etapa 2)

### Etapa 2 — Motorul llama.cpp (IN PROGRESS, aprobat de Mihai la 31 decembrie 2026; lucru exclusiv pe branch-ul codellmpro-muse, fără merge cu codellmpro-development, fundația Rust păstrată)

- [x] Integrare llama.cpp prin JNI (NDK 28.2.13676358, CMake 3.22.1),
      FetchContent la tagul fixat b13806, build doar arm64-v8a, C++17.
- [x] Încărcarea modelului GGUF descărcat în etapa 1.
- [x] Generare token cu token (streaming în UI), buton de oprire.
- [x] Parametri siguri: context 2048, batch 512, temperatură 0.7,
      top-p 0.9, top-k 40, max 512 tokeni noi,
      fire = min(4, nuclee - 1).
- [x] Prompt ChatML cu sistem în română, orientat pe coding Kotlin/Rust.
- [x] Corecție poziții explicite ale tokenurilor în llama_batch_ext
      (commit d08dbc2 pe branch; llama_batch_ext_add_token nu deduce
      pozițiile, se setează cu llama_batch_ext_set_pos).
- [x] Audit 31 decembrie 2026: API verificat în llama.h la b13806;
      oprire/închidere care întrerup generarea (flag înainte de lock);
      generare plafonată la context (prompt + nou ≤ 2048); verificări
      null (vocab, sampler, memorie); tokenizare/piece cu retry la
      buffer mic; mmap fără mlock; încărcare cu verificare mărime exactă;
      prompt ChatML extras în ChatMlPrompt.kt + teste JVM (formatare,
      nu inferență); ghid de testare în docs/TESTARE-ETAPA2.md.
- [x] Remedieri audit independent (31 decembrie 2026): documentație
      onestă — calea activă e `LlamaEngine.kt` → `codellm` JNI C++ →
      llama.cpp, contractul `engine.rs` NU e conectat, arhitectura Rust
      e direcție aprobată, nu implementare, migrarea nu a început;
      buget de tokeni reali verificat nativ după tokenizare (cod -2,
      mesaj clar în UI, conversație păstrată), nu doar limite de
      caractere; workflow pregătit local cu job separat `rust-check`
      (cargo test, independent de jobul Android) — de lipit de Mihai.
- [x] Generare validată pe telefon de Mihai (31 decembrie 2026):
      versiunea instalată răspunde corect, fără blocaje JNI sau erori
      la generare (după compilarea nativă Release -O3 +
      armv8.2-a+dotprod). APK-ul funcțional e punct de referință.
- [ ] Audit de stabilitate și optimizare în curs (docs/AUDIT-STABILITATE.md):
      conversație 20+ mesaje, răspunsuri lungi/context, STOP,
      fundal/prim-plan, redeschidere, RAM, erori JNI, compatibilitate
      modele. Remedieri justificate: cursa STOP/generare următoare,
      watchdog 180 s cu contoare atomice, trunchiere semnalată (cod 3),
      reîncercare fără istoric la depășirea bugetului de tokeni.
      Auditul NU e finalizat fără testele lui Mihai pe telefon;
      fără funcționalități noi și fără Etapa 3 înainte de închiderea lui.
- [ ] PR către codellmpro-development doar după validarea pe telefon.

### Etapa 3 — Experiență de coding (IN PROGRESS, interfață după macheta lui Mihai, 31 decembrie 2026)

- [x] Interfață după machetă: ModalNavigationDrawer cu logo + model
      activ, buton „Chat nou", ISTORIC CHAT, card compact „Model local
      verificat", Setări și Ajutor; top bar cu hamburger, titlu,
      punct verde „Offline" și buton +; input „Scrie un mesaj..."
      cu atașament/microfon vizuale („în curând" la apăsare).
- [x] Istoric conversații salvat local (conversations.json în
      filesDir): chat nou, deschidere din istoric, titlu din prima
      întrebare, ștergere (iconiță sau apăsare lungă), persistă la
      redeschidere.
- [x] Blocuri de cod ```limbaj randate separat: fundal închis,
      limbaj afișat, evidențiere sintactică simplă (cuvinte-cheie,
      șiruri, comentarii, numere), buton Copiază.
- [x] Setări (model activ + selectorul de modele) și Ajutor în română.
- [x] Teste JVM: parsare blocuri de cod, evidențiere, serializare
      istoric (diacritice, ghilimele, cod).
- [ ] CI verde + test pe telefon înainte de DONE.

### Etapa 4 — Testare și optimizare pe telefon (PENDING)

- Măsurare viteză (tokeni/secundă), memorie, baterie, încălzire.
- Ajustare cuantizare/context/fire după rezultatele de pe telefonul lui Mihai.
- Gestionare erori: spațiu insuficient, model corupt, memorie insuficientă.

### Etapa 5 — Selector de modele (IN PROGRESS, aprobat de Mihai la 31 decembrie 2026)

- Catalog de modele GGUF în aplicație: descărcare, mărime, RAM recomandat,
  ștergere, alegerea modelului activ; descărcarea existentă (reluare +
  SHA-256) se generalizează pentru orice model din catalog.
- Modele planificate, în ordinea adăugării:
  1. Qwen2.5-Coder 3B (~1,9 GB) — coding mai bun, telefoane puternice.
  2. Gemma 3 4B (~2,5 GB) — general, română bună.
  3. Opțional ulterior: Qwen3 4B, Llama 3.2 3B, Phi-4 Mini 3.8B,
     DeepSeek-Coder 6.7B, SmolLM2 1.7B / Qwen2.5-Coder 0.5B (telefoane slabe).
- Avertizare în UI când modelul ales depășește memoria telefonului.
- [x] Implementat local (31 decembrie 2026): catalog descărcabil
      Qwen2.5-Coder 0.5B / 1.5B (implicit, migrare fără redesărcare) /
      3B, mărimi + SHA-256 verificate prin API Hugging Face + HEAD;
      descărcare generalizată per model (reluare, progres, SHA-256,
      ștergere); UI Material 3 cu stare per model, activare cu
      reîncărcarea motorului, avertizare RAM (ActivityManager),
      identitate system prompt după modelul activ, persistență
      SharedPreferences; teste JVM ModelCatalogTest.
- Gemma 3 4B și Llama 3.2 3B excluse din catalogul descărcabil:
  repo-uri oficiale gated (Gemma verificat 401 la descărcare fără
  licență/token; Llama fără GGUF oficial) — rămân candidați în
  docs/MODELE-TELEFON.md.
- [ ] CI verde + test pe telefon (descărcare 0.5B/3B, comutare,
      ștergere, avertizare RAM) înainte de DONE.

### Etapa 6 — Extensii opționale (PENDING, doar la cererea lui Mihai)

- Fine-tuning LoRA pe codul lui Mihai.
- RAG pe proiectele lui (ex. RUST CAMERA PRO, site-ul de energie).

## Decizii tehnice

- **Model:** Qwen2.5-Coder-1.5B-Instruct GGUF Q4_K_M, din repo-ul oficial
  `Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF` (Apache-2.0).
  Fișier: `qwen2.5-coder-1.5b-instruct-q4_k_m.gguf`,
  1.117.320.768 bytes, SHA-256
  `cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046`
  (URL și mărime verificate la 31 decembrie 2026).
- **Motor:** llama.cpp prin JNI, FetchContent la tagul b13806
  (verificat la 31 decembrie 2026; API modern llama_model_load_from_file /
  llama_init_from_model / llama_batch_ext_* / llama_process /
  llama_sampler_chain_*). Doar arm64-v8a, CPU only (n_gpu_layers = 0).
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
- 2026-12-31: etapa 1 DONE (CI verde + test pe telefon, confirmat de
  Mihai). Etapa 2 aprobată de Mihai, direct pe main; motorul llama.cpp
  implementat local (JNI + streaming + oprire), necompilat încă —
  urmează push, workflow actualizat de Mihai cu NDK/CMake, CI verde,
  test pe telefon.
- 2026-12-31: colaborare pe branch-uri (codellmpro-muse /
  codellmpro-development), etapa 2 urcată pe codellmpro-muse, CI refăcut
  (NDK 28.2 + CMake) și în verificare. Adăugate: iconiță adaptivă
  vectorială (</> turcoaz pe charcoal-blue, ca macheta aprobată) și
  README profesional de repo (badge-uri, arhitectură, roadmap 1-6).
  Implementat local, urmează push + CI verde + test pe telefon.


## Jurnal — audit independent Etapa 2 (31 decembrie 2026)

- JNI/Unicode: eliminat UTF-8 modificat (`NewStringUTF`/`GetStringUTFChars`);
  textul trece ca octeți UTF-8 standard, inclusiv emoji 4-octeți.
- Ciclu de viață: id de sesiune la încărcare/închidere; dispose asincron
  vechi nu mai poate elibera un motor nou-încărcat.
- Context: întrebarea curentă uriașă se trunchiază controlat (cap+coadă),
  cu teste unitare JVM.
- Rust: contract `InferenceEngine` pregătit în `native-core/src/engine.rs`
  (neconectat) + propunere de integrare în
  `docs/ARHITECTURA-RUST-LLAMA.md`, de aprobat. Fundația Rust păstrată.
- Etapa 2 rămâne IN PROGRESS: inferența pe telefon NU a fost testată;
  PR către `codellmpro-development` doar după validarea pe dispozitiv.
- 2026-12-31: adăugată lista de modele pentru telefon
  (`docs/MODELE-TELEFON.md`): 13 modele GGUF cu mărimi/RAM orientative,
  licențe, surse oficiale și stare (activ/planificat etapa 5/candidat),
  legată din README. Documentație de planificare, nu funcționalitate;
  selectorul rămâne etapa 5.

- 2026-12-31: Etapa 2 validată pe telefon de Mihai (modelul răspunde
  corect, fără blocaje JNI/erori). Pornit auditul de stabilitate și
  optimizare pe codellmpro-muse (docs/AUDIT-STABILITATE.md), cu
  remedieri justificate și teste JVM noi; urmează push, CI verde și
  testele de stabilitate ale lui Mihai pe telefon (20 de mesaje,
  răspuns lung, STOP, fundal, redeschidere, RAM).
- 2026-12-31: setare de lungime a răspunsului în Setări (Scurt 192 /
  Normal 512 implicit / Lung 1024 tokeni, plafonat de contextul 2048
  minus prompt), persistată; cerută de Mihai după testul cu modelul 3B
  (pornește greu, scrie lung). Teste JVM pentru mapare/plafonare.
