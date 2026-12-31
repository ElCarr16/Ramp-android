package com.ramp.audio

import androidx.compose.runtime.Immutable

enum class OutputEncodingPref(val label: String, val subtitle: String) {
    AUTO("Auto (Hi-Res)", "Float 32-bit for Hi-Res, 16-bit for STD"),
    PCM_16("16-bit PCM", "CD quality standard integer PCM"),
    PCM_24("24-bit Packed", "Hi-Res 24-bit integer (Android 12+)"),
    PCM_FLOAT_32("32-bit Float", "Maximum precision DSP pipeline")
}

enum class SampleRatePref(val hz: Int, val label: String) {
    NATIVE(0, "Native (Source)"),
    HZ_44100(44_100, "44.1 kHz"),
    HZ_48000(48_000, "48 kHz"),
    HZ_96000(96_000, "96 kHz"),
    HZ_192000(192_000, "192 kHz"),
    HZ_384000(384_000, "384 kHz")
}

enum class AudioFocusMode(val labelEn: String, val labelId: String) {
    PAUSE("Pause on Interrupt", "Jeda saat Interupsi"),
    DUCK("Duck Volume", "Kecilkan Volume"),
    IGNORE("Ignore Focus", "Abaikan Fokus")
}

enum class BufferPerfPref(val label: String) {
    STANDARD("Standard"),
    LOW_LATENCY("Low Latency"),
    POWER_SAVING("Power Saving")
}

@Immutable
data class AudioOutputConfig(
    val encoding: OutputEncodingPref = OutputEncodingPref.AUTO,
    val sampleRate: SampleRatePref = SampleRatePref.NATIVE,
    val performance: BufferPerfPref = BufferPerfPref.STANDARD
)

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
    val bitPerfectActive: Boolean = false
)

@Immutable
data class CustomEqProfile(
    val id: String,
    val name: String,
    val bandsDb: List<Float>,
    val preampDb: Float,
    val bassDb: Float = 0f,
    val trebleDb: Float = 0f
)
