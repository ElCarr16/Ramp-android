//! [ID] Modul ekstraksi metadata audio, cover art tersemat, dan klasifikasi tingkat kualitas audio berbasis `lofty`.
//! [EN] Audio metadata extraction, embedded cover art retrieval, and quality tier classification module powered by `lofty`.

#[cfg(unix)]
use lofty::config::ParseOptions;
#[cfg(unix)]
use lofty::file::FileType;
#[cfg(unix)]
use lofty::prelude::{Accessor, AudioFile, ItemKey, TaggedFileExt};
#[cfg(unix)]
use lofty::probe::Probe;
#[cfg(unix)]
use std::io::{BufReader, Read, Seek};
#[cfg(unix)]
use std::path::Path;

/// [ID] Tingkat klasifikasi kualitas audio yang diselaraskan dengan aturan RAMP Desktop.
/// [EN] Audio quality classification tier aligned with RAMP Desktop rules.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, uniffi::Enum)]
pub enum QualityTier {
    /// [ID] Audio terkompresi standar (lossy bitrate rendah/menengah).
    /// [EN] Standard compressed audio (low/medium bitrate lossy).
    Standard = 0,
    /// [ID] Audio lossy berkualitas tinggi (>=256 kbps atau sample rate >=48 kHz).
    /// [EN] High-quality lossy audio (>=256 kbps or >=48 kHz sample rate).
    HighQuality = 1,
    /// [ID] Audio lossless kualitas CD (16-bit / 44.1 kHz).
    /// [EN] CD-quality lossless audio (16-bit / 44.1 kHz).
    Lossless = 2,
    /// [ID] Audio lossless resolusi tinggi (>44.1 kHz atau kedalaman bit >=24-bit).
    /// [EN] High-resolution lossless audio (>44.1 kHz or >=24-bit depth).
    HiRes = 3,
}

/// [ID] Struktur metadata lengkap sebuah track audio yang diekspos ke Kotlin melalui UniFFI.
/// [EN] Complete track metadata record exported to Kotlin via UniFFI.
#[derive(Debug, Clone, uniffi::Record)]
pub struct TrackMetadata {
    /// [ID] URI dokumen Android (SAF / MediaStore) milik file audio.
    /// [EN] Android document URI (SAF / MediaStore) of the audio file.
    pub uri: String,
    /// [ID] Nama file lengkap beserta ekstensi.
    /// [EN] Full file name including extension.
    pub file_name: String,
    /// [ID] Nama folder induk tempat file berada.
    /// [EN] Parent folder name containing the file.
    pub folder_name: String,
    /// [ID] Judul lagu (fallback ke nama file tanpa ekstensi jika tag kosong).
    /// [EN] Track title (falls back to file stem if tag is absent).
    pub title: String,
    /// [ID] Nama artis.
    /// [EN] Artist name.
    pub artist: String,
    /// [ID] Nama album.
    /// [EN] Album name.
    pub album: String,
    /// [ID] Genre musik.
    /// [EN] Music genre.
    pub genre: String,
    /// [ID] Tahun rilis opsional.
    /// [EN] Optional release year.
    pub year: Option<u32>,
    /// [ID] Nomor urut track dalam album.
    /// [EN] Track number within the album.
    pub track_number: Option<u32>,
    /// [ID] Durasi audio dalam milidetik.
    /// [EN] Audio duration in milliseconds.
    pub duration_ms: u64,
    /// [ID] Label format/ekstensi audio dalam huruf kapital (mis. `"FLAC"`, `"MP3"`).
    /// [EN] Uppercase audio format/extension label (e.g. `"FLAC"`, `"MP3"`).
    pub format_audio: String,
    /// [ID] Sample rate stream dalam Hz (mis. `44100`, `96000`).
    /// [EN] Stream sample rate in Hz (e.g. `44100`, `96000`).
    pub sample_rate: Option<u32>,
    /// [ID] Kedalaman bit per sampel (mis. `16`, `24`).
    /// [EN] Bit depth per sample (e.g. `16`, `24`).
    pub bit_depth: Option<u8>,
    /// [ID] Bitrate audio dalam kbps.
    /// [EN] Audio bitrate in kbps.
    pub bitrate: Option<u32>,
    /// [ID] Jumlah kanal audio.
    /// [EN] Audio channel count.
    pub channels: Option<u8>,
    /// [ID] Ukuran fisik file dalam byte.
    /// [EN] Physical file size in bytes.
    pub file_size: u64,
    /// [ID] Kategori kualitas audio hasil klasifikasi [`classify_quality`].
    /// [EN] Audio quality category computed by [`classify_quality`].
    pub quality_tier: QualityTier,
    /// [ID] Nilai tag `REPLAYGAIN_TRACK_GAIN` dalam dB jika tersedia.
    /// [EN] Parsed `REPLAYGAIN_TRACK_GAIN` tag value in dB, if present.
    pub rg_track_gain_db: Option<f32>,
    /// [ID] Nilai tag `REPLAYGAIN_ALBUM_GAIN` dalam dB jika tersedia.
    /// [EN] Parsed `REPLAYGAIN_ALBUM_GAIN` tag value in dB, if present.
    pub rg_album_gain_db: Option<f32>,
}

