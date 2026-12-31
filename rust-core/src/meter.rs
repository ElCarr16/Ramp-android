//! [ID] Modul metering audio real-time dan analisis spektrum 16-band berbasis algoritma Goertzel dengan jendela Hann untuk visualisasi UI.
//! [EN] Real-time audio metering and 16-band Goertzel spectrum analysis module with Hann windowing for UI visualization.

use std::f32::consts::TAU;
use std::sync::{Mutex, OnceLock};

/// [ID] Jumlah band frekuensi pada spectrum analyzer.
/// [EN] Number of frequency bands in the spectrum analyzer.
pub const SPECTRUM_BANDS: usize = 16;
/// [ID] Jumlah maksimum sampel mono dalam satu jendela analisis Goertzel.
/// [EN] Maximum number of mono samples in a single Goertzel analysis window.
const WINDOW_FRAMES: usize = 512;

/// [ID] Daftar 16 frekuensi target (Hz) dari sub-bass (55 Hz) hingga treble tinggi (14.5 kHz).
/// [EN] Target frequencies (Hz) for the 16 bands spanning sub-bass (55 Hz) to high treble (14.5 kHz).
const BAND_FREQS: [f32; SPECTRUM_BANDS] = [
    55.0, 90.0, 140.0, 220.0, 340.0, 520.0, 780.0, 1150.0, 1700.0, 2400.0, 3400.0, 4800.0,
    6600.0, 8800.0, 11500.0, 14500.0,
];

/// [ID] Snapshot data metering (RMS, dB, dan spektrum 16-band) yang diekspos ke UI Android via UniFFI.
/// [EN] Metering snapshot (RMS, dB, and 16-band spectrum) exported to the Android UI via UniFFI.
#[derive(Debug, Clone, uniffi::Record)]
pub struct MeterSnapshot {
    /// [ID] Nilai Root Mean Square (RMS) linear kanal kiri.
    /// [EN] Linear Root Mean Square (RMS) amplitude for the left channel.
    pub left_rms: f32,
    /// [ID] Nilai Root Mean Square (RMS) linear kanal kanan.
    /// [EN] Linear Root Mean Square (RMS) amplitude for the right channel.
    pub right_rms: f32,
    /// [ID] Level amplitudo kanal kiri dalam desibel (`-60.0..=3.0` dB).
    /// [EN] Left channel level in decibels (`-60.0..=3.0` dB).
    pub left_db: f32,
    /// [ID] Level amplitudo kanal kanan dalam desibel (`-60.0..=3.0` dB).
    /// [EN] Right channel level in decibels (`-60.0..=3.0` dB).
    pub right_db: f32,
    /// [ID] Magnitudo 16 band spektrum ternormalisasi dalam rentang `[0.0, 1.0]`.
    /// [EN] Normalized 16-band spectrum magnitudes in `[0.0, 1.0]`.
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

/// [ID] Buffer internal penyimpan sampel mono dan RMS terbaru yang diisi oleh thread dekoder.
/// [EN] Internal buffer storing the latest mono sample window and RMS levels pushed by the decoder thread.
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

/// [ID] Mengembalikan referensi singleton ke buffer metering global yang dilindungi [`Mutex`].
/// [EN] Returns a singleton reference to the [`Mutex`]-protected global metering state.
fn global_meter() -> &'static Mutex<RawMeterState> {
    static METER: OnceLock<Mutex<RawMeterState>> = OnceLock::new();
    METER.get_or_init(|| Mutex::new(RawMeterState::default()))
}

