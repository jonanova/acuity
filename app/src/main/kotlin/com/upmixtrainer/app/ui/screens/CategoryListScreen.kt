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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.upmixtrainer.training.CategoryEntry
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.CategoryStatus

/**
 * The category home screen (FR-2).
 *
 * Planned categories are listed greyed out rather than hidden. A listener
 * choosing a training plan benefits from seeing the whole syllabus, and it
 * keeps the app honest about what is finished.
 */
@Composable
fun CategoryListScreen(
    onCategorySelected: (String) -> Unit,
    levelFor: (String) -> Int,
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
            text = "TRAINING CATEGORIES",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.primary,
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CategoryRegistry.entries) { entry ->
                CategoryRow(
                    entry = entry,
                    level = levelFor(entry.id),
                    onClick = { onCategorySelected(entry.id) },
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(
    entry: CategoryEntry,
    level: Int,
    onClick: () -> Unit,
) {
    val available = entry.status == CategoryStatus.AVAILABLE
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = available, onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (available) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${entry.number}. ${entry.workingTitle}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (available) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = entry.hiddenParameter,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = if (available) "Level $level" else "Planned",
                style = MaterialTheme.typography.labelLarge,
                color = if (available) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
