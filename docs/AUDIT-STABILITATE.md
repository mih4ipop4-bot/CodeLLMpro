# Audit de stabilitate și optimizare — CodeLLMpro

Data: 31 decembrie 2026. Branch: `codellmpro-muse` (exclusiv).
Punct de referință: APK-ul instalat și testat cu succes de Mihai pe
telefon — modelul local răspunde corect, fără blocaje JNI sau erori la
generare. Auditul NU adaugă funcționalități, NU începe Etapa 3 și nu
modifică ce funcționează fără justificare. O singură cale activă de
inferență: `LlamaEngine.kt` → biblioteca `codellm` (JNI C++) → llama.cpp
b13806. Contractul Rust `engine.rs` rămâne neconectat.

**Auditul NU e finalizat** până la testele pe telefon de la finalul
acestui document. Compilarea/CI verde nu înseamnă stabilitate validată.

## Rezumat remedieri (doar probleme reale, justificate)

1. **STOP nu mai poate opri generarea următoare.** Înainte, butonul X
   anula jobul și debloca UI-ul imediat; `awaitClose` putea apela
   `nativeStop()` după pornirea generării următoare și o oprea pe
   aceea, iar două generări se puteau suprapune pe mutexul nativ.
   Acum X doar semnalează oprirea; starea se resetează în `finally`,
   după oprirea efectivă (latență: cel mult un token, verificat între
   tokeni și între bucățile de prompt).
2. **Watchdog de diagnostic corectat.** Contoarele fragmente/caractere
   erau variabile simple citite de pe alt fir (risc de citire stale →
   oprirea unei generări legitime); acum sunt atomice. Pragul pentru
   primul fragment crește de la 60 s la 180 s și se aplică doar la
   0 caractere — generarea merge confirmat, nu ucidem răspunsuri
   legitime lente (telefon slab, prompt lung). STOP-ul utilizatorului
   înainte de primul token nu mai e raportat fals ca timeout; UI-ul
   arată „(generare oprită)".
3. **Trunchierea la plafon nu mai e silențioasă.** Nativul returnează
   codul distinct 3 când generarea atinge plafonul (512 tokeni sau
   contextul de 2048); UI-ul adaugă nota „[Răspuns oprit la limita de
   generare/context…]".
4. **Conversația lungă nu mai rămâne blocată peste bugetul de tokeni.**
   Dacă istoricul dens depășește bugetul (cod nativ -2), se reîncearcă
   o singură dată doar cu întrebarea curentă, în loc ca fiecare mesaj
   următor să eșueze la fel.

Maparea codurilor native e extrasă în `GenerationOutcome.kt` (JVM pur)
cu teste unitare. Nicio optimizare speculativă: parametri nativi
(context 2048, batch 512, ubatch 256, fire min(4, nuclee−1), sampler)
neschimbați față de versiunea validată pe telefon.

## Punct cu punct

### 1. Conversație 20+ mesaje consecutive
- **Verificat în cod:** promptul e reconstruit la fiecare generare din
  ultimele max. 8 mesaje / 6.000 caractere istoric (întrebarea curentă
  păstrată, trunchiată controlat peste 4.000 caractere); memoria KV se
  șterge la fiecare generare (`llama_memory_clear`), deci nu se
  acumulează stare nativă între mesaje; samplerul și batch-ul sunt
  create și eliberate la fiecare generare. Lista UI crește nemărginit
  în sesiune (text, câțiva KB/mesaj — neglijabil la zeci de mesaje);
  concatenarea răspunsului pe fragmente e O(n²) pe răspuns, dar
  plafonul de 512 tokeni o ține mică. Reîncercarea fără istoric la
  depășirea bugetului (remedierea 4) previne blocarea conversației.
- **Verificat automat:** teste JVM — istoric plafonat, conversație de
  24 de mesaje alternate cu întrebarea curentă păstrată și prompt
  mărginit (`ChatMlPromptTest`).
- **Necesită telefon:** testul de 20 de mesaje de mai jos.

### 2. Răspunsuri lungi și context 2048
- **Verificat în cod:** prompt peste 2048−64 tokeni reali → cod -2,
  mesaj clar, fără decode; generarea e plafonată la
  min(512, 2048 − prompt − 1) tokeni, deci prompt+generare nu depășește
  contextul; atingerea plafonului e acum semnalată în UI (cod 3).
- **Verificat automat:** `PromptBudgetTest`, `GenerationOutcomeTest`
  (trunchiere ≠ eroare).
