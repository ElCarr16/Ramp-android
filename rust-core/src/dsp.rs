//! [ID] Modul pemrosesan sinyal digital (DSP) real-time: EQ grafis 10-band, bass/treble shelf, ReplayGain, Mid-Side width, headphone crossfeed, soft-limiter, parser AutoEq, dan kurva EQ analitis.
//! [EN] Real-time DSP module: 10-band graphic EQ, bass/treble shelves, ReplayGain, Mid-Side width, headphone crossfeed, soft-limiter, AutoEq parser, and analytical EQ curve.

use std::f32::consts::TAU;
use std::sync::atomic::{AtomicU32, AtomicU64, Ordering};
use std::sync::{Arc, Mutex, OnceLock};

/// [ID] Jumlah band pada equalizer grafis.
/// [EN] Number of bands in the graphic equalizer.
pub const EQ_BANDS: usize = 10;
/// [ID] Frekuensi pusat (Hz) untuk masing-masing dari 10 band equalizer.
/// [EN] Center frequencies (Hz) for each of the 10 equalizer bands.
pub const EQ_FREQS: [f32; EQ_BANDS] = [
    31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0,
];
/// [ID] Batas minimum gain EQ/preamp/tone dalam desibel (dB).
/// [EN] Minimum EQ/preamp/tone gain bound in decibels (dB).
pub const EQ_MIN_DB: f32 = -12.0;
/// [ID] Batas maksimum gain EQ/preamp/tone dalam desibel (dB).
/// [EN] Maximum EQ/preamp/tone gain bound in decibels (dB).
pub const EQ_MAX_DB: f32 = 12.0;
/// [ID] Faktor kualitas (Q) default untuk filter biquad peaking (~1 oktaf).
/// [EN] Default quality factor (Q) for peaking biquad filters (~1 octave).
const EQ_Q: f32 = 1.414;

/// [ID] Preset equalizer bawaan yang dapat dipilih pengguna.
/// [EN] Built-in equalizer presets selectable by the user.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum EqPreset {
    Flat,
    HiResBass,
    Vocal,
    Acoustic,
    Jazz,
    Classical,
    Pop,
    Rock,
    Electronic,
    Custom,
}

impl EqPreset {
    /// [ID] Mengembalikan array gain 10-band (dB) untuk preset ini.
    /// [EN] Returns the 10-band gain array (dB) for this preset.
    pub fn gains(&self) -> [f32; EQ_BANDS] {
        match self {
            EqPreset::Flat => [0.0; EQ_BANDS],
            EqPreset::HiResBass => [5.5, 4.5, 2.5, 0.5, 0.0, 0.0, 1.0, 2.0, 2.5, 2.0],
            EqPreset::Vocal => [-1.5, -1.0, 0.0, 2.0, 3.5, 4.0, 3.0, 1.5, 0.5, 0.0],
            EqPreset::Acoustic => [2.0, 1.5, 1.0, 0.5, 1.5, 2.0, 2.5, 2.0, 1.5, 1.0],
            EqPreset::Jazz => [2.5, 1.5, 1.0, 2.0, -1.0, -1.0, 0.5, 1.5, 2.5, 3.0],
            EqPreset::Classical => [3.0, 2.0, 1.0, 0.0, 0.0, 0.0, 1.0, 2.5, 3.0, 3.5],
            EqPreset::Pop => [-1.0, 1.5, 3.0, 3.5, 2.0, 0.0, -1.0, 1.5, 2.5, 2.0],
            EqPreset::Rock => [4.0, 3.0, 1.5, -1.0, -1.5, 0.5, 2.5, 3.5, 4.0, 3.0],
            EqPreset::Electronic => [5.0, 4.0, 1.5, 0.0, -1.5, 1.0, 2.5, 3.5, 4.5, 4.0],
            EqPreset::Custom => [0.0; EQ_BANDS],
        }
    }
}

/// [ID] Mode normalisasi loudness ReplayGain.
/// [EN] ReplayGain loudness normalization mode.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum ReplayGainMode {
    /// [ID] Nonaktifkan ReplayGain.
    /// [EN] Disable ReplayGain.
    Off,
    /// [ID] Gunakan gain per-track (`REPLAYGAIN_TRACK_GAIN`).
    /// [EN] Apply per-track gain (`REPLAYGAIN_TRACK_GAIN`).
    Track,
    /// [ID] Gunakan gain per-album (`REPLAYGAIN_ALBUM_GAIN`) dengan fallback ke track gain.
    /// [EN] Apply per-album gain (`REPLAYGAIN_ALBUM_GAIN`) falling back to track gain.
    Album,
}

