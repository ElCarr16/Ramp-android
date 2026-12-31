//! [ID] Modul impor, ekspor, dan pencocokan playlist lintas-platform (`.ramp.json` & `.m3u8`/`.m3u`) antara RAMP Desktop dan Android dengan algoritma pencocokan 5-tier.
//! [EN] Cross-platform playlist import, export, and matching module (`.ramp.json` & `.m3u8`/`.m3u`) between RAMP Desktop and Android using a 5-tier matcher.

use crate::metadata::TrackMetadata;
use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};
use std::path::Path;

/// [ID] Representasi internal satu entri lagu pada playlist portabel (`.ramp.json` atau hasil parsing M3U).
/// [EN] Internal representation of a single track entry in a portable playlist (`.ramp.json` or parsed M3U).
#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(default)]
struct PortableEntry {
    path: String,
    file_name: String,
    file_stem: String,
    parent_folder: String,
    judul: String,
    artis: String,
    album: String,
    durasi_secs: u64,
}

/// [ID] Struktur payload JSON portabel untuk serialisasi/deserialisasi playlist RAMP.
/// [EN] Portable JSON payload schema for serializing and deserializing RAMP playlists.
#[derive(Debug, Clone, Serialize, Deserialize)]
struct PortableJsonPlaylist {
    format: String,
    version: u32,
    name: String,
    entries: Vec<PortableEntry>,
}

/// [ID] Ringkasan hasil impor dan pencocokan playlist yang dikembalikan ke Kotlin via UniFFI.
/// [EN] Summary of playlist import and matching results returned to Kotlin via UniFFI.
#[derive(Debug, Clone, uniffi::Record)]
pub struct ImportedPlaylistResult {
    /// [ID] Nama playlist hasil parsing atau fallback dari nama file.
    /// [EN] Parsed playlist name or fallback derived from the file name.
    pub name: String,
    /// [ID] Daftar URI track lokal Android yang berhasil dicocokkan (sudah dideduplikasi).
    /// [EN] Deduplicated list of matched local Android track URIs.
    pub matched_uris: Vec<String>,
    /// [ID] Jumlah total entri yang ditemukan pada file playlist sumber.
    /// [EN] Total number of entries parsed from the source playlist file.
    pub total_entries: u32,
    /// [ID] Jumlah entri yang berhasil dipetakan ke pustaka musik lokal.
    /// [EN] Number of entries successfully matched to the local music library.
    pub matched_count: u32,
}

/// [ID] Menormalisasi string untuk pencocokan case-insensitive tanpa spasi tepi.
/// [EN] Normalizes a string for case-insensitive matching with surrounding whitespace trimmed.
fn norm(s: &str) -> String {
    s.trim().to_lowercase()
}

/// [ID] Mengekstrak nama file tanpa ekstensi (`file_stem`) dalam huruf kecil, mendukung pemisah path Windows (`\`) maupun Unix (`/`).
/// [EN] Extracts the lowercase file stem from a path or filename, supporting both Windows (`\`) and Unix (`/`) separators.
fn file_stem_of(name_or_path: &str) -> String {
    let normalized = name_or_path.replace('\\', "/");
    let file_part = normalized.rsplit('/').next().unwrap_or(&normalized);
    Path::new(file_part)
        .file_stem()
        .and_then(|s| s.to_str())
        .unwrap_or(file_part)
        .trim()
        .to_lowercase()
}

/// [ID] Mengekstrak nama file beserta ekstensi dari path lintas-platform dalam huruf kecil.
/// [EN] Extracts the lowercase filename with extension from a cross-platform path.
fn file_name_of(name_or_path: &str) -> String {
    let normalized = name_or_path.replace('\\', "/");
    normalized
        .rsplit('/')
        .next()
        .unwrap_or(&normalized)
        .trim()
        .to_lowercase()
}

/// [ID] Indeks pencarian multi-kunci untuk mencocokkan entri playlist terhadap pustaka lokal.
/// [EN] Multi-key lookup index used to match playlist entries against the local track library.
struct LibraryMatcher<'a> {
    library: &'a [TrackMetadata],
    by_uri: HashMap<String, usize>,
    by_file_name: HashMap<String, Vec<usize>>,
    by_file_stem: HashMap<String, Vec<usize>>,
    by_artist_title: HashMap<String, usize>,
    by_title: HashMap<String, Vec<usize>>,
}

