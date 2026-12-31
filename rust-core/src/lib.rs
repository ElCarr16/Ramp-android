pub mod decoder;
pub mod dsp;
pub mod lyrics;
pub mod metadata;
pub mod meter;
pub mod playlist;

use std::sync::Once;

uniffi::setup_scaffolding!();

static INIT: Once = Once::new();

#[derive(Debug, Clone, uniffi::Record)]
pub struct CoreInfo {
    pub version: String,
    pub target_arch: String,
    pub greeting: String,
}

/// Initializes Android logging and a panic hook that forwards Rust panics to logcat.
/// Safe to call multiple times.
#[uniffi::export]
pub fn init_rust_core() {
    INIT.call_once(|| {
        #[cfg(target_os = "android")]
        {
            android_logger::init_once(
                android_logger::Config::default()
                    .with_max_level(log::LevelFilter::Info)
                    .with_tag("RAMP_RUST"),
            );
        }

        std::panic::set_hook(Box::new(|info| {
            log::error!("RUST PANIC: {info}");
        }));

        log::info!("RAMP Rust Core initialized (v{})", env!("CARGO_PKG_VERSION"));
    });
}

/// Returns basic build and runtime metadata to verify the Kotlin <-> UniFFI <-> Rust bridge.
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
