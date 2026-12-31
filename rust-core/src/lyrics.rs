use std::cmp::Ordering;
use wana_kana::ConvertJapanese;

#[derive(Debug, Clone, uniffi::Record)]
pub struct LyricLine {
    pub time_ms: Option<u64>,
    pub text: String,
}

pub fn contains_japanese(text: &str) -> bool {
    text.chars().any(|c| {
        matches!(
            c as u32,
            0x3040..=0x309F | 0x30A0..=0x30FF | 0x4E00..=0x9FFF | 0x3400..=0x4DBF
        )
    })
}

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

/// Offline Japanese (Kanji + Hiragana + Katakana) -> Romaji converter using IPADIC + wana_kana.
#[uniffi::export]
pub fn kana_to_romaji(text: String) -> Option<String> {
    use std::borrow::Cow;
    let trimmed = text.trim();
    if trimmed.is_empty() || !contains_japanese(trimmed) {
        return None;
    }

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

#[derive(Debug, Clone, Default, uniffi::Record)]
pub struct LyricsData {
    pub lines: Vec<LyricLine>,
    pub is_synced: bool,
    pub source_label: String,
}

#[uniffi::export]
pub fn parse_lyrics_text(raw: String, source: String) -> LyricsData {
    let mut synced_lines: Vec<LyricLine> = Vec::new();
    let mut plain_lines: Vec<LyricLine> = Vec::new();
    let mut offset_sec: f32 = 0.0;

    let cleaned_raw = raw.strip_prefix('\u{feff}').unwrap_or(&raw);

    for raw_line in cleaned_raw.lines() {
        let trimmed = raw_line.trim().trim_start_matches('\u{feff}');
        if trimmed.is_empty() {
            continue;
        }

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

        let clean_text = strip_inline_timestamps(rest.trim());
        if !timestamps.is_empty() {
            for t in timestamps {
                let adjusted = (t - offset_sec).max(0.0);
                synced_lines.push(LyricLine {
                    time_ms: Some((adjusted * 1000.0).round() as u64),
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