impl<'a> LibraryMatcher<'a> {
    /// [ID] Membangun indeks pencarian (URI, nama file, file stem, artis+judul, dan judul) dari slice pustaka [`TrackMetadata`].
    /// [EN] Builds lookup indices (URI, filename, file stem, artist+title, and title) from a [`TrackMetadata`] slice.
    fn build(library: &'a [TrackMetadata]) -> Self {
        let mut by_uri = HashMap::with_capacity(library.len());
        let mut by_file_name: HashMap<String, Vec<usize>> = HashMap::with_capacity(library.len());
        let mut by_file_stem: HashMap<String, Vec<usize>> = HashMap::with_capacity(library.len());
        let mut by_artist_title = HashMap::with_capacity(library.len());
        let mut by_title: HashMap<String, Vec<usize>> = HashMap::with_capacity(library.len());

        for (idx, t) in library.iter().enumerate() {
            by_uri.insert(t.uri.clone(), idx);
            let fn_low = norm(&t.file_name);
            if !fn_low.is_empty() {
                by_file_name.entry(fn_low).or_default().push(idx);
            }
            let stem_low = file_stem_of(&t.file_name);
            if !stem_low.is_empty() {
                by_file_stem.entry(stem_low).or_default().push(idx);
            }
            let title_low = norm(&t.title);
            let artist_low = norm(&t.artist);
            if !title_low.is_empty() {
                by_title.entry(title_low.clone()).or_default().push(idx);
                if !artist_low.is_empty() && artist_low != "unknown artist" {
                    by_artist_title
                        .entry(format!("{artist_low}||{title_low}"))
                        .or_insert(idx);
                }
            }
        }

        Self {
            library,
            by_uri,
            by_file_name,
            by_file_stem,
            by_artist_title,
            by_title,
        }
    }

    /// [ID] Memilih kandidat track dengan selisih durasi terkecil terhadap `target_secs` untuk memecah ambiguitas.
    /// [EN] Selects the candidate track whose duration is closest to `target_secs` to disambiguate multiple matches.
    fn pick_closest_duration(&self, candidates: &[usize], target_secs: u64) -> Option<usize> {
        if candidates.is_empty() {
            return None;
        }
        if candidates.len() == 1 || target_secs == 0 {
            return Some(candidates[0]);
        }
        candidates
            .iter()
            .copied()
            .min_by_key(|&idx| {
                let d = self.library[idx].duration_ms / 1000;
                d.abs_diff(target_secs)
            })
    }

    /// [ID] Mencocokkan satu [`PortableEntry`] via strategi 5-tier: URI persis -> nama file -> file stem -> artis+judul -> judul+durasi.
    /// [EN] Matches a [`PortableEntry`] via a 5-tier strategy: exact URI -> filename -> file stem -> artist+title -> title+duration.
    fn match_entry(&self, entry: &PortableEntry) -> Option<usize> {
        // ID: Tier 1: Kecocokan URI persis. | EN: Tier 1: Exact URI match.
        if !entry.path.is_empty() {
            if let Some(&idx) = self.by_uri.get(&entry.path) {
                return Some(idx);
            }
        }

        // ID: Tier 2: Kecocokan nama file persis (case-insensitive). | EN: Tier 2: Exact filename match (case-insensitive).
        let fname = if !entry.file_name.is_empty() {
            norm(&entry.file_name)
        } else {
            file_name_of(&entry.path)
        };
        if !fname.is_empty() {
            if let Some(cands) = self.by_file_name.get(&fname) {
                return self.pick_closest_duration(cands, entry.durasi_secs);
            }
        }

        // ID: Tier 3: Kecocokan file stem (menangani perbedaan format .flac <-> .mp3). | EN: Tier 3: File stem match (handles format changes e.g. .flac <-> .mp3).
        let stem = if !entry.file_stem.is_empty() {
            norm(&entry.file_stem)
        } else {
            file_stem_of(&entry.path)
        };
        if !stem.is_empty() {
            if let Some(cands) = self.by_file_stem.get(&stem) {
                return self.pick_closest_duration(cands, entry.durasi_secs);
            }
        }

        // ID: Tier 4: Kecocokan metadata Artis + Judul. | EN: Tier 4: Artist + Title metadata match.
        let title = norm(&entry.judul);
        let artist = norm(&entry.artis);
        if !title.is_empty() && !artist.is_empty() && artist != "unknown artist" {
            if let Some(&idx) = self.by_artist_title.get(&format!("{artist}||{title}")) {
                return Some(idx);
            }
        }

        // ID: Tier 5: Fallback kecocokan Judul + durasi terdekat. | EN: Tier 5: Title + closest duration fallback.
        if !title.is_empty() {
            if let Some(cands) = self.by_title.get(&title) {
                return self.pick_closest_duration(cands, entry.durasi_secs);
            }
        }

        None
    }
}

