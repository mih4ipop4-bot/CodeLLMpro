# Modele LLM care pot rula pe telefon

Lista modelelor de limbaj open-source pe care **CODE LLM PRO** le poate
rula local, offline, pe un telefon Android — prin motorul
[llama.cpp](https://github.com/ggml-org/llama.cpp) și formatul **GGUF**.

> **Important:** mărimile de fișier și necesarul de RAM de mai jos sunt
> **estimări orientative** pentru cuantizarea recomandată **Q4_K_M**
> (echilibrul bun între calitate, mărime și viteză pe telefon), nu
> garanții. Valorile reale depind de varianta exactă a fișierului, de
> contextul folosit, de procesor și de memoria liberă a dispozitivului.

## Condiții generale

- **Procesor arm64** (arm64-v8a) — aplicația nu rulează pe telefoane
  32-bit.
- **Context de 2048 tokeni** (valoarea implicită a aplicației) — un
  context mai mare consumă mai multă RAM.
- Modelul e încărcat prin **mmap**, fără mlock: sistemul de operare
  poate elibera pagini sub presiune de memorie, ceea ce reduce riscul
  de închidere forțată, dar nu îl elimină pe telefoanele cu RAM puțin.
- **Telefoane cu ≥6 GB RAM** sunt recomandate pentru modele de 3–4B;
  modelele de **7B sunt doar pentru flagship-uri** (8–12 GB RAM) și vor
  genera mai lent.
- Modelul se descarcă o singură dată (recomandat pe Wi-Fi), se verifică
  prin SHA-256 și apoi funcționează complet offline.

## Tabelul modelelor

| Model | Parametri | Cuantizare | Fișier aprox. | RAM minim / recomandat | Punct forte | Licență | Sursă oficială (Hugging Face) | Stare în aplicație |
|---|---|---|---|---|---|---|---|---|
| Qwen2.5-Coder 0.5B Instruct | 0,5B | Q4_K_M | 0,49 GB | 2 GB / 3 GB | Coding, foarte rapid, telefoane slabe | Apache-2.0 | [Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF](https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF) | ✅ În selector (descărcabil) |
| **Qwen2.5-Coder 1.5B Instruct** | 1,5B | Q4_K_M | 1,12 GB | 3 GB / 4 GB | Coding (Kotlin/Rust), echilibru bun | Apache-2.0 | [Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF](https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF) | ✅ **Activ implicit** în selector |
| Qwen2.5-Coder 3B Instruct | 3B | Q4_K_M | 2,10 GB | 4 GB / 6 GB | Coding vizibil mai bun | Apache-2.0 | [Qwen/Qwen2.5-Coder-3B-Instruct-GGUF](https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF) | ✅ În selector (descărcabil) |
| Qwen2.5-Coder 7B Instruct | 7B | Q4_K_M | ~4,7 GB | 8 GB / 12 GB | Coding serios, doar flagship | Apache-2.0 | [Qwen/Qwen2.5-Coder-7B-Instruct-GGUF](https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF) | Candidat |
| Qwen3 4B | 4B | Q4_K_M | ~2,5 GB | 6 GB / 8 GB | General + coding, generația nouă Qwen | Apache-2.0 | [Qwen/Qwen3-4B-GGUF](https://huggingface.co/Qwen/Qwen3-4B-GGUF) | Candidat |
| Gemma 3 1B IT | 1B | Q4_K_M | ~0,8 GB | 2 GB / 3 GB | General, multilingv, ușor | Gemma (Google) | [google/gemma-3-1b-it-qat-q4_0-gguf](https://huggingface.co/google/gemma-3-1b-it-qat-q4_0-gguf) | Candidat |
| Gemma 3 4B IT | 4B | Q4_K_M | ~2,5 GB | 6 GB / 8 GB | General + **română bună** | Gemma (Google) | [google/gemma-3-4b-it-qat-q4_0-gguf](https://huggingface.co/google/gemma-3-4b-it-qat-q4_0-gguf) | Candidat — repo oficial gated (401 fără licență/token), exclus din catalogul descărcabil |
| Llama 3.2 1B Instruct | 1B | Q4_K_M | ~0,8 GB | 2 GB / 3 GB | General, conversație, ușor | Llama Community | [meta-llama/Llama-3.2-1B-Instruct](https://huggingface.co/meta-llama/Llama-3.2-1B-Instruct) | Candidat |
| Llama 3.2 3B Instruct | 3B | Q4_K_M | ~2,0 GB | 4 GB / 6 GB | General, română decentă | Llama Community | [meta-llama/Llama-3.2-3B-Instruct](https://huggingface.co/meta-llama/Llama-3.2-3B-Instruct) | Candidat |
| Phi-4 Mini Instruct | 3,8B | Q4_K_M | ~2,5 GB | 6 GB / 8 GB | Raționament puternic pentru mărime | MIT | [microsoft/Phi-4-mini-instruct](https://huggingface.co/microsoft/Phi-4-mini-instruct) | Candidat |
| DeepSeek-Coder 6.7B Instruct | 6,7B | Q4_K_M | ~4,1 GB | 8 GB / 12 GB | Coding, completare de cod | DeepSeek License | [deepseek-ai/deepseek-coder-6.7b-instruct](https://huggingface.co/deepseek-ai/deepseek-coder-6.7b-instruct) | Candidat |
| StarCoder2 3B | 3B | Q4_K_M | ~1,8 GB | 4 GB / 6 GB | Coding, foarte multe limbaje | BigCode OpenRAIL-M | [bigcode/starcoder2-3b](https://huggingface.co/bigcode/starcoder2-3b) | Candidat |
| SmolLM2 1.7B Instruct | 1,7B | Q4_K_M | ~1,1 GB | 3 GB / 4 GB | General, mic și rapid | Apache-2.0 | [HuggingFaceTB/SmolLM2-1.7B-Instruct](https://huggingface.co/HuggingFaceTB/SmolLM2-1.7B-Instruct) | Candidat |

Note:

- Pentru modelele fără repo GGUF oficial (Llama, Phi, DeepSeek,
  StarCoder2, SmolLM2), sursa de mai sus e repo-ul oficial al modelului;
  fișierul GGUF folosit în aplicație va fi ales/verificat (mărime +
  SHA-256) la adăugarea în selector, etapa 5.
- Gemma 3 are repo-uri GGUF oficiale Google în variante QAT q4_0, dar
  sunt **gated**: verificat la 31 decembrie 2026, descărcarea
  `gemma-3-4b-it-q4_0.gguf` (3.155.051.328 bytes) răspunde 401 fără
  acceptarea licenței și token Hugging Face. De aceea Gemma 3 4B NU e
  în catalogul descărcabil din aplicație; la fel Llama 3.2 3B (repo
  oficial gated, fără GGUF oficial; variantele publice sunt neoficiale).
  Mărimile/hash-urile Qwen din selector sunt verificate prin API-ul
  Hugging Face (blobs) și cereri HEAD la aceeași dată.
- „Candidat" înseamnă model luat în calcul pentru selectorul din
  etapa 5, fără angajament de adăugare; ordinea planificată începe cu
  Qwen2.5-Coder 3B, apoi Gemma 3 4B.

## Cum alegi modelul

**După RAM-ul telefonului:**

| RAM telefon | Modele potrivite |
|---|---|
| 2–3 GB | Qwen2.5-Coder 0.5B, Gemma 3 1B, Llama 3.2 1B |
| 4 GB | Qwen2.5-Coder 1.5B (activ), SmolLM2 1.7B |
| 6 GB | Qwen2.5-Coder 3B, Llama 3.2 3B, StarCoder2 3B |
| 8 GB | Gemma 3 4B, Qwen3 4B, Phi-4 Mini |
| 12 GB (flagship) | Qwen2.5-Coder 7B, DeepSeek-Coder 6.7B |

**După scop:**

- **Coding în primul rând** → familia Qwen2.5-Coder (1.5B azi, 3B în
  etapa 5); alternativ StarCoder2 sau DeepSeek-Coder pe flagship.
- **Română și conversație generală** → Gemma 3 4B (planificat), apoi
  Llama 3.2 3B sau Qwen3 4B.
- **Viteză maximă / telefon slab** → modelele de 0,5–1B.
- **Raționament** → Phi-4 Mini.

Regula practică: alege cel mai mare model care încape confortabil în
RAM-ul liber al telefonului — un model mai mic, dar rapid și stabil,
bate un model mare care se închide din lipsă de memorie.

## Starea în aplicație

Selectorul de modele din **etapa 5** este implementat (în curs de
validare pe telefon): catalog descărcabil cu Qwen2.5-Coder 0.5B,
1.5B (activ implicit, același fișier ca înainte — fără redesărcare)
și 3B, fiecare cu descărcare reluabilă, verificare mărime + SHA-256,
ștergere, RAM recomandat și avertizare când modelul depășește memoria
telefonului. Alegerea modelului activ persistă și reîncarcă motorul.
Celelalte modele din tabel rămân candidați de planificare.
