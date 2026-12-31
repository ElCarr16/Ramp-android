//! [ID] Titik masuk utama (crate root) pustaka inti Rust (`rust-core`) untuk RAMP Android; mengoordinasikan submodul audio serta scaffolding UniFFI.
//! [EN] Main crate root of the Rust core library (`rust-core`) for RAMP Android; coordinates audio submodules and UniFFI scaffolding.

/// [ID] Modul dekoding stream audio berbasis Symphonia beserta pipeline DSP dan resampling.
/// [EN] Symphonia-based audio stream decoding module with DSP pipeline and resampling.
pub mod decoder;
/// [ID] Modul pemrosesan sinyal digital (EQ 10-band, bass/treble, spatial, ReplayGain, limiter).
/// [EN] Digital signal processing module (10-band EQ, bass/treble, spatial, ReplayGain, limiter).
pub mod dsp;
/// [ID] Modul parsing lirik LRC/teks, ekstraksi lirik tersemat, dan konversi Romaji Jepang offline.
/// [EN] LRC/plain lyrics parsing, embedded lyrics extraction, and offline Japanese Romaji conversion module.
pub mod lyrics;
/// [ID] Modul ekstraksi metadata track, cover art tersemat, dan klasifikasi kualitas audio.
/// [EN] Track metadata extraction, embedded cover art, and audio quality tier classification module.
pub mod metadata;
/// [ID] Modul pengukuran level RMS/dB dan analisis spektrum 16-band berbasis algoritma Goertzel.
/// [EN] RMS/dB level metering and 16-band Goertzel spectrum analysis module.
pub mod meter;
/// [ID] Modul impor, ekspor, dan pencocokan lintas-platform playlist (`.ramp.json` dan `.m3u8`).
/// [EN] Cross-platform playlist import, export, and library matching module (`.ramp.json` and `.m3u8`).
pub mod playlist;

use std::sync::Once;

// ID: Mendaftarkan scaffolding binding FFI yang dihasilkan UniFFI. | EN: Registers UniFFI-generated FFI scaffolding.
uniffi::setup_scaffolding!();

/// [ID] Penjaga inisialisasi tunggal agar logger dan panic hook hanya dipasang sekali.
/// [EN] One-time initialization guard ensuring logger and panic hook are registered only once.
static INIT: Once = Once::new();

/// [ID] Informasi dasar versi build dan arsitektur runtime dari Rust Core.
/// [EN] Basic build version and runtime architecture metadata from Rust Core.
#[derive(Debug, Clone, uniffi::Record)]
pub struct CoreInfo {
    /// [ID] Versi crate `rust-core` sesuai `Cargo.toml`.
    /// [EN] Crate version of `rust-core` from `Cargo.toml`.
    pub version: String,
    /// [ID] Arsitektur CPU target kompilasi (mis. `aarch64`, `x86_64`).
    /// [EN] Target CPU architecture of the build (e.g. `aarch64`, `x86_64`).
    pub target_arch: String,
    /// [ID] Pesan sambutan untuk memverifikasi konektivitas jembatan UniFFI.
    /// [EN] Greeting message used to verify UniFFI bridge connectivity.
    pub greeting: String,
}

/// [ID] Menginisialisasi logging Android (`logcat`) dan memasang global panic hook agar panic Rust tercatat; aman dipanggil berulang kali.
/// [EN] Initializes Android logging (`logcat`) and installs a global panic hook forwarding Rust panics; safe to call multiple times.
#[uniffi::export]
pub fn init_rust_core() {
    INIT.call_once(|| {
        // ID: Konfigurasi android_logger hanya dikompilasi pada target Android. | EN: android_logger setup is compiled only for Android targets.
        #[cfg(target_os = "android")]
        {
            android_logger::init_once(
                android_logger::Config::default()
                    .with_max_level(log::LevelFilter::Info)
                    .with_tag("RAMP_RUST"),
            );
        }

        // ID: Tangkap setiap panic Rust dan teruskan pesannya ke logger sebelum abort. | EN: Capture Rust panics and forward them to the logger before aborting.
        std::panic::set_hook(Box::new(|info| {
            log::error!("RUST PANIC: {info}");
        }));

        log::info!("RAMP Rust Core initialized (v{})", env!("CARGO_PKG_VERSION"));
    });
}

/// [ID] Mengembalikan metadata build dan runtime dasar untuk memverifikasi jembatan Kotlin <-> UniFFI <-> Rust.
/// [EN] Returns basic build and runtime metadata to verify the Kotlin <-> UniFFI <-> Rust bridge.
#[uniffi::export]
pub fn get_core_info() -> CoreInfo {
    CoreInfo {
        version: env!("CARGO_PKG_VERSION").to_string(),
        target_arch: std::env::consts::ARCH.to_string(),
        greeting: "Hello from RAMP Rust Core!".to_string(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn core_info_returns_expected_values() {
        init_rust_core();
        let info = get_core_info();
        assert_eq!(info.version, "0.1.0");
        assert!(!info.target_arch.is_empty());
        assert_eq!(info.greeting, "Hello from RAMP Rust Core!");
    }
}
