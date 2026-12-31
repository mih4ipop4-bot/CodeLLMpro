//! Interfața Rust pregătită pentru motorul de inferență (Etapa 2).
//!
//! Deocamdată NU e conectată la llama.cpp și NU schimbă calea de execuție
//! curentă (Kotlin -> JNI C++ -> llama.cpp, verificată în CI). Ea fixează
//! contractul pe care îl va implementa adaptorul Rust peste llama.cpp,
//! conform docs/ARHITECTURA-RUST-LLAMA.md: Rust deține motorul, Kotlin
//! rămâne UI + descărcare model, fără duplicarea logicii de generare.

/// Parametri de generare siguri pentru telefoane cu resurse limitate.
#[derive(Debug, Clone, PartialEq)]
pub struct GenerationParams {
    pub context_tokens: u32,
    pub max_new_tokens: u32,
    pub temperature: f32,
    pub top_p: f32,
    pub top_k: i32,
    pub threads: u32,
}

impl Default for GenerationParams {
    fn default() -> Self {
        Self {
            context_tokens: 2048,
            max_new_tokens: 512,
            temperature: 0.7,
            top_p: 0.9,
            top_k: 40,
            threads: 4,
        }
    }
}

impl GenerationParams {
    /// Plafonează valorile la limite sigure pentru Android slab.
    pub fn clamped(mut self) -> Self {
        self.context_tokens = self.context_tokens.clamp(512, 4096);
        self.max_new_tokens = self
            .max_new_tokens
            .min(self.context_tokens.saturating_sub(64).max(1));
        self.temperature = self.temperature.clamp(0.0, 2.0);
        self.top_p = self.top_p.clamp(0.0, 1.0);
        self.top_k = self.top_k.clamp(0, 200);
        self.threads = self.threads.clamp(1, 8);
        self
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum EngineError {
    ModelNotLoaded,
    ModelLoadFailed,
    PromptTooLong { tokens: u32, context_tokens: u32 },
    GenerationFailed,
    Stopped,
}

/// Contractul motorului de inferență, indiferent de backend.
///
/// Implementarea țintă: adaptor Rust peste llama.cpp (FFI), cu sesiune
/// unică, oprire prin flag atomic și eliberare în ordinea
/// sampler -> context -> model. Până la migrare, implementarea activă
/// rămâne cea C++/JNI din app/src/main/cpp/llama_jni.cpp.
pub trait InferenceEngine {
    /// Încarcă modelul GGUF; returnează id-ul sesiunii (> 0).
    fn load(&mut self, model_path: &str, params: GenerationParams)
        -> Result<u64, EngineError>;

    /// Generează streaming; `on_token` primește bucăți UTF-8 complete
    /// (inclusiv diacritice și Unicode 4-octeți), niciodată UTF-8 modificat.
    fn generate(
        &mut self,
        prompt_utf8: &str,
        on_token: &mut dyn FnMut(&str),
    ) -> Result<(), EngineError>;

    /// Cere oprirea generării curente; sigur de apelat din alt fir.
    fn stop(&self);

    /// Eliberează resursele sesiunii; idempotent, sesiunea veche nu
    /// eliberează un motor nou-încărcat.
    fn close(&mut self, session: u64);
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn defaults_match_stage2_native_limits() {
        let params = GenerationParams::default();
        assert_eq!(params.context_tokens, 2048);
        assert_eq!(params.max_new_tokens, 512);
    }

    #[test]
    fn clamped_params_stay_within_safe_bounds() {
        let params = GenerationParams {
            context_tokens: 100_000,
            max_new_tokens: 100_000,
            temperature: 9.0,
            top_p: 2.0,
            top_k: 10_000,
            threads: 64,
        }
        .clamped();
        assert_eq!(params.context_tokens, 4096);
        assert!(params.max_new_tokens <= 4096 - 64);
        assert_eq!(params.threads, 8);
    }
}
