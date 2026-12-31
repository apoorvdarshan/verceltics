package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** The logo's three lines, traced from docs/icon.png and moved to a 0,0 origin. */
private object LogoGeometry {
    const val WIDTH = 884f
    const val HEIGHT = 530f
    const val LINE = 36f
    const val DOT_RADIUS = 37f

    fun hosting() = Path().apply {
        moveTo(37f, 38f)
        lineTo(244f, 38f)
        cubicTo(319f, 38f, 374f, 83f, 419f, 131f)
        lineTo(474f, 189f)
        cubicTo(519f, 235f, 569f, 263f, 629f, 263f)
        lineTo(847f, 263f)
    }

    fun registrars() = Path().apply {
        moveTo(37f, 258f)
        lineTo(346f, 258f)
    }

    fun sites() = Path().apply {
        moveTo(37f, 492f)
        lineTo(274f, 492f)
        cubicTo(339f, 492f, 389f, 461f, 429f, 421f)
        lineTo(486f, 364f)
    }
}

/** The logo drawn on the canvas. [progress] from 0 to 1 draws the lines from their first stops. */
@Composable
fun LogoLines(modifier: Modifier = Modifier, progress: () -> Float = { 1f }) {
    val colors = Lines.colors
    val hosting = remember { LogoGeometry.hosting() }
    val registrars = remember { LogoGeometry.registrars() }
    val sites = remember { LogoGeometry.sites() }
    Canvas(modifier.aspectRatio(LogoGeometry.WIDTH / LogoGeometry.HEIGHT)) {
        val fraction = progress().coerceIn(0f, 1f)
        scale(size.width / LogoGeometry.WIDTH, pivot = Offset.Zero) {
            logoLine(sites, colors.lineSites, fraction)
            logoLine(registrars, colors.lineRegistrars, fraction)
            logoLine(hosting, colors.lineHosting, fraction, endsWithDot = true)
        }
    }
}

private fun DrawScope.logoLine(path: Path, color: Color, fraction: Float, endsWithDot: Boolean = false) {
    val measure = PathMeasure().apply { setPath(path, false) }
    drawCircle(color, LogoGeometry.DOT_RADIUS * (fraction * 6f).coerceAtMost(1f), measure.getPosition(0f))
    drawPathProgress(path, measure, color, LogoGeometry.LINE, fraction)
    if (endsWithDot && fraction > 0.9f) {
        drawCircle(color, LogoGeometry.DOT_RADIUS * ((fraction - 0.9f) * 10f), measure.getPosition(measure.length))
    }
}

/** Draws the first [fraction] of [path] with round ends. */
internal fun DrawScope.drawPathProgress(path: Path, measure: PathMeasure, color: Color, width: Float, fraction: Float) {
    if (fraction <= 0f) return
    val stroke = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    if (fraction >= 1f) {
        drawPath(path, color, style = stroke)
        return
    }
    val visible = Path()
    measure.getSegment(0f, measure.length * fraction, visible, startWithMoveTo = true)
    drawPath(visible, color, style = stroke)
}
