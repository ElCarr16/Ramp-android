use crate::dsp::DspProcessor;
use crate::meter::{clear_meter, push_meter_samples};
use std::fmt;
#[cfg(unix)]
use std::io::{Read, Seek};
use std::sync::Mutex;
use symphonia::core::audio::SampleBuffer;
use symphonia::core::codecs::Decoder;
use symphonia::core::errors::Error as SymphoniaError;
use symphonia::core::formats::{FormatReader, SeekMode, SeekTo};
#[cfg(unix)]
use symphonia::core::io::MediaSource;
use symphonia::core::units::Time;

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum OutputEncoding {
    Pcm16,
    Pcm24Packed,
    PcmFloat32,
}

#[derive(Debug, uniffi::Error)]
pub enum DecoderError {
    OpenFailed { msg: String },
    NoAudioTrack,
    DecodeFailed { msg: String },
}

impl fmt::Display for DecoderError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            DecoderError::OpenFailed { msg } => write!(f, "Failed to open audio stream: {msg}"),
            DecoderError::NoAudioTrack => write!(f, "No supported audio track found"),
            DecoderError::DecodeFailed { msg } => write!(f, "Decoder error: {msg}"),
        }
    }
}

impl std::error::Error for DecoderError {}

#[cfg(unix)]
struct FileMediaSource {
    file: std::fs::File,
    len: Option<u64>,
}

#[cfg(unix)]
impl Read for FileMediaSource {
    fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
        self.file.read(buf)
    }
}

#[cfg(unix)]
impl Seek for FileMediaSource {
    fn seek(&mut self, pos: std::io::SeekFrom) -> std::io::Result<u64> {
        self.file.seek(pos)
    }
}

#[cfg(unix)]
impl MediaSource for FileMediaSource {
    fn is_seekable(&self) -> bool {
        true
    }

    fn byte_len(&self) -> Option<u64> {
        self.len
    }
}

struct InnerDecoder {
    format: Box<dyn FormatReader>,
    decoder: Box<dyn Decoder>,
    track_id: u32,
    sample_rate: u32,
    channels: u16,
    duration_ms: u64,
    time_base: Option<symphonia::core::units::TimeBase>,
    position_ms: u64,
    dsp: DspProcessor,
    eof: bool,
    // Stateful linear resampler across packet boundaries
    resample_pos: f64,
    prev_l: f32,
    prev_r: f32,
    has_prev: bool,
    // Micro fade-in state (prevents click/pop on start & seek)
    fade_pos: u32,
    fade_total: u32,
}

#[derive(uniffi::Object)]
pub struct AudioDecoder {
    inner: Mutex<InnerDecoder>,
}

#[inline]
fn encode_stereo_sample(out: &mut Vec<u8>, l: f32, r: f32, encoding: OutputEncoding, mono: bool) {
    let lc = l.clamp(-1.0, 1.0);
    let rc = r.clamp(-1.0, 1.0);
    match encoding {
        OutputEncoding::Pcm16 => {
            let li = (lc * 32767.0) as i16;
            out.extend_from_slice(&li.to_le_bytes());
            if !mono {
                let ri = (rc * 32767.0) as i16;
                out.extend_from_slice(&ri.to_le_bytes());
            }
        }
        OutputEncoding::Pcm24Packed => {
            let li = (lc * 8_388_607.0).round() as i32;
            let lb = li.to_le_bytes();
            out.extend_from_slice(&lb[..3]);
            if !mono {
                let ri = (rc * 8_388_607.0).round() as i32;
                let rb = ri.to_le_bytes();
                out.extend_from_slice(&rb[..3]);
            }
        }
        OutputEncoding::PcmFloat32 => {
            out.extend_from_slice(&lc.to_le_bytes());
            if !mono {
                out.extend_from_slice(&rc.to_le_bytes());
            }
        }
    }
}

