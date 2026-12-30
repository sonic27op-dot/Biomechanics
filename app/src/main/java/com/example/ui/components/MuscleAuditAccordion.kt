package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AuditResult
import com.example.ui.theme.*

@Composable
fun MuscleAuditAccordion(
    audit: AuditResult,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardEspresso.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (expanded) BurnishedGold else GoldSoft.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onToggle,
                color = CardEspresso.copy(alpha = 0.0f),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("muscle_audit_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowRight,
                        contentDescription = if (expanded) "Collapse muscle audit" else "Expand muscle audit",
                        tint = BurnishedGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Muscle audit: ${audit.uniqueCount} of ${audit.expectedCount} present · ${audit.missingCount} missing",
                        style = MaterialTheme.typography.titleSmall,
                        color = BurnishedGold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "All muscles verified",
                        tint = if (audit.missingCount == 0 && audit.duplicateIds.isEmpty()) AuditCheckGreen else StateTension,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = CardBorderGold.copy(alpha = 0.5f))
                    audit.byRegion.forEach { (region, muscles) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = region.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BurnishedGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${muscles.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IvoryMuted
                                )
                            }
                            muscles.forEach { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = AuditCheckGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = m.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = IvoryPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = m.architecture.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IvorySubtle
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
