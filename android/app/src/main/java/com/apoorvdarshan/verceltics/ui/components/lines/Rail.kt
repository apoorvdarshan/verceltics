package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.domain.Workspace
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.usesNavigationRail
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlin.math.roundToInt

/** Fixed geometry of a rail (docs/design-system.md, "Geometry"). */
object Rail {
    /** The phone margin; pages take [pageMargin]. */
    val PageMargin = 20.dp
    val LineWidth = 5.dp

    /** Centre of the vertical line, measured from the row's leading edge. */
    val Center = 20.dp
    val TextStart = 56.dp
    val StopSize = 40.dp
    val DotSize = 14.dp

    /** Canvas-coloured gap where the line breaks around a stop. */
    val StopGap = 4.dp

    /** Half of the 26 between rows; every row carries its own half so the touch areas meet. */
    val RowPadding = 13.dp
}

/** Space beside a page: wider once the navigation moves to the side. */
@Composable
fun pageMargin(): Dp {
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    return if (usesNavigationRail(windowWidth.value)) 24.dp else Rail.PageMargin
}

/** Which parts of the line a row draws. A rail starts at its first stop and ends at its last. */
enum class RailPosition(val hasLineAbove: Boolean, val hasLineBelow: Boolean) {
    FIRST(false, true),
    MIDDLE(true, true),
    LAST(true, false),
    ONLY(false, false),
    ;

    companion object {
        /** Position of row [index] of [count]; [startsAbove] when an account stop precedes the rows. */
        fun of(index: Int, count: Int, startsAbove: Boolean = false): RailPosition {
            return of(hasLineAbove = startsAbove || index > 0, hasLineBelow = index < count - 1)
        }

        fun of(hasLineAbove: Boolean, hasLineBelow: Boolean): RailPosition =
            entries.first { it.hasLineAbove == hasLineAbove && it.hasLineBelow == hasLineBelow }
    }
}

/** The colour of a workspace's line. */
@Composable
fun lineColor(workspace: Workspace): Color = when (workspace) {
    Workspace.HOSTING -> Lines.colors.lineHosting
    Workspace.REGISTRARS -> Lines.colors.lineRegistrars
    Workspace.SITES -> Lines.colors.lineSites
}

/**
 * One row of a rail. The row draws its own part of the line over its full height, padding
 * included, so rows placed directly under each other form one continuous line. Never put spacing
 * between rail rows.
 */