#[uniffi::export]
impl AudioDecoder {
    #[uniffi::constructor]
    pub fn open_fd(fd: i32, file_name_hint: String) -> Result<Self, DecoderError> {
        #[cfg(unix)]
        {
            use std::io::SeekFrom;
            use std::os::unix::io::FromRawFd;
            use std::path::Path;
            use symphonia::core::codecs::{DecoderOptions, CODEC_TYPE_NULL};
            use symphonia::core::formats::FormatOptions;
            use symphonia::core::io::MediaSourceStream;
            use symphonia::core::meta::MetadataOptions;
            use symphonia::core::probe::Hint;

            if fd < 0 {
                return Err(DecoderError::OpenFailed {
                    msg: "Invalid file descriptor".to_string(),
                });
            }
            let mut file = unsafe { std::fs::File::from_raw_fd(fd) };
            let len = file.seek(SeekFrom::End(0)).ok();
            let _ = file.seek(SeekFrom::Start(0));

            let source = Box::new(FileMediaSource { file, len });
            let mss = MediaSourceStream::new(source, Default::default());

            let mut hint = Hint::new();
            if let Some(ext) = Path::new(&file_name_hint).extension().and_then(|e| e.to_str()) {
                hint.with_extension(ext);
            }

            let probed = symphonia::default::get_probe()
                .format(
                    &hint,
                    mss,
                    &FormatOptions::default(),
                    &MetadataOptions::default(),
                )
                .map_err(|e| DecoderError::OpenFailed {
                    msg: e.to_string(),
                })?;

            let format = probed.format;
            let track = format
                .tracks()
                .iter()
                .find(|t| t.codec_params.codec != CODEC_TYPE_NULL)
                .ok_or(DecoderError::NoAudioTrack)?;

            let track_id = track.id;
            let codec_params = track.codec_params.clone();
            let sample_rate = codec_params.sample_rate.unwrap_or(44_100);
            let channels = codec_params
                .channels
                .map(|c| c.count() as u16)
                .unwrap_or(2)
                .max(1);
            let time_base = codec_params.time_base;
            let duration_ms = match (codec_params.n_frames, time_base) {
                (Some(n_frames), Some(tb)) => {
                    let t = tb.calc_time(n_frames);
                    t.seconds * 1000 + ((t.frac * 1000.0) as u64)
                }
                (Some(n_frames), None) => (n_frames * 1000) / (sample_rate as u64).max(1),
                _ => 0,
            };

            let decoder = symphonia::default::get_codecs()
                .make(&codec_params, &DecoderOptions::default())
                .map_err(|e| DecoderError::DecodeFailed {
                    msg: e.to_string(),
                })?;

            Ok(Self {
                inner: Mutex::new(InnerDecoder {
                    format,
                    decoder,
                    track_id,
                    sample_rate,
                    channels,
                    duration_ms,
                    time_base,
                    position_ms: 0,
                    dsp: DspProcessor::new(sample_rate),
                    eof: false,
                    resample_pos: 0.0,
                    prev_l: 0.0,
                    prev_r: 0.0,
                    has_prev: false,
                    fade_pos: 0,
                    fade_total: (sample_rate * 35) / 1000,
                }),
            })
        }

        #[cfg(not(unix))]
        {
            let _ = (fd, file_name_hint);
            Err(DecoderError::OpenFailed {
                msg: "open_fd is only supported on Unix/Android".to_string(),
            })
        }
    }

    pub fn sample_rate(&self) -> u32 {
        self.inner.lock().map(|g| g.sample_rate).unwrap_or(44_100)
    }

    pub fn channels(&self) -> u16 {
        self.inner.lock().map(|g| g.channels).unwrap_or(2)
    }

    pub fn duration_ms(&self) -> u64 {
        self.inner.lock().map(|g| g.duration_ms).unwrap_or(0)
    }

    pub fn position_ms(&self) -> u64 {
        self.inner.lock().map(|g| g.position_ms).unwrap_or(0)
    }

    pub fn is_eof(&self) -> bool {
        self.inner.lock().map(|g| g.eof).unwrap_or(true)
    }

    pub fn trigger_micro_fade(&self, enabled: bool) {
        if let Ok(mut guard) = self.inner.lock() {
            if enabled {
                guard.fade_pos = 0;
                guard.fade_total = (guard.sample_rate * 35) / 1000;
            } else {
                guard.fade_total = 0;
            }
        }
    }

    pub fn read_pcm_bytes(&self, min_frames: u32) -> Vec<u8> {
        self.read_pcm_encoded(min_frames, OutputEncoding::Pcm16, 0, true)
    }

