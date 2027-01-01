package com.ramp.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uniffi.ramp_core.DspSettings
import uniffi.ramp_core.EqPreset
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.ReplayGainMode
import uniffi.ramp_core.TrackMetadata
import uniffi.ramp_core.getCoreInfo
import uniffi.ramp_core.getDspSettings
import uniffi.ramp_core.updateDspSettings
import kotlin.math.roundToInt

/**
 * [ID] Dialog diagnostik "Info Audio" yang menampilkan diagram vertikal alur sinyal audio
 * (Trek -> Dekoder Rust Symphonia -> Resampler -> DSP Float32 -> Kontrol Volume -> Output
 * AudioTrack -> Perangkat Keras) beserta kartu skor Fidelitas & DSP (0–100).
 *
 * [EN] Diagnostic "Audio Info" dialog rendering the full vertical audio signal-chain diagram
 * (Track -> Rust Symphonia Decoder -> Resampler -> Float32 DSP -> Volume Control -> AudioTrack
 * Output -> Hardware Device) along with transparent Fidelity & DSP score cards (0–100).
 */
@Composable
fun AudioInfoFlowDialog(
    track: TrackMetadata?,
    telemetry: ActiveOutputTelemetry,
    userData: UserAppData,
    onDismiss: () -> Unit,
    onOpenOutputEngine: () -> Unit
) {
    val colors = LocalRampColors.current
    val dsp = remember(track?.uri, telemetry) { getDspSettings() }
    val coreInfo = remember { getCoreInfo() }
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.68f).dp.coerceIn(220.dp, 560.dp)

    // ID: Resolusi sample rate sumber vs output & bit-depth untuk deteksi resampling | EN: Resolve source vs output sample rate & bit-depth to detect resampling
    val srcSr = telemetry.sourceSampleRateHz.takeIf { it > 0 } ?: (track?.sampleRate?.toInt() ?: 44_100)
    val outSr = telemetry.sampleRateHz.takeIf { it > 0 } ?: srcSr
    val srcBd = telemetry.sourceBitDepth.takeIf { it > 0 } ?: (track?.bitDepth?.toInt() ?: 16)
    val resampled = outSr != srcSr

    // ID: Skor Fidelitas (tier kualitas trek, bit-depth output, Bit-Perfect, USB DAC) | EN: Fidelity score (track quality tier, output bit-depth, Bit-Perfect, USB DAC)
    val fidelityScore = remember(track, telemetry, dsp, userData.bitPerfectMode) {
        var score = 45
        when (track?.qualityTier) {
            QualityTier.HI_RES -> score += 28
            QualityTier.LOSSLESS -> score += 22
            QualityTier.HIGH_QUALITY -> score += 12
            else -> score += 4
        }
        if (telemetry.encodingLabel.contains("32") || telemetry.encodingLabel.contains("24")) score += 14 else score += 6
        if (outSr >= srcSr) score += 8
        if (telemetry.bitPerfectActive || userData.bitPerfectMode) score += 10
        if (telemetry.deviceTypeLabel == "USB DAC") score += 6
        score.coerceIn(10, 100)
    }

    // ID: Skor DSP berdasarkan fitur pipeline Float32 Rust yang aktif | EN: DSP score based on active Rust Float32 processing features
    val dspScore = remember(dsp, telemetry, userData.bitPerfectMode) {
        var score = 68 // ID: Skor dasar pipeline internal DSP Float32 Rust | EN: Baseline for Rust Float32 internal DSP pipeline
        if (dsp.enabled && !userData.bitPerfectMode) score += 14
        if (dsp.replayGain != ReplayGainMode.OFF) score += 6
        if (dsp.crossfeed > 0.05f || dsp.stereoWidth != 1.0f) score += 5
        if (userData.microFadeIn) score += 4
        if (outSr >= 96_000) score += 5
        score.coerceIn(10, 100)
    }

    // ID: Pilih ikon perangkat keras output sesuai tipe rute aktif | EN: Select hardware output icon matching detected device route type
    val deviceIcon = when (telemetry.deviceTypeLabel) {
        "USB DAC" -> Icons.Rounded.Usb
        "Bluetooth" -> Icons.Rounded.Bluetooth
        "Wired Audio" -> Icons.Rounded.Headphones
        else -> Icons.Rounded.Speaker
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                Text(tr("Info Audio", "Audio Info"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // ID: Tahap 1 — Sumber berkas trek & format asli | EN: Stage 1 — Track source & native audio format
                SignalChainNode(
                    icon = Icons.Rounded.Audiotrack,
                    title = tr("Trek", "Track"),
                    lines = if (track != null) {
                        listOf(
                            "${track.formatAudio} • ${telemetry.channels} ${tr("Saluran", "Ch")} • ${track.bitrate?.let { "${it} kbps" } ?: "-"}",
                            "${formatKhz(srcSr)} • ${srcBd}-bit",
                            when {
                                !userData.gaplessPlayback -> tr("Gapless: Mati", "Gapless: Off")
                                telemetry.gaplessActive -> tr("True Gapless 0 ms (Aktif)", "True Gapless 0 ms (Active)")
                                else -> tr("True Gapless (Siaga Pra-muat)", "True Gapless (Preload Armed)")
                            }
                        )
                    } else {
                        listOf(tr("Belum ada trek aktif", "No active track"))
                    },
                    showArrowBelow = true
                )

                // ID: Tahap 2 — Dekoder native Rust Symphonia | EN: Stage 2 — Native Rust Symphonia decoder
                SignalChainNode(
                    icon = Icons.Rounded.Memory,
                    title = tr("Dekoder", "Decoder"),
                    lines = listOf(
                        "RAMP Built-in Rust Symphonia Decoder",
                        "Native ${coreInfo.targetArch} • v${coreInfo.version}"
                    ),
                    showArrowBelow = true
                )

                // ID: Tahap 3 — Resampler/upsampling atau bypass native | EN: Stage 3 — Resampler/upsampling or native bypass
                SignalChainNode(
                    icon = Icons.Rounded.Speed,
                    title = if (resampled) tr("Upsampling / Resampler", "Resampler") else "Resampler",
                    lines = if (resampled) {
                        listOf(
                            "RAMP Rust Resampler",
                            "${formatKhz(srcSr)} → ${formatKhz(outSr)}",
                            "${srcBd}-bit → Float32 DSP"
                        )
                    } else {
                        listOf(
                            tr("Native (Tanpa Resampling)", "Native (No Resampling)"),
                            "${formatKhz(srcSr)} • ${srcBd}-bit → Float32"
                        )
                    },
                    showArrowBelow = true
                )

                // ID: Tahap 4 — Pipeline DSP (EQ 10-Band, Tone, ReplayGain, Crossfade) | EN: Stage 4 — DSP pipeline (10-Band EQ, Tone, ReplayGain, Crossfade)
                SignalChainNode(
                    icon = Icons.Rounded.GraphicEq,
                    title = "DSP",
                    lines = listOf(
                        "${formatKhz(outSr)} • Float32 Pipeline",
                        if (userData.bitPerfectMode || !dsp.enabled) {
                            tr("Equalizer: Bypass / Bit-Perfect", "Equalizer: Bypassed / Bit-Perfect")
                        } else {
                            "EQ 10-Band (31Hz–16K) • ${dsp.preset.name}"
                        },
                        "Bass ${String.format("%+.1f", dsp.bassDb)} dB • Treble ${String.format("%+.1f", dsp.trebleDb)} dB • RG: ${dsp.replayGain.name}",
                        "${tr("Pudarsilang", "Crossfade")}: ${userData.crossfadeSecs.roundToInt()}s • Buffer: ${telemetry.bufferFrames} frames"
                    ),
                    showArrowBelow = true
                )

                // ID: Tahap 5 — Kontrol volume software, Preamp, Micro Fade-In & Fokus | EN: Stage 5 — Software volume boost, Preamp, Micro Fade-In & Audio Focus
                SignalChainNode(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    title = tr("Kontrol Volume", "Volume Control"),
                    lines = listOf(
                        "Software Boost: ${(dsp.softwareVolume * 100).roundToInt()}% • Preamp: ${String.format("%+.1f", dsp.preampDb)} dB",
                        "Micro Fade-In: ${if (userData.microFadeIn) "ON" else "OFF"} • ${tr("Fokus", "Focus")}: ${trLang(LocalAppLang.current, userData.audioFocusMode.labelId, userData.audioFocusMode.labelEn)}"
                    ),
                    showArrowBelow = true
                )

                // ID: Tahap 6 — Engine output AudioTrack (encoding, performa, latensi) | EN: Stage 6 — AudioTrack output engine (encoding, performance, latency)
                SignalChainNode(
                    icon = Icons.Rounded.HighQuality,
                    title = "Output",
                    lines = listOf(
                        if (telemetry.bitPerfectActive) "RAMP Bit-Perfect Direct Output" else "RAMP Hi-Res AudioTrack Output",
                        "${telemetry.encodingLabel} • ${formatKhz(outSr)} • ${userData.outputConfig.performance.label}",
                        "${tr("Latensi Estimasi", "Estimated Latency")}: ~${telemetry.estimatedLatencyMs} ms"
                    ),
                    showArrowBelow = true
                )

                // ID: Tahap 7 — Perangkat keras output fisik | EN: Stage 7 — Physical hardware output device
                SignalChainNode(
                    icon = deviceIcon,
                    title = tr("Perangkat Output", "Output Device"),
                    lines = listOf(
                        telemetry.deviceName,
                        "${telemetry.deviceTypeLabel} • ${formatKhz(outSr)} • ${telemetry.encodingLabel}"
                    ),
                    showArrowBelow = false
                )

                Spacer(modifier = Modifier.height(10.dp))

                // ID: Kartu ringkasan skor Fidelitas & DSP | EN: Fidelity & DSP summary score card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("Fidelitas", "Fidelity"), color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("$fidelityScore", color = colors.accent, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(48.dp)
                                .background(colors.border)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("DSP", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("$dspScore", color = colors.textPrimary, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onOpenOutputEngine()
            }) {
                Text(tr("Atur Output", "Output Engine"), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Tutup", "Close"), color = colors.textSecondary)
            }
        }
    )
}

/**
 * [ID] Simpul tunggal pada diagram vertikal alur sinyal audio ([AudioInfoFlowDialog]) dengan
 * lencana ikon bulat, konektor panah ke tahap berikutnya, dan daftar baris detail teknis.
 * [EN] Single vertical node in the audio signal-chain diagram ([AudioInfoFlowDialog]) with a
 * circular icon badge, downward arrow connector, and technical detail lines.
 */
@Composable
private fun SignalChainNode(
    icon: ImageVector,
    title: String,
    lines: List<String>,
    showArrowBelow: Boolean
) {
    val colors = LocalRampColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(28.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colors.accentSoftBg)
                    .border(1.dp, colors.accent.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
            }
            if (showArrowBelow) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .height(22.dp)
                        .background(colors.accent.copy(alpha = 0.45f))
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    tint = colors.accent.copy(alpha = 0.7f),
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showArrowBelow) 8.dp else 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            lines.forEach { line ->
                Text(line, color = colors.textSecondary, fontSize = 11.sp, lineHeight = 14.sp)
            }
        }
    }
}