/// [ID] Konfigurasi DSP lengkap yang disinkronkan antara Kotlin dan Rust Core.
/// [EN] Complete DSP settings synchronized between Kotlin and Rust Core.
#[derive(Debug, Clone, uniffi::Record)]
pub struct DspSettings {
    /// [ID] Mengaktifkan atau menonaktifkan blok EQ, preamp, dan bass/treble shelf.
    /// [EN] Enables or bypasses the EQ, preamp, and bass/treble shelf stage.
    pub enabled: bool,
    /// [ID] Preset EQ yang sedang aktif.
    /// [EN] Currently active EQ preset.
    pub preset: EqPreset,
    /// [ID] Nilai gain (dB) untuk masing-masing 10 band equalizer.
    /// [EN] Gain values (dB) for each of the 10 equalizer bands.
    pub bands_db: Vec<f32>,
    /// [ID] Gain preamp global (dB) sebelum filter EQ.
    /// [EN] Global preamp gain (dB) applied before EQ filters.
    pub preamp_db: f32,
    /// [ID] Keseimbangan stereo (`-1.0` = penuh kiri, `0.0` = tengah, `+1.0` = penuh kanan).
    /// [EN] Stereo balance (`-1.0` = full left, `0.0` = center, `+1.0` = full right).
    pub balance: f32,
    /// [ID] Gain filter low-shelf bass pada 100 Hz (dB).
    /// [EN] Bass low-shelf filter gain at 100 Hz (dB).
    pub bass_db: f32,
    /// [ID] Gain filter high-shelf treble pada 8000 Hz (dB).
    /// [EN] Treble high-shelf filter gain at 8000 Hz (dB).
    pub treble_db: f32,
    /// [ID] Faktor lebar panggung stereo Mid-Side (`0.0` = mono, `1.0` = normal, `2.0` = ekstra lebar).
    /// [EN] Mid-Side stereo width factor (`0.0` = mono, `1.0` = normal, `2.0` = extra wide).
    pub stereo_width: f32,
    /// [ID] Intensitas headphone crossfeed (`0.0` = mati, `1.0` = maksimum).
    /// [EN] Headphone crossfeed intensity (`0.0` = off, `1.0` = maximum).
    pub crossfeed: f32,
    /// [ID] Mode ReplayGain yang dipilih.
    /// [EN] Selected ReplayGain mode.
    pub replay_gain: ReplayGainMode,
    /// [ID] Pengali volume perangkat lunak linear (`0.0..=1.5`).
    /// [EN] Linear software volume multiplier (`0.0..=1.5`).
    pub software_volume: f32,
}

/// [ID] Hasil parsing profil AutoEq yang telah dipetakan ke 10 band equalizer RAMP.
/// [EN] Parsed AutoEq profile mapped onto RAMP's 10 equalizer bands.
#[derive(Debug, Clone, uniffi::Record)]
pub struct AutoEqProfile {
    /// [ID] Nilai preamp opsional dari profil AutoEq (dB).
    /// [EN] Optional preamp value from the AutoEq profile (dB).
    pub preamp_db: Option<f32>,
    /// [ID] Array gain 10-band hasil interpolasi/evaluasi (dB).
    /// [EN] Interpolated/evaluated 10-band gain array (dB).
    pub bands_db: Vec<f32>,
}

impl Default for DspSettings {
    fn default() -> Self {
        Self {
            enabled: false,
            preset: EqPreset::Flat,
            bands_db: vec![0.0; EQ_BANDS],
            preamp_db: 0.0,
            balance: 0.0,
            bass_db: 0.0,
            treble_db: 0.0,
            stereo_width: 1.0,
            crossfeed: 0.0,
            replay_gain: ReplayGainMode::Off,
            software_volume: 1.0,
        }
    }
}

/// [ID] State DSP bersama lintas thread dengan penghitung revisi atomik untuk sinkronisasi cepat.
/// [EN] Cross-thread shared DSP state with an atomic revision counter for fast synchronization.
struct SharedDspState {
    settings: Mutex<DspSettings>,
    /// [ID] Dinaikkan setiap kali pengaturan atau ReplayGain berubah agar `DspProcessor` tahu kapan harus sinkronisasi.
    /// [EN] Incremented on every settings or ReplayGain update to notify `DspProcessor` to resync.
    revision: AtomicU64,
    /// [ID] Nilai `f32` ReplayGain track aktif yang disimpan sebagai bit `u32` atomik.
    /// [EN] Active track ReplayGain `f32` stored atomically as `u32` bits.
    track_rg_bits: AtomicU32,
    /// [ID] Nilai `f32` ReplayGain album aktif yang disimpan sebagai bit `u32` atomik.
    /// [EN] Active album ReplayGain `f32` stored atomically as `u32` bits.
    album_rg_bits: AtomicU32,
}

/// [ID] Mengembalikan referensi singleton ke state DSP global.
/// [EN] Returns a singleton reference to the global DSP state.
fn global_dsp_state() -> &'static Arc<SharedDspState> {
    static STATE: OnceLock<Arc<SharedDspState>> = OnceLock::new();
    STATE.get_or_init(|| {
        Arc::new(SharedDspState {
            settings: Mutex::new(DspSettings::default()),
            revision: AtomicU64::new(1),
            track_rg_bits: AtomicU32::new(0.0_f32.to_bits()),
            album_rg_bits: AtomicU32::new(0.0_f32.to_bits()),
        })
    })
}

