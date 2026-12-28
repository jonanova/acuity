package com.upmixtrainer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.app.ui.AppUiState
import com.upmixtrainer.app.ui.AppViewModel
import com.upmixtrainer.app.ui.components.BrandMark
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.dsp.ChannelCheck
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.tr
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.Calibration
import com.upmixtrainer.training.ListeningProfile

/**
 * Everything set once and then left alone.
 *
 * A full screen rather than the desktop's modal: a dialog large enough to hold
 * this would cover the display anyway, and Android's back gesture already
 * means "close this".
 */
@Composable
fun PreferencesScreen(
    state: AppUiState,
    model: AppViewModel,
    /** The channel check that plays, if one does. */
    activeCheck: ChannelCheck?,
    onCheck: (ChannelCheck) -> Unit,
    onCalibrate: () -> Unit,
    onAddMusic: () -> Unit,
    onRemoveTrack: (MaterialReference) -> Unit,
    onClose: () -> Unit,
    scroll: LazyListState,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 16.dp),
        state = scroll,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("Preferences", "Einstellungen"),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, AcuityColours.Outline, RoundedCornerShape(8.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(tr("Done", "Fertig"), fontSize = 12.sp, color = AcuityColours.Accent)
                }
            }
        }

        item { SettingsLabel(tr("Music", "Musik")) }
        item {
            Text(
                AppInfo.MUSIC_HINT.text,
                fontSize = 12.sp,
                color = AcuityColours.Muted,
            )
        }

        if (state.ownTracks.isEmpty()) {
            item {
                InfoNote(AppInfo.NO_OWN_SONGS.text)
            }
        } else {
            items(state.tracks.size) { index ->
                val track = state.tracks[index]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(AcuityColours.Chrome)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(AcuityColours.Accent),
                    )
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            BuiltInSignalProvider.titleOf(track).text,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        track.artist?.let {
                            Text(it, fontSize = 11.sp, color = AcuityColours.Muted)
                        }
                    }
                    // Built-in tracks are part of the app and cannot be removed.
                    if (track in state.ownTracks) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onRemoveTrack(track) }
                                .padding(10.dp),
                        ) {
                            Text("\u2715", fontSize = 13.sp, color = AcuityColours.Dim)
                        }
                    }
                }
            }
        }

        item {
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, AcuityColours.Outline, RoundedCornerShape(8.dp))
                    .clickable(onClick = onAddMusic)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(tr("Add songs\u2026", "Lieder hinzufügen\u2026"), fontSize = 12.sp, color = AcuityColours.Body)
            }
        }

        item { SettingsLabel(tr("Channel check", "Kanalprüfung")) }
        item { Text(ChannelCheck.PURPOSE.text, fontSize = 12.sp, color = AcuityColours.Muted) }
        items(ChannelCheck.entries) { check -> CheckRow(check.label.text, playing = check == activeCheck) { onCheck(check) } }
        item { InfoNote(ChannelCheck.advice(activeCheck).text) }

        item { SettingsLabel(Calibration.TITLE.text) }
        item { Text(Calibration.PURPOSE.text, fontSize = 12.sp, color = AcuityColours.Muted) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                val perEar = state.profile.perEar
                SetupChip(Calibration.HEADPHONES.text, Calibration.EACH_EAR.text, perEar, Modifier.weight(1f)) { model.setPerEarCalibration(true) }
                SetupChip(Calibration.SPEAKERS.text, Calibration.BOTH_EARS.text, !perEar, Modifier.weight(1f)) { model.setPerEarCalibration(false) }
            }
        }
        item { HearingResult(state.profile, onCalibrate, onDelete = model::clearCalibration) }

        item { SettingsLabel(tr("Listening", "Hören")) }
        item {
            SettingSwitch(
                label = tr("Compensate loudness", "Lautstärke ausgleichen"),
                description = AppInfo.LOUDNESS_HINT.text,
                checked = state.compensateLevel,
                onCheckedChange = model::setCompensateLevel,
            )
        }
        item {
            InfoNote(
                tr(
                    "Use headphones with a cable. Bluetooth changes the sound a little, and that spoils the exercises about space.",
                    "Nimm Kopfhörer mit Kabel. Bluetooth verändert den Klang ein wenig, und das stört bei den Übungen zum Raum.",
                ),
            )
        }

        // In both languages, or whoever landed in the wrong one could not find the way back.
        item { SettingsLabel("Language \u00b7 Sprache") }
        item { Text(AppInfo.LANGUAGE_HINT.text, fontSize = 12.sp, color = AcuityColours.Muted) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                for (language in Language.entries) {
                    LanguageChip(language, selected = language == state.language) { model.setLanguage(language) }
                }
            }
        }

        item { SettingsLabel(tr("About", "Über die App")) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(Modifier.width(30.dp).height(28.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(AppInfo.NAME, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${AppInfo.TAGLINE.text} \u00b7 ${tr("version", "Version")} ${AppInfo.VERSION}",
                        fontSize = 11.sp,
                        color = AcuityColours.Muted,
                    )
                }
            }
        }
        item { Text(AppInfo.CREDIT.text, fontSize = 12.sp, color = AcuityColours.Body) }

        items(AppInfo.notices.size) { index ->
            Text(
                AppInfo.notices[index].text,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = AcuityColours.Muted,
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** One of the channel checks. A tap plays it, another one stops it. */
@Composable
private fun CheckRow(label: String, playing: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (playing) AcuityColours.Selected else AcuityColours.Sunken)
            .border(1.dp, if (playing) AcuityColours.Accent else AcuityColours.Outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        val colour = if (playing) AcuityColours.Accent else AcuityColours.Body
        Text(label, fontSize = 13.sp, color = colour, modifier = Modifier.weight(1f))
        Text(if (playing) tr("Stop", "Stopp") else tr("Play", "Abspielen"), fontSize = 12.sp, color = colour)
    }
}

/** What the calibration measures with. */
@Composable
private fun SetupChip(title: String, how: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) AcuityColours.Selected else AcuityColours.Sunken)
            .border(1.dp, if (selected) AcuityColours.Accent else AcuityColours.Outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (selected) AcuityColours.Accent else AcuityColours.Body)
        Text(how, fontSize = 11.sp, color = AcuityColours.Muted)
    }
}

