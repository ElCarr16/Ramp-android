//! [ID] Modul parsing lirik (LRC, Enhanced LRC, teks polos), ekstraksi lirik tersemat via `lofty`, serta transliterasi offline bahasa Jepang ke Romaji menggunakan `lindera` (IPADIC) dan `wana_kana`.
//! [EN] Lyrics parsing (LRC, Enhanced LRC, plain text), embedded lyrics extraction via `lofty`, and offline Japanese-to-Romaji transliteration using `lindera` (IPADIC) and `wana_kana`.

use std::cmp::Ordering;
use wana_kana::ConvertJapanese;

/// [ID] Representasi satu baris lirik beserta timestamp sinkronisasi opsional.
/// [EN] Represents a single lyric line with an optional synchronization timestamp.
#[derive(Debug, Clone, uniffi::Record)]
pub struct LyricLine {
    /// [ID] Waktu kemunculan baris lirik dalam milidetik (`None` untuk lirik polos).
    /// [EN] Line display timestamp in milliseconds (`None` for unsynced plain lyrics).
    pub time_ms: Option<u64>,
    /// [ID] Teks lirik yang telah dibersihkan dari tag timestamp.
    /// [EN] Lyric text cleaned of timestamp tags.
    pub text: String,
}

/// [ID] Memeriksa apakah teks mengandung karakter Jepang (Hiragana, Katakana, atau Kanji CJK).
/// [EN] Checks whether the text contains Japanese characters (Hiragana, Katakana, or CJK Kanji).
pub fn contains_japanese(text: &str) -> bool {
    text.chars().any(|c| {
        matches!(
            c as u32,
            0x3040..=0x309F | 0x30A0..=0x30FF | 0x4E00..=0x9FFF | 0x3400..=0x4DBF
        )
    })
}

/// [ID] Menginisialisasi dan mengembalikan singleton segmenter morfologi `lindera` dengan kamus IPADIC tersemat.
/// [EN] Lazily initializes and returns the singleton `lindera` morphological segmenter backed by embedded IPADIC.
fn jp_segmenter() -> Option<&'static lindera::segmenter::Segmenter> {
    use lindera::dictionary::load_dictionary;
    use lindera::mode::Mode;
    use lindera::segmenter::Segmenter;
    use std::sync::OnceLock;

    static SEG: OnceLock<Option<Segmenter>> = OnceLock::new();
    SEG.get_or_init(|| {
        let dict = load_dictionary("embedded://ipadic").ok()?;
        Some(Segmenter::new(Mode::Normal, dict, None))
    })
    .as_ref()
}

/// [ID] Mengonversi bacaan Katakana ke Romaji alami dengan memperpanjang vokal sebelumnya pada tanda `ー`/`-`.
/// [EN] Converts Katakana readings to natural lowercase Romaji, elongating the preceding vowel for `ー`/`-`.
fn katakana_to_natural_romaji(katakana: &str) -> String {
    let hira = katakana.to_hiragana();
    let raw = hira.to_romaji();
    let mut out = String::with_capacity(raw.len());
    let mut prev_vowel: Option<char> = None;
    for ch in raw.chars() {
        if ch == 'ー' || ch == '-' {
            if let Some(v) = prev_vowel {
                out.push(v);
                continue;
            }
        }
        let lc = ch.to_ascii_lowercase();
        if matches!(lc, 'a' | 'i' | 'u' | 'e' | 'o') {
            prev_vowel = Some(lc);
        } else if !lc.is_ascii_alphabetic() {
            prev_vowel = None;
        }
        out.push(lc);
    }
    out
}

