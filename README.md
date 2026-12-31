<div align="center">

# </> CODE LLM PRO

**Asistent de coding cu LLM offline, direct pe telefon.**
Fără cont, fără server, fără internet după prima descărcare —
modelul rulează local, pe dispozitivul tău.

[![Android CI](https://github.com/mih4ipop4-bot/CodeLLMpro/actions/workflows/android-ci.yml/badge.svg?branch=codellmpro-muse)](https://github.com/mih4ipop4-bot/CodeLLMpro/actions/workflows/android-ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![llama.cpp](https://img.shields.io/badge/motor-llama.cpp-000000)
![Model](https://img.shields.io/badge/model-Qwen2.5--Coder%201.5B-2DD4BF)
![Licență model](https://img.shields.io/badge/licen%C8%9B%C4%83%20model-Apache--2.0-blue)

</div>

---

## Despre

CODE LLM PRO este o aplicație Android care aduce un model de limbaj
specializat pe cod **direct pe telefon**. După descărcarea unică a
modelului la prima pornire, totul funcționează complet offline:
întrebările și codul tău nu părăsesc niciodată dispozitivul.

Proiectul se dezvoltă **etapizat**, cu CI pe GitHub Actions și testare
pe dispozitiv real la fiecare etapă — o etapă e considerată terminată
doar după build verde și confirmare pe telefon.

## Funcționalități

- 💬 **Chat de coding** cu răspunsuri generate local, token cu token
  (streaming), cu buton de oprire a generării
- 🎨 **Temă Material 3 premium** „dark titanium + accente turcoaz":
  sertar lateral cu istoric de conversații salvat local, chat nou,
  setări și ajutor, bule de chat, chips rapide
  („Explică codul", „Corectează eroarea", „Scrie o funcție")
- 🧩 **Blocuri de cod** cu evidențiere sintactică și buton de copiere
- ⬇️ **Descărcare sigură a modelului**: progres în timp real, reluare
  după întrerupere (HTTP Range) și verificare **SHA-256** înainte de
  activare — un fișier corupt nu ajunge niciodată în motor
- 🇷🇴 **Prompt de sistem în română**, orientat pe coding Kotlin/Rust
- 🔒 **100% local**: fără cont, fără telemetrie, fără server

## Captură de ecran

> Macheta de design aprobată pentru interfața finală (dark titanium,
> accente turcoaz, bloc de cod cu evidențiere de sintaxă) este
> referința vizuală a proiectului; captura din aplicația reală va fi
> adăugată după testarea etapei 2 pe dispozitiv.

## Arhitectură

| Strat | Tehnologie |
|---|---|
| UI | Kotlin + Jetpack Compose + Material 3 |
| Motor de inferență (calea activă, singura) | `LlamaEngine.kt` → biblioteca `codellm` (JNI C++17, NDK, CMake) → llama.cpp, arm64-v8a |
| Nucleu Rust (`native-core`) | Contract pregătit (`engine.rs`), **neconectat la execuție**; arhitectura Rust e propunere aprobată ca direcție, nu implementare — vezi `docs/ARHITECTURA-RUST-LLAMA.md` |
| Model | GGUF cuantizat, încărcat din stocarea locală |
| Descărcare | HttpURLConnection, fișier `.part` + reluare, SHA-256 |
| CI | GitHub Actions: build debug + teste unitare, APK ca artifact |

Parametri de generare (valori sigure implicite): context 2048 tokeni,
batch 512, temperatură 0.7, top-p 0.9, top-k 40, maximum 512 tokeni
noi per răspuns, fire de calcul adaptate la procesor.

## Model

| | |
|---|---|
| **Model** | Qwen2.5-Coder-1.5B-Instruct |
| **Cuantizare** | GGUF Q4_K_M (~1,12 GB) |
| **Sursa** | repo-ul oficial Qwen pe Hugging Face |
| **Licență** | Apache-2.0 |
| **Verificare** | mărime exactă + SHA-256 la descărcare |

Modelul **nu** este inclus în APK — se descarcă o singură dată, la
prima pornire, și rămâne pe dispozitiv.

## Modele

Selectorul de modele (etapa 5, în curs de validare) oferă în aplicație
Qwen2.5-Coder 0.5B, 1.5B (implicit) și 3B, cu descărcare verificată
SHA-256, ștergere și avertizare RAM. Alte modele GGUF pot rula pe telefon prin
llama.cpp (Qwen2.5-Coder 3B/7B, Gemma 3, Llama 3.2, Phi-4 Mini și
altele) — lista completă, cu mărimi, RAM recomandat și cum alegi
modelul după telefon și scop, e în
[`docs/MODELE-TELEFON.md`](docs/MODELE-TELEFON.md), inclusiv de ce
Gemma 3 4B și Llama 3.2 3B (repo-uri oficiale gated) nu sunt încă în
catalogul descărcabil.

## Cum rulezi

1. Deschide tab-ul **Actions** al repo-ului și alege cel mai recent
   run verde „Android CI".
2. Descarcă artifact-ul **`code-llm-pro-debug-apk`** și instalează
   APK-ul pe telefon (Android 8.0+, procesor arm64).
3. La prima pornire, apasă **„Descarcă modelul"** (1,12 GB —
   recomandat pe Wi-Fi). Descărcarea se poate întrerupe și relua.
4. După mesajul „Model descărcat și verificat", aplicația
   funcționează complet offline. Pune o întrebare de cod!

## Roadmap

| Etapă | Conținut | Stare |
|---|---|---|
| 1 | Scheletul: chat Compose, descărcare model verificată, temă Material 3, CI | ✅ Terminată, testată pe telefon |
| 2 | Motorul llama.cpp prin JNI, generare streaming offline | 🔄 În curs — cod implementat, CI în verificare |
| 3 | Experiență de coding: evidențiere de sintaxă, copiere cod, istoric conversații | ⏳ Planificată |
| 4 | Testare și optimizare pe telefon: viteză, memorie, baterie | ⏳ Planificată |
| 5 | Selector de modele: Qwen2.5-Coder 0.5B/1.5B/3B descărcabile | 🔄 Implementată, în validare pe telefon |
| 6 | Extensii opționale: fine-tuning LoRA, RAG pe proiecte proprii | 💡 La cerere |

Detaliile și jurnalul complet al deciziilor sunt în
[`DEVELOPMENT_PLAN.md`](DEVELOPMENT_PLAN.md).

## Contribuții și colaborare

Proiectul e dezvoltat în colaborare, pe branch-uri dedicate:

- **`codellmpro-muse`** — motorul llama.cpp, interfața Material 3,
  selectorul de modele
- **`codellmpro-development`** — experimente și strat auxiliar

Regula de lucru: câte o etapă pe rând, fără trecere la etapa următoare
fără aprobare; o etapă se închide doar după CI verde și test pe
dispozitiv real. Sugestiile și raportările de erori sunt binevenite
prin Issues.

## Licență

Modelul Qwen2.5-Coder este distribuit sub licența **Apache-2.0** de
către echipa Qwen. Motorul llama.cpp este open-source (licență MIT).
Codul aplicației aparține autorului proiectului.
