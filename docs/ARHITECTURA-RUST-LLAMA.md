# Arhitectură Rust + llama.cpp — propunere de integrare (Etapa 2)

> **Stare:** propunere documentată, de aprobat ca direcție — **nu**
> implementare. Fundația Rust (`native-core/`) e păstrată integral și
> **nu** e înlocuită de JNI direct ca arhitectură finală. Inferența pe
> telefon nu a fost testată încă.
>
> **Calea activă de inferență (singura):** `LlamaEngine.kt` → biblioteca
> `codellm` (JNI C++, `app/src/main/cpp/llama_jni.cpp`) → llama.cpp.
> Contractul Rust `native-core/src/engine.rs` **NU este conectat la
> execuție**; arhitectura Rust este o propunere aprobată ca direcție,
> **NU este implementată**. Migrarea către Rust nu a început; întâi se
> validează motorul actual pe telefon.

## Arhitectura aprobată

Kotlin + Jetpack Compose (UI, descărcare model) + Rust (orchestrare și
deținerea motorului) + llama.cpp (inferență) + GGUF (model).

## Cine deține ce (fără duplicare)

| Strat | Responsabilitate unică |
|---|---|
| Kotlin/Compose | UI, stare chat, descărcarea și verificarea SHA-256 a modelului, construirea promptului ChatML |
| Rust (`native-core`) | Deținerea sesiunii motorului, parametri validați, oprire, eliberare resurse, granița JNI către Kotlin |
| llama.cpp | Tokenizare, decode, sampling — apelat o singură dată, din Rust |
| C++ JNI actual | Implementare de tranziție; se retrage după migrare, nu coexistă ca a doua logică de generare |

Regula anti-duplicare: o singură implementare a buclei de generare la un
moment dat. Migrarea mută bucla, nu o copiază.

## Granițe

- **Kotlin ↔ Rust (JNI):** aceleași semnături ca azi, dar pe
  `NativeInference`: `load(pathBytes, threads) -> sessionId`,
  `generate(promptBytes, callback) -> cod`, `stop()`, `close(sessionId)`.
  Textul trece ca **octeți UTF-8 standard** (`ByteArray`), niciodată
  UTF-8 modificat JNI — diacriticele și emoji (4 octeți) rămân intacte.
- **Rust ↔ llama.cpp (FFI):** binding-uri generate cu `bindgen` din
  `llama.h` la tagul fixat b13806, în spatele trait-ului
  `InferenceEngine` (`native-core/src/engine.rs`, deja adăugat, neconectat).
  Pointerii nativi trăiesc într-un struct Rust cu `Drop` în ordinea
  sampler → context → model; sesiune unică + flag atomic de oprire +
  id de sesiune, ca azi.

## Cum ajunge llama.cpp în Rust

Opțiunea recomandată: **linkare statică** a `libllama`/`libggml` construite
de CMake existent (FetchContent, tag b13806) în biblioteca Rust
`libcodellm_core.so`, prin `build.rs` care primește căile bibliotecilor
statice din Gradle/CMake. Rezultat: un singur `.so` nativ în APK, fără
ordine de încărcare fragilă între biblioteci partajate.

Alternativa (bibliotecă partajată separată `libllama.so` încărcată înainte
de Rust) e mai simplă la build, dar adaugă risc de încărcare/versiuni pe
dispozitive și e respinsă ca țintă finală; poate servi doar ca pas
intermediar de validare.

## Pași de migrare (fiecare cu CI verde, fără ruperea build-ului)

1. ✅ Contract Rust (`engine.rs`: parametri, erori, trait) + teste unitare.
2. Build: CMake produce bibliotecile statice llama/ggml; CI le pasează
   către `cargo-ndk` prin `build.rs`. APK-ul conține încă ambele căi,
   dar activă rămâne cea C++.
3. Adaptor Rust peste llama.cpp implementează `InferenceEngine`;
   teste Rust pentru parametri/trunchiere, fără dispozitiv.
4. Comutare controlată: `NativeInference` preia load/generate/stop/close;
   calea C++ rămâne în cod, dezactivată, pentru revenire rapidă.
5. Validare pe telefon după `docs/TESTARE-ETAPA2.md`; abia după succes,
   retragerea `llama_jni.cpp` și a bibliotecii `codellm`.

## Riscuri

- `bindgen` + cross-compile arm64 în CI: timp de build mai mare, posibile
  nepotriviri de header la schimbarea tagului llama.cpp (tagul rămâne fixat).
- Linkarea statică mărește `libcodellm_core.so`; de măsurat pe telefon.
- Callback-ul de streaming Rust → Kotlin trebuie să respecte aceleași
  reguli UTF-8 complet ca azi (prefix complet, rest păstrat).
- Orice pas care cere NDK/Rust în workflow-ul GitHub Actions trebuie
  adăugat de Mihai (integrarea nu poate scrie fișiere de workflow).

## Decizie necesară

Aprobarea pașilor 2–5 și a momentului comutării. Până atunci, Etapa 2 se
validează pe calea curentă, iar Rust rămâne fundația aprobată, nu decor.
