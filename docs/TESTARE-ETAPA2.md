# Testare Etapa 2 — motorul llama.cpp pe telefon

> **Stare:** etapa 2 NU este finalizată. Codul e implementat și auditat,
> dar inferența reală se validează doar prin testul de mai jos, pe
> dispozitivul lui Mihai. **CI verde ≠ inferență validată** — compilarea
> dovedește doar că APK-ul se construiește.
>
> **Calea activă de inferență (singura):** `LlamaEngine.kt` → biblioteca
> `codellm` (JNI C++, `app/src/main/cpp/llama_jni.cpp`) → llama.cpp.
> Contractul Rust `native-core/src/engine.rs` **NU este conectat la
> execuție**; arhitectura Rust este o propunere aprobată ca direcție,
> **NU este implementată**. Migrarea către Rust nu a început; întâi se
> validează motorul actual pe telefon.

## Implementat / verificat automat / necesită test pe telefon

**Implementat (cod, branch `codellmpro-muse`):**
- Încărcare GGUF Qwen2.5-Coder 1.5B Q4_K_M cu verificări de fișier/mărime,
  mmap fără mlock, context 2048, batch 512, fire limitate, CPU only.
- Generare streaming token cu token, oprire prin flag atomic, închidere
  cu id de sesiune (dispose vechi nu eliberează un motor nou), eliberare
  sampler → context → model.
- Text peste JNI ca octeți UTF-8 standard (diacritice + emoji 4-octeți),
  fără `NewStringUTF`/`GetStringUTFChars`.
- Prompt ChatML cu istoric plafonat și trunchiere controlată a întrebării
  curente uriașe (cap + coadă + marcaj), fără crash.
- Contract Rust pregătit (`native-core/src/engine.rs`) și propunerea de
  integrare în `docs/ARHITECTURA-RUST-LLAMA.md` — **neconectat la
  execuție**; calea activă rămâne `LlamaEngine.kt` → `codellm` (JNI C++)
  → llama.cpp. Arhitectura Rust e direcție aprobată, nu implementare.
- Buget de tokeni reali: limitele de caractere nu garantează 2048 tokeni,
  deci nativul verifică după tokenizare; promptul peste buget (context
  minus rezerva de generare) primește cod distinct (-2), fără decode și
  fără crash, iar UI-ul afișează mesaj clar în română și păstrează
  conversația.

**Verificat automat (CI + teste, fără dispozitiv):**
- Compilare APK + teste unitare JVM (prompt ChatML, trunchiere, buget de
  tokeni/maparea codului -2, config model) în GitHub Actions pe branch.
- Job CI separat `rust-check` (cargo test pe `native-core`), independent
  de jobul Android și fără a bloca artifactul APK — după ce Mihai lipește
  workflow-ul actualizat (integrarea nu poate scrie fișiere de workflow).
  Doar `cargo test`, fără fmt/clippy impuse încă.
- Semnături llama.cpp b13806 verificate în headerul oficial; nume JNI și
  consistență Kotlin/C++/Rust verificate static.
- Testele NU dovedesc inferența, viteza sau memoria pe telefon.

**Necesită test pe telefon (criteriile de mai jos):**
- Încărcarea reală, prima generare offline, streaming, oprire/reluare,
  închidere în timpul generării, rotație, memorie, încălzire.

## Limite RAM și dispozitive slabe

- Modelul Q4_K_M are 1,12 GB pe disc; cu mmap fără mlock, paginile se
  încarcă la cerere și pot fi eliberate sub presiune — dar contextul
  (2048 tokeni, KV cache), batch-ul și activările cer RAM rezidentă
  suplimentară, estimat câteva sute de MB peste paginile atinse.
- Recomandat: telefon arm64 cu **cel puțin 6 GB RAM** pentru experiență
  stabilă; pe 4 GB RAM sunt posibile închideri de către sistem (OOM
  killer) la generări lungi — de confirmat pe dispozitiv, nu garantat.
- Doar arm64-v8a: telefoanele 32-bit nu pot instala aplicația.
- Viteza depinde de CPU/NEON; `GGML_NATIVE=OFF` e alegerea sigură pentru
  CI și poate lăsa performanță pe masă (optimizare ulterioară, măsurată).

## Pregătire

1. Descarcă artifact-ul `code-llm-pro-debug-apk` din ultimul run verde
   de GitHub Actions pe branch-ul `codellmpro-muse` și instalează-l
   (peste versiunea existentă, fără dezinstalare, ca modelul descărcat
   să rămână).
2. Verifică în aplicație cardul „Model descărcat și verificat”
   (Qwen2.5-Coder 1.5B Q4_K_M, 1,12 GB). Dacă lipsește, descarcă-l pe
   Wi-Fi înainte de testul offline.
3. Notează: modelul telefonului, RAM, versiunea Android, spațiul liber.