/// [ID] Konverter offline bahasa Jepang (Kanji + Hiragana + Katakana) ke Romaji menggunakan IPADIC (`lindera`) dan `wana_kana`.
/// [EN] Offline Japanese (Kanji + Hiragana + Katakana) to Romaji converter using IPADIC (`lindera`) and `wana_kana`.
#[uniffi::export]
pub fn kana_to_romaji(text: String) -> Option<String> {
    use std::borrow::Cow;
    let trimmed = text.trim();
    if trimmed.is_empty() || !contains_japanese(trimmed) {
        return None;
    }

    // ID: Fallback langsung ke wana_kana bila kamus/segmenter lindera gagal dimuat. | EN: Fall back directly to wana_kana if the lindera segmenter fails to load.
    let Some(seg) = jp_segmenter() else {
        return Some(trimmed.to_romaji().to_lowercase());
    };
    let Ok(mut tokens) = seg.segment(Cow::Borrowed(trimmed)) else {
        return Some(trimmed.to_romaji().to_lowercase());
    };

    let mut out = String::new();
    let mut prev_is_punct_or_open = true;

    for token in tokens.iter_mut() {
        let surface = token.surface.to_string();
        if surface.trim().is_empty() {
            continue;
        }
        let details = token.details();
        let pos = details.first().copied().unwrap_or("");
        let sub_pos = details.get(1).copied().unwrap_or("");

        // ID: Tangani pelafalan partikel ("は"->"wa", "へ"->"e"), lalu gunakan kolom bacaan Katakana IPADIC (indeks 7). | EN: Handle grammatical particle readings ("は"->"wa", "へ"->"e"), then use IPADIC Katakana reading (index 7).
        let piece = if pos == "助詞" && surface == "は" {
            "wa".to_string()
        } else if pos == "助詞" && surface == "へ" {
            "e".to_string()
        } else if let Some(katakana) = details.get(7).copied().filter(|r| !r.is_empty() && *r != "*") {
            katakana_to_natural_romaji(katakana)
        } else if contains_japanese(&surface) {
            katakana_to_natural_romaji(&surface)
        } else {
            surface.clone()
        };

        // ID: Atur spasi antar token berdasarkan tanda baca dan kelas morfologi (aux/suffix/て/で menempel). | EN: Control word spacing using punctuation and morphological POS rules (aux/suffix/て/で attach to previous token).
        let is_close_punct = matches!(
            piece.as_str(),
            "," | "." | "!" | "?" | "。" | "、" | ")" | "]" | "」" | "』" | ":" | ";" | "~" | "…"
        );
        let is_open_punct = matches!(piece.as_str(), "(" | "[" | "「" | "『");
        let attach_to_prev = pos == "助動詞"
            || sub_pos == "接尾"
            || (pos == "助詞" && sub_pos == "接続助詞" && matches!(surface.as_str(), "て" | "で"));

        if !out.is_empty() && !prev_is_punct_or_open && !is_close_punct && !attach_to_prev {
            out.push(' ');
        }
        out.push_str(&piece);
        prev_is_punct_or_open = is_open_punct;
    }

    if out.is_empty() {
        Some(trimmed.to_romaji().to_lowercase())
    } else {
        Some(out)
    }
}

/// [ID] Struktur hasil lirik lengkap yang dikembalikan ke UI Android.
/// [EN] Complete parsed lyrics structure returned to the Android UI.
#[derive(Debug, Clone, Default, uniffi::Record)]
pub struct LyricsData {
    /// [ID] Daftar baris lirik (terurut kronologis apabila `is_synced == true`).
    /// [EN] List of lyric lines (chronologically sorted when `is_synced == true`).
    pub lines: Vec<LyricLine>,
    /// [ID] Menandakan apakah lirik memiliki timestamp sinkronisasi.
    /// [EN] Indicates whether the lyrics contain synchronization timestamps.
    pub is_synced: bool,
    /// [ID] Label sumber lirik (mis. `"Embedded Tag (Synced)"`).
    /// [EN] Human-readable lyrics source label (e.g. `"Embedded Tag (Synced)"`).
    pub source_label: String,
}

