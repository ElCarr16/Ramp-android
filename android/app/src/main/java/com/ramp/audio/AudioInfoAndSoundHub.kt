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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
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
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.ReplayGainMode
import uniffi.ramp_core.TrackMetadata
import uniffi.ramp_core.getCoreInfo
import uniffi.ramp_core.getDspSettings
import uniffi.ramp_core.updateDspSettings
import kotlin.math.roundToInt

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

    val srcSr = telemetry.sourceSampleRateHz.takeIf { it > 0 } ?: (track?.sampleRate?.toInt() ?: 44_100)
    val outSr = telemetry.sampleRateHz.takeIf { it > 0 } ?: srcSr
    val srcBd = telemetry.sourceBitDepth.takeIf { it > 0 } ?: (track?.bitDepth?.toInt() ?: 16)
    val resampled = outSr != srcSr

    // Compute transparent Fidelity & DSP scores (Poweramp-style)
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

    val dspScore = remember(dsp, telemetry, userData.bitPerfectMode) {
        var score = 68 // Float32 internal Rust DSP pipeline baseline
        if (dsp.enabled && !userData.bitPerfectMode) score += 14
        if (dsp.replayGain != ReplayGainMode.OFF) score += 6
        if (dsp.crossfeed > 0.05f || dsp.stereoWidth != 1.0f) score += 5
        if (userData.microFadeIn) score += 4
        if (outSr >= 96_000) score += 5
        score.coerceIn(10, 100)
    }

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
                // 1. Track
                SignalChainNode(
                    icon = Icons.Rounded.Audiotrack,
                    title = tr("Trek", "Track"),
                    lines = if (track != null) {
                        listOf(
                            "${track.formatAudio} • ${telemetry.channels} ${tr("Saluran", "Ch")} • ${track.bitrate?.let { "${it} kbps" } ?: "-"}",
                            "${formatKhz(srcSr)} • ${srcBd}-bit",
                            tr("Tanpa celah (Gapless)", "Gapless playback")
                        )
                    } else {
                        listOf(tr("Belum ada trek aktif", "No active track"))
                    },
                    showArrowBelow = true
                )

                // 2. Decoder
                SignalChainNode(
                    icon = Icons.Rounded.Memory,
                    title = tr("Dekoder", "Decoder"),
                    lines = listOf(
                        "RAMP Built-in Rust Symphonia Decoder",
                        "Native ${coreInfo.targetArch} • v${coreInfo.version}"
                    ),
                    showArrowBelow = true
                )

                // 3. Resampler / Upsampling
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

                // 4. DSP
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

                // 5. Volume Control
                SignalChainNode(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    title = tr("Kontrol Volume", "Volume Control"),
                    lines = listOf(
                        "Software Boost: ${(dsp.softwareVolume * 100).roundToInt()}% • Preamp: ${String.format("%+.1f", dsp.preampDb)} dB",
                        "Micro Fade-In: ${if (userData.microFadeIn) "ON" else "OFF"} • ${tr("Fokus", "Focus")}: ${trLang(LocalAppLang.current, userData.audioFocusMode.labelId, userData.audioFocusMode.labelEn)}"
                    ),
                    showArrowBelow = true
                )

                // 6. Output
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

                // 7. Hardware Output Device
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

                // Fidelity & DSP Score Card (matching Poweramp Screenshot 2)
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

@Composable
fun SoundSettingsHubDialog(
    userData: UserAppData,
    telemetry: ActiveOutputTelemetry,
    onDismiss: () -> Unit,
    onOpenAudioInfo: () -> Unit,
    onOpenOutputEngine: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onUpdateCrossfade: (Float) -> Unit,
    onToggleMicroFade: (Boolean) -> Unit,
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
                // 1. Info Audio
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

                // 2. Output Audio
                SoundHubNavRow(
                    title = tr("Output Audio", "Audio Output"),
                    subtitle = "${userData.outputConfig.encoding.label} • ${userData.outputConfig.sampleRate.label} • ${userData.outputConfig.performance.label}",
                    icon = Icons.Rounded.HighQuality,
                    onClick = {
                        onDismiss()
                        onOpenOutputEngine()
                    }
                )

                // 3. Equalizer
                SoundHubNavRow(
                    title = "Equalizer",
                    subtitle = tr("10-Band EQ Pro, Bass/Treble, Spatial & Profil AutoEq", "10-Band EQ Pro, Tone, Spatial & AutoEq Profiles"),
                    icon = Icons.Rounded.Equalizer,
                    onClick = {
                        onDismiss()
                        onOpenEqualizer()
                    }
                )

                HorizontalDivider(color = colors.border)

                // 4. Bit Perfect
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

                // 5. Resampler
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

                // 6. Replay Gain (RG)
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

                // 7. Fokus Suara (Audio Focus)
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

                // 8. Pudarsilang, Pudar, dan Tanpa Celah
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

private fun formatKhz(hz: Int): String {
    return if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format("%.1f kHz", hz / 1000f)
}