/// [ID] Mengambil salinan konfigurasi DSP yang sedang aktif.
/// [EN] Retrieves a cloned copy of the currently active DSP settings.
#[uniffi::export]
pub fn get_dsp_settings() -> DspSettings {
    global_dsp_state()
        .settings
        .lock()
        .map(|s| s.clone())
        .unwrap_or_default()
}

/// [ID] Memperbarui konfigurasi DSP global setelah menormalisasi panjang band dan membatasi seluruh parameter ke rentang aman.
/// [EN] Updates global DSP settings after normalizing band count and clamping all parameters to safe bounds.
#[uniffi::export]
pub fn update_dsp_settings(mut settings: DspSettings) {
    if settings.bands_db.len() != EQ_BANDS {
        settings.bands_db.resize(EQ_BANDS, 0.0);
    }
    for v in &mut settings.bands_db {
        *v = v.clamp(EQ_MIN_DB, EQ_MAX_DB);
    }
    settings.preamp_db = settings.preamp_db.clamp(EQ_MIN_DB, EQ_MAX_DB);
    settings.balance = settings.balance.clamp(-1.0, 1.0);
    settings.bass_db = settings.bass_db.clamp(EQ_MIN_DB, EQ_MAX_DB);
    settings.treble_db = settings.treble_db.clamp(EQ_MIN_DB, EQ_MAX_DB);
    settings.stereo_width = settings.stereo_width.clamp(0.0, 2.0);
    settings.crossfeed = settings.crossfeed.clamp(0.0, 1.0);
    settings.software_volume = settings.software_volume.clamp(0.0, 1.5);

    let state = global_dsp_state();
    if let Ok(mut guard) = state.settings.lock() {
        *guard = settings;
        // ID: Naikkan revisi dengan ordering Release agar thread audio melihat pembaruan secara konsisten. | EN: Bump revision with Release ordering so the audio thread observes updates consistently.
        state.revision.fetch_add(1, Ordering::Release);
    }
}

/// [ID] Menetapkan nilai ReplayGain (track dan album, dB) untuk lagu yang sedang diputar.
/// [EN] Sets the active track and album ReplayGain values (dB) for the currently playing track.
#[uniffi::export]
pub fn set_active_track_replay_gain(track_gain_db: Option<f32>, album_gain_db: Option<f32>) {
    let state = global_dsp_state();
    let tg = track_gain_db.unwrap_or(0.0).clamp(-18.0, 12.0);
    let ag = album_gain_db.or(track_gain_db).unwrap_or(0.0).clamp(-18.0, 12.0);
    state.track_rg_bits.store(tg.to_bits(), Ordering::Release);
    state.album_rg_bits.store(ag.to_bits(), Ordering::Release);
    state.revision.fetch_add(1, Ordering::Release);
}

/// [ID] Mengembalikan daftar gain 10-band (dB) untuk [`EqPreset`] tertentu.
/// [EN] Returns the 10-band gain vector (dB) for a given [`EqPreset`].
#[uniffi::export]
pub fn get_eq_preset_gains(preset: EqPreset) -> Vec<f32> {
    preset.gains().to_vec()
}