/// [ID] Mem-parsing konten playlist M3U/M3U8 (`#EXTM3U`, `#PLAYLIST:`, `#EXTINF:`) menjadi nama playlist dan daftar [`PortableEntry`].
/// [EN] Parses M3U/M3U8 playlist text (`#EXTM3U`, `#PLAYLIST:`, `#EXTINF:`) into a playlist name and [`PortableEntry`] list.
fn parse_m3u_entries(raw: &str, default_name: &str) -> (String, Vec<PortableEntry>) {
    let mut name = default_name.to_string();
    let mut entries = Vec::new();
    let mut pending_extinf: Option<(u64, String, String)> = None;

    let cleaned = raw.strip_prefix('\u{feff}').unwrap_or(raw);
    for line in cleaned.lines() {
        let trimmed = line.trim();
        if trimmed.is_empty() {
            continue;
        }
        if let Some(pl_name) = trimmed.strip_prefix("#PLAYLIST:") {
            let p = pl_name.trim();
            if !p.is_empty() {
                name = p.to_string();
            }
            continue;
        }
        if let Some(info) = trimmed.strip_prefix("#EXTINF:") {
            // ID: Ekstrak durasi (detik) serta pasangan "Artis - Judul" bila dipisahkan " - ". | EN: Extract duration (seconds) and "Artist - Title" metadata when separated by " - ".
            let (dur_str, meta) = info.split_once(',').unwrap_or((info, ""));
            let dur = dur_str.trim().parse::<i64>().unwrap_or(0).max(0) as u64;
            let (artist, title) = if let Some((a, t)) = meta.split_once(" - ") {
                (a.trim().to_string(), t.trim().to_string())
            } else {
                (String::new(), meta.trim().to_string())
            };
            pending_extinf = Some((dur, artist, title));
            continue;
        }
        if trimmed.starts_with('#') {
            continue;
        }

        // ID: Gabungkan info `#EXTINF` tertunda (jika ada) dengan baris path/URI track. | EN: Combine pending `#EXTINF` metadata (if any) with the track path/URI line.
        let (dur, artist, title) = pending_extinf.take().unwrap_or((0, String::new(), String::new()));
        let fname = file_name_of(trimmed);
        let stem = file_stem_of(trimmed);
        entries.push(PortableEntry {
            path: trimmed.to_string(),
            file_name: fname,
            file_stem: stem,
            parent_folder: String::new(),
            judul: title,
            artis: artist,
            album: String::new(),
            durasi_secs: dur,
        });
    }

    (name, entries)
}

/// [ID] Mem-parsing playlist (`.ramp.json` atau `.m3u8`/`.m3u`) secara otomatis lalu mencocokkannya ke pustaka musik lokal Android.
/// [EN] Auto-detects and parses a playlist (`.ramp.json` or `.m3u8`/`.m3u`), then matches its entries against the local Android library.
#[uniffi::export]
pub fn parse_and_match_playlist(
    raw_content: String,
    file_name_hint: String,
    library: Vec<TrackMetadata>,
) -> ImportedPlaylistResult {
    // ID: Ambil nama default dari file stem (hapus akhiran `.ramp` untuk `.ramp.json`). | EN: Derive default name from file stem (stripping `.ramp` suffix for `.ramp.json`).
    let default_name = Path::new(&file_name_hint)
        .file_stem()
        .and_then(|s| s.to_str())
        .filter(|s| !s.trim().is_empty())
        .unwrap_or("Imported Playlist")
        .trim_end_matches(".ramp")
        .to_string();

    // ID: Konten diawali '{' dicoba sebagai JSON portabel RAMP, selainnya diparsing sebagai M3U. | EN: Content starting with '{' is parsed as RAMP portable JSON; otherwise parsed as M3U.
    let trimmed = raw_content.trim_start_matches('\u{feff}').trim();
    let (name, entries) = if trimmed.starts_with('{') {
        if let Ok(parsed) = serde_json::from_str::<PortableJsonPlaylist>(trimmed) {
            let n = if parsed.name.trim().is_empty() {
                default_name
            } else {
                parsed.name
            };
            (n, parsed.entries)
        } else {
            parse_m3u_entries(trimmed, &default_name)
        }
    } else {
        parse_m3u_entries(trimmed, &default_name)
    };

    // ID: Bangun indeks pencocokan dan kumpulkan URI cocok tanpa duplikasi. | EN: Build lookup index and collect deduplicated matched URIs.
    let matcher = LibraryMatcher::build(&library);
    let mut seen = HashSet::new();
    let mut matched_uris = Vec::new();
    let total_entries = entries.len() as u32;

    for entry in &entries {
        if let Some(idx) = matcher.match_entry(entry) {
            let uri = library[idx].uri.clone();
            if seen.insert(uri.clone()) {
                matched_uris.push(uri);
            }
        }
    }

    let matched_count = matched_uris.len() as u32;
    ImportedPlaylistResult {
        name,
        matched_uris,
        total_entries,
        matched_count,
    }
}

