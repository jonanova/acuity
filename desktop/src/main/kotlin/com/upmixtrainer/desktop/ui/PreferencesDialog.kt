package com.upmixtrainer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.dsp.ChannelCheck
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.training.AppInfo

/** The sections of Preferences, in the order they are offered. */
enum class PreferencePage(val title: String, val subtitle: String) {
    AUDIO("Audio & devices", "Output, loudness, channel check"),
    HEARING("Hearing calibration", "Per-ear, per-headphone"),
    MUSIC("Music", "Your tracks"),
    ABOUT("About", "Version, credits, notices"),
}

/**
 * Everything that is set once and then left alone.
 *
 * These used to be panels on the start screen, which meant crossing them every
 * time a session was started even though they change perhaps twice a year. A
 * modal keeps them available without putting them on the path.
 */
@Composable
fun PreferencesDialog(
    state: DesktopUiState,
    model: DesktopTrainerModel,
    onPickFolder: () -> Unit,
    onPickFiles: () -> Unit,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(PreferencePage.AUDIO) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC05080B))
            // Catches clicks on the scrim so they cannot reach the screen
            // behind, which would otherwise change a setting you cannot see.
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                onDismiss()
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(1000.dp)
                .height(660.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ShellColours.Background)
                .border(1.dp, Color(0xFF333C48), RoundedCornerShape(12.dp))
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {},
        ) {
            PreferencesTitleBar(onDismiss)
            Row(Modifier.fillMaxSize()) {
                PreferencesNav(page) { page = it }
                Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 26.dp, vertical = 22.dp)) {
                    when (page) {
                        PreferencePage.AUDIO -> AudioPage(state, model)
                        PreferencePage.HEARING -> HearingPage(state, model)
                        PreferencePage.MUSIC -> MusicPage(state, model, onPickFolder, onPickFiles)
                        PreferencePage.ABOUT -> AboutPage(state)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreferencesTitleBar(onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(ShellColours.Chrome)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Preferences", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Text("\u2715", fontSize = 14.sp, color = Color(0xFF9AA3AE))
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(ShellColours.Divider))
}

@Composable
private fun PreferencesNav(current: PreferencePage, onSelect: (PreferencePage) -> Unit) {
    Row {
        Column(
            Modifier
                .width(214.dp)
                .fillMaxHeight()
                .background(ShellColours.Chrome)
                .padding(vertical = 11.dp),
        ) {
            for (page in PreferencePage.entries) {
                val active = page == current
                Row(
                    Modifier
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) ShellColours.Selected else Color.Transparent)
                        .clickable { onSelect(page) },
                ) {
                    if (active) {
                        Box(Modifier.width(3.dp).height(50.dp).background(TrainerColours.Accent))
                    }
                    Column(Modifier.padding(horizontal = 15.dp, vertical = 9.dp)) {
                        Text(
                            page.title,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) TrainerColours.Accent else MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(page.subtitle, fontSize = 10.sp, color = ShellColours.Dim)
                    }
                }
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(ShellColours.Divider))
    }
}

