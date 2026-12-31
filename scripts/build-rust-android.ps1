$ErrorActionPreference = "Stop"

if (-not (Get-Command cargo -ErrorAction SilentlyContinue)) {
    throw "Rust toolchain is missing. Install rustup and the stable toolchain first."
}
if (-not (Get-Command cargo-ndk -ErrorAction SilentlyContinue)) {
    cargo install cargo-ndk --locked
}

$repoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $repoRoot
try {
    cargo ndk -t arm64-v8a -o app/src/main/jniLibs build --manifest-path native-core/Cargo.toml --release
} finally {
    Pop-Location
}
