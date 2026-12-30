package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ProjectedLabel
import com.example.engine.SceneProjectionState
import com.example.ui.theme.*
import kotlin.math.roundToInt

private data class PositionedPill(
    val label: ProjectedLabel,
    val isLeftColumn: Boolean,
    val pillEdgeX: Float,
    val pillCenterY: Float,
    val pillLeftPx: Float,
    val pillTopPx: Float
)

/**
 * Draws crisp external floating label pills pushed strictly OUTSIDE the visible 2D skeleton
 * bounding box into left/right margin columns with vertical collision-avoidance spacing,
 * connected by 1px leader lines to each muscle's exact projected 3D anchor dot.
 */
@Composable
fun LeaderOverlay(
    projection: SceneProjectionState,
    sheetFraction: Float,
    onSelectStructure: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleLabels = projection.labels.filter { it.visible }
    if (visibleLabels.isEmpty() || projection.viewWidth <= 1f || projection.viewHeight <= 1f) return

    val density = LocalDensity.current
    val marginPx = with(density) { 10.dp.toPx() }
    val pillWidthPx = with(density) { 124.dp.toPx() }
    val pillHeightPx = with(density) { 26.dp.toPx() }
    val minGapPx = with(density) { 6.dp.toPx() }
    val topBoundPx = with(density) { 86.dp.toPx() }
    val maxSheetTopPx = (projection.viewHeight * (1f - sheetFraction) - with(density) { 18.dp.toPx() })
        .coerceAtLeast(topBoundPx + pillHeightPx)
    val gutterPx = with(density) { 14.dp.toPx() }

    val centerX = (projection.skeletonLeft + projection.skeletonRight) * 0.5f

    // Split into left vs right margin columns relative to skeleton center
    val leftRaw = mutableListOf<ProjectedLabel>()
    val rightRaw = mutableListOf<ProjectedLabel>()
    visibleLabels.forEach { lbl ->
        if (lbl.screenX <= centerX) leftRaw.add(lbl) else rightRaw.add(lbl)
    }

    // Balance if one side becomes overloaded
    while (leftRaw.size > rightRaw.size + 1) {
        val moved = leftRaw.maxByOrNull { it.screenX } ?: break
        leftRaw.remove(moved)
        rightRaw.add(moved)
    }
    while (rightRaw.size > leftRaw.size + 1) {
        val moved = rightRaw.minByOrNull { it.screenX } ?: break
        rightRaw.remove(moved)
        leftRaw.add(moved)
    }

    fun resolveColumnY(items: List<ProjectedLabel>): List<Float> {
        val sorted = items.sortedBy { it.screenY }
        val ys = sorted.map {
            it.screenY.coerceIn(topBoundPx + pillHeightPx * 0.5f, maxSheetTopPx - pillHeightPx * 0.5f)
        }.toMutableList()
        val step = pillHeightPx + minGapPx
        for (i in 1 until ys.size) {
            if (ys[i] - ys[i - 1] < step) ys[i] = ys[i - 1] + step
        }
        val bottomLimit = maxSheetTopPx - pillHeightPx * 0.5f
        if (ys.isNotEmpty() && ys.last() > bottomLimit) {
            val overflow = ys.last() - bottomLimit
            for (i in ys.indices) ys[i] -= overflow
        }
        val topLimit = topBoundPx + pillHeightPx * 0.5f
        for (i in ys.indices) {
            if (ys[i] < topLimit) ys[i] = topLimit
        }
        return ys
    }

    val leftSorted = leftRaw.sortedBy { it.screenY }
    val rightSorted = rightRaw.sortedBy { it.screenY }
    val leftYs = resolveColumnY(leftSorted)
    val rightYs = resolveColumnY(rightSorted)

    val positioned = ArrayList<PositionedPill>()
    // Left column pill strictly left of skeletonLeft (or clamped to screen left margin)
    val leftMaxRight = (projection.skeletonLeft - gutterPx).coerceAtLeast(marginPx + pillWidthPx * 0.65f)
    val leftPillLeft = (leftMaxRight - pillWidthPx).coerceIn(marginPx, (projection.viewWidth * 0.36f - pillWidthPx).coerceAtLeast(marginPx))
    leftSorted.forEachIndexed { idx, lbl ->
        val cy = leftYs[idx]
        positioned.add(
            PositionedPill(
                label = lbl,
                isLeftColumn = true,
                pillEdgeX = leftPillLeft + pillWidthPx,
                pillCenterY = cy,
                pillLeftPx = leftPillLeft,
                pillTopPx = cy - pillHeightPx * 0.5f
            )
        )
    }

    // Right column pill strictly right of skeletonRight (or clamped to screen right margin)
    val rightMinLeft = (projection.skeletonRight + gutterPx).coerceAtMost(projection.viewWidth - marginPx - pillWidthPx * 0.65f)
    val rightPillLeft = rightMinLeft.coerceIn(
        (projection.viewWidth * 0.64f).coerceAtMost(projection.viewWidth - marginPx - pillWidthPx),
        (projection.viewWidth - marginPx - pillWidthPx).coerceAtLeast(marginPx)
    )
    rightSorted.forEachIndexed { idx, lbl ->
        val cy = rightYs[idx]
        positioned.add(
            PositionedPill(
                label = lbl,
                isLeftColumn = false,
                pillEdgeX = rightPillLeft,
                pillCenterY = cy,
                pillLeftPx = rightPillLeft,
                pillTopPx = cy - pillHeightPx * 0.5f
            )
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Crisp 1px leader lines + anchor dots
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dotRadius = 3.2.dp.toPx()
            val strokePx = 1.1.dp.toPx()
            positioned.forEach { p ->
                val stateColor = if (p.label.isSelected) StateSelected else p.label.state.uiColor()
                val lineColor = if (p.label.isSelected) BurnishedGold else stateColor.copy(alpha = 0.72f)
                val anchor = Offset(
                    x = p.label.screenX.coerceIn(4f, size.width - 4f),
                    y = p.label.screenY.coerceIn(topBoundPx, maxSheetTopPx + 10f)
                )
                val elbowX = if (p.isLeftColumn) p.pillEdgeX + 8.dp.toPx() else p.pillEdgeX - 8.dp.toPx()
                val elbow = Offset(elbowX, p.pillCenterY)
                val pillAttach = Offset(p.pillEdgeX, p.pillCenterY)

                drawLine(color = lineColor, start = anchor, end = elbow, strokeWidth = strokePx)
                drawLine(color = lineColor, start = elbow, end = pillAttach, strokeWidth = strokePx)
                drawCircle(color = VoidBlack, radius = dotRadius + 1.2.dp.toPx(), center = anchor)
                drawCircle(color = lineColor, radius = dotRadius, center = anchor)
            }
        }

        // External floating pills
        positioned.forEach { p ->
            val lbl = p.label
            val dotCol = if (lbl.isSelected) StateSelected else lbl.state.uiColor()
            val borderCol = if (lbl.isSelected) BurnishedGold else if (lbl.isPrimary) StateCompression else PillBorderCoral
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CardEspresso.copy(alpha = 0.92f),
                border = BorderStroke(if (lbl.isSelected) 1.5.dp else 1.dp, borderCol),
                modifier = Modifier
                    .offset { IntOffset(p.pillLeftPx.roundToInt(), p.pillTopPx.roundToInt()) }
                    .width(124.dp)
                    .height(26.dp)
                    .clickable { onSelectStructure(lbl.structureId) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(color = dotCol, shape = CircleShape)
                    )
                    Text(
                        text = lbl.displayName,
                        color = if (lbl.isSelected) BurnishedGold else IvoryPrimary,
                        fontFamily = BodyFontFamily,
                        fontWeight = if (lbl.isPrimary || lbl.isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