/// [ID] Mem-parsing profil AutoEq `.txt` (`GraphicEQ:` atau `Filter N: ON PK Fc ... Gain ... Q ...`) dan memetakannya ke 10 band [`EQ_FREQS`].
/// [EN] Parses AutoEq `.txt` profiles (`GraphicEQ:` or `Filter N: ON PK Fc ... Gain ... Q ...`) and maps them to the 10 [`EQ_FREQS`] bands.
#[uniffi::export]
pub fn parse_autoeq_txt(content: String) -> Option<AutoEqProfile> {
    let mut preamp: Option<f32> = None;
    let mut graphic_pts: Vec<(f32, f32)> = Vec::new();
    let mut parametric_filters: Vec<(f32, f32, f32)> = Vec::new();

    // ID: Tahap 1: Ekstrak directive Preamp, titik GraphicEQ, dan definisi Filter PK. | EN: Stage 1: Extract Preamp directive, GraphicEQ points, and PK Filter definitions.
    for raw_line in content.lines() {
        let line = raw_line.trim();
        if line.is_empty() || line.starts_with('#') {
            continue;
        }
        let low = line.to_ascii_lowercase();
        if let Some(rest) = low.strip_prefix("preamp:") {
            let num_str: String = rest
                .trim()
                .chars()
                .take_while(|c| c.is_ascii_digit() || *c == '-' || *c == '+' || *c == '.')
                .collect();
            if let Ok(v) = num_str.parse::<f32>() {
                preamp = Some(v.clamp(EQ_MIN_DB, EQ_MAX_DB));
            }
        } else if let Some(idx) = low.find("graphiceq:") {
            let after = &line[idx + "graphiceq:".len()..];
            for pair in after.split(';') {
                let mut nums = pair.split_whitespace().filter_map(|s| s.parse::<f32>().ok());
                if let (Some(freq), Some(gain)) = (nums.next(), nums.next()) {
                    if freq > 0.0 {
                        graphic_pts.push((freq, gain.clamp(EQ_MIN_DB, EQ_MAX_DB)));
                    }
                }
            }
        } else if low.starts_with("filter") && low.contains(" on ") && low.contains(" pk ") {
            let tokens: Vec<&str> = line.split_whitespace().collect();
            let mut fc: Option<f32> = None;
            let mut gain: Option<f32> = None;
            let mut q: f32 = EQ_Q;
            for w in tokens.windows(2) {
                match w[0].to_ascii_lowercase().as_str() {
                    "fc" => fc = w[1].parse::<f32>().ok(),
                    "gain" => gain = w[1].parse::<f32>().ok(),
                    "q" => {
                        if let Ok(qv) = w[1].parse::<f32>() {
                            q = qv.clamp(0.1, 12.0);
                        }
                    }
                    _ => {}
                }
            }
            if let (Some(f), Some(g)) = (fc, gain) {
                parametric_filters.push((f, g, q));
            }
        }
    }

    // ID: Tahap 2a: Untuk GraphicEQ, interpolasi linear pada skala log10 frekuensi. | EN: Stage 2a: For GraphicEQ, linearly interpolate in log10-frequency space.
    if !graphic_pts.is_empty() {
        graphic_pts.sort_by(|a, b| a.0.total_cmp(&b.0));
        let mut bands = vec![0.0_f32; EQ_BANDS];
        for (bi, &target_f) in EQ_FREQS.iter().enumerate() {
            let log_t = target_f.log10();
            if target_f <= graphic_pts[0].0 {
                bands[bi] = graphic_pts[0].1;
            } else if target_f >= graphic_pts[graphic_pts.len() - 1].0 {
                bands[bi] = graphic_pts[graphic_pts.len() - 1].1;
            } else {
                for w in graphic_pts.windows(2) {
                    if target_f >= w[0].0 && target_f <= w[1].0 {
                        let l0 = w[0].0.log10();
                        let l1 = w[1].0.log10();
                        let t = if (l1 - l0).abs() > 1e-6 {
                            (log_t - l0) / (l1 - l0)
                        } else {
                            0.0
                        };
                        bands[bi] = (w[0].1 + (w[1].1 - w[0].1) * t).clamp(EQ_MIN_DB, EQ_MAX_DB);
                        break;
                    }
                }
            }
        }
        return Some(AutoEqProfile {
            preamp_db: preamp,
            bands_db: bands,
        });
    }

    // ID: Tahap 2b: Untuk filter parametrik, evaluasi respons magnitudo biquad kumulatif di tiap EQ_FREQS. | EN: Stage 2b: For parametric filters, evaluate cumulative biquad magnitude response at each EQ_FREQS.
    if !parametric_filters.is_empty() {
        let sr = 48_000.0_f32;
        let mut bands = vec![0.0_f32; EQ_BANDS];
        for (bi, &target_f) in EQ_FREQS.iter().enumerate() {
            let omega = TAU * target_f.min(sr * 0.48) / sr;
            let cos1 = omega.cos();
            let sin1 = omega.sin();
            let cos2 = (2.0 * omega).cos();
            let sin2 = (2.0 * omega).sin();
            let mut sum_db = 0.0_f32;
            for &(fc, gain, q) in &parametric_filters {
                let c = BiquadCoeffs::peaking(sr, fc, q, gain);
                // ID: Evaluasi |H(e^jω)|^2 = |b0 + b1 e^-jω + b2 e^-j2ω|^2 / |1 + a1 e^-jω + a2 e^-j2ω|^2. | EN: Evaluate |H(e^jω)|^2 = |b0 + b1 e^-jω + b2 e^-j2ω|^2 / |1 + a1 e^-jω + a2 e^-j2ω|^2.
                let nr = c.b0 + c.b1 * cos1 + c.b2 * cos2;
                let ni = -c.b1 * sin1 - c.b2 * sin2;
                let dr = 1.0 + c.a1 * cos1 + c.a2 * cos2;
                let di = -c.a1 * sin1 - c.a2 * sin2;
                sum_db += 10.0
                    * ((nr * nr + ni * ni) / (dr * dr + di * di).max(1e-12))
                        .max(1e-12)
                        .log10();
            }
            bands[bi] = sum_db.clamp(EQ_MIN_DB, EQ_MAX_DB);
        }
        return Some(AutoEqProfile {
            preamp_db: preamp,
            bands_db: bands,
        });
    }

    None
}

