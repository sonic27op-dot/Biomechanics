package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.*
import com.example.engine.AnatomyViewport
import com.example.engine.SceneProjectionState
import com.example.engine.SceneRenderInput
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.BiomechanicsViewModel
import kotlin.math.abs

@Composable
fun BiomechanicsApp(
    viewModel: BiomechanicsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var projection by remember { mutableStateOf(SceneProjectionState()) }

    LaunchedEffect(Unit) {
        viewModel.hydrateSavedMeshes(context)
    }

    val showBack = state.backStack.size > 1
    BackHandler(enabled = state.meshManagerOpen || showBack) {
        if (state.meshManagerOpen) {
            viewModel.setMeshManagerOpen(false)
        } else {
            viewModel.navigateBack()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        val totalHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
        var dragOffsetFraction by remember { mutableFloatStateOf(0f) }

        val targetFraction = (state.sheetSnap.fraction + dragOffsetFraction).coerceIn(0.18f, 0.84f)
        val animatedFraction by animateFloatAsState(
            targetValue = if (abs(dragOffsetFraction) > 0.001f) targetFraction else state.sheetSnap.fraction,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioLowBouncy),
            label = "sheet_fraction"
        )

        // 1. Pure black full-bleed OpenGL ES 3D Viewport
        AnatomyViewport(
            renderInput = SceneRenderInput(
                movement = state.activeMovement,
                progress = state.progress,
                selectedStructureId = state.selectedStructureId,
                cameraPreset = state.activeCameraPreset,
                sheetFraction = animatedFraction,
                cameraResetToken = state.cameraResetToken,
                meshRenderMode = state.meshRenderMode,
                importedMeshes = state.importedMeshes,
                showAllMusclesOnHome = state.showAllMusclesOnHome,
                packAlignmentMode = state.packAlignmentMode,
                packCalibration = state.packCalibration
            ),
            onProjectionUpdate = { projection = it },
            onMuscleTap = { structId -> viewModel.toggleSelectStructure(structId) },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Strict external leader lines & margin pills (shown during simulations/previews)
        if (state.activeMovement != null) {
            LeaderOverlay(
                projection = projection,
                sheetFraction = animatedFraction,
                onSelectStructure = { id -> viewModel.toggleSelectStructure(id) },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Top floating navigation chrome (Home/Back left, Reset & 3D Mesh Manager right)
        TopNavChrome(
            title = state.topTitle,
            breadcrumb = state.topBreadcrumb,
            showBack = showBack,
            customMeshCount = state.importedMeshes.size,
            customModeActive = state.hasActiveCustomMeshes,
            showMusclesToggle = state.activeMovement == null,
            musclesOn = state.showAllMusclesOnHome,
            onToggleMuscles = { viewModel.toggleShowMusclesOnHome() },
            onHomeClick = { viewModel.navigateHome() },
            onBackClick = { viewModel.navigateBack() },
            onResetCameraClick = { viewModel.resetCamera() },
            onAssetsClick = { viewModel.setMeshManagerOpen(true) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 720.dp)
        )

        // 3b. Non-blocking gold restoring pill banner while hydrating cached CT meshes on startup
        androidx.compose.animation.AnimatedVisibility(
            visible = state.isHydratingMeshes,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 68.dp, start = 16.dp, end = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CardEspresso.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.85f)),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("mesh_hydrating_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        color = BurnishedGold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (state.hydrateProgressTotal > 0) {
                            "Restoring saved CT meshes… (${state.hydrateProgressCurrent} / ${state.hydrateProgressTotal})"
                        } else {
                            "Restoring saved CT meshes…"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = IvoryPrimary
                    )
                }
            }
        }

        // 4. Draggable bottom sheet (#0E0D0A, rounded-t-3xl, 3 snap heights: 22%, 48%, 78%)
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = SheetObsidian,
            border = BorderStroke(1.dp, CardBorderGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .fillMaxHeight(animatedFraction)
                .testTag("bottom_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // Drag handle pill area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .pointerInput(totalHeightPx) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    val finalFrac = (state.sheetSnap.fraction + dragOffsetFraction).coerceIn(0.18f, 0.84f)
                                    val nearest = SheetSnap.entries.minByOrNull { abs(it.fraction - finalFrac) }
                                        ?: SheetSnap.BALANCED
                                    viewModel.setSheetSnap(nearest)
                                    dragOffsetFraction = 0f
                                },
                                onDragCancel = { dragOffsetFraction = 0f },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    if (totalHeightPx > 1f) {
                                        dragOffsetFraction -= dragAmount / totalHeightPx
                                    }
                                }
                            )
                        }
                        .testTag("sheet_drag_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(5.dp)
                            .background(BurnishedGold.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    )
                }

                // Compact two-pill segmented control (Region Hub, Movement List, Simulation, Previews)
                val showTutorTabs = state.currentScreen != AppScreen.Home
                if (showTutorTabs) {
                    SheetTabSwitcher(
                        activeTab = state.sheetTab,
                        hasSelectedMuscle = state.selectedStructureId != null,
                        onSelectTab = { viewModel.setSheetTab(it) }
                    )
                }

                // Scrollable sheet body switching cleanly across the 4-step user flow or Ask Tutor
                val scrollState = rememberScrollState()
                LaunchedEffect(state.currentScreen, state.sheetTab) {
                    if (state.sheetTab == BottomSheetTab.INSPECTOR) {
                        scrollState.scrollTo(0)
                    }
                }
                LaunchedEffect(state.tutorMessages.size, state.tutorStreamingText.length) {
                    if (state.sheetTab == BottomSheetTab.TUTOR) {
                        scrollState.animateScrollTo(scrollState.maxValue)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showTutorTabs && state.sheetTab == BottomSheetTab.TUTOR) {
                        TutorPanel(
                            contextPayload = state.tutorContextPayload,
                            messages = state.tutorMessages,
                            streamingText = state.tutorStreamingText,
                            isLoading = state.tutorLoading,
                            errorMessage = state.tutorError,
                            onSendQuestion = { q -> viewModel.askTutor(q) },
                            onRetry = { viewModel.retryLastTutorQuestion() },
                            onClearChat = { viewModel.clearTutorChat() }
                        )
                    } else when (val screen = state.currentScreen) {
                        AppScreen.Home -> {
                            Text(
                                text = "Select a joint and watch it move.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = IvoryMuted,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )

                            // Exact 7-region order
                            JointRegion.entries.forEach { region ->
                                AtlasCard(
                                    title = region.title,
                                    subtitle = region.subtitle,
                                    onClick = { viewModel.openRegion(region) },
                                    testTag = "home_region_${region.id}"
                                )
                            }

                            // 2 direct preview cards
                            AtlasCard(
                                title = "Dorsal interossei preview",
                                subtitle = "All four, bipennate between the metatarsals",
                                badgeText = "PREVIEW",
                                badgeColor = BurnishedGold,
                                onClick = { viewModel.openDorsalInterosseiPreview() },
                                testTag = "home_preview_dorsal_interossei"
                            )
                            AtlasCard(
                                title = "Sartorius preview",
                                subtitle = "Isolated left sartorius · ASIS to pes anserinus",
                                badgeText = "PREVIEW",
                                badgeColor = BurnishedGold,
                                onClick = { viewModel.openSartoriusPreview() },
                                testTag = "home_preview_sartorius"
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            // Live 66/66 muscle audit accordion
                            MuscleAuditAccordion(
                                audit = state.audit,
                                expanded = state.auditExpanded,
                                onToggle = { viewModel.toggleAuditExpanded() }
                            )
                        }

                        is AppScreen.RegionHub -> {
                            Text(
                                text = screen.region.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IvoryMuted,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            val kinCount = countMovements(screen.region, MovementMode.KINEMATICS)
                            val pathCount = countMovements(screen.region, MovementMode.PATHOKINEMATICS)
                            AtlasCard(
                                title = "Kinematics",
                                subtitle = "$kinCount normal movement${if (kinCount == 1) "" else "s"} with active agonist contraction",
                                badgeText = "$kinCount",
                                badgeColor = StateActive,
                                onClick = { viewModel.openMovementList(screen.region, MovementMode.KINEMATICS) },
                                testTag = "hub_kinematics"
                            )
                            AtlasCard(
                                title = "Pathokinematics",
                                subtitle = "$pathCount abnormal pattern${if (pathCount == 1) "" else "s"} with teal ghost reference",
                                badgeText = "$pathCount",
                                badgeColor = TealGhost,
                                onClick = { viewModel.openMovementList(screen.region, MovementMode.PATHOKINEMATICS) },
                                testTag = "hub_pathokinematics"
                            )
                        }

                        is AppScreen.MovementList -> {
                            val list = movementsFor(screen.region, screen.mode)
                            Text(
                                text = if (screen.mode == MovementMode.PATHOKINEMATICS) {
                                    "Select a condition to compare abnormal alignment against the teal ghost."
                                } else {
                                    "Select a movement to auto-play its 3D animation."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = IvoryMuted,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            list.forEach { mv ->
                                AtlasCard(
                                    title = mv.title,
                                    subtitle = "${mv.subtitle} · ${mv.romText}",
                                    badgeText = if (mv.mode == MovementMode.PATHOKINEMATICS) "PATHO" else "ROM",
                                    badgeColor = if (mv.mode == MovementMode.PATHOKINEMATICS) TealGhost else BurnishedGold,
                                    onClick = { viewModel.openMovement(mv) },
                                    testTag = "movement_card_${mv.id}"
                                )
                            }
                        }

                        is AppScreen.Simulation -> {
                            SimulationPanel(
                                movement = screen.movement,
                                isPlaying = state.isPlaying,
                                progress = state.progress,
                                selectedStructureId = state.selectedStructureId,
                                onTogglePlay = { viewModel.togglePlayPause() },
                                onScrubChange = { viewModel.scrubTo(it) },
                                onSelectStructure = { viewModel.toggleSelectStructure(it) }
                            )
                        }

                        AppScreen.PreviewDorsalInterossei -> {
                            SimulationPanel(
                                movement = PREVIEW_DORSAL_INTEROSSEI,
                                isPlaying = state.isPlaying,
                                progress = state.progress,
                                selectedStructureId = state.selectedStructureId,
                                onTogglePlay = { viewModel.togglePlayPause() },
                                onScrubChange = { viewModel.scrubTo(it) },
                                onSelectStructure = { viewModel.toggleSelectStructure(it) }
                            )
                        }

                        AppScreen.PreviewSartorius -> {
                            SimulationPanel(
                                movement = PREVIEW_SARTORIUS,
                                isPlaying = state.isPlaying,
                                progress = state.progress,
                                selectedStructureId = state.selectedStructureId,
                                onTogglePlay = { viewModel.togglePlayPause() },
                                onScrubChange = { viewModel.scrubTo(it) },
                                onSelectStructure = { viewModel.toggleSelectStructure(it) }
                            )
                        }
                    }

                    // Dynamic license attribution footer across all screens
                    HorizontalDivider(
                        color = CardBorderGold.copy(alpha = 0.35f),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        text = if (state.hasActiveCustomMeshes) {
                            "Custom imported meshes active · Compatible with NIH Visible Human (NLM Terms) & BodyParts3D (CC BY-SA 2.1 Japan)"
                        } else {
                            "Procedural 3D bone & muscle geometry · 66 lower-limb & pelvic floor muscles modelled"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = if (state.hasActiveCustomMeshes) TealGhost.copy(alpha = 0.85f) else IvorySubtle,
                        modifier = Modifier.testTag("license_footer")
                    )
                }
            }
        }

        // 5. Slide-over 3D Mesh Manager Drawer (top-right Layers button)
        MeshManagerDrawer(
            visible = state.meshManagerOpen,
            renderMode = state.meshRenderMode,
            packAlignmentMode = state.packAlignmentMode,
            packCalibration = state.packCalibration,
            importedMeshes = state.importedMeshes,
            isImporting = state.isImportingMeshes,
            importProgressCurrent = state.importProgressCurrent,
            importProgressTotal = state.importProgressTotal,
            importSummaryBadge = state.importSummaryBadge,
            statusMessage = state.importStatusMessage,
            cachedMeshBytes = state.cachedMeshBytes,
            storageUnavailable = state.storageUnavailable,
            storageWarningMessage = state.storageWarningMessage,
            onDismiss = { viewModel.setMeshManagerOpen(false) },
            onModeChange = { viewModel.setMeshRenderMode(it) },
            onPackModeChange = { viewModel.setPackAlignmentMode(it) },
            onUpdatePackCalibration = { viewModel.updatePackCalibration(it) },
            onFlipPack180 = { viewModel.flipPack180() },
            onResetPackCalibration = { viewModel.resetPackCalibration() },
            onImportUris = { uris -> viewModel.importMeshFiles(context, uris) },
            onReassignSlot = { id, slotId -> viewModel.reassignMeshSlot(id, slotId) },
            onToggleVisibility = { id -> viewModel.toggleMeshVisibility(id) },
            onUpdateTransform = { id, transform -> viewModel.updateMeshTransform(id, transform) },
            onRemoveMesh = { id -> viewModel.removeMesh(id) },
            onClearAll = { viewModel.clearAllMeshes(context) }
        )
    }
}
