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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.training.AppInfo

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
    onAddMusic: () -> Unit,
    onRemoveTrack: (MaterialReference) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Preferences",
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
                    Text("Done", fontSize = 12.sp, color = AcuityColours.Accent)
                }
            }
        }

        item { SettingsLabel("Music") }
        item {
            Text(
                "The tracks training plays. Use material you know well \u2014 the skill " +
                    "transfers through real mixes, not through test tones.",
                fontSize = 12.sp,
                color = AcuityColours.Muted,
            )
        }

        if (state.ownTracks.isEmpty()) {
            item {
                InfoNote(
                    "No tracks loaded. Training falls back to the built-in set: speech, " +
                        "voice and guitar, a funk groove, two bands, an electronic track, " +
                        "a dense mix and pink noise.",
                )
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
                            track.title,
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
                Text("Add music\u2026", fontSize = 12.sp, color = AcuityColours.Body)
            }
        }

        item { SettingsLabel("Listening") }
        item {
            SettingSwitch(
                label = "Compensate loudness",
                description = "Train on timbre and space, not on which version is louder.",
                checked = state.compensateLevel,
                onCheckedChange = model::setCompensateLevel,
            )
        }
        item {
            InfoNote(
                "Use wired headphones. Bluetooth resamples and adds delay, which makes " +
                    "the spatial categories unreliable for reasons that have nothing to do " +
                    "with your hearing.",
            )
        }

        item { SettingsLabel("About") }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(Modifier.width(30.dp).height(28.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(AppInfo.NAME, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${AppInfo.TAGLINE} \u00b7 version ${AppInfo.VERSION}",
                        fontSize = 11.sp,
                        color = AcuityColours.Muted,
                    )
                }
            }
        }
        item { Text(AppInfo.CREDIT, fontSize = 12.sp, color = AcuityColours.Body) }

        items(AppInfo.notices.size) { index ->
            Text(
                AppInfo.notices[index],
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = AcuityColours.Muted,
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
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
private fun InfoNote(text: String) {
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