/// [ID] Mengekspor daftar track menjadi string JSON portabel `.ramp.json` (versi 1) lintas-platform.
/// [EN] Exports a track list as a cross-platform portable `.ramp.json` (version 1) JSON string.
#[uniffi::export]
pub fn export_playlist_ramp_json(name: String, tracks: Vec<TrackMetadata>) -> String {
    let entries: Vec<PortableEntry> = tracks
        .into_iter()
        .map(|t| PortableEntry {
            path: t.uri,
            file_name: t.file_name.clone(),
            file_stem: file_stem_of(&t.file_name),
            parent_folder: "Android".to_string(),
            judul: t.title,
            artis: t.artist,
            album: t.album,
            durasi_secs: t.duration_ms / 1000,
        })
        .collect();

    let payload = PortableJsonPlaylist {
        format: "ramp-playlist".to_string(),
        version: 1,
        name,
        entries,
    };
    serde_json::to_string_pretty(&payload).unwrap_or_else(|_| "{}".to_string())
}

/// [ID] Mengekspor daftar track menjadi teks playlist standar `#EXTM3U` / `.m3u8`.
/// [EN] Exports a track list as standard `#EXTM3U` / `.m3u8` playlist text.
#[uniffi::export]
pub fn export_playlist_m3u8(name: String, tracks: Vec<TrackMetadata>) -> String {
    let mut out = String::from("#EXTM3U\n");
    out.push_str(&format!("#PLAYLIST:{name}\n"));
    for t in tracks {
        let secs = t.duration_ms / 1000;
        out.push_str(&format!("#EXTINF:{secs},{} - {}\n", t.artist, t.title));
        out.push_str(&format!("{}\n", t.file_name));
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::metadata::QualityTier;

    fn sample_track(uri: &str, file_name: &str, title: &str, artist: &str) -> TrackMetadata {
        TrackMetadata {
            uri: uri.to_string(),
            file_name: file_name.to_string(),
            folder_name: "Music".to_string(),
            title: title.to_string(),
            artist: artist.to_string(),
            album: "Test Album".to_string(),
            genre: "Rock".to_string(),
            year: Some(2024),
            track_number: Some(1),
            duration_ms: 210_000,
            format_audio: "FLAC".to_string(),
            sample_rate: Some(96_000),
            bit_depth: Some(24),
            bitrate: Some(2800),
            channels: Some(2),
            file_size: 40_000_000,
            quality_tier: QualityTier::HiRes,
            rg_track_gain_db: None,
            rg_album_gain_db: None,
        }
    }

    #[test]
    fn matches_windows_m3u8_and_ramp_json_on_android() {
        let lib = vec![
            sample_track("content://media/1", "01 - Neon Sky.flac", "Neon Sky", "Aimer"),
            sample_track("content://media/2", "Starlight.mp3", "Starlight", "Muse"),
        ];

        let m3u = "#EXTM3U\n#PLAYLIST:My Mix\n#EXTINF:210,Aimer - Neon Sky\nD:\\Music\\JPop\\01 - Neon Sky.flac\n#EXTINF:210,Muse - Starlight\nC:\\Audio\\Starlight.flac\n";
        let res = parse_and_match_playlist(m3u.to_string(), "mix.m3u8".to_string(), lib.clone());
        assert_eq!(res.name, "My Mix");
        assert_eq!(res.matched_count, 2);
        assert_eq!(res.matched_uris, vec!["content://media/1", "content://media/2"]);

        let exported = export_playlist_ramp_json("Exported".to_string(), lib.clone());
        let reimported = parse_and_match_playlist(exported, "exp.ramp.json".to_string(), lib);
        assert_eq!(reimported.name, "Exported");
        assert_eq!(reimported.matched_count, 2);
    }
}