/**
 * [ID] Dialog pusat pengaturan mesin audio ("Suara / Audio Engine Hub"): navigasi cepat ke
 * Info Audio, Output Engine, dan Equalizer, serta kontrol langsung Bit-Perfect, Resampler,
 * ReplayGain, Fokus Suara, Crossfade (0–12 dtk), dan Micro Fade-In anti-pop.
 * [EN] Central "Audio Engine" settings hub dialog providing quick navigation to Audio Info,
 * Output Engine, and Equalizer, plus direct controls for Bit-Perfect, Resampler, ReplayGain,
 * Audio Focus, Crossfade (0–12 s), and anti-pop Micro Fade-In.
 */
@Composable
fun SoundSettingsHubDialog(
    userData: UserAppData,
    telemetry: ActiveOutputTelemetry,
    onDismiss: () -> Unit,
    onOpenAudioInfo: () -> Unit,
    onOpenOutputEngine: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenAutoEq: () -> Unit,
    onUpdateCrossfade: (Float) -> Unit,
    onToggleMicroFade: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onSelectAudioFocus: (AudioFocusMode) -> Unit,
    onSelectSampleRate: (SampleRatePref) -> Unit,
    onToggleBitPerfect: (Boolean) -> Unit,
    onDspChanged: (DspSettings) -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    var dsp by remember { mutableStateOf(getDspSettings()) }
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.68f).dp.coerceIn(220.dp, 540.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                Text(tr("Suara (Audio Engine)", "Audio Engine"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ID: 1. Pintasan ke diagram alur sinyal Info Audio | EN: 1. Shortcut to Audio Info signal-chain dialog
                SoundHubNavRow(
                    title = tr("Info Audio", "Audio Info"),
                    subtitle = if (telemetry.sampleRateHz > 0) {
                        "${telemetry.deviceName} • ${telemetry.encodingLabel} • ${formatKhz(telemetry.sampleRateHz)}"
                    } else {
                        tr("Info detail jalur pemrosesan audio RAMP", "Detailed RAMP audio signal-chain processing")
                    },
                    icon = Icons.Rounded.Info,
                    onClick = {
                        onDismiss()
                        onOpenAudioInfo()
                    }
                )

                // ID: 2. Pintasan ke pengaturan Output Engine | EN: 2. Shortcut to Audio Output Engine settings
                SoundHubNavRow(
                    title = tr("Output Audio", "Audio Output"),
                    subtitle = "${userData.outputConfig.encoding.label} • ${userData.outputConfig.sampleRate.label} • ${userData.outputConfig.performance.label}",
                    icon = Icons.Rounded.HighQuality,
                    onClick = {
                        onDismiss()
                        onOpenOutputEngine()
                    }
                )

                // ID: 3. Pintasan ke Equalizer 10-Band, Tone, Spatial & AutoEq | EN: 3. Shortcut to 10-Band EQ, Tone, Spatial & AutoEq
                SoundHubNavRow(
                    title = "Equalizer",
                    subtitle = tr("10-Band EQ Pro, Bass/Treble, Spatial & Profil AutoEq", "10-Band EQ Pro, Tone, Spatial & AutoEq Profiles"),
                    icon = Icons.Rounded.Equalizer,
                    onClick = {
                        onDismiss()
                        onOpenEqualizer()
                    }
                )

                // ID: 3b. Pintasan ke Auto-Switch EQ per Perangkat Output | EN: 3b. Shortcut to Per-Device Auto-Switch EQ settings
                val assignedCount = userData.deviceEqAssignments.count { it.value.isNotBlank() }
                SoundHubNavRow(
                    title = tr("Auto-Switch EQ per Perangkat", "Auto-Switch EQ by Device"),
                    subtitle = if (userData.autoSwitchEqByDevice) {
                        "${tr("Aktif", "Active")} • $assignedCount ${tr("profil perangkat terpasang", "device profiles bound")}"
                    } else {
                        tr("Ganti profil EQ otomatis untuk USB DAC, Bluetooth, Wired & Speaker", "Auto-switch EQ profiles for USB DAC, Bluetooth, Wired & Speaker")
                    },
                    icon = Icons.Rounded.Headphones,
                    onClick = {
                        onDismiss()
                        onOpenAutoEq()
                    }
                )

                HorizontalDivider(color = colors.border)

                // ID: 4. Sakelar Bit-Perfect (bypass EQ & kunci sample rate asli) | EN: 4. Bit-Perfect toggle (bypass EQ & lock native sample rate)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Bit Perfect", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = tr("Bypass EQ & kunci sample rate asli (native) ke DAC", "Bypass EQ & lock native sample rate directly to DAC"),
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = userData.bitPerfectMode,
                        onCheckedChange = onToggleBitPerfect,
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                    )
                }

                // ID: 5. Pemilih chip sample rate Resampler | EN: 5. Resampler target sample-rate chip selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Resampler", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SampleRatePref.entries.forEach { sr ->
                            val sel = userData.outputConfig.sampleRate == sr
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.accent else colors.cardBg)
                                    .border(1.dp, if (sel) Color.Transparent else colors.border, RoundedCornerShape(8.dp))
                                    .clickable { onSelectSampleRate(sr) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(sr.label, color = if (sel) colors.onAccent else colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // ID: 6. Pemilih mode normalisasi ReplayGain (Mati / Track / Album) | EN: 6. ReplayGain loudness normalization mode (Off / Track / Album)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Replay Gain (RG)", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            ReplayGainMode.OFF to tr("Mati", "Off"),
                            ReplayGainMode.TRACK to "Track",
                            ReplayGainMode.ALBUM to "Album"
                        ).forEach { (mode, lbl) ->
                            val sel = dsp.replayGain == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.accent else colors.cardBg)
                                    .border(1.dp, if (sel) Color.Transparent else colors.border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        val next = dsp.copy(replayGain = mode)
                                        dsp = next
                                        updateDspSettings(next)
                                        onDspChanged(next)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(lbl, color = if (sel) colors.onAccent else colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // ID: 7. Pemilih kebijakan Fokus Suara (Jeda / Ducking / Abaikan) | EN: 7. Audio Focus policy selector (Pause / Duck / Ignore)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Fokus Suara", "Audio Focus"), color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AudioFocusMode.entries.forEach { mode ->
                            val sel = userData.audioFocusMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.accent else colors.cardBg)
                                    .border(1.dp, if (sel) Color.Transparent else colors.border, RoundedCornerShape(8.dp))
                                    .clickable { onSelectAudioFocus(mode) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = trLang(lang, mode.labelId, mode.labelEn),
                                    color = if (sel) colors.onAccent else colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // ID: 8. Slider Pudarsilang (0..12s) dan sakelar Micro Fade-In anti-pop | EN: 8. Crossfade slider (0..12s) and anti-pop Micro Fade-In switch
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${tr("Pudarsilang (Crossfade)", "Crossfade")}: ${userData.crossfadeSecs.roundToInt()}s",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Slider(
                        value = userData.crossfadeSecs,
                        onValueChange = onUpdateCrossfade,
                        valueRange = 0f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent,
                            inactiveTrackColor = colors.trackInactive
                        ),
                        modifier = Modifier.height(28.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(tr("Pudar Mikro (Micro Fade-In)", "Micro Fade-In (Anti-Pop)"), color = colors.textSecondary, fontSize = 12.sp)
                        Switch(
                            checked = userData.microFadeIn,
                            onCheckedChange = onToggleMicroFade,
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                        )
                    }
                    // ID: 8b. Sakelar True Gapless Playback (pra-muat trek berikutnya tanpa jeda) | EN: 8b. True Gapless Playback toggle (preload next track with 0 ms gap)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(tr("Tanpa Celah (True Gapless)", "True Gapless Playback"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text(
                                text = tr("Pra-muat lagu berikutnya untuk transisi 0 ms antar trek", "Preload next track for seamless 0 ms transitions"),
                                color = colors.textMuted,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = userData.gaplessPlayback,
                            onCheckedChange = onToggleGapless,
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Selesai", "Done"), color = colors.accent)
            }
        }
    )
}

