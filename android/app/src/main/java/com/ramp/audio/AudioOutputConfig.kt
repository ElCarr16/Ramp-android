package com.ramp.audio

import androidx.compose.runtime.Immutable

/**
 * [ID] Preferensi format encoding PCM untuk jalur keluaran audio (`AudioTrack`).
 * [EN] PCM encoding format preference for the audio output (`AudioTrack`) pipeline.
 *
 * @property label [ID] Nama singkat format encoding. / [EN] Short UI label.
 * @property subtitle [ID] Penjelasan teknis karakteristik format. / [EN] Technical description.
 */
enum class OutputEncodingPref(val label: String, val subtitle: String) {
    AUTO("Auto (Hi-Res)", "Float 32-bit for Hi-Res, 16-bit for STD"),
    PCM_16("16-bit PCM", "CD quality standard integer PCM"),
    PCM_24("24-bit Packed", "Hi-Res 24-bit integer (Android 12+)"),
    PCM_FLOAT_32("32-bit Float", "Maximum precision DSP pipeline")
}

/**
 * [ID] Preferensi laju pencuplikan (sample rate) keluaran audio.
 * [EN] Audio output sample rate preference.
 *
 * @property hz [ID] Sample rate dalam Hertz (`0` = ikuti sumber). / [EN] Sample rate in Hz (`0` = follow source).
 * @property label [ID] Label tampilan sample rate. / [EN] Display label.
 */
enum class SampleRatePref(val hz: Int, val label: String) {
    NATIVE(0, "Native (Source)"),
    HZ_44100(44_100, "44.1 kHz"),
    HZ_48000(48_000, "48 kHz"),
    HZ_96000(96_000, "96 kHz"),
    HZ_192000(192_000, "192 kHz"),
    HZ_384000(384_000, "384 kHz")
}

/**
 * [ID] Perilaku pemutar saat kehilangan Android Audio Focus akibat aplikasi lain.
 * [EN] Playback behavior when Android Audio Focus is lost to another app.
 *
 * @property labelEn [ID] Label Bahasa Inggris. / [EN] English display label.
 * @property labelId [ID] Label Bahasa Indonesia. / [EN] Indonesian display label.
 */
enum class AudioFocusMode(val labelEn: String, val labelId: String) {
    PAUSE("Pause on Interrupt", "Jeda saat Interupsi"),
    DUCK("Duck Volume", "Kecilkan Volume"),
    IGNORE("Ignore Focus", "Abaikan Fokus")
}

/**
 * [ID] Profil performa buffer `AudioTrack` untuk menyeimbangkan latensi dan efisiensi daya.
 * [EN] `AudioTrack` buffer performance profile balancing latency and power efficiency.
 *
 * @property label [ID] Label mode performa pada pengaturan. / [EN] Settings display label.
 */
enum class BufferPerfPref(val label: String) {
    STANDARD("Standard"),
    LOW_LATENCY("Low Latency"),
    POWER_SAVING("Power Saving")
}

/**
 * [ID] Konfigurasi keluaran audio yang dipilih pengguna untuk mesin pemutaran.
 * [EN] User-selected audio output configuration for the playback engine.
 *
 * @property encoding [ID] Preferensi format PCM keluaran. / [EN] Output PCM encoding preference.
 * @property sampleRate [ID] Preferensi sample rate keluaran/native. / [EN] Output/native sample rate preference.
 * @property performance [ID] Mode performa buffer keluaran. / [EN] Output buffer performance mode.
 */
@Immutable
data class AudioOutputConfig(
    val encoding: OutputEncodingPref = OutputEncodingPref.AUTO,
    val sampleRate: SampleRatePref = SampleRatePref.NATIVE,
    val performance: BufferPerfPref = BufferPerfPref.STANDARD
)

/**
 * [ID] Kategori perangkat keluaran audio untuk fitur Auto-Switch EQ per perangkat.
 * [EN] Audio output device category used by per-device Auto-Switch EQ routing.
 */
enum class AudioDeviceCategory(val labelId: String, val labelEn: String) {
    USB_DAC("USB DAC", "USB DAC"),
    BLUETOOTH("Bluetooth", "Bluetooth"),
    WIRED("Headset Kabel", "Wired Headset"),
    SPEAKER("Speaker HP", "Internal Speaker")
}

/**
 * [ID] Telemetri real-time jalur keluaran audio aktif (encoding, sample rate, buffer, latensi, perangkat, gapless, dan status bit-perfect).
 * [EN] Real-time telemetry for the active audio output path (encoding, sample rate, buffer, latency, device, gapless, and bit-perfect state).
 */
@Immutable
data class ActiveOutputTelemetry(
    val encodingLabel: String = "-",
    val sampleRateHz: Int = 0,
    val sourceSampleRateHz: Int = 0,
    val sourceBitDepth: Int = 16,
    val channels: Int = 2,
    val bufferBytes: Int = 0,
    val bufferFrames: Int = 0,
    val estimatedLatencyMs: Int = 0,
    val deviceName: String = "Internal Speaker",
    val deviceTypeLabel: String = "Speaker",
    val deviceCategory: AudioDeviceCategory = AudioDeviceCategory.SPEAKER,
    val bitPerfectActive: Boolean = false,
    val gaplessActive: Boolean = false
)

/**
 * [ID] Profil equalizer kustom yang disimpan pengguna.
 * [EN] User-saved custom equalizer profile.
 *
 * @property id [ID] Pengenal unik profil EQ. / [EN] Unique EQ profile identifier.
 * @property name [ID] Nama profil pada daftar preset. / [EN] Display name in preset list.
 * @property bandsDb [ID] Daftar gain 10 pita frekuensi (dB). / [EN] 10-band gain values in dB.
 * @property preampDb [ID] Gain preamp global (dB). / [EN] Global preamp gain in dB.
 * @property bassDb [ID] Penguatan bass tambahan (dB). / [EN] Extra bass boost in dB.
 * @property trebleDb [ID] Penguatan treble tambahan (dB). / [EN] Extra treble boost in dB.
 */
@Immutable
data class CustomEqProfile(
    val id: String,
    val name: String,
    val bandsDb: List<Float>,
    val preampDb: Float,
    val bassDb: Float = 0f,
    val trebleDb: Float = 0f
)
