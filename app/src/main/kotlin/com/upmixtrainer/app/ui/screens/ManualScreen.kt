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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.app.ui.Destination
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.Manual
import com.upmixtrainer.training.ManualBlock
import com.upmixtrainer.training.ManualSection

/**
 * The manual.
 *
 * Contents first, then a section: on a handheld there is no room for a list
 * beside the text, so the two are separate views and back returns to the list.
 * The content itself is [Manual], which both front ends read, so the guidance
 * cannot differ between them.
 */
@Composable
fun ManualScreen(
    /** The id of the open section, or null for the contents. */
    page: String?,
    helpsWithQuestion: Boolean,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val section = page?.let(Manual::section)
    if (section == null) {
        ManualContents(onOpen = { onOpen(it.id) }, modifier = modifier)
    } else {
        BackHandler(onBack = onBack)
        val whereTo = if (helpsWithQuestion) tr("Back to the question", "Zurück zur Frage") else tr("Contents", "Inhalt")
        ManualSectionView(section, whereTo, onBack, modifier)
    }
}

@Composable
private fun ManualContents(onOpen: (ManualSection) -> Unit, modifier: Modifier) {
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Text(Destination.MANUAL.label.text, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(
                tr("How to listen, and what to listen for.", "Wie du hinhörst und worauf du achtest."),
                fontSize = 12.sp,
                color = AcuityColours.Muted,
            )
        }

        for (chapter in Manual.chapters) {
            item {
                Text(
                    chapter.title.text.uppercase(),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    color = AcuityColours.Dim,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            items(chapter.sections.size) { index ->
                val section = chapter.sections[index]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AcuityColours.Chrome)
                        .clickable { onOpen(section) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(section.title.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text("\u203A", fontSize = 18.sp, color = AcuityColours.Dim)
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ManualSectionView(
    section: ManualSection,
    whereTo: String,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, AcuityColours.Outline, RoundedCornerShape(8.dp))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text("\u2039 $whereTo", fontSize = 12.sp, color = AcuityColours.Body)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(section.title.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }

        items(section.blocks.size) { index -> ManualBlockView(section.blocks[index]) }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ManualBlockView(block: ManualBlock) {
    when (block) {
        is ManualBlock.Heading -> Text(
            block.text.text.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = AcuityColours.Accent,
            modifier = Modifier.padding(top = 8.dp),
        )

        is ManualBlock.Paragraph -> Text(
            block.text.text,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = AcuityColours.Body,
        )

        is ManualBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (item in block.items) {
                Row {
                    Text("\u2022", fontSize = 13.sp, color = AcuityColours.Accent)
                    Spacer(Modifier.width(9.dp))
                    Text(item.text, fontSize = 13.sp, lineHeight = 19.sp, color = AcuityColours.Body)
                }
            }
        }

        is ManualBlock.Steps -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((index, item) in block.items.withIndex()) {
                Row {
                    Text(
                        "${index + 1}.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = AcuityColours.Accent,
                        modifier = Modifier.width(22.dp),
                    )
                    Text(item.text, fontSize = 13.sp, lineHeight = 19.sp, color = AcuityColours.Body)
                }
            }
        }

        is ManualBlock.Tip -> Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(AcuityColours.Selected)
                .border(1.dp, androidx.compose.ui.graphics.Color(0xFF2A3D49), RoundedCornerShape(8.dp))
                .padding(13.dp),
        ) {
            Text(block.text.text, fontSize = 12.sp, lineHeight = 18.sp, color = AcuityColours.Muted)
        }

        // Tables are wider than a handheld screen, so each row is stacked as a
        // labelled block rather than squeezed into columns that would truncate.
        is ManualBlock.Table -> Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(AcuityColours.Chrome)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (row in block.rows) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    row.forEachIndexed { index, cell ->
                        val header = block.headers.getOrNull(index)?.text.orEmpty()
                        if (index == 0) {
                            Text(cell.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text(
                                if (header.isBlank()) cell.text else "$header: ${cell.text}",
                                fontSize = 12.sp,
                                color = AcuityColours.Muted,
                            )
                        }
                    }
                }
            }
        }
    }
}