/// [ID] Mem-parsing teks lirik mentah (LRC tersinkronisasi, Enhanced LRC, atau teks polos) termasuk multi-timestamp, `[offset:ms]`, dan pembersihan BOM.
/// [EN] Parses raw lyrics text (synced LRC, Enhanced LRC, or plain text), supporting multi-timestamps, `[offset:ms]`, and UTF-8 BOM stripping.
#[uniffi::export]
pub fn parse_lyrics_text(raw: String, source: String) -> LyricsData {
    let mut synced_lines: Vec<LyricLine> = Vec::new();
    let mut plain_lines: Vec<LyricLine> = Vec::new();
    let mut offset_sec: f32 = 0.0;

    // ID: Bersihkan UTF-8 BOM di awal file bila ada. | EN: Strip leading UTF-8 BOM if present.
    let cleaned_raw = raw.strip_prefix('\u{feff}').unwrap_or(&raw);

    for raw_line in cleaned_raw.lines() {
        let trimmed = raw_line.trim().trim_start_matches('\u{feff}');
        if trimmed.is_empty() {
            continue;
        }

        // ID: Ekstrak seluruh tag `[...]` di awal baris (timestamp LRC atau directive `[offset:]`). | EN: Extract all leading `[...]` tags (LRC timestamps or `[offset:]` directives).
        let mut rest = trimmed;
        let mut timestamps = Vec::new();
        while rest.starts_with('[') {
            if let Some(close_idx) = rest.find(']') {
                let tag_body = rest[1..close_idx].trim();
                if let Some(sec) = parse_lrc_timestamp(tag_body) {
                    timestamps.push(sec);
                    rest = rest[close_idx + 1..].trim_start();
                    continue;
                } else {
                    if let Some(off_val) = tag_body
                        .strip_prefix("offset:")
                        .or_else(|| tag_body.strip_prefix("OFFSET:"))
                    {
                        if let Ok(ms) = off_val.trim().parse::<f32>() {
                            offset_sec = ms / 1000.0;
                        }
                    }
                    rest = rest[close_idx + 1..].trim_start();
                    if rest.is_empty() {
                        timestamps.clear();
                        break;
                    }
                    continue;
                }
            } else {
                break;
            }
        }

        // ID: Hapus timestamp inline `<mm:ss.xx>` dan pisahkan baris tersinkronisasi vs polos. | EN: Strip inline `<mm:ss.xx>` timestamps and collect synced vs plain lines.
        let clean_text = strip_inline_timestamps(rest.trim());
        if !timestamps.is_empty() {
            for t in timestamps {
                let adjusted = (t - offset_sec).max(0.0);
                synced_lines.push(LyricLine {
                    time_ms: Some((adjusted * 1000.0).round() as u64),
                    // ID: Baris ber-timestamp kosong direpresentasikan sebagai jeda instrumental. | EN: Empty timestamped lines are rendered as an instrumental break marker.
                    text: if clean_text.is_empty() {
                        "• • •".to_string()
                    } else {
                        clean_text.clone()
                    },
                });
            }
        } else if !clean_text.is_empty() {
            plain_lines.push(LyricLine {
                time_ms: None,
                text: clean_text,
            });
        }
    }

    // ID: Prioritaskan lirik tersinkronisasi bila minimal satu baris ber-timestamp ditemukan. | EN: Prefer synced lyrics if at least one timestamped line was parsed.
    if !synced_lines.is_empty() {
        synced_lines.sort_by(|a, b| {
            a.time_ms
                .unwrap_or(0)
                .cmp(&b.time_ms.unwrap_or(0))
                .then(Ordering::Equal)
        });
        LyricsData {
            lines: synced_lines,
            is_synced: true,
            source_label: format!("{source} (Synced)"),
        }
    } else {
        LyricsData {
            lines: plain_lines,
            is_synced: false,
            source_label: format!("{source} (Text)"),
        }
    }
}

/// [ID] Mengekstrak lirik tersemat pada tag file audio dari detached Android `fd`, memprioritaskan lirik tersinkronisasi dibanding teks polos.
/// [EN] Extracts embedded lyrics from audio file tags via a detached Android `fd`, prioritizing synced lyrics over plain text.
#[uniffi::export]
pub fn extract_embedded_lyrics_from_fd(fd: i32, file_name: String) -> LyricsData {
    #[cfg(unix)]
    {
        use lofty::file::FileType;
        use lofty::prelude::{ItemKey, TaggedFileExt};
        use lofty::probe::Probe;
        use std::fs::File;
        use std::io::{BufReader, Seek, SeekFrom};
        use std::os::unix::io::FromRawFd;
        use std::path::Path;

        if fd < 0 {
            return LyricsData::default();
        }
        let mut file = unsafe { File::from_raw_fd(fd) };
        let _ = file.seek(SeekFrom::Start(0));

        // ID: Deteksi tipe file via magic bytes atau fallback ekstensi file. | EN: Probe container format via magic bytes or file extension fallback.
        let ext = Path::new(&file_name)
            .extension()
            .and_then(|e| e.to_str())
            .unwrap_or("");
        let probe = Probe::new(BufReader::new(file));
        let probed = match probe.guess_file_type() {
            Ok(p) if p.file_type().is_some() => Some(p),
            Ok(p) => {
                let ft = match ext.to_lowercase().as_str() {
                    "mp3" => Some(FileType::Mpeg),
                    "flac" => Some(FileType::Flac),
                    "wav" => Some(FileType::Wav),
                    "ogg" | "oga" => Some(FileType::Vorbis),
                    "opus" => Some(FileType::Opus),
                    "m4a" | "mp4" | "aac" => Some(FileType::Mp4),
                    "aiff" | "aif" => Some(FileType::Aiff),
                    _ => None,
                };
                ft.map(|t| p.set_file_type(t))
            }
            Err(_) => None,
        };

        let Some(probed) = probed else {
            return LyricsData::default();
        };
        let Ok(tagged) = probed.read() else {
            return LyricsData::default();
        };

        // ID: Telusuri semua tag; segera kembalikan lirik tersinkronisasi atau simpan kandidat teks polos terbaik. | EN: Scan all tags; return immediately on synced lyrics or keep the best plain-text fallback.
        let mut best_plain: Option<LyricsData> = None;
        for tag in tagged.tags() {
            if let Some(text) = tag.get_string(&ItemKey::Lyrics) {
                let parsed = parse_lyrics_text(text.to_string(), "Embedded Tag".to_string());
                if parsed.is_synced {
                    return parsed;
                }
                if !parsed.lines.is_empty() && best_plain.is_none() {
                    best_plain = Some(parsed);
                }
            }
            for item in tag.items() {
                let is_lyric_key = match item.key() {
                    ItemKey::Lyrics => true,
                    ItemKey::Unknown(k) => {
                        let up = k.to_ascii_uppercase();
                        up.contains("LYRIC") || up == "LRC"
                    }
                    _ => false,
                };
                if is_lyric_key {
                    if let Some(text) = item.value().text() {
                        let parsed = parse_lyrics_text(text.to_string(), "Embedded Tag".to_string());
                        if parsed.is_synced {
                            return parsed;
                        }
                        if !parsed.lines.is_empty() && best_plain.is_none() {
                            best_plain = Some(parsed);
                        }
                    }
                }
            }
        }
        best_plain.unwrap_or_default()
    }

    #[cfg(not(unix))]
    {
        let _ = (fd, file_name);
        LyricsData::default()
    }
}