/**
 * [ID] Baris kartu navigasi internal di dalam [SoundSettingsHubDialog] dengan ikon, judul, subjudul, dan chevron.
 * [EN] Internal navigation row card inside [SoundSettingsHubDialog] displaying an icon, title, subtitle, and chevron.
 */
@Composable
private fun SoundHubNavRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = LocalRampColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.cardSelectedBg,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(subtitle, color = colors.textSecondary, fontSize = 11.sp, lineHeight = 14.sp)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * [ID] Memformat frekuensi sampel dalam Hertz ([hz]) menjadi string kHz ringkas (mis. `"48 kHz"` atau `"44.1 kHz"`).
 * [EN] Formats a sample rate in Hertz ([hz]) into a compact kHz string (e.g., `"48 kHz"` or `"44.1 kHz"`).
 */
private fun formatKhz(hz: Int): String {
    return if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format("%.1f kHz", hz / 1000f)
}

/**
 * [ID] Dialog pengaturan Auto-Switch EQ per Perangkat Output (USB DAC, Bluetooth, Headset Kabel,
 * dan Speaker HP). Saat aktif, perpindahan perangkat otomatis memuat preset bawaan, profil EQ
 * kustom/AutoEQ, atau bypass EQ yang ditetapkan pengguna.
 * [EN] Per-Device Auto-Switch EQ configuration dialog (USB DAC, Bluetooth, Wired Headset, Internal
 * Speaker). When enabled, output hardware changes automatically apply the bound built-in preset,
 * custom/AutoEQ profile, or EQ bypass.
 */