/// [ID] Menghitung kurva respons magnitudo analitis (dB) pada `num_points` frekuensi berjarak logaritmik dari 20 Hz hingga 20 kHz.
/// [EN] Computes the analytical magnitude response curve (dB) across `num_points` log-spaced frequencies from 20 Hz to 20 kHz.
#[uniffi::export]
pub fn compute_eq_curve(sample_rate: u32, num_points: u32) -> Vec<f32> {
    let count = num_points.clamp(16, 256) as usize;
    let sr = (sample_rate.max(8_000) as f32).max(44_100.0);
    let cfg = get_dsp_settings();
    if !cfg.enabled {
        return vec![0.0; count];
    }

    let min_log = 20.0_f32.ln();
    let max_log = 20_000.0_f32.ln();
    let mut out = Vec::with_capacity(count);

    for i in 0..count {
        let frac = i as f32 / (count - 1).max(1) as f32;
        let freq = (min_log + (max_log - min_log) * frac).exp().min(sr * 0.48);
        let omega = TAU * freq / sr;
        let cos1 = omega.cos();
        let sin1 = omega.sin();
        let cos2 = (2.0 * omega).cos();
        let sin2 = (2.0 * omega).sin();

        // ID: Evaluasi magnitudo fungsi transfer biquad 10*log10(|N|^2 / |D|^2). | EN: Evaluate biquad transfer function magnitude 10*log10(|N|^2 / |D|^2).
        let eval_biquad = |c: BiquadCoeffs| -> f32 {
            let nr = c.b0 + c.b1 * cos1 + c.b2 * cos2;
            let ni = -c.b1 * sin1 - c.b2 * sin2;
            let dr = 1.0 + c.a1 * cos1 + c.a2 * cos2;
            let di = -c.a1 * sin1 - c.a2 * sin2;
            let num_sq = nr * nr + ni * ni;
            let den_sq = (dr * dr + di * di).max(1e-12);
            10.0 * (num_sq / den_sq).max(1e-12).log10()
        };

        // ID: Akumulasi kontribusi dB dari preamp, 10 band peaking EQ, dan low/high shelf. | EN: Sum dB contributions from preamp, 10 peaking EQ bands, and low/high shelves.
        let mut db = cfg.preamp_db;
        for (idx, &gain) in cfg.bands_db.iter().enumerate() {
            if idx < EQ_BANDS && gain.abs() >= 0.02 {
                db += eval_biquad(BiquadCoeffs::peaking(sr, EQ_FREQS[idx], EQ_Q, gain));
            }
        }
        if cfg.bass_db.abs() >= 0.02 {
            db += eval_biquad(BiquadCoeffs::low_shelf(100.0, sr, cfg.bass_db));
        }
        if cfg.treble_db.abs() >= 0.02 {
            db += eval_biquad(BiquadCoeffs::high_shelf(8000.0, sr, cfg.treble_db));
        }
        out.push(db.clamp(-24.0, 24.0));
    }
    out
}

/// [ID] Koefisien filter IIR biquad yang sudah dinormalisasi terhadap `a0`.
/// [EN] Normalized IIR biquad filter coefficients (divided by `a0`).
#[derive(Clone, Copy)]
struct BiquadCoeffs {
    b0: f32,
    b1: f32,
    b2: f32,
    a1: f32,
    a2: f32,
}

impl Default for BiquadCoeffs {
    fn default() -> Self {
        Self::IDENTITY
    }
}

impl BiquadCoeffs {
    /// [ID] Koefisien identitas (bypass tanpa mengubah sinyal).
    /// [EN] Identity coefficients (unity passthrough without altering the signal).
    const IDENTITY: Self = Self {
        b0: 1.0,
        b1: 0.0,
        b2: 0.0,
        a1: 0.0,
        a2: 0.0,
    };

    /// [ID] Menghitung koefisien filter Peaking EQ berdasarkan rumus Audio EQ Cookbook.
    /// [EN] Computes Peaking EQ biquad coefficients using the Audio EQ Cookbook formulas.
    fn peaking(sample_rate: f32, freq: f32, q: f32, gain_db: f32) -> Self {
        if gain_db.abs() < 0.02 || freq >= sample_rate * 0.48 {
            return Self::IDENTITY;
        }
        let a = 10.0_f32.powf(gain_db.clamp(EQ_MIN_DB, EQ_MAX_DB) / 40.0);
        let w0 = TAU * freq.clamp(10.0, sample_rate * 0.45) / sample_rate;
        let cos_w0 = w0.cos();
        let sin_w0 = w0.sin();
        let alpha = sin_w0 / (2.0 * q);

        let b0 = 1.0 + alpha * a;
        let b1 = -2.0 * cos_w0;
        let b2 = 1.0 - alpha * a;
        let a0 = 1.0 + alpha / a;
        let a1 = -2.0 * cos_w0;
        let a2 = 1.0 - alpha / a;
        let inv = 1.0 / a0;

        Self {
            b0: b0 * inv,
            b1: b1 * inv,
            b2: b2 * inv,
            a1: a1 * inv,
            a2: a2 * inv,
        }
    }

