package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun MeshManagerDrawer(
    visible: Boolean,
    renderMode: MeshRenderMode,
    packAlignmentMode: PackAlignmentMode,
    packCalibration: GlobalPackCalibration,
    importedMeshes: List<ImportedMeshRecord>,
    isImporting: Boolean,
    importProgressCurrent: Int,
    importProgressTotal: Int,
    importSummaryBadge: String?,
    statusMessage: String?,
    cachedMeshBytes: Long = 0L,
    storageUnavailable: Boolean = false,
    storageWarningMessage: String? = null,
    onDismiss: () -> Unit,
    onModeChange: (MeshRenderMode) -> Unit,
    onPackModeChange: (PackAlignmentMode) -> Unit,
    onUpdatePackCalibration: (GlobalPackCalibration) -> Unit,
    onFlipPack180: () -> Unit,
    onResetPackCalibration: () -> Unit,
    onImportUris: (List<android.net.Uri>) -> Unit,
    onReassignSlot: (String, String?) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onUpdateTransform: (String, ImportedMeshTransform) -> Unit,
    onRemoveMesh: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportUris(uris)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim backdrop
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidBlack.copy(alpha = 0.62f))
                    .clickable(onClick = onDismiss)
            )
        }

        // Slide-over dark-obsidian drawer from right
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp),
                color = SheetObsidian,
                border = BorderStroke(1.dp, CardBorderGold),
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 420.dp)
                    .testTag("mesh_manager_drawer")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = BurnishedGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "3D Mesh Manager",
                                style = MaterialTheme.typography.headlineSmall,
                                color = IvoryPrimary
                            )
                            Text(
                                text = "Local .zip, .glb, or .gltf · auto-normalized & rig-mounted",
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryMuted
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("mesh_manager_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close 3D Mesh Manager",
                                tint = IvoryPrimary
                            )
                        }
                    }

                    // Top mode toggle: Procedural Rig vs Custom CT / BodyParts3D Meshes
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardEspresso,
                        border = BorderStroke(1.dp, CardBorderGold)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ModeTogglePill(
                                label = "Procedural Rig",
                                selected = renderMode == MeshRenderMode.PROCEDURAL,
                                onClick = { onModeChange(MeshRenderMode.PROCEDURAL) },
                                testTag = "mode_procedural",
                                modifier = Modifier.weight(1f)
                            )
                            ModeTogglePill(
                                label = "Custom CT / BodyParts3D",
                                selected = renderMode == MeshRenderMode.CUSTOM,
                                onClick = { onModeChange(MeshRenderMode.CUSTOM) },
                                testTag = "mode_custom",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Upload multi-file / ZIP archive button card
                    Surface(
                        onClick = {
                            if (!isImporting) {
                                pickerLauncher.launch(arrayOf("*/*"))
                            }
                        },
                        enabled = !isImporting,
                        shape = RoundedCornerShape(16.dp),
                        color = CardEspresso,
                        border = BorderStroke(1.2.dp, BurnishedGold.copy(alpha = if (isImporting) 0.45f else 0.85f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mesh_upload_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    color = BurnishedGold,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.FolderZip,
                                    contentDescription = null,
                                    tint = BurnishedGold,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Import .zip, .glb, or .gltf Meshes",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = IvoryPrimary
                                )
                                Text(
                                    text = "Upload biomechanics_all_glbs.zip or select multiple bone & muscle files",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IvoryMuted
                                )
                            }
                        }
                    }

                    // Sleek gold sequential loading progress bar
                    if (isImporting) {
                        val fraction = if (importProgressTotal > 0) {
                            (importProgressCurrent.toFloat() / importProgressTotal.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardEspresso,
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mesh_import_progress_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = statusMessage ?: if (importProgressTotal > 0) {
                                            "Unzipping & mounting $importProgressCurrent / $importProgressTotal meshes…"
                                        } else {
                                            "Inspecting archive…"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = IvoryPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (importProgressTotal > 0) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${(fraction * 100f).roundToInt()}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BurnishedGold
                                        )
                                    }
                                }
                                if (importProgressTotal > 0) {
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        color = BurnishedGold,
                                        trackColor = CardBorderGold.copy(alpha = 0.35f),
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .testTag("mesh_import_progress_bar")
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        color = BurnishedGold,
                                        trackColor = CardBorderGold.copy(alpha = 0.35f),
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                }
                            }
                        }
                    } else if (!importSummaryBadge.isNullOrBlank()) {
                        // Concise summary badge once finished (e.g., "Loaded 75 meshes · 17 bones, 58 muscles")
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BurnishedGold.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mesh_summary_badge")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(TealGhost, CircleShape)
                                )
                                Text(
                                    text = statusMessage ?: importSummaryBadge,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = IvoryPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else if (!statusMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TealGhost.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, TealGhost.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Compact offline cache status indicator beneath summary pill
                    if (storageUnavailable) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StateCompression.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StateCompression.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mesh_cache_warning")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = StateSelected,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = storageWarningMessage?.let { "Session only · local storage unavailable ($it)" }
                                        ?: "Session only · local storage unavailable",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IvoryPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else if (cachedMeshBytes > 0L) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .testTag("mesh_cache_status"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = BurnishedGold.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Saved offline · ${MeshStorageRepository.formatCacheSizeMb(cachedMeshBytes)} cached on device",
                                style = MaterialTheme.typography.labelSmall,
                                color = IvoryMuted
                            )
                        }
                    }

                    // Mapping table header + Clear All button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "IMPORTED ASSETS (${importedMeshes.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = BurnishedGold
                        )
                        if (importedMeshes.isNotEmpty() || isImporting) {
                            Surface(
                                onClick = onClearAll,
                                shape = RoundedCornerShape(999.dp),
                                color = StateActive.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, StateActive.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("mesh_clear_all")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteSweep,
                                        contentDescription = "Clear all imported meshes and local offline cache",
                                        tint = StateActive,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Clear All & Cache",
                                        color = StateActive,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }

                    if (importedMeshes.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CardEspresso.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, CardBorderGold.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .wrapContentHeight(Alignment.Top)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewInAr,
                                    contentDescription = null,
                                    tint = IvorySubtle,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "No custom meshes loaded",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = IvoryPrimary
                                )
                                Text(
                                    text = "Upload biomechanics_all_glbs.zip or individual .glb / .gltf files. Names matching bones (e.g. femur_l, pelvis) or any of the 66 muscles (or FMA IDs) auto-map directly into the animated rig.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IvoryMuted
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "global_pack_calibration") {
                                GlobalPackCalibrationCard(
                                    packAlignmentMode = packAlignmentMode,
                                    calibration = packCalibration,
                                    onPackModeChange = onPackModeChange,
                                    onUpdateCalibration = onUpdatePackCalibration,
                                    onFlip180 = onFlipPack180,
                                    onReset = onResetPackCalibration
                                )
                            }
                            items(
                                items = importedMeshes,
                                key = { it.id }
                            ) { rec ->
                                ImportedMeshCard(
                                    record = rec,
                                    showIndividualSliders = packAlignmentMode == PackAlignmentMode.SINGLE_STANDALONE,
                                    onReassignSlot = { slotId -> onReassignSlot(rec.id, slotId) },
                                    onToggleVisibility = { onToggleVisibility(rec.id) },
                                    onUpdateTransform = { t -> onUpdateTransform(rec.id, t) },
                                    onRemove = { onRemoveMesh(rec.id) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = CardBorderGold.copy(alpha = 0.4f))
                    Text(
                        text = "Compatible with NIH Visible Human (NLM Terms) & BodyParts3D (CC BY-SA 2.1 Japan). Imported bone meshes automatically generate a 22% teal ghost clone in Pathokinematics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IvorySubtle
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) BurnishedGold else SheetObsidian.copy(alpha = 0.0f),
        modifier = modifier
            .heightIn(min = 44.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) VoidBlack else IvoryMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlobalPackCalibrationCard(
    packAlignmentMode: PackAlignmentMode,
    calibration: GlobalPackCalibration,
    onPackModeChange: (PackAlignmentMode) -> Unit,
    onUpdateCalibration: (GlobalPackCalibration) -> Unit,
    onFlip180: () -> Unit,
    onReset: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardEspresso,
        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("global_pack_calibration_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = BurnishedGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "GLOBAL PACK CALIBRATION",
                        style = MaterialTheme.typography.labelMedium,
                        color = BurnishedGold
                    )
                }
                TextButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("reset_pack_calibration")
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryMuted
                    )
                }
            }

            // Co-Registered Pack (default) vs Single Standalone Mesh toggle
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SheetObsidian,
                border = BorderStroke(1.dp, CardBorderGold)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeTogglePill(
                        label = "Co-Registered Pack",
                        selected = packAlignmentMode == PackAlignmentMode.CO_REGISTERED_PACK,
                        onClick = { onPackModeChange(PackAlignmentMode.CO_REGISTERED_PACK) },
                        testTag = "pack_mode_coregistered",
                        modifier = Modifier.weight(1f)
                    )
                    ModeTogglePill(
                        label = "Single Standalone",
                        selected = packAlignmentMode == PackAlignmentMode.SINGLE_STANDALONE,
                        onClick = { onPackModeChange(PackAlignmentMode.SINGLE_STANDALONE) },
                        testTag = "pack_mode_standalone",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (packAlignmentMode == PackAlignmentMode.CO_REGISTERED_PACK) {
                Text(
                    text = "One shared scale & origin across all bones and muscles preserves exact BodyParts3D CT alignment.",
                    style = MaterialTheme.typography.bodySmall,
                    color = IvoryMuted
                )
                TransformSliderRow(
                    label = "Scale",
                    valueText = "${String.format("%.2f", calibration.scale)}×",
                    value = calibration.scale,
                    range = 0.50f..2.00f,
                    onChange = { onUpdateCalibration(calibration.copy(scale = it)) }
                )
                TransformSliderRow(
                    label = "Y-Offset",
                    valueText = "${String.format("%+.2f", calibration.offsetY)} m",
                    value = calibration.offsetY,
                    range = -0.45f..0.45f,
                    onChange = { onUpdateCalibration(calibration.copy(offsetY = it)) }
                )
                Surface(
                    onClick = onFlip180,
                    shape = RoundedCornerShape(10.dp),
                    color = if (calibration.flipY180) BurnishedGold.copy(alpha = 0.22f) else SheetObsidian,
                    border = BorderStroke(1.dp, if (calibration.flipY180) BurnishedGold else CardBorderGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .testTag("flip_pack_180_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flip,
                            contentDescription = null,
                            tint = if (calibration.flipY180) BurnishedGold else IvoryPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (calibration.flipY180) "Flip Front/Back 180° (Active)" else "Flip Front/Back 180°",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (calibration.flipY180) BurnishedGold else IvoryPrimary
                        )
                    }
                }
            } else {
                Text(
                    text = "Standalone mode centers and fits each uploaded mesh independently using the sliders on each card below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = IvoryMuted
                )
            }
        }
    }
}