/// [ID] Menghapus token timestamp inline Enhanced LRC (`<mm:ss.xx>`) sambil mempertahankan tag `<...>` non-timestamp.
/// [EN] Strips Enhanced LRC inline timestamp tokens (`<mm:ss.xx>`) while preserving non-timestamp `<...>` text.
fn strip_inline_timestamps(s: &str) -> String {
    if !s.contains('<') {
        return s.to_string();
    }
    let mut out = String::with_capacity(s.len());
    let mut chars = s.chars().peekable();
    while let Some(c) = chars.next() {
        if c == '<' {
            let mut buf = String::new();
            let mut closed = false;
            for inner in chars.by_ref() {
                if inner == '>' {
                    closed = true;
                    break;
                }
                buf.push(inner);
            }
            // ID: Pertahankan isi asli bila kurung tidak tertutup atau bukan timestamp LRC valid. | EN: Preserve original text if unclosed or not a valid LRC timestamp.
            if !closed || parse_lrc_timestamp(&buf).is_none() {
                out.push('<');
                out.push_str(&buf);
                if closed {
                    out.push('>');
                }
            }
        } else {
            out.push(c);
        }
    }
    out.trim().to_string()
}

/// [ID] Mem-parsing string timestamp LRC (`mm:ss.xx`, `mm:ss,xx`, atau `mm:ss:xx`/`mm:ss:xxx`) ke satuan detik `f32`.
/// [EN] Parses an LRC timestamp string (`mm:ss.xx`, `mm:ss,xx`, or `mm:ss:xx`/`mm:ss:xxx`) into seconds (`f32`).
fn parse_lrc_timestamp(tag: &str) -> Option<f32> {
    let parts: Vec<&str> = tag.split(':').collect();
    match parts.len() {
        2 => {
            let mins: f32 = parts[0].trim().parse().ok()?;
            let secs: f32 = parts[1].trim().replace(',', ".").parse().ok()?;
            if mins >= 0.0 && secs >= 0.0 {
                Some(mins * 60.0 + secs)
            } else {
                None
            }
        }
        3 => {
            let mins: f32 = parts[0].trim().parse().ok()?;
            let secs: f32 = parts[1].trim().parse().ok()?;
            let frac_str = parts[2].trim();
            let frac_val: f32 = frac_str.parse().ok()?;
            let divisor = if frac_str.len() >= 3 { 1000.0 } else { 100.0 };
            if mins >= 0.0 && secs >= 0.0 {
                Some(mins * 60.0 + secs + frac_val / divisor)
            } else {
                None
            }
        }
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_synced_lrc_and_enhanced_tags() {
        let raw = "[00:12.50]First <00:12.80>line\n[00:05.00]Intro\n[offset:500]\n[00:20.00]Offset line";
        let data = parse_lyrics_text(raw.to_string(), "Test".to_string());
        assert!(data.is_synced);
        assert_eq!(data.lines.len(), 3);
        assert_eq!(data.lines[0].text, "Intro");
        assert_eq!(data.lines[0].time_ms, Some(5000));
        assert_eq!(data.lines[1].text, "First line");
        assert_eq!(data.lines[2].time_ms, Some(19500));
        assert_eq!(kana_to_romaji("さくら".to_string()).as_deref(), Some("sakura"));
        assert_eq!(kana_to_romaji("桜が咲く".to_string()).as_deref(), Some("sakura ga saku"));
        assert!(kana_to_romaji("Hello world".to_string()).is_none());
    }
}
