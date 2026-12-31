param(
    [switch]$Release
)

$ErrorActionPreference = "Stop"

$RootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RustDir = Join-Path $RootDir "rust-core"
$JniLibsDir = Join-Path $RootDir "android\app\src\main\jniLibs"
$KotlinOutDir = Join-Path $RootDir "android\app\src\main\java"

if (-not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA "Android\Sdk"
}

Push-Location $RustDir
try {
    Write-Host "==> Running Rust unit tests..." -ForegroundColor Cyan
    cargo test
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "==> Building Android .so libraries (arm64-v8a, x86_64)..." -ForegroundColor Cyan
    if ($Release) {
        cargo ndk -t arm64-v8a -t x86_64 -o $JniLibsDir build --release
    } else {
        cargo ndk -t arm64-v8a -t x86_64 -o $JniLibsDir build
    }
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "==> Building host DLL for UniFFI bindgen..." -ForegroundColor Cyan
    cargo build
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "==> Generating Kotlin UniFFI bindings..." -ForegroundColor Cyan
    cargo run --bin uniffi-bindgen -- generate `
        --library (Join-Path $RustDir "target\debug\ramp_core.dll") `
        --language kotlin `
        --out-dir $KotlinOutDir
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "==> Done! Native libs and Kotlin bindings are up to date." -ForegroundColor Green
}
finally {
    Pop-Location
}