@Composable
private fun ImportedMeshCard(
    record: ImportedMeshRecord,
    showIndividualSliders: Boolean,
    onReassignSlot: (String?) -> Unit,
    onToggleVisibility: () -> Unit,
    onUpdateTransform: (ImportedMeshTransform) -> Unit,
    onRemove: () -> Unit
) {
    var slotMenuOpen by remember { mutableStateOf(false) }
    val slotLabel = record.slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it]?.label } ?: "Unassigned (pelvis origin)"
    val isBone = record.slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it]?.kind == MeshSlotKind.BONE } ?: false

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardEspresso,
        border = BorderStroke(1.dp, if (record.visible) CardBorderGold else CardBorderGold.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = IvoryPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${record.vertexCount / 3} tris · ${if (isBone) "Ivory CT Bone + Teal ghost" else "Interactive Muscle State"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = IvorySubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleVisibility) {
                    Icon(
                        imageVector = if (record.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (record.visible) "Hide mesh" else "Show mesh",
                        tint = if (record.visible) BurnishedGold else IvorySubtle,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove mesh",
                        tint = StateActive,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Slot reassignment dropdown
            Box {
                Surface(
                    onClick = { slotMenuOpen = true },
                    shape = RoundedCornerShape(10.dp),
                    color = SheetObsidian,
                    border = BorderStroke(1.dp, CardBorderGold.copy(alpha = 0.8f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = slotLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (record.slotId != null) BurnishedGold else IvoryMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Choose slot",
                            tint = BurnishedGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = slotMenuOpen,
                    onDismissRequest = { slotMenuOpen = false },
                    modifier = Modifier
                        .background(SheetObsidian)
                        .heightIn(max = 320.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("Unassigned (pelvis origin)", color = IvoryMuted, fontSize = 12.sp) },
                        onClick = {
                            slotMenuOpen = false
                            onReassignSlot(null)
                        }
                    )
                    HorizontalDivider(color = CardBorderGold.copy(alpha = 0.35f))
                    MeshSlotCatalog.ALL_SLOTS.forEach { slot ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = slot.label,
                                    color = if (slot.kind == MeshSlotKind.BONE) IvoryPrimary else StateSelected,
                                    fontSize = 12.sp
                                )
                            },
                            onClick = {
                                slotMenuOpen = false
                                onReassignSlot(slot.id)
                            }
                        )
                    }
                }
            }

            // Show per-mesh alignment sliders ONLY in Single Standalone Mesh mode
            if (showIndividualSliders) {
                TransformSliderRow(
                    label = "Scale",
                    valueText = "${String.format("%.2f", record.transform.scale)}×",
                    value = record.transform.scale,
                    range = 0.25f..3.0f,
                    onChange = { onUpdateTransform(record.transform.copy(scale = it)) }
                )
                TransformSliderRow(
                    label = "Y-Offset",
                    valueText = "${String.format("%+.2f", record.transform.offsetY)} m",
                    value = record.transform.offsetY,
                    range = -0.35f..0.35f,
                    onChange = { onUpdateTransform(record.transform.copy(offsetY = it)) }
                )
                TransformSliderRow(
                    label = "Rot-Y",
                    valueText = "${record.transform.rotationYDeg.roundToInt()}°",
                    value = record.transform.rotationYDeg,
                    range = -180f..180f,
                    onChange = { onUpdateTransform(record.transform.copy(rotationYDeg = it)) }
                )
            }
        }
    }
}

@Composable
private fun TransformSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = IvoryMuted,
            modifier = Modifier.width(52.dp)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = BurnishedGold,
                activeTrackColor = BurnishedGold,
                inactiveTrackColor = CardBorderGold.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = BurnishedGold,
            modifier = Modifier.width(46.dp)
        )
    }
}