    /// [ID] Menghitung koefisien filter Low-Shelf untuk penguatan/peredaman bass (slope S = 1.0).
    /// [EN] Computes Low-Shelf biquad coefficients for bass boost/cut (shelf slope S = 1.0).
    fn low_shelf(freq_hz: f32, sample_rate: f32, gain_db: f32) -> Self {
        if gain_db.abs() < 0.02 {
            return Self::IDENTITY;
        }
        let clamped_f = freq_hz.clamp(20.0, sample_rate * 0.45);
        let a = 10.0_f32.powf(gain_db.clamp(EQ_MIN_DB, EQ_MAX_DB) / 40.0);
        let omega = TAU * clamped_f / sample_rate;
        let cos_w = omega.cos();
        let sin_w = omega.sin();
        let alpha = sin_w / 2.0 * (2.0_f32).sqrt();
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;

        let b0 = a * ((a + 1.0) - (a - 1.0) * cos_w + two_sqrt_a_alpha);
        let b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cos_w);
        let b2 = a * ((a + 1.0) - (a - 1.0) * cos_w - two_sqrt_a_alpha);
        let a0 = (a + 1.0) + (a - 1.0) * cos_w + two_sqrt_a_alpha;
        let a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cos_w);
        let a2 = (a + 1.0) + (a - 1.0) * cos_w - two_sqrt_a_alpha;
        let inv = 1.0 / a0;

        Self {
            b0: b0 * inv,
            b1: b1 * inv,
            b2: b2 * inv,
            a1: a1 * inv,
            a2: a2 * inv,
        }
    }

    /// [ID] Menghitung koefisien filter High-Shelf untuk penguatan/peredaman treble (slope S = 1.0).
    /// [EN] Computes High-Shelf biquad coefficients for treble boost/cut (shelf slope S = 1.0).
    fn high_shelf(freq_hz: f32, sample_rate: f32, gain_db: f32) -> Self {
        if gain_db.abs() < 0.02 {
            return Self::IDENTITY;
        }
        let clamped_f = freq_hz.clamp(20.0, sample_rate * 0.45);
        let a = 10.0_f32.powf(gain_db.clamp(EQ_MIN_DB, EQ_MAX_DB) / 40.0);
        let omega = TAU * clamped_f / sample_rate;
        let cos_w = omega.cos();
        let sin_w = omega.sin();
        let alpha = sin_w / 2.0 * (2.0_f32).sqrt();
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;

        let b0 = a * ((a + 1.0) + (a - 1.0) * cos_w + two_sqrt_a_alpha);
        let b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cos_w);
        let b2 = a * ((a + 1.0) + (a - 1.0) * cos_w - two_sqrt_a_alpha);
        let a0 = (a + 1.0) - (a - 1.0) * cos_w + two_sqrt_a_alpha;
        let a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cos_w);
        let a2 = (a + 1.0) - (a - 1.0) * cos_w - two_sqrt_a_alpha;
        let inv = 1.0 / a0;

        Self {
            b0: b0 * inv,
            b1: b1 * inv,
            b2: b2 * inv,
            a1: a1 * inv,
            a2: a2 * inv,
        }
    }
}

/// [ID] Register delay internal filter biquad menggunakan arsitektur Transposed Direct Form II.
/// [EN] Internal biquad delay registers using Transposed Direct Form II topology.
#[derive(Clone, Copy, Default)]
struct BiquadState {
    z1: f32,
    z2: f32,
}

impl BiquadState {
    /// [ID] Memproses satu sampel `x` melalui biquad; mereset state otomatis bila terdeteksi NaN/Inf.
    /// [EN] Processes a single sample `x` through the biquad; automatically resets state on NaN/Inf.
    #[inline]
    fn process(&mut self, x: f32, c: &BiquadCoeffs) -> f32 {
        let y = c.b0 * x + self.z1;
        self.z1 = c.b1 * x - c.a1 * y + self.z2;
        self.z2 = c.b2 * x - c.a2 * y;
        if !self.z1.is_finite() || !self.z2.is_finite() {
            self.z1 = 0.0;
            self.z2 = 0.0;
            return x;
        }
        y
    }

    /// [ID] Mengosongkan register delay filter ke nol.
    /// [EN] Clears the filter delay registers to zero.
    fn reset(&mut self) {
        self.z1 = 0.0;
        self.z2 = 0.0;
    }
}

/// [ID] Soft-limiter berbasis kurva `tanh` di atas ambang `±0.92` untuk mencegah distorsi hard-clipping secara halus.
/// [EN] `tanh`-based soft-limiter above the `±0.92` knee to smoothly prevent hard-clipping distortion.
#[inline]
fn soft_limit(x: f32) -> f32 {
    if x.abs() <= 0.92 {
        x
    } else {
        let sign = x.signum();
        let excess = (x.abs() - 0.92) / 0.08;
        sign * (0.92 + 0.08 * excess.tanh())
    }
}

/// [ID] Mesin pemroses DSP stereo per-instans dekoder dengan caching koefisien dan sinkronisasi berbasis revisi.
/// [EN] Per-decoder stereo DSP processor with cached coefficients and revision-based synchronization.
pub struct DspProcessor {
    sample_rate: f32,
    last_revision: u64,
    enabled: bool,
    passthrough: bool,
    preamp_linear: f32,
    rg_linear: f32,
    software_volume: f32,
    gain_l: f32,
    gain_r: f32,
    bass_db: f32,
    treble_db: f32,
    stereo_width: f32,
    crossfeed: f32,
    coeffs: [BiquadCoeffs; EQ_BANDS],
    bass_coeffs: BiquadCoeffs,
    treble_coeffs: BiquadCoeffs,
    states_l: [BiquadState; EQ_BANDS],
    states_r: [BiquadState; EQ_BANDS],
    bass_state: [BiquadState; 2],
    treble_state: [BiquadState; 2],
    xf_lp_l: f32,
    xf_lp_r: f32,
}