/// [ID] Memperbarui state metering global dengan nilai RMS stereo terbaru dan hingga [`WINDOW_FRAMES`] sampel mono terakhir.
/// [EN] Updates global metering state with the latest stereo RMS values and up to [`WINDOW_FRAMES`] trailing mono samples.
pub fn push_meter_samples(mono_samples: &[f32], left_rms: f32, right_rms: f32, sample_rate: u32) {
    let Ok(mut guard) = global_meter().lock() else {
        return;
    };
    guard.left_rms = left_rms;
    guard.right_rms = right_rms;
    guard.sample_rate = (sample_rate as f32).max(8_000.0);

    // ID: Ambil potongan sampel paling akhir agar spektrum mencerminkan audio terkini. | EN: Keep the trailing slice of samples so the spectrum reflects the latest audio.
    let take = mono_samples.len().min(WINDOW_FRAMES);
    if take > 0 {
        let start = mono_samples.len() - take;
        guard.mono_window[..take].copy_from_slice(&mono_samples[start..]);
        guard.frame_count = take;
    }
}

/// [ID] Mereset state metering global ke kondisi senyap (misalnya setelah seek atau berhenti).
/// [EN] Resets global metering state to silence (e.g. after seeking or stopping playback).
pub fn clear_meter() {
    if let Ok(mut guard) = global_meter().lock() {
        *guard = RawMeterState::default();
    }
}

/// [ID] Mengonversi nilai RMS linear ke skala desibel (`20 * log10(rms)`), dibatasi pada `[-60.0, 3.0]` dB.
/// [EN] Converts linear RMS amplitude to decibels (`20 * log10(rms)`), clamped to `[-60.0, 3.0]` dB.
fn rms_to_db(rms: f32) -> f32 {
    if rms <= 1e-5 {
        -60.0
    } else {
        (20.0 * rms.log10()).clamp(-60.0, 3.0)
    }
}

/// [ID] Mengambil [`MeterSnapshot`] terkini; bila `compute_spectrum` aktif, menghitung 16 band spektrum menggunakan algoritma Goertzel + jendela Hann.
/// [EN] Captures the latest [`MeterSnapshot`]; when `compute_spectrum` is true, evaluates 16 spectrum bands using the Goertzel algorithm with Hann windowing.
#[uniffi::export]
pub fn get_meter_snapshot(compute_spectrum: bool) -> MeterSnapshot {
    // ID: Salin state lalu segera lepas lock sebelum komputasi Goertzel berjalan. | EN: Copy state and release lock immediately before running Goertzel computations.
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
            // ID: Lewati frekuensi yang mendekati atau melebihi batas Nyquist. | EN: Skip frequencies at or above the Nyquist safety threshold.
            if freq >= sr * 0.48 {
                continue;
            }
            // ID: Siapkan koefisien rekursif Goertzel: coeff = 2 * cos(2π * f / sr). | EN: Prepare Goertzel recurrence coefficient: coeff = 2 * cos(2π * f / sr).
            let omega = TAU * freq / sr;
            let coeff = 2.0 * omega.cos();
            let mut q1 = 0.0_f32;
            let mut q2 = 0.0_f32;
            for (i, &x) in window[..count].iter().enumerate() {
                // ID: Terapkan jendela Hann untuk menekan spectral leakage. | EN: Apply Hann window to reduce spectral leakage.
                let win = 0.5 * (1.0 - (TAU * i as f32 / (count - 1) as f32).cos());
                let q0 = coeff * q1 - q2 + x * win;
                q2 = q1;
                q1 = q0;
            }
            // ID: Hitung daya dan magnitudo ternormalisasi dari state akhir Goertzel. | EN: Compute normalized power and magnitude from final Goertzel states.
            let power = (q1 * q1 + q2 * q2 - q1 * q2 * coeff).max(0.0);
            let mag = power.sqrt() * inv_n;
            // ID: Kompresi logaritmik ke [-60, 0] dB lalu petakan ke [0.0, 1.0]. | EN: Log-compress to [-60, 0] dB and normalize to [0.0, 1.0].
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
        // ID: Band 7 berpusat pada 1150 Hz. | EN: Band 7 is centered at 1150 Hz.
        assert!(snap.bands[7] > 0.7, "Expected 1150 Hz band to be high, got {}", snap.bands[7]);
        assert!(snap.left_db > -10.0);
    }
}