## Criterii de acceptare

### 1. Încărcare model
- [ ] Prima întrebare declanșează „Se încarcă modelul…” și încărcarea
      se termină fără crash (câteva secunde).
- [ ] Dacă modelul lipsește/e incomplet, apare mesaj clar, nu crash.

### 2. Prima generare offline (testul decisiv)
- [ ] Activează **modul avion**.
- [ ] Întreabă: „Scrie o funcție Kotlin care sortează o listă de numere”.
- [ ] Răspunsul apare **token cu token** (streaming), în română, cu cod
      plauzibil, și se încheie singur (EOS sau limită), fără blocare.
- [ ] Repetă cu o întrebare de urmărire („Explică codul de mai sus”) —
      istoricul e luat în calcul.
- [ ] Diacriticele românești apar corect, fără caractere rupte (�).

### 3. Oprire
- [ ] În timpul unei generări lungi, butonul de oprire (X roșu) oprește
      generarea în ~1 secundă; textul deja afișat rămâne.
- [ ] După oprire, o nouă întrebare funcționează normal.

### 4. Închidere / redeschidere
- [ ] Închide aplicația din recents în timpul generării — fără crash,
      fără proces rămas agățat.
- [ ] Redeschide: modelul se reîncarcă și răspunde din nou.
- [ ] Rotește ecranul în timpul generării — aplicația nu crapă
      (generarea poate reporni; notează comportamentul).

### 5. Memorie și resurse
- [ ] 5 întrebări consecutive fără crash și fără închidere de către
      sistem (OOM killer).
- [ ] Notează timpul până la primul token și viteza aproximativă
      (tokeni/secundă, estimat din lungimea răspunsului / timp).
- [ ] Telefonul nu se încălzește excesiv la o generare de ~30 s.

### 6. Erori
- [ ] Întrebare foarte lungă (paste de cod mare): mesaj clar „prea lungă
      pentru contextul de 2048 tokeni”, conversația păstrată, fără crash;
      o întrebare scurtă ulterioară funcționează.
- [ ] Fără spațiu / model șters manual: mesaj clar la încărcare.

## Raportare

Pentru fiecare criteriu: ✅ / ❌ + observații. La crash: screenshot +
ultimele rânduri din logcat dacă e posibil (`adb logcat | grep CodeLlmPro`),
plus întrebarea exactă care l-a declanșat.

Etapa 2 se marchează DONE doar după ce toate criteriile trec pe telefon.
Abia atunci se deschide PR către `codellmpro-development` pentru audit
și integrare ulterioară.

## Simptom raportat: „mesaje goale" (31 decembrie 2026)

Mihai a instalat aplicația și generarea producea bule goale. Cauza nu e
confirmată pe dispozitiv; în cod, căile posibile erau: EOG imediat
(primul token generat e token de sfârșit), callback streaming care nu
livrează fragmente, sau logits lipsă. Întăriri adăugate:

- Callback explicit `object : TokenCallback` în loc de lambda SAM
  (metoda `onToken` garantat vizibilă pentru JNI).
- Cod nativ distinct `2` pentru 0 tokeni generați; UI afișează
  „Modelul nu a generat text (0 tokeni)…" în loc de bulă goală tăcută.
- Diagnostic logcat, tag `CodeLlmPro`: încărcare, tokeni prompt, primii
  tokeni generați (id + eog), număr tokeni, motiv oprire
  (eog/max_tokens/stop/eroare), fragmente/caractere primite în Kotlin.

De raportat de pe telefon: mesajul exact din bulă după noul build și,
dacă e posibil, `adb logcat | grep CodeLlmPro` pentru o generare.

## Simptom confirmat: blocaj 10 minute, bulă goală (31 decembrie 2026, 17:24)

Pe telefon: „Încep procesarea llama.cpp la poziția 0 (32 tokeni)…", bula
asistentului goală, butonul X activ, după **10 minute** niciun text.
Generarea nu era oprită imediat (EOG), ci blocată/extrem de lentă în decode.

Cauza cea mai probabilă găsită la comparația cu simple-chat b13806:
varianta **debug** a APK-ului compilează codul nativ cu
`-DCMAKE_BUILD_TYPE=Debug` (-O0), iar `GGML_NATIVE=OFF` fără
`GGML_CPU_ARM_ARCH` lasă ggml pe baseline armv8.0 fără dotprod.
Împreună, inferența Q4 pe arm64 devine de zeci de ori mai lentă.

Remedieri: nativul se compilează întotdeauna Release/-O3, țintă
`armv8.2-a+dotprod`, ubatch 256, logcat cu timpi (prompt decode ms,
primul token ms, tok/s) și timeout de diagnostic 60 s în UI.
De confirmat pe telefon: primul token în câteva secunde, tok/s în logcat.