impl DspProcessor {
    /// [ID] Membuat instans [`DspProcessor`] baru untuk `sample_rate` tertentu dan langsung menyinkronkan state global.
    /// [EN] Creates a new [`DspProcessor`] for the given `sample_rate` and immediately syncs with global state.
    pub fn new(sample_rate: u32) -> Self {
        let mut proc = Self {
            sample_rate: sample_rate.max(8_000) as f32,
            last_revision: 0,
            enabled: false,
            passthrough: true,
            preamp_linear: 1.0,
            rg_linear: 1.0,
            software_volume: 1.0,
            gain_l: 1.0,
            gain_r: 1.0,
            bass_db: 0.0,
            treble_db: 0.0,
            stereo_width: 1.0,
            crossfeed: 0.0,
            coeffs: [BiquadCoeffs::default(); EQ_BANDS],
            bass_coeffs: BiquadCoeffs::IDENTITY,
            treble_coeffs: BiquadCoeffs::IDENTITY,
            states_l: [BiquadState::default(); EQ_BANDS],
            states_r: [BiquadState::default(); EQ_BANDS],
            bass_state: [BiquadState::default(); 2],
            treble_state: [BiquadState::default(); 2],
            xf_lp_l: 0.0,
            xf_lp_r: 0.0,
        };
        proc.sync_if_needed();
        proc
    }

    /// [ID] Mereset seluruh state delay biquad dan filter low-pass crossfeed untuk menghindari bunyi transien.
    /// [EN] Resets all biquad delay registers and crossfeed low-pass states to avoid transient clicks.
    pub fn reset_state(&mut self) {
        for s in &mut self.states_l {
            s.reset();
        }
        for s in &mut self.states_r {
            s.reset();
        }
        for s in &mut self.bass_state {
            s.reset();
        }
        for s in &mut self.treble_state {
            s.reset();
        }
        self.xf_lp_l = 0.0;
        self.xf_lp_r = 0.0;
    }

    /// [ID] Memeriksa revisi DSP global dan menghitung ulang koefisien filter serta flag passthrough hanya jika ada perubahan.
    /// [EN] Checks the global DSP revision and recomputes filter coefficients and passthrough flag only when changed.
    pub fn sync_if_needed(&mut self) {
        let state = global_dsp_state();
        let rev = state.revision.load(Ordering::Acquire);
        if rev == self.last_revision {
            return;
        }
        if let Ok(cfg) = state.settings.lock() {
            let was_enabled = self.enabled;
            self.enabled = cfg.enabled;
            self.preamp_linear = 10.0_f32.powf(cfg.preamp_db / 20.0);

            // ID: Konversi gain ReplayGain aktif (dB) ke faktor pengali linear. | EN: Convert active ReplayGain (dB) to linear gain multiplier.
            let rg_db = match cfg.replay_gain {
                ReplayGainMode::Off => 0.0,
                ReplayGainMode::Track => f32::from_bits(state.track_rg_bits.load(Ordering::Acquire)),
                ReplayGainMode::Album => f32::from_bits(state.album_rg_bits.load(Ordering::Acquire)),
            };
            self.rg_linear = 10.0_f32.powf(rg_db / 20.0);
            self.software_volume = cfg.software_volume.clamp(0.0, 1.5);

            // ID: Redam kanal berlawanan untuk balance agar tidak terjadi penguatan berlebih. | EN: Attenuate the opposite channel for balance to avoid unintentional boosting.
            self.gain_l = if cfg.balance > 0.0 {
                (1.0 - cfg.balance).clamp(0.0, 1.0)
            } else {
                1.0
            };
            self.gain_r = if cfg.balance < 0.0 {
                (1.0 + cfg.balance).clamp(0.0, 1.0)
            } else {
                1.0
            };

            self.bass_db = cfg.bass_db;
            self.treble_db = cfg.treble_db;
            self.stereo_width = cfg.stereo_width;
            self.crossfeed = cfg.crossfeed;

            // ID: Hitung ulang koefisien 10 band peaking EQ dan filter bass/treble shelf. | EN: Recompute 10-band peaking EQ and bass/treble shelf coefficients.
            let mut any_band = false;
            for i in 0..EQ_BANDS {
                let db = cfg.bands_db.get(i).copied().unwrap_or(0.0);
                if db.abs() >= 0.02 {
                    any_band = true;
                }
                self.coeffs[i] = BiquadCoeffs::peaking(self.sample_rate, EQ_FREQS[i], EQ_Q, db);
            }

            self.bass_coeffs = BiquadCoeffs::low_shelf(100.0, self.sample_rate, cfg.bass_db);
            self.treble_coeffs = BiquadCoeffs::high_shelf(8000.0, self.sample_rate, cfg.treble_db);

            // ID: Aktifkan jalur passthrough nol-overhead bila seluruh efek DSP netral. | EN: Enable zero-overhead passthrough when all DSP effects are neutral.
            let eq_needed = cfg.enabled
                && (any_band
                    || cfg.preamp_db.abs() >= 0.02
                    || cfg.bass_db.abs() >= 0.02
                    || cfg.treble_db.abs() >= 0.02);
            let spatial_needed = (cfg.stereo_width - 1.0).abs() >= 0.01 || cfg.crossfeed >= 0.01;
            let rg_needed = rg_db.abs() >= 0.02;
            let vol_needed = (self.software_volume - 1.0).abs() >= 0.005;
            let bal_needed = cfg.balance.abs() >= 0.005;
            self.passthrough = !eq_needed && !spatial_needed && !rg_needed && !vol_needed && !bal_needed;

            if was_enabled != self.enabled {
                self.reset_state();
            }
            self.last_revision = rev;
        }
    }