- **Necesită telefon:** răspuns lung cerut explicit (test mai jos).

### 3. Butonul STOP
- **Verificat în cod:** flag atomic verificat între tokeni și între
  bucățile de prompt; oprirea NU întrerupe un `llama_process` deja în
  curs (o bucată de prompt de 512 tokeni pe telefon slab poate dura
  secunde — latența maximă de oprire). Cursa cu generarea următoare
  reparată (remedierea 1); după oprire, generarea nouă pornește pe
  mutex liber, cu `g_stop` resetat la intrarea în generare.
- **Verificat automat:** maparea STOP utilizator vs timeout
  (`GenerationOutcomeTest`).
- **Necesită telefon:** STOP în timpul unui răspuns lung + întrebare
  nouă imediat după (test mai jos).

### 4. Fundal / prim-plan, rotație
- **Verificat în cod:** rotația nu recreează activitatea
  (`configChanges="orientation|screenSize|keyboardHidden"`), deci
  conversația și generarea supraviețuiesc rotației. Nu există oprire
  la `onPause/onStop`: generarea continuă în fundal cât timp procesul
  trăiește (consum CPU/baterie; Android poate ucide procesul sub
  presiune de memorie — atunci conversația din sesiune se pierde,
  modelul descărcat rămâne). Dacă activitatea e distrusă,
  `DisposableEffect` oprește și închide motorul pe fir separat.
  Comportamentul e păstrat intenționat (nu schimbăm ce merge);
  documentat ca limită cunoscută, nu reparat speculativ.
- **Necesită telefon:** fundal în timpul generării + revenire (test).

### 5. Închidere și redeschidere
- **Verificat în cod:** închiderea e pe id de sesiune — un dispose
  asincron vechi nu eliberează un motor nou-încărcat; la redeschidere
  modelul se reîncarcă la prima întrebare (încărcare leneșă), fișierul
  descărcat și verificat e recunoscut fără redesărcare. Conversația
  NU se persistă între închideri (limitare cunoscută, Etapa 3).
- **Necesită telefon:** închidere din recents în timpul generării,
  redeschidere, întrebare nouă (test).

### 6. RAM și eliberarea resurselor native
- **Verificat în cod:** model mmap fără mlock (paginile pot fi
  eliberate de sistem sub presiune); context/batch/sampler eliberate
  pe toate căile de ieșire din generare (inclusiv erori și oprire);
  referințele locale JNI sunt șterse (callback, string-uri, clase);
  backend-ul llama se inițializează o singură dată per proces și nu se
  eliberează (intenționat, cost mic). Nu s-au găsit scurgeri pe căile
  auditate. Consumul real (RSS) nu a fost măsurat — nu afirmăm cifre.
- **Necesită telefon:** 20 de mesaje + verificare memorie în Setări →
  Aplicații / `adb shell dumpsys meminfo ro.codellm.pro` înainte/după.

### 7. Erori JNI și stabilitatea llama.cpp
- **Verificat în cod:** excepțiile JNI la callback sunt curățate și
  transformate în cod de eroare; verificări null la model/vocab/
  context/sampler/logits; coduri distincte pentru prompt prea lung
  (-2), 0 tokeni (2), limită atinsă (3), oprit (1), eroare (-1);
  watchdog corectat (remedierea 2). UTF-8 standard peste JNI
  (diacritice + emoji), neschimbat față de versiunea validată.
- **Verificat automat:** `GenerationOutcomeTest` (toate codurile).
- **Necesită telefon:** întrebări cu diacritice/emoji, cod mare lipit.

### 8. Compatibilitate cu modelele existente
- **Verificat în cod:** descărcarea, mărimea exactă
  (1.117.320.768 bytes), SHA-256 și calea fișierului sunt neschimbate;
  încărcarea verifică existența/citibilitatea/mărimea înainte de nativ.
  Nicio schimbare de format sau de parametri care să afecteze modelul
  deja descărcat pe telefonul lui Mihai — APK-ul nou îl reutilizează.
- **Verificat automat:** `ModelConfigTest` (URL oficial, mărime exactă).

## Teste pe telefon pentru Mihai (după push + CI verde + instalare peste versiunea actuală)

1. **20 de mesaje:** pune 20 de întrebări scurte consecutive (amestecă
   română, cod, diacritice 😀). Criteriu: fiecare primește răspuns,
   niciun crash, viteza nu se degradează vizibil spre final.
