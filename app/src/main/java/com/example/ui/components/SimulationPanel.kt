package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MovementDef
import com.example.data.MovementMode
import com.example.data.StructureInvolvement
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun SimulationPanel(
    movement: MovementDef,
    isPlaying: Boolean,
    progress: Float,
    selectedStructureId: String?,
    onTogglePlay: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onSelectStructure: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Always pin primary structure first
    val orderedStructures = movement.structures.sortedByDescending { it.isPrimary }
    val primaryBadgeText = if (movement.mode == MovementMode.PATHOKINEMATICS) {
        "MAIN OVERLOADED STRUCTURE"
    } else {
        "MAIN MUSCLE"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Concise anatomical/clinical description
        Text(
            text = movement.description,
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryMuted
        )

        // Gold ROM highlight + optional Teal ghost note
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = BurnishedGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f))
            ) {
                Text(
                    text = movement.romText,
                    style = MaterialTheme.typography.labelMedium,
                    color = BurnishedGold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            if (movement.showGhostNormal) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = TealGhost.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, TealGhost.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(TealGhost, CircleShape)
                        )
                        Text(
                            text = "Teal ghost = normal position",
                            style = MaterialTheme.typography.labelSmall,
                            color = TealGhost
                        )
                    }
                }
            }
        }

        // Play / Pause pill + smooth gold timeline scrubber
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardEspresso,
            border = BorderStroke(1.dp, CardBorderGold)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onTogglePlay,
                    shape = RoundedCornerShape(999.dp),
                    color = SheetObsidian,
                    border = BorderStroke(1.dp, BurnishedGold),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("play_pause_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = BurnishedGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isPlaying) "Pause" else "Play",
                            style = MaterialTheme.typography.titleSmall,
                            color = IvoryPrimary
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Slider(
                        value = progress,
                        onValueChange = onScrubChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = BurnishedGold,
                            activeTrackColor = BurnishedGold,
                            inactiveTrackColor = CardBorderGold.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("timeline_scrubber")
                    )
                }

                Text(
                    text = "${(progress * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = BurnishedGold,
                    modifier = Modifier.width(38.dp)
                )
            }
        }

        // Interaction help text + compact 6-dot color legend
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Drag to orbit · Pinch to zoom · Tap a muscle or row to isolate",
                style = MaterialTheme.typography.bodySmall,
                color = IvorySubtle
            )
            LegendGrid()
        }

        HorizontalDivider(color = CardBorderGold.copy(alpha = 0.45f))

        // Scrollable structure list (primary pinned first)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            orderedStructures.forEach { st ->
                StructureRow(
                    structure = st,
                    primaryBadge = if (st.isPrimary) primaryBadgeText else null,
                    isSelected = st.id == selectedStructureId,
                    onClick = { onSelectStructure(st.id) }
                )
            }
        }
    }
}

@Composable
private fun LegendGrid() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LegendDot("Active · natural", StateActive, Modifier.weight(1f))
            LegendDot("Selected · brighter", StateSelected, Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LegendDot("Lengthening · faded", StateLengthening, Modifier.weight(1f))
            LegendDot("Weak", StateWeak, Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LegendDot("Under tension", StateTension, Modifier.weight(1f))
            LegendDot("Under compression", StateCompression, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            fontFamily = BodyFontFamily,
            fontSize = 11.sp,
            color = IvoryMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun StructureRow(
    structure: StructureInvolvement,
    primaryBadge: String?,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val stateCol = if (isSelected) StateSelected else structure.state.uiColor()
    val borderCol = when {
        isSelected -> BurnishedGold
        structure.isPrimary -> StateCompression
        else -> CardBorderGold
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) CardHighlightBg else CardEspresso,
        border = BorderStroke(if (isSelected || structure.isPrimary) 1.3.dp else 1.dp, borderCol),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("structure_row_${structure.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (primaryBadge != null) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = StateCompression
                ) {
                    Text(
                        text = primaryBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .background(stateCol, CircleShape)
                )
                Text(
                    text = structure.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) BurnishedGold else IvoryPrimary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = stateCol.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, stateCol.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = structure.state.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = stateCol,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = structure.detail,
                style = MaterialTheme.typography.bodySmall,
                color = IvoryMuted
            )
        }
    }
}