/// [ID] Mem-parsing string nilai ReplayGain (mis. `"-6.42 dB"`) menjadi angka `f32` berhingga.
/// [EN] Parses a ReplayGain string (e.g. `"-6.42 dB"`) into a finite `f32` value.
#[cfg(unix)]
fn parse_rg_db(raw: &str) -> Option<f32> {
    let cleaned = raw
        .trim()
        .trim_end_matches("dB")
        .trim_end_matches("DB")
        .trim();
    cleaned.parse::<f32>().ok().filter(|v| v.is_finite())
}

/// [ID] Mengklasifikasikan tingkat kualitas audio ([`QualityTier`]) mengikuti aturan RAMP Desktop.
/// [EN] Classifies audio quality tier ([`QualityTier`]) using the same rules as RAMP Desktop.
#[uniffi::export]
pub fn classify_quality(
    format_audio: &str,
    sample_rate: Option<u32>,
    bit_depth: Option<u8>,
    bitrate: Option<u32>,
) -> QualityTier {
    let fmt = format_audio.trim().to_uppercase();
    // ID: Deteksi format lossless murni serta kontainer M4A/ALAC ber-bitrate tinggi. | EN: Identify pure lossless formats as well as high-bitrate M4A/ALAC containers.
    let is_lossless = matches!(fmt.as_str(), "FLAC" | "WAV" | "AIFF" | "ALAC" | "DSF" | "DFF")
        || (fmt == "M4A" && bit_depth.unwrap_or(0) >= 16 && bitrate.unwrap_or(0) >= 450);

    if is_lossless {
        if sample_rate.unwrap_or(0) > 44_100 || bit_depth.unwrap_or(0) >= 24 {
            QualityTier::HiRes
        } else {
            QualityTier::Lossless
        }
    } else if bitrate.unwrap_or(0) >= 256 || sample_rate.unwrap_or(0) >= 48_000 {
        QualityTier::HighQuality
    } else {
        QualityTier::Standard
    }
}

/// [ID] Memetakan ekstensi file ke [`lofty::file::FileType`] sebagai fallback saat deteksi magic bytes gagal.
/// [EN] Maps a file extension to [`lofty::file::FileType`] as a fallback when magic-byte probing fails.
#[cfg(unix)]
fn file_type_from_ext(ext: &str) -> Option<FileType> {
    match ext.to_lowercase().as_str() {
        "mp3" => Some(FileType::Mpeg),
        "flac" => Some(FileType::Flac),
        "wav" => Some(FileType::Wav),
        "ogg" | "oga" => Some(FileType::Vorbis),
        "opus" => Some(FileType::Opus),
        "m4a" | "mp4" | "aac" => Some(FileType::Mp4),
        "aiff" | "aif" => Some(FileType::Aiff),
        _ => None,
    }
}