@Composable
private fun HearingResult(profile: ListeningProfile, onMeasure: () -> Unit, onDelete: () -> Unit) {
    val measured = profile.isCalibrated
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(Calibration.result(profile).text, fontSize = 13.sp, color = if (measured) AcuityColours.Body else AcuityColours.Muted)
        if (measured) InfoNote(Calibration.WHAT_IT_CHANGES.text)
        if (measured && profile.hasNotableAsymmetry) Text(Calibration.EARS_DIFFER.text, fontSize = 12.sp, color = AcuityColours.Wrong)
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Button(onClick = onMeasure) { Text(Calibration.start(profile).text) }
            if (measured) OutlinedButton(onClick = onDelete) { Text(Calibration.DELETE.text) }
        }
    }
}

@Composable
private fun LanguageChip(language: Language, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        language.ownName,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (selected) AcuityColours.Accent else AcuityColours.Body,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) AcuityColours.Selected else AcuityColours.Sunken)
            .border(1.dp, if (selected) AcuityColours.Accent else AcuityColours.Outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    )
}

@Composable
private fun SettingsLabel(text: String) {
    Text(
        text.uppercase(),
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        color = AcuityColours.Dim,
        modifier = Modifier.padding(top = 12.dp),
    )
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
            Text(label, fontSize = 13.sp)
            Text(description, fontSize = 11.sp, color = AcuityColours.Muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = AcuityColours.Accent,
                checkedThumbColor = AcuityColours.Chrome,
            ),
        )
    }
}

@Composable
internal fun InfoNote(text: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(AcuityColours.Selected)
            .border(1.dp, androidx.compose.ui.graphics.Color(0xFF2A3D49), RoundedCornerShape(8.dp))
            .padding(13.dp),
    ) {
        Text(text, fontSize = 11.5.sp, lineHeight = 17.sp, color = AcuityColours.Muted)
    }
}
