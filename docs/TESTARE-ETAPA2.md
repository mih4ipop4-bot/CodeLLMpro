# Testare Etapa 2 — motorul llama.cpp pe telefon

> **Stare:** etapa 2 NU este finalizată. Codul e implementat și auditat,
> dar inferența reală se validează doar prin testul de mai jos, pe
> dispozitivul lui Mihai. **CI verde ≠ inferență validată** — compilarea
> dovedește doar că APK-ul se construiește.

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
- [ ] Întrebare foarte lungă (paste de cod mare): mesaj de eroare clar
      sau răspuns trunchiat, fără crash.
- [ ] Fără spațiu / model șters manual: mesaj clar la încărcare.

## Raportare

Pentru fiecare criteriu: ✅ / ❌ + observații. La crash: screenshot +
ultimele rânduri din logcat dacă e posibil (`adb logcat | grep CodeLlmPro`),
plus întrebarea exactă care l-a declanșat.

Etapa 2 se marchează DONE doar după ce toate criteriile trec pe telefon.
Abia atunci se deschide PR către `codellmpro-development` pentru audit
și integrare ulterioară.