/// [ID] Mengekstrak [`TrackMetadata`] dari reader generik via `lofty` tanpa memuat cover art agar pemindaian pustaka cepat.
/// [EN] Extracts [`TrackMetadata`] from a generic reader via `lofty` with cover art skipped for fast library scanning.
#[cfg(unix)]
fn extract_from_reader<R: Read + Seek>(
    reader: R,
    file_name: &str,
    folder_name: &str,
    uri: &str,
    file_size: u64,
) -> TrackMetadata {
    let path_hint = Path::new(file_name);
    let stem = path_hint
        .file_stem()
        .and_then(|s| s.to_str())
        .filter(|s| !s.trim().is_empty())
        .unwrap_or("Unknown")
        .to_string();
    let ext = path_hint
        .extension()
        .and_then(|e| e.to_str())
        .unwrap_or("");
    let format_audio = if ext.is_empty() {
        "AUDIO".to_string()
    } else {
        ext.to_uppercase()
    };

    let mut title = stem;
    let mut artist = "Unknown Artist".to_string();
    let mut album = "Unknown Album".to_string();
    let mut genre = "Unknown Genre".to_string();
    let mut year = None;
    let mut track_number = None;
    let mut duration_ms = 0u64;
    let mut sample_rate = None;
    let mut bit_depth = None;
    let mut bitrate = None;
    let mut channels = None;
    let mut rg_track_gain_db = None;
    let mut rg_album_gain_db = None;

    // ID: Deteksi format file via magic bytes terlebih dahulu, lalu fallback ke ekstensi. | EN: Probe container type via magic bytes first, falling back to file extension.
    let probe = Probe::new(BufReader::new(reader));
    let probed = match probe.guess_file_type() {
        Ok(p) if p.file_type().is_some() => Some(p),
        Ok(p) => file_type_from_ext(ext).map(|ft| p.set_file_type(ft)),
        Err(_) => None,
    };

    if let Some(p) = probed {
        // ID: Lewati parsing cover art agar ekstraksi metadata ringan dan hemat memori. | EN: Skip cover art parsing to keep metadata extraction fast and memory-light.
        let parse_opts = ParseOptions::new().read_cover_art(false);
        if let Ok(tagged_file) = p.options(parse_opts).read() {
            let props = tagged_file.properties();
            duration_ms = props.duration().as_millis() as u64;
            sample_rate = props.sample_rate();
            bit_depth = props.bit_depth();
            bitrate = props.audio_bitrate().or_else(|| props.overall_bitrate());
            channels = props.channels();

            // ID: Baca tag utama (atau tag pertama yang tersedia) untuk metadata deskriptif. | EN: Read primary tag (or first available tag) for descriptive metadata.
            if let Some(tag) = tagged_file.primary_tag().or_else(|| tagged_file.first_tag()) {
                if let Some(t) = tag.title() {
                    if !t.trim().is_empty() {
                        title = t.into_owned();
                    }
                }
                if let Some(a) = tag.artist() {
                    if !a.trim().is_empty() {
                        artist = a.into_owned();
                    }
                }
                if let Some(alb) = tag.album() {
                    if !alb.trim().is_empty() {
                        album = alb.into_owned();
                    }
                }
                if let Some(g) = tag.genre() {
                    if !g.trim().is_empty() {
                        genre = g.into_owned();
                    }
                }
                year = tag.year();
                track_number = tag.track();

                // ID: Pindai item tag kustom untuk mengekstrak ReplayGain Track & Album. | EN: Scan custom tag items to extract ReplayGain Track & Album gains.
                for item in tag.items() {
                    if let ItemKey::Unknown(k) = item.key() {
                        let up = k.to_ascii_uppercase();
                        if up == "REPLAYGAIN_TRACK_GAIN" {
                            if let Some(val) = item.value().text().and_then(parse_rg_db) {
                                rg_track_gain_db = Some(val);
                            }
                        } else if up == "REPLAYGAIN_ALBUM_GAIN" {
                            if let Some(val) = item.value().text().and_then(parse_rg_db) {
                                rg_album_gain_db = Some(val);
                            }
                        }
                    }
                }
            }
        }
    }

    let quality_tier = classify_quality(&format_audio, sample_rate, bit_depth, bitrate);

    TrackMetadata {
        uri: uri.to_string(),
        file_name: file_name.to_string(),
        folder_name: folder_name.to_string(),
        title,
        artist,
        album,
        genre,
        year,
        track_number,
        duration_ms,
        format_audio,
        sample_rate,
        bit_depth,
        bitrate,
        channels,
        file_size,
        quality_tier,
        rg_track_gain_db,
        rg_album_gain_db,
    }
}

