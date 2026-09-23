package com.upmixtrainer.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference

/**
 * Programme material picker.
 *
 * Several tracks are chosen rather than one. Each question then draws a random
 * track from the selection at a random offset, so the listener trains on the
 * processing rather than learning one familiar passage.
 */
@Composable
fun MaterialScreen(
    tracks: List<MaterialReference>,
    selected: Set<String>,
    onToggle: (MaterialReference) -> Unit,
    onImportFile: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "PROGRAMME MATERIAL",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.primary,
        )

        Text(
            text = "Choose ${MaterialPool.MIN_RECOMMENDED} to ${MaterialPool.MAX_RECOMMENDED} " +
                "tracks you know well. Each question picks one at random and starts at a " +
                "random point.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(onClick = onImportFile, modifier = Modifier.fillMaxWidth()) {
            Text("Import audio from this device")
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(tracks.size) { index ->
                val reference = tracks[index]
                TrackRow(
                    reference = reference,
                    checked = reference.externalId in selected,
                    onToggle = { onToggle(reference) },
                )
            }
        }

        Button(
            onClick = onStart,
            enabled = selected.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (selected.isEmpty()) "Select at least one track"
                else "Start session with ${selected.size} track(s)",
            )
        }
    }
}

@Composable
private fun TrackRow(
    reference: MaterialReference,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f)) {
                Text(reference.title, style = MaterialTheme.typography.bodyMedium)
                reference.artist?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
