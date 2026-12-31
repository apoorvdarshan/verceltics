package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.components.rememberReducedMotion
import com.apoorvdarshan.verceltics.ui.theme.Lines

enum class DeploymentStop { DONE, BUILDING, FAILED, CANCELED }

private val BranchOffset = 20.dp
private val BranchWidth = 3.dp

/** Drop from a preview stop down to where its branch leaves the rail. */
private val BranchDrop = 38.dp
private val RingWidth = 3.dp

/** Centre of the stop: the middle of a 22 high first text line below the row padding. */
private val StopCenter = Rail.RowPadding + 11.dp

/**
 * One deployment, newest first. Production sits on the rail. A preview sits one step to the side
 * and joins the rail below it with the logo's S-curve, because it branched off earlier.
 */
@Composable
fun DeploymentRailRow(
    position: RailPosition,
    isPreview: Boolean,
    stop: DeploymentStop,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val rail = Lines.colors.lineHosting
    val branch = Lines.colors.lineSites
    val canvas = Lines.colors.canvas
    val stopColor = when (stop) {
        DeploymentStop.FAILED -> Lines.colors.danger
        DeploymentStop.CANCELED -> Lines.colors.textTertiary
        else -> if (isPreview) branch else rail
    }
    val pulse by if (stop == DeploymentStop.BUILDING && !rememberReducedMotion()) {
        rememberInfiniteTransition(label = "building").animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(1_000), RepeatMode.Reverse),
            label = "buildingAlpha",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val center = StopCenter.toPx()
                if (isPreview) {
                    // The branch slides under the rail, like the logo's joining line.
                    drawBranch(branch, center)
                    previewRail(rail, position, center + BranchDrop.toPx())
                } else {
                    val gap = (Rail.DotSize / 2 + Rail.StopGap).toPx()
                    if (position.hasLineAbove) drawRailSegment(rail, 0f, center - gap)
                    if (position.hasLineBelow) drawRailSegment(rail, center + gap, size.height)
                }
                val x = railX((Rail.Center + if (isPreview) BranchOffset else 0.dp).toPx())
                drawStop(stopColor, canvas, stop, Offset(x, center), pulse)
            }
            .padding(vertical = Rail.RowPadding),
    ) {
        Column(Modifier.padding(start = Rail.TextStart + 4.dp).weight(1f), content = content)
    }
}

/** The main line passes a preview; it starts or ends where the branch joins when it is an end. */
private fun DrawScope.previewRail(color: Color, position: RailPosition, join: Float) {
    val bottom = join.coerceAtMost(size.height)
    when (position) {
        RailPosition.FIRST -> drawRailSegment(color, bottom - Rail.LineWidth.toPx(), size.height, roundTop = true)
        RailPosition.MIDDLE -> drawRailSegment(color, 0f, size.height)
        RailPosition.LAST -> drawRailSegment(color, 0f, bottom, roundBottom = true)
        RailPosition.ONLY -> drawRailSegment(color, bottom - Rail.LineWidth.toPx(), bottom, roundTop = true, roundBottom = true)
    }
}

private fun DrawScope.drawBranch(color: Color, center: Float) {
    val top = center + (Rail.DotSize / 2).toPx() - 1f
    val bottom = (center + BranchDrop.toPx()).coerceAtMost(size.height) - Rail.LineWidth.toPx() / 2f
    val from = railX((Rail.Center + BranchOffset).toPx())
    val to = railX(Rail.Center.toPx())
    val bend = (bottom - top) * 0.55f
    val path = Path().apply {
        moveTo(from, top)
        cubicTo(from, top + bend, to, bottom - bend, to, bottom)
    }
    drawPath(path, color, style = Stroke(BranchWidth.toPx(), cap = StrokeCap.Butt))
}

private fun DrawScope.drawStop(color: Color, canvas: Color, stop: DeploymentStop, center: Offset, pulse: Float) {
    val radius = (Rail.DotSize / 2).toPx()
    if (stop == DeploymentStop.DONE) {
        drawCircle(color, radius, center)
        return
    }
    val ring = RingWidth.toPx()
    drawCircle(canvas, radius, center)
    drawCircle(color.copy(alpha = color.alpha * pulse), radius - ring / 2f, center, style = Stroke(ring))
}
