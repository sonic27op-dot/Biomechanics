package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*

@Composable
fun TopNavChrome(
    title: String,
    breadcrumb: String?,
    showBack: Boolean,
    customMeshCount: Int,
    customModeActive: Boolean,
    showMusclesToggle: Boolean = false,
    musclesOn: Boolean = false,
    onToggleMuscles: () -> Unit = {},
    onHomeClick: () -> Unit,
    onBackClick: () -> Unit,
    onResetCameraClick: () -> Unit,
    onAssetsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Circular dark-gold Home button (always visible, 48.dp touch target)
        Surface(
            shape = CircleShape,
            color = SheetObsidian.copy(alpha = 0.86f),
            border = BorderStroke(1.dp, CardBorderGold)
        ) {
            IconButton(
                onClick = onHomeClick,
                modifier = Modifier.testTag("nav_home_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "Home",
                    tint = BurnishedGold,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        if (showBack) {
            Surface(
                shape = CircleShape,
                color = SheetObsidian.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, CardBorderGold)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("nav_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = IvoryPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
            if (!breadcrumb.isNullOrBlank()) {
                Text(
                    text = breadcrumb,
                    style = MaterialTheme.typography.labelMedium,
                    color = BurnishedGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = IvoryPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Small circular pill toggle on Home/Region Hub: Muscles: Off / On
        if (showMusclesToggle) {
            Surface(
                onClick = onToggleMuscles,
                shape = CircleShape,
                color = if (musclesOn) StateActive.copy(alpha = 0.22f) else SheetObsidian.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, if (musclesOn) StateActive else CardBorderGold.copy(alpha = 0.8f)),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .testTag("toggle_home_muscles")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(if (musclesOn) StateActive else IvorySubtle, CircleShape)
                    )
                    Text(
                        text = if (musclesOn) "Muscles: On" else "Muscles: Off",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (musclesOn) IvoryPrimary else IvoryMuted,
                        maxLines = 1
                    )
                }
            }
        }

        // Camera recenter button for easy orbit recovery
        Surface(
            shape = CircleShape,
            color = SheetObsidian.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, CardBorderGold.copy(alpha = 0.7f))
        ) {
            IconButton(
                onClick = onResetCameraClick,
                modifier = Modifier.testTag("reset_camera_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset 3D camera",
                    tint = IvoryMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        // Top-right circular dark-gold Assets / 3D Mesh Manager button
        Box {
            Surface(
                shape = CircleShape,
                color = if (customModeActive) CardEspresso else SheetObsidian.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, if (customModeActive) BurnishedGold else CardBorderGold)
            ) {
                IconButton(
                    onClick = onAssetsClick,
                    modifier = Modifier.testTag("nav_mesh_manager_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = "Open 3D Mesh Manager",
                        tint = BurnishedGold,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            if (customMeshCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(9.dp)
                        .background(if (customModeActive) TealGhost else BurnishedGold, CircleShape)
                )
            }
        }
    }
}