@Composable
fun DeviceAutoEqDialog(
    enabled: Boolean,
    assignments: Map<String, String>,
    customProfiles: List<CustomEqProfile>,
    telemetry: ActiveOutputTelemetry,
    onDismiss: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onAssignDevice: (AudioDeviceCategory, String?) -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.68f).dp.coerceIn(220.dp, 540.dp)

    val presetChoices = remember {
        listOf(
            EqPreset.FLAT to "Flat",
            EqPreset.HI_RES_BASS to "Hi-Res Bass",
            EqPreset.VOCAL to "Vocal",
            EqPreset.ACOUSTIC to "Acoustic",
            EqPreset.JAZZ to "Jazz",
            EqPreset.CLASSICAL to "Classical",
            EqPreset.POP to "Pop",
            EqPreset.ROCK to "Rock",
            EqPreset.ELECTRONIC to "Electronic"
        )
    }

    fun resolveLabel(key: String?): String {
        if (key.isNullOrBlank()) return trLang(lang, "Tidak Diatur (Manual)", "Not Set (Manual)")
        if (key == "OFF") return trLang(lang, "Matikan EQ (Bypass)", "Disable EQ (Bypass)")
        if (key.startsWith("PRESET:")) {
            val name = key.removePrefix("PRESET:")
            return presetChoices.find { it.first.name == name }?.second ?: name
        }
        if (key.startsWith("CUSTOM:")) {
            val id = key.removePrefix("CUSTOM:")
            return customProfiles.find { it.id == id }?.name ?: trLang(lang, "Profil Terhapus", "Deleted Profile")
        }
        return key
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                Text(tr("Auto-Switch EQ Perangkat", "Auto-Switch EQ by Device"), color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // ID: Sakelar utama aktif/nonaktif Auto-Switch EQ | EN: Master Auto-Switch EQ enable/disable switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(tr("Aktifkan Auto-Switch EQ", "Enable Auto-Switch EQ"), color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = tr("Ganti profil EQ otomatis saat output audio berpindah", "Automatically switch EQ profile when audio hardware changes"),
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                    )
                }

                // ID: Kartu indikator perangkat yang terdeteksi aktif saat ini | EN: Currently active hardware device badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.accentSoftBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val curIcon = when (telemetry.deviceCategory) {
                            AudioDeviceCategory.USB_DAC -> Icons.Rounded.Usb
                            AudioDeviceCategory.BLUETOOTH -> Icons.Rounded.Bluetooth
                            AudioDeviceCategory.WIRED -> Icons.Rounded.Headphones
                            AudioDeviceCategory.SPEAKER -> Icons.Rounded.Speaker
                        }
                        Icon(curIcon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("Perangkat Aktif Saat Ini", "Currently Connected Output"), color = colors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("${telemetry.deviceName} (${trLang(lang, telemetry.deviceCategory.labelId, telemetry.deviceCategory.labelEn)})", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                HorizontalDivider(color = colors.border)

                // ID: Daftar pemetaan 4 kategori perangkat (USB DAC, Bluetooth, Wired, Speaker) | EN: Mapping rows for all 4 device categories
                AudioDeviceCategory.entries.forEach { cat ->
                    var menuOpen by remember { mutableStateOf(false) }
                    val currentKey = assignments[cat.name]
                    val isCurrentHw = telemetry.deviceCategory == cat
                    val devIcon = when (cat) {
                        AudioDeviceCategory.USB_DAC -> Icons.Rounded.Usb
                        AudioDeviceCategory.BLUETOOTH -> Icons.Rounded.Bluetooth
                        AudioDeviceCategory.WIRED -> Icons.Rounded.Headphones
                        AudioDeviceCategory.SPEAKER -> Icons.Rounded.Speaker
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrentHw) colors.cardSelectedBg else colors.cardBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isCurrentHw) 1.3.dp else 1.dp,
                                    color = if (isCurrentHw) colors.accent.copy(alpha = 0.7f) else colors.border,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { menuOpen = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(devIcon, contentDescription = null, tint = if (isCurrentHw) colors.accent else colors.textSecondary, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = trLang(lang, cat.labelId, cat.labelEn),
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = resolveLabel(currentKey),
                                        color = if (!currentKey.isNullOrBlank()) colors.accent else colors.textMuted,
                                        fontSize = 11.sp,
                                        fontWeight = if (!currentKey.isNullOrBlank()) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }

                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = colors.panelBg
                        ) {
                            DropdownMenuItem(
                                text = { Text(tr("Tidak Diatur (Manual)", "Not Set (Manual)"), color = if (currentKey.isNullOrBlank()) colors.accent else colors.textPrimary) },
                                trailingIcon = { if (currentKey.isNullOrBlank()) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp)) },
                                onClick = { menuOpen = false; onAssignDevice(cat, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Matikan EQ (Bypass)", "Disable EQ (Bypass)"), color = if (currentKey == "OFF") colors.accent else colors.textPrimary) },
                                trailingIcon = { if (currentKey == "OFF") Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp)) },
                                onClick = { menuOpen = false; onAssignDevice(cat, "OFF") }
                            )
                            if (customProfiles.isNotEmpty()) {
                                HorizontalDivider(color = colors.border)
                                customProfiles.forEach { prof ->
                                    val k = "CUSTOM:${prof.id}"
                                    DropdownMenuItem(
                                        text = { Text("★ ${prof.name}", color = if (currentKey == k) colors.accent else colors.textPrimary, fontWeight = FontWeight.SemiBold) },
                                        trailingIcon = { if (currentKey == k) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp)) },
                                        onClick = { menuOpen = false; onAssignDevice(cat, k) }
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.border)
                            presetChoices.forEach { (preset, label) ->
                                val k = "PRESET:${preset.name}"
                                DropdownMenuItem(
                                    text = { Text(label, color = if (currentKey == k) colors.accent else colors.textPrimary) },
                                    trailingIcon = { if (currentKey == k) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp)) },
                                    onClick = { menuOpen = false; onAssignDevice(cat, k) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Selesai", "Done"), color = colors.accent)
            }
        }
    )
}
