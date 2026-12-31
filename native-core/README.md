# CodeLLMpro Rust core

This crate is the Rust/JNI boundary for Android. It is intentionally a small
first integration milestone: the JNI status method proves that the Rust
shared library can be built and loaded by the Android app.

**It is not an inference engine yet.** The status string explicitly reports
that the llama.cpp backend is pending. Do not expose chat generation as ready
until the llama.cpp adapter loads the GGUF model and completes a real prompt.

Android target currently enabled: `arm64-v8a`.

## Windows build

Run `scripts/build-rust-android.ps1` from PowerShell after installing Rust
stable and Android Studio's NDK. The script installs `cargo-ndk` if needed
and writes the shared library into `app/src/main/jniLibs/arm64-v8a`.