    /// Decodes audio packets, applies full DSP, optionally resamples to `target_sample_rate`
    /// (0 = native source rate), and encodes in `Pcm16`, `Pcm24Packed`, or `PcmFloat32`.
    pub fn read_pcm_encoded(
        &self,
        min_frames: u32,
        encoding: OutputEncoding,
        target_sample_rate: u32,
        micro_fade_in: bool,
    ) -> Vec<u8> {
        let Ok(mut guard) = self.inner.lock() else {
            return Vec::new();
        };
        if guard.eof {
            return Vec::new();
        }

        guard.dsp.sync_if_needed();
        let bytes_per_sample = match encoding {
            OutputEncoding::Pcm16 => 2usize,
            OutputEncoding::Pcm24Packed => 3usize,
            OutputEncoding::PcmFloat32 => 4usize,
        };
        let out_ch = guard.channels.min(2).max(1) as usize;
        let target_bytes = (min_frames as usize) * out_ch * bytes_per_sample;
        let mut out = Vec::<u8>::with_capacity(target_bytes + 1024);

        let src_rate = guard.sample_rate.max(8_000);
        let dst_rate = if target_sample_rate == 0 {
            src_rate
        } else {
            target_sample_rate.max(8_000)
        };
        let need_resample = dst_rate != src_rate;
        let step = (src_rate as f64) / (dst_rate as f64);

        loop {
            let packet = match guard.format.next_packet() {
                Ok(p) => p,
                Err(SymphoniaError::IoError(ref e))
                    if e.kind() == std::io::ErrorKind::UnexpectedEof =>
                {
                    guard.eof = true;
                    break;
                }
                Err(_) => {
                    guard.eof = true;
                    break;
                }
            };

            if packet.track_id() != guard.track_id {
                continue;
            }

            if let Some(tb) = guard.time_base {
                let t = tb.calc_time(packet.ts());
                guard.position_ms = t.seconds * 1000 + ((t.frac * 1000.0) as u64);
            }

            let decoded = match guard.decoder.decode(&packet) {
                Ok(d) => d,
                Err(SymphoniaError::DecodeError(_)) => continue,
                Err(_) => {
                    guard.eof = true;
                    break;
                }
            };

            let spec = *decoded.spec();
            let frames = decoded.frames();
            if frames == 0 {
                continue;
            }

            let mut sample_buf = SampleBuffer::<f32>::new(frames as u64, spec);
            sample_buf.copy_interleaved_ref(decoded);
            let samples = sample_buf.samples();
            let ch = spec.channels.count().max(1);
            let is_mono = ch == 1;

            let mut processed = Vec::<(f32, f32)>::with_capacity(frames);
            let mut sum_sq_l = 0.0_f32;
            let mut sum_sq_r = 0.0_f32;
            let mut mono_buf = Vec::<f32>::with_capacity(frames);

            if ch >= 2 {
                for frame in samples.chunks_exact(ch) {
                    let (mut l, mut r) = guard.dsp.process_stereo_frame(frame[0], frame[1]);
                    if micro_fade_in && guard.fade_pos < guard.fade_total && guard.fade_total > 0 {
                        let g = guard.fade_pos as f32 / guard.fade_total as f32;
                        l *= g;
                        r *= g;
                        guard.fade_pos += 1;
                    }
                    sum_sq_l += l * l;
                    sum_sq_r += r * r;
                    mono_buf.push(0.5 * (l + r));
                    processed.push((l, r));
                }
            } else {
                for &s in samples {
                    let (mut l, _) = guard.dsp.process_stereo_frame(s, s);
                    if micro_fade_in && guard.fade_pos < guard.fade_total && guard.fade_total > 0 {
                        let g = guard.fade_pos as f32 / guard.fade_total as f32;
                        l *= g;
                        guard.fade_pos += 1;
                    }
                    sum_sq_l += l * l;
                    sum_sq_r += l * l;
                    mono_buf.push(l);
                    processed.push((l, l));
                }
            }

            if !processed.is_empty() {
                let l_rms = (sum_sq_l / processed.len() as f32).sqrt();
                let r_rms = (sum_sq_r / processed.len() as f32).sqrt();
                push_meter_samples(&mono_buf, l_rms, r_rms, src_rate);
            }

            if !need_resample {
                for (l, r) in processed {
                    encode_stereo_sample(&mut out, l, r, encoding, is_mono);
                }
            } else if !processed.is_empty() {
                if !guard.has_prev {
                    guard.prev_l = processed[0].0;
                    guard.prev_r = processed[0].1;
                    guard.has_prev = true;
                    guard.resample_pos = 0.0;
                }
                let n = processed.len();
                let mut pos = guard.resample_pos;
                while pos < (n as f64) {
                    let (l, r) = if pos < 0.0 {
                        let frac = (pos + 1.0).clamp(0.0, 1.0) as f32;
                        (
                            guard.prev_l + (processed[0].0 - guard.prev_l) * frac,
                            guard.prev_r + (processed[0].1 - guard.prev_r) * frac,
                        )
                    } else {
                        let idx = (pos as usize).min(n - 1);
                        let next_idx = (idx + 1).min(n - 1);
                        let frac = (pos - idx as f64).clamp(0.0, 1.0) as f32;
                        let (l0, r0) = processed[idx];
                        let (l1, r1) = processed[next_idx];
                        (l0 + (l1 - l0) * frac, r0 + (r1 - r0) * frac)
                    };
                    encode_stereo_sample(&mut out, l, r, encoding, is_mono);
                    pos += step;
                }
                guard.resample_pos = pos - (n as f64);
                let last = processed[n - 1];
                guard.prev_l = last.0;
                guard.prev_r = last.1;
            }

            if out.len() >= target_bytes {
                break;
            }
        }

        out
    }

    pub fn seek_ms(&self, target_ms: u64) -> bool {
        let Ok(mut guard) = self.inner.lock() else {
            return false;
        };
        let secs = target_ms / 1000;
        let frac = ((target_ms % 1000) as f64) / 1000.0;
        let track_id = guard.track_id;
        let res = guard.format.seek(
            SeekMode::Accurate,
            SeekTo::Time {
                time: Time::new(secs, frac),
                track_id: Some(track_id),
            },
        );
        if res.is_ok() {
            guard.decoder.reset();
            guard.position_ms = target_ms;
            guard.eof = false;
            guard.resample_pos = 0.0;
            guard.has_prev = false;
            guard.fade_pos = 0;
            clear_meter();
            true
        } else {
            false
        }
    }
}