@Composable
fun RailRow(
    position: RailPosition,
    lineColor: Color,
    stop: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    stopSize: Dp = Rail.StopSize,
    stopHeight: Dp = Rail.StopSize,
    topPadding: Dp = Rail.RowPadding,
    bottomPadding: Dp = Rail.RowPadding,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .railLine(lineColor, position, stopCenter = topPadding + stopHeight / 2, stopSize = stopSize)
            .padding(top = topPadding, bottom = bottomPadding),
    ) {
        Box(Modifier.size(Rail.StopSize, stopHeight), contentAlignment = Alignment.Center) { stop() }
        Column(
            modifier = Modifier
                .padding(start = Rail.TextStart - Rail.StopSize)
                .weight(1f)
                .heightIn(min = stopHeight),
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

/** Draws the vertical line of one rail row, leaving the gap around its stop. */
fun Modifier.railLine(color: Color, position: RailPosition, stopCenter: Dp, stopSize: Dp): Modifier = drawBehind {
    val gap = (stopSize / 2 + Rail.StopGap).toPx()
    val center = stopCenter.toPx()
    if (position.hasLineAbove) drawRailSegment(color, 0f, center - gap)
    if (position.hasLineBelow) drawRailSegment(color, center + gap, size.height)
}

/** A whole-pixel vertical segment on the rail, so neighbouring rows meet without a seam. */
internal fun DrawScope.drawRailSegment(color: Color, top: Float, bottom: Float, roundTop: Boolean = false, roundBottom: Boolean = false) {
    if (bottom <= top) return
    val width = Rail.LineWidth.toPx().roundToInt().toFloat()
    val left = (railX(Rail.Center.toPx()) - width / 2f).roundToInt().toFloat()
    if (!roundTop && !roundBottom) {
        drawRect(color, Offset(left, top), Size(width, bottom - top))
        return
    }
    val radius = CornerRadius(width / 2f)
    drawRoundRect(color, Offset(left, top), Size(width, bottom - top), radius)
    val half = (bottom - top) / 2f
    if (!roundTop) drawRect(color, Offset(left, top), Size(width, half))
    if (!roundBottom) drawRect(color, Offset(left, top + half), Size(width, half))
}

/** Mirrors a leading-edge x coordinate in right-to-left layouts. */
internal fun DrawScope.railX(x: Float): Float = if (layoutDirection == LayoutDirection.Rtl) size.width - x else x

/** The first stop of a rail: the provider's logo in a raised circle. */
@Composable
fun AccountStop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .size(Rail.StopSize)
            .background(Lines.colors.surfaceRaised, CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun ProviderStop(provider: IntegrationProvider, modifier: Modifier = Modifier) {
    AccountStop(modifier) { ProviderLogo(provider, Modifier.size(22.dp)) }
}

/** A row without an icon: a small stop in the line's colour, level with the first line of text. */
@Composable
fun DotRailRow(
    position: RailPosition,
    lineColor: Color,
    modifier: Modifier = Modifier,
    stopColor: Color = lineColor,
    topPadding: Dp = Rail.RowPadding,
    bottomPadding: Dp = Rail.RowPadding,
    content: @Composable ColumnScope.() -> Unit,
) {
    RailRow(
        position = position,
        lineColor = lineColor,
        stop = { Box(Modifier.size(Rail.DotSize).background(stopColor, CircleShape)) },
        modifier = modifier,
        stopSize = Rail.DotSize,
        stopHeight = 22.dp,
        topPadding = topPadding,
        bottomPadding = bottomPadding,
        content = content,
    )
}

/** Short points on one line, such as what a connection opens up. */
@Composable
fun PointRail(points: List<String>, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        points.forEachIndexed { index, point ->
            DotRailRow(RailPosition.of(index, points.size), color, topPadding = 5.dp, bottomPadding = 5.dp) {
                Text(point, style = Lines.type.body, color = Lines.colors.textPrimary)
            }
        }
    }
}

/** The account that owns a rail: name and a plain summary such as "5 projects". */
@Composable
fun AccountRow(
    title: String,
    summary: String?,
    position: RailPosition,
    lineColor: Color,
    modifier: Modifier = Modifier,
    stop: @Composable () -> Unit,
) {
    RailRow(position, lineColor, stop = { AccountStop(content = stop) }, modifier = modifier) {
        RailTitle(title)
        summary?.let { SupportingText(it) }
    }
}

/** Row title with a time or key value at the trailing edge, both on the same baseline. */
@Composable
fun RailTitle(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    valueColor: Color = Lines.colors.textSecondary,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    badge: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.weight(1f).alignByBaseline(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f, fill = false),
                style = Lines.type.rowTitle,
                color = Lines.colors.textPrimary,
                maxLines = maxLines,
                overflow = overflow,
            )
            badge?.invoke()
        }
        if (value != null) {
            Text(
                value,
                modifier = Modifier.alignByBaseline(),
                style = Lines.type.supporting,
                color = valueColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun SupportingText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Lines.colors.textSecondary,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    Text(
        text,
        modifier = modifier.padding(top = 2.dp),
        style = Lines.type.supporting,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
    )
}

private val PressOverhang = 12.dp

/**
 * Makes an unboxed row pressable: the highlight is a rounded area reaching 12 past the text, while
 * the row's content keeps its place on the page margin.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressableRow(
    onClickLabel: String? = null,
    enabled: Boolean = true,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    role: Role? = Role.Button,
    onClick: () -> Unit,
): Modifier = this
    .layout { measurable, constraints ->
        val overhang = PressOverhang.roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = overhang * 2))
        layout(placeable.width - overhang * 2, placeable.height) { placeable.place(-overhang, 0) }
    }
    .clip(RoundedCornerShape(18.dp))
    .combinedClickable(
        enabled = enabled,
        onClickLabel = onClickLabel,
        role = role,
        onLongClickLabel = onLongClickLabel,
        onLongClick = onLongClick,
        onClick = onClick,
    )
    .padding(horizontal = PressOverhang)

/** Numbered instructions: each step is a stop on one line. */
@Composable
fun StepRail(steps: List<String>, modifier: Modifier = Modifier, color: Color = Lines.colors.lineHosting) {
    Column(modifier.fillMaxWidth()) {
        steps.forEachIndexed { index, step ->
            RailRow(
                position = RailPosition.of(index, steps.size),
                lineColor = color,
                stop = {
                    Box(Modifier.size(StepStopSize).background(color, CircleShape), contentAlignment = Alignment.Center) {
                        Text(
                            "${index + 1}",
                            style = Lines.type.small,
                            color = if (color == Lines.colors.lineHosting) Lines.colors.onLineHosting else Lines.colors.canvas,
                        )
                    }
                },
                stopSize = StepStopSize,
                topPadding = 2.dp,
                bottomPadding = 6.dp,
                modifier = Modifier.semantics(mergeDescendants = true) { },
            ) {
                Text(step, style = Lines.type.body, color = Lines.colors.textPrimary)
            }
        }
    }
}

private val StepStopSize = 26.dp