2. **Răspuns lung:** „Scrie un exemplu complet de aplicație Kotlin
   Compose cu listă și detaliu, cât mai detaliat.” Criteriu: răspuns
   lung streaming; dacă atinge plafonul, apare nota de trunchiere.
3. **STOP:** cere un răspuns lung, apasă X la mijloc. Criteriu: textul
   se oprește în ~1 s, rămâne afișat, butonul revine la trimitere;
   pune imediat altă întrebare — trebuie să răspundă normal.
4. **STOP devreme:** întreabă ceva și apasă X imediat. Criteriu:
   „(generare oprită)” sau text parțial, NU mesaj de timeout.
5. **Fundal:** pornește o generare lungă, treci în altă aplicație
   30 s, revino. Criteriu: răspunsul e complet sau continuă; notează
   ce s-a întâmplat. Rotește ecranul în timpul generării — conversația
   și textul trebuie să rămână.
6. **Redeschidere:** închide aplicația din recents (inclusiv o dată în
   timpul generării), redeschide, întreabă din nou. Criteriu: modelul
   e recunoscut descărcat, răspunde fără redesărcare.
7. **Memorie:** notează memoria aplicației (Setări → Aplicații →
   CODE LLM PRO) înainte de testul de 20 de mesaje și după.
8. **Cod mare:** lipește un fișier de cod mare (>6.000 caractere) și
   cere explicație. Criteriu: răspuns sau mesaj clar de prompt prea
   lung, fără crash; mesajul următor scurt trebuie să funcționeze.

Raportează ✅/❌ per punct, cu telefon/RAM/Android și orice închidere
de sistem. Auditul se închide doar după aceste rezultate.

## Bug UI: tastatura acoperea câmpul de introducere (31 decembrie 2026)

- **Simptom confirmat pe telefon (captură):** la deschiderea tastaturii,
  aceasta stătea peste zona de jos (chips + câmp de introducere +
  buton de trimitere); utilizatorul nu vedea ce scrie.
- **Cauză:** cu targetSdk 36 fereastra e edge-to-edge, deci
  `windowSoftInputMode="adjustResize"` (prezent în manifest) nu mai
  micșorează conținutul Compose; lipsea tratarea inset-ului IME.
- **Remediu:** `Scaffold(contentWindowInsets = WindowInsets(0,0,0,0))`
  și pe coloana principală `Modifier.navigationBarsPadding()
  .imePadding()`, astfel încât zona de jos urcă deasupra tastaturii,
  iar lista de mesaje (weight 1f) se micșorează. Layoutul și tema
  Material 3 sunt neschimbate; manifestul rămâne `adjustResize`.
- **De confirmat pe telefon:** deschide tastatura și scrie un mesaj
  lung (mai multe rânduri) — câmpul, chips-urile și butonul de
  trimitere trebuie să fie vizibile deasupra tastaturii; închide
  tastatura — layoutul revine la forma inițială, fără spațiu gol jos.

## Observații din capturi: repetiție și contaminare de context (31 decembrie 2026)

- **Simptome confirmate pe telefon (capturi):** la întrebarea despre
  redarea unui MP3, răspunsul a degenerat în buclă de repetiție
  („ajutătătătăt..."); la întrebări ulterioare pe alte subiecte
  (website mic, fișier Jetpack Compose), modelul a revenit la
  subiectul MP3 și a refuzat/deraiat — contaminare de context din
  istoricul conversației, tipică unui model mic (1.5B) cu istoric
  lung, nu o eroare JNI: generarea a funcționat, calitatea a cedat.
- **Remedieri:** sampler de penalizare a repetiției în lanț, primul
  (`llama_sampler_init_penalties`, last_n 64, repeat_penalty 1.1,
  frequency/presence 0), fără alte schimbări de parametri validați;
  system prompt cu identitate explicită (CODE LLM PRO, Qwen2.5-Coder
  1.5B prin llama.cpp, offline), răspuns în română, cod corect și
  complet, fără biblioteci inventate.
- **Criteriu de retest pe telefon:** aceleași întrebări (funcție MP3,
  website mic, fișier Jetpack Compose) în conversație nouă și în
  conversația existentă, plus „Ce model ești?" — așteptat: fără buclă
  de repetiție, răspuns la subiectul curent, identitate corectă.
  Contaminarea reziduală pe conversații lungi rămâne limită cunoscută
  a modelului 1.5B; conversație nouă = context curat.