/// [ID] Mengekstrak metadata audio dari detached Android file descriptor (`ParcelFileDescriptor.detachFd()`); Rust mengambil kepemilikan `fd` dan menutupnya otomatis.
/// [EN] Extracts audio metadata from a detached Android file descriptor (`ParcelFileDescriptor.detachFd()`); Rust takes ownership of `fd` and closes it automatically.
#[uniffi::export]
pub fn extract_metadata_from_fd(
    fd: i32,
    file_name: String,
    folder_name: String,
    uri: String,
) -> TrackMetadata {
    #[cfg(unix)]
    {
        use std::fs::File;
        use std::io::SeekFrom;
        use std::os::unix::io::FromRawFd;
        if fd < 0 {
            return extract_from_reader(
                std::io::Cursor::new(Vec::<u8>::new()),
                &file_name,
                &folder_name,
                &uri,
                0,
            );
        }
        // ID: Bungkus raw fd menjadi File, baca ukuran file, lalu kembalikan ke offset 0. | EN: Wrap raw fd into File, read byte size, and rewind to offset 0.
        let mut file = unsafe { File::from_raw_fd(fd) };
        let file_size = file.seek(SeekFrom::End(0)).unwrap_or(0);
        let _ = file.seek(SeekFrom::Start(0));
        extract_from_reader(file, &file_name, &folder_name, &uri, file_size)
    }

    #[cfg(not(unix))]
    {
        let _ = (fd, file_name, folder_name, uri);
        TrackMetadata {
            uri: String::new(),
            file_name: String::new(),
            folder_name: String::new(),
            title: "Unsupported".to_string(),
            artist: "Unknown Artist".to_string(),
            album: "Unknown Album".to_string(),
            genre: "Unknown Genre".to_string(),
            year: None,
            track_number: None,
            duration_ms: 0,
            format_audio: "AUDIO".to_string(),
            sample_rate: None,
            bit_depth: None,
            bitrate: None,
            channels: None,
            file_size: 0,
            quality_tier: QualityTier::Standard,
            rg_track_gain_db: None,
            rg_album_gain_db: None,
        }
    }
}

/// [ID] Mengekstrak byte gambar cover art album yang tersemat di dalam file audio dari detached Android file descriptor (`fd`).
/// [EN] Extracts embedded album cover art bytes from a detached Android file descriptor (`fd`).
#[uniffi::export]
pub fn extract_cover_art_from_fd(fd: i32, file_name: String) -> Option<Vec<u8>> {
    #[cfg(unix)]
    {
        use std::fs::File;
        use std::io::SeekFrom;
        use std::os::unix::io::FromRawFd;
        if fd < 0 {
            return None;
        }
        let mut file = unsafe { File::from_raw_fd(fd) };
        let _ = file.seek(SeekFrom::Start(0));
        let ext = Path::new(&file_name)
            .extension()
            .and_then(|e| e.to_str())
            .unwrap_or("");
        // ID: Deteksi tipe file via magic bytes atau fallback ekstensi, lalu ambil gambar pertama pada tag. | EN: Probe file type via magic bytes or extension fallback, then return the first embedded picture.
        let probe = Probe::new(BufReader::new(file));
        let probed = match probe.guess_file_type() {
            Ok(p) if p.file_type().is_some() => p,
            Ok(p) => match file_type_from_ext(ext) {
                Some(ft) => p.set_file_type(ft),
                None => return None,
            },
            Err(_) => return None,
        };
        let tagged = probed.read().ok()?;
        let tag = tagged.primary_tag().or_else(|| tagged.first_tag())?;
        tag.pictures().first().map(|pic| pic.data().to_vec())
    }

    #[cfg(not(unix))]
    {
        let _ = (fd, file_name);
        None
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn quality_classification_matches_desktop_rules() {
        assert_eq!(
            classify_quality("FLAC", Some(96_000), Some(24), Some(2800)),
            QualityTier::HiRes
        );
        assert_eq!(
            classify_quality("FLAC", Some(44_100), Some(16), Some(900)),
            QualityTier::Lossless
        );
        assert_eq!(
            classify_quality("MP3", Some(44_100), None, Some(320)),
            QualityTier::HighQuality
        );
        assert_eq!(
            classify_quality("MP3", Some(44_100), None, Some(128)),
            QualityTier::Standard
        );
    }
}
