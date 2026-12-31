use std::f32::consts::TAU;
use std::sync::{Mutex, OnceLock};

pub const SPECTRUM_BANDS: usize = 16;
const WINDOW_FRAMES: usize = 512;

const BAND_FREQS: [f32; SPECTRUM_BANDS] = [
    55.0, 90.0, 140.0, 220.0, 340.0, 520.0, 780.0, 1150.0, 1700.0, 2400.0, 3400.0, 4800.0,
    6600.0, 8800.0, 11500.0, 14500.0,
];

#[derive(Debug, Clone, uniffi::Record)]
pub struct MeterSnapshot {
    pub left_rms: f32,
    pub right_rms: f32,
    pub left_db: f32,
    pub right_db: f32,
    pub bands: Vec<f32>,
}

impl Default for MeterSnapshot {
    fn default() -> Self {
        Self {
            left_rms: 0.0,
            right_rms: 0.0,
            left_db: -60.0,
            right_db: -60.0,
            bands: vec![0.0; SPECTRUM_BANDS],
        }
    }
}

struct RawMeterState {
    left_rms: f32,
    right_rms: f32,
    sample_rate: f32,
    mono_window: [f32; WINDOW_FRAMES],
    frame_count: usize,
}

impl Default for RawMeterState {
    fn default() -> Self {
        Self {
            left_rms: 0.0,
            right_rms: 0.0,
            sample_rate: 44_100.0,
            mono_window: [0.0; WINDOW_FRAMES],
            frame_count: 0,
        }
    }
}

fn global_meter() -> &'static Mutex<RawMeterState> {
    static METER: OnceLock<Mutex<RawMeterState>> = OnceLock::new();
    METER.get_or_init(|| Mutex::new(RawMeterState::default()))
}

pub fn push_meter_samples(mono_samples: &[f32], left_rms: f32, right_rms: f32, sample_rate: u32) {
    let Ok(mut guard) = global_meter().lock() else {
        return;
    };
    guard.left_rms = left_rms;
    guard.right_rms = right_rms;
    guard.sample_rate = (sample_rate as f32).max(8_000.0);

    let take = mono_samples.len().min(WINDOW_FRAMES);
    if take > 0 {
        let start = mono_samples.len() - take;
        guard.mono_window[..take].copy_from_slice(&mono_samples[start..]);
        guard.frame_count = take;
    }
}

pub fn clear_meter() {
    if let Ok(mut guard) = global_meter().lock() {
        *guard = RawMeterState::default();
    }
}

fn rms_to_db(rms: f32) -> f32 {
    if rms <= 1e-5 {
        -60.0
    } else {
        (20.0 * rms.log10()).clamp(-60.0, 3.0)
    }
}

#[uniffi::export]
pub fn get_meter_snapshot(compute_spectrum: bool) -> MeterSnapshot {
    let (left_rms, right_rms, sr, window, n) = match global_meter().lock() {
        Ok(guard) => (
            guard.left_rms,
            guard.right_rms,
            guard.sample_rate,
            guard.mono_window,
            guard.frame_count,
        ),
        Err(_) => return MeterSnapshot::default(),
    };

    let mut bands = vec![0.0_f32; SPECTRUM_BANDS];
    if compute_spectrum && n > 16 {
        let count = n.min(WINDOW_FRAMES);
        let inv_n = 2.0 / count as f32;
        for (idx, &freq) in BAND_FREQS.iter().enumerate() {
            if freq >= sr * 0.48 {
                continue;
            }
            let omega = TAU * freq / sr;
            let coeff = 2.0 * omega.cos();
            let mut q1 = 0.0_f32;
            let mut q2 = 0.0_f32;
            for (i, &x) in window[..count].iter().enumerate() {
                // Hann window to reduce spectral leakage
                let win = 0.5 * (1.0 - (TAU * i as f32 / (count - 1) as f32).cos());
                let q0 = coeff * q1 - q2 + x * win;
                q2 = q1;
                q1 = q0;
            }
            let power = (q1 * q1 + q2 * q2 - q1 * q2 * coeff).max(0.0);
            let mag = power.sqrt() * inv_n;
            // Log-compressed 0..1 normalization
            let db = if mag <= 1e-5 {
                -60.0
            } else {
                (20.0 * mag.log10()).clamp(-60.0, 0.0)
            };
            bands[idx] = ((db + 60.0) / 60.0).clamp(0.0, 1.0);
        }
    }

    MeterSnapshot {
        left_rms,
        right_rms,
        left_db: rms_to_db(left_rms),
        right_db: rms_to_db(right_rms),
        bands,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn goertzel_detects_1khz_tone() {
        let sr = 44_100.0_f32;
        let samples: Vec<f32> = (0..512)
            .map(|i| (TAU * 1150.0 * i as f32 / sr).sin() * 0.8)
            .collect();
        push_meter_samples(&samples, 0.56, 0.56, 44_100);
        let snap = get_meter_snapshot(true);
        // Band 7 is 1150 Hz
        assert!(snap.bands[7] > 0.7, "Expected 1150 Hz band to be high, got {}", snap.bands[7]);
        assert!(snap.left_db > -10.0);
    }
}
