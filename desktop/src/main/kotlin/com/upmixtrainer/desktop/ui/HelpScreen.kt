package com.upmixtrainer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.Manual
import com.upmixtrainer.training.ManualBlock
import com.upmixtrainer.training.ManualSection
import kotlin.math.sqrt

/**
 * The manual.
 *
 * Contents on the left, page on the right. The content itself lives in the
 * training module so that it can be tested against the category registry and
 * shared with the Android app.
 */
@Composable
fun HelpScreen(
    modifier: Modifier = Modifier,
    initialSectionId: String? = null,
) {
    var selectedId by remember {
        mutableStateOf(initialSectionId ?: Manual.sections.first().id)
    }
    val section = Manual.section(selectedId) ?: Manual.sections.first()

    Row(modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        ContentsPane(
            selectedId = section.id,
            onSelect = { selectedId = it },
            modifier = Modifier.width(250.dp).fillMaxHeight(),
        )
        // A new page starts at its top, however far the last one was scrolled.
        key(section.id) { SectionPane(section, Modifier.weight(1f).fillMaxHeight()) }
    }
}

@Composable
private fun ContentsPane(
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            Destination.MANUAL.label.text.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = TrainerColours.Accent,
            modifier = Modifier.padding(bottom = 6.dp),
        )

        for (chapter in Manual.chapters) {
            Text(
                chapter.title.text.uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = TrainerColours.Muted,
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
            )
            for (section in chapter.sections) {
                val selected = section.id == selectedId
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (selected) TrainerColours.Accent.copy(alpha = 0.18f)
                            else Color.Transparent,
                        )
                        .clickable { onSelect(section.id) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Text(
                        section.title.text,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) {
                            TrainerColours.Accent
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionPane(section: ManualSection, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            section.title.text,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        for (block in section.blocks) {
            ManualBlockView(block)
        }
    }
}

@Composable
private fun ManualBlockView(block: ManualBlock) {
    when (block) {
        is ManualBlock.Heading -> Text(
            block.text.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = TrainerColours.Accent,
            modifier = Modifier.padding(top = 8.dp),
        )

        is ManualBlock.Paragraph -> Text(
            block.text.text,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )

        is ManualBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (item in block.items) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .padding(top = 7.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(TrainerColours.Accent),
                    )
                    Text(
                        item.text,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        is ManualBlock.Steps -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((index, item) in block.items.withIndex()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(TrainerColours.Accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${index + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrainerColours.Accent)
                    }
                    Text(
                        item.text,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        is ManualBlock.Tip -> Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(TrainerColours.Accent.copy(alpha = 0.1f))
                .border(1.dp, TrainerColours.Accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(tr("TIP", "TIPP"), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TrainerColours.Accent)
            Text(
                block.text.text,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        is ManualBlock.Table -> ManualTable(block)
    }
}

/**
 * A plain table.
 *
 * A column gets its width by its longest text, but not in full proportion: a
 * short answer beside a long explanation still needs to fit on its line.
 */
@Composable
private fun ManualTable(table: ManualBlock.Table) {
    val widths = table.headers.indices.map { column ->
        sqrt((table.rows.map { it[column] } + table.headers[column]).maxOf { it.text.length }.coerceAtLeast(9).toFloat())
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for ((column, header) in table.headers.withIndex()) {
                Text(
                    header.text.uppercase(),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = TrainerColours.Accent,
                    modifier = Modifier.weight(widths[column]),
                )
            }
        }
        for ((index, row) in table.rows.withIndex()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        if (index % 2 == 0) Color.Transparent
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                for ((column, cell) in row.withIndex()) {
                    Text(
                        cell.text,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(widths[column]),
                    )
                }
            }
        }
    }
}