/** Heading plus explanatory lines, repeated on every page. */
@Composable
private fun PageHeader(title: String, vararg lines: String) {
    Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    for (line in lines) {
        Text(line, fontSize = 11.5.sp, color = TrainerColours.Muted)
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun AudioPage(state: DesktopUiState, model: DesktopTrainerModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PageHeader(
            "Audio & devices",
            "Verify the output really is stereo before trusting any spatial result.",
        )

        Text(
            "CHANNEL CHECK",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = ShellColours.Dim,
        )
        Spacer(Modifier.height(9.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (check in ChannelCheck.entries) {
                CheckRow(
                    label = check.label,
                    playing = state.activeCheck == check,
                    onClick = { model.playCheck(check) },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (state.activeCheck != null) {
            OutlinedButton(onClick = model::stopCheck) { Text("Stop", fontSize = 11.sp) }
            Spacer(Modifier.height(10.dp))
        }
        InfoNote(
            state.activeCheck?.expectation
                ?: "\"Out of phase\" is the decisive test: it should sound wide with no centre. " +
                "If it goes quiet, something after the application is summing left and right " +
                "to mono, and every spatial category will be unanswerable.",
        )

        Spacer(Modifier.height(22.dp))
        SettingSwitch(
            label = "Compensate loudness",
            description = "Train on timbre and space, not on which version is louder.",
            checked = state.compensateLevel,
            onCheckedChange = model::setCompensateLevel,
        )
    }
}

@Composable
private fun CheckRow(label: String, playing: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(if (playing) ShellColours.Selected else ShellColours.Sunken)
            .border(
                1.dp,
                if (playing) TrainerColours.Accent else ShellColours.Outline,
                RoundedCornerShape(7.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 12.sp,
            color = if (playing) TrainerColours.Accent else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (playing) {
            Text("playing", fontSize = 10.sp, color = TrainerColours.Accent)
        }
    }
}

@Composable
private fun HearingPage(state: DesktopUiState, model: DesktopTrainerModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PageHeader(
            "Hearing calibration",
            "Calibration belongs to the headphones, not to you. A tone you cannot hear " +
                "might be your ears or might be the transducer, and swapping headphones " +
                "changes the answer, so the profile is stored per setup.",
        )

        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            ChoiceChip(
                title = "Headphones",
                trailing = "each ear",
                selected = state.profile.perEar,
                onClick = { model.setPerEarCalibration(true) },
            )
            ChoiceChip(
                title = "Speakers",
                trailing = "both together",
                selected = !state.profile.perEar,
                onClick = { model.setPerEarCalibration(false) },
            )
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "${state.profile.name}: ${state.profile.describe()}",
            fontSize = 12.sp,
            color = if (state.profile.isCalibrated) {
                MaterialTheme.colorScheme.onSurface
            } else {
                TrainerColours.Muted
            },
        )

        if (state.profile.isCalibrated) {
            Spacer(Modifier.height(10.dp))
            InfoNote(
                "Filter cutoffs and EQ bands outside this range are no longer offered, so you " +
                    "are never asked to identify something you cannot hear.",
            )
            if (state.profile.hasNotableAsymmetry) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Your ears differ noticeably at the top end. That is worth knowing: it makes " +
                        "the spatial categories harder for reasons unrelated to skill.",
                    fontSize = 11.sp,
                    color = TrainerColours.Wrong,
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Button(onClick = model::startCalibration) {
                Text(if (state.profile.isCalibrated) "Re-calibrate" else "Calibrate")
            }
            if (state.profile.isCalibrated) {
                OutlinedButton(onClick = model::clearCalibration) { Text("Clear") }
            }
        }
    }
}

@Composable
private fun MusicPage(
    state: DesktopUiState,
    model: DesktopTrainerModel,
    onPickFolder: () -> Unit,
    onPickFiles: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        PageHeader(
            "Music",
            "The tracks training plays. Use material you know well \u2014 the skill transfers " +
                "through real mixes, not through test tones.",
        )

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(ShellColours.Sunken)
                .border(1.dp, ShellColours.Divider, RoundedCornerShape(9.dp)),
        ) {
            if (state.tracks.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No tracks loaded.",
                        fontSize = 12.sp,
                        color = ShellColours.Dim,
                    )
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    for ((index, track) in state.tracks.withIndex()) {
                        if (index > 0) {
                            Box(
                                Modifier
                                    .padding(horizontal = 12.dp)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color(0xFF1D232B)),
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .width(3.dp)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(TrainerColours.Accent),
                            )
                            Spacer(Modifier.width(11.dp))
                            Text(
                                track.title,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(
                                Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .clickable { model.removeTrack(track) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("\u2715", fontSize = 11.sp, color = ShellColours.Dim)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onPickFiles) { Text("Add files\u2026", fontSize = 12.sp) }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(onClick = onPickFolder) { Text("Add folder\u2026", fontSize = 12.sp) }
            Spacer(Modifier.weight(1f))
            Text(
                "${state.tracks.size} track${if (state.tracks.size == 1) "" else "s"} \u00b7 " +
                    "${MaterialPool.MIN_RECOMMENDED}\u2013${MaterialPool.MAX_RECOMMENDED} recommended",
                fontSize = 11.sp,
                color = ShellColours.Dim,
            )
        }

        Spacer(Modifier.height(14.dp))
        InfoNote(
            "With no tracks loaded, training falls back to the built-in set: speech, voice " +
                "and guitar, a funk groove, two bands, an electronic track, a dense mix and " +
                "pink noise.",
        )
    }
}

@Composable
private fun AboutPage(state: DesktopUiState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(Modifier.size(34.dp, 32.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    AppInfo.NAME,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    "${AppInfo.TAGLINE} \u00b7 version ${AppInfo.VERSION}",
                    fontSize = 11.5.sp,
                    color = TrainerColours.Muted,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(AppInfo.CREDIT, fontSize = 12.sp, color = ShellColours.Body)
        Spacer(Modifier.height(18.dp))

        for (notice in AppInfo.notices) {
            Text(notice, fontSize = 11.sp, color = TrainerColours.Muted)
            Spacer(Modifier.height(12.dp))
        }

        Text(
            "Settings and statistics are stored in ${state.storeLocation}",
            fontSize = 10.sp,
            color = ShellColours.Dim,
        )
    }
}

@Composable
private fun ChoiceChip(
    title: String,
    trailing: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) ShellColours.Selected else ShellColours.Sunken)
            .border(
                1.dp,
                if (selected) TrainerColours.Accent else ShellColours.Outline,
                RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) TrainerColours.Accent else MaterialTheme.colorScheme.onSurface,
        )
        if (trailing != null) {
            Text(trailing, fontSize = 10.sp, color = ShellColours.Dim)
        }
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 12.5.sp)
            Text(description, fontSize = 11.sp, color = TrainerColours.Muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = TrainerColours.Accent,
                checkedThumbColor = ShellColours.Chrome,
            ),
        )
    }
}

/** A note that is information rather than a warning. */
@Composable
private fun InfoNote(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF141A22))
            .border(1.dp, Color(0xFF2A3D49), RoundedCornerShape(8.dp))
            .padding(14.dp),
    ) {
        Box(
            Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, TrainerColours.Accent, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("i", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TrainerColours.Accent)
        }
        Spacer(Modifier.width(11.dp))
        Text(text, fontSize = 11.sp, color = TrainerColours.Muted)
    }
}