    /// [ID] Memproses satu frame stereo `(left, right)` melewati rantai ReplayGain -> Preamp/EQ -> Shelf -> Mid-Side Width -> Crossfeed -> Balance/Volume -> Soft Limiter.
    /// [EN] Processes one stereo frame `(left, right)` through ReplayGain -> Preamp/EQ -> Shelves -> Mid-Side Width -> Crossfeed -> Balance/Volume -> Soft Limiter.
    #[inline]
    pub fn process_stereo_frame(&mut self, left: f32, right: f32) -> (f32, f32) {
        if self.passthrough {
            return (left, right);
        }
        let mut l = left * self.rg_linear;
        let mut r = right * self.rg_linear;

        if self.enabled {
            l *= self.preamp_linear;
            r *= self.preamp_linear;
            for i in 0..EQ_BANDS {
                l = self.states_l[i].process(l, &self.coeffs[i]);
                r = self.states_r[i].process(r, &self.coeffs[i]);
            }
            if self.bass_db.abs() >= 0.02 {
                l = self.bass_state[0].process(l, &self.bass_coeffs);
                r = self.bass_state[1].process(r, &self.bass_coeffs);
            }
            if self.treble_db.abs() >= 0.02 {
                l = self.treble_state[0].process(l, &self.treble_coeffs);
                r = self.treble_state[1].process(r, &self.treble_coeffs);
            }
        }

        // ID: Spasial: pelebaran/penyempitan stereo berbasis dekomposisi Mid-Side. | EN: Spatial: Mid-Side stereo width adjustment.
        if (self.stereo_width - 1.0).abs() >= 0.01 {
            let mid = 0.5 * (l + r);
            let side = 0.5 * (l - r) * self.stereo_width;
            l = mid + side;
            r = mid - side;
        }

        // ID: Spasial: Headphone Crossfeed menggunakan filter low-pass satu kutub (one-pole). | EN: Spatial: Headphone crossfeed using a one-pole low-pass filter.
        if self.crossfeed >= 0.01 {
            self.xf_lp_l += 0.085 * (l - self.xf_lp_l);
            self.xf_lp_r += 0.085 * (r - self.xf_lp_r);
            let blend = self.crossfeed * 0.28;
            let nl = l * (1.0 - blend * 0.5) + self.xf_lp_r * blend;
            let nr = r * (1.0 - blend * 0.5) + self.xf_lp_l * blend;
            l = nl;
            r = nr;
        }

        // ID: Terapkan balance kanal, software volume, dan soft-limiter keluaran. | EN: Apply channel balance, software volume, and output soft-limiter.
        l = soft_limit(l * self.gain_l * self.software_volume);
        r = soft_limit(r * self.gain_r * self.software_volume);
        (l, r)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn dsp_processor_bypass_and_eq_work() {
        update_dsp_settings(DspSettings::default());
        let mut dsp = DspProcessor::new(48_000);
        let (l, r) = dsp.process_stereo_frame(0.5, -0.5);
        assert!((l - 0.5).abs() < 1e-6);
        assert!((r + 0.5).abs() < 1e-6);

        let mut boosted = DspSettings::default();
        boosted.enabled = true;
        boosted.preset = EqPreset::HiResBass;
        boosted.bands_db = get_eq_preset_gains(EqPreset::HiResBass);
        boosted.bass_db = 3.0;
        boosted.stereo_width = 1.25;
        boosted.crossfeed = 0.25;
        update_dsp_settings(boosted);
        dsp.sync_if_needed();
        let (bl, br) = dsp.process_stereo_frame(0.25, -0.25);
        assert!(bl.is_finite() && br.is_finite());

        let curve = compute_eq_curve(48_000, 48);
        assert_eq!(curve.len(), 48);
        assert!(curve[0] > 4.0);

        let autoeq = "Preamp: -4.2 dB\nFilter 1: ON PK Fc 62 Hz Gain 4.0 dB Q 1.41\nFilter 2: ON PK Fc 4000 Hz Gain -2.5 dB Q 2.0";
        let parsed = parse_autoeq_txt(autoeq.to_string()).expect("AutoEq should parse");
        assert_eq!(parsed.preamp_db, Some(-4.2));
        assert!(parsed.bands_db[1] > 2.5);
    }
}
