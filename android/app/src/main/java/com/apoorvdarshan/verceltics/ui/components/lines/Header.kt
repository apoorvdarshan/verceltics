package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlin.math.roundToInt

/**
 * A page with a large left-aligned title. Root pages keep the title and their toolbar actions on
 * one row. Pages opened from another one put [navigation] and [actions] in a toolbar above the
 * title, which folds into the toolbar as the content scrolls and returns when scrolling back.
 */
@Composable
fun LinesPage(
    title: String,
    modifier: Modifier = Modifier,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    horizontalPadding: Dp = pageMargin(),
    titleTestTag: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    if (navigation == null) {
        Column(modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(start = horizontalPadding, end = horizontalPadding - ActionInset, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageTitle(title, Modifier.weight(1f))
                actions()
            }
            Box(Modifier.fillMaxWidth().weight(1f), content = content)
        }
        return
    }

    // A new title means a new page, which opens unfolded.
    val header = remember(title) { FoldingHeaderState() }
    Column(modifier.fillMaxSize().nestedScroll(header)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = horizontalPadding - ActionInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navigation()
            Text(
                title,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
                    .graphicsLayer { alpha = ((header.fraction - 0.6f) / 0.4f).coerceIn(0f, 1f) }
                    .then(if (header.isFolded) Modifier.semantics { heading() } else Modifier.clearAndSetSemantics { }),
                style = Lines.type.rowTitle,
                color = Lines.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            actions()
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    header.height = placeable.height
                    val visible = (placeable.height + header.offset.roundToInt()).coerceAtLeast(0)
                    layout(placeable.width, visible) { placeable.place(0, visible - placeable.height) }
                }
                .graphicsLayer { alpha = 1f - (header.fraction / 0.7f).coerceIn(0f, 1f) },
        ) {
            PageTitle(
                title,
                Modifier
                    .padding(start = horizontalPadding, end = horizontalPadding, top = 2.dp, bottom = 10.dp)
                    .then(if (titleTestTag == null) Modifier else Modifier.testTag(titleTestTag))
                    .then(if (header.isFolded) Modifier.clearAndSetSemantics { } else Modifier),
            )
        }
        Box(Modifier.fillMaxWidth().weight(1f), content = content)
    }
}

/** 48 touch targets hold 24 icons, so their glyphs line up with the page margin. */
private val ActionInset = 12.dp

@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    // Names without spaces (domains, projects) shrink to one line instead of breaking mid-word.
    val isSingleWord = text.none(Char::isWhitespace)
    Text(
        text,
        modifier = modifier.semantics { heading() },
        style = Lines.type.pageTitle,
        color = Lines.colors.textPrimary,
        autoSize = if (isSingleWord) TextAutoSize.StepBased(20.sp, Lines.type.pageTitle.fontSize, 1.sp) else null,
        maxLines = if (isSingleWord) 1 else 2,
        overflow = TextOverflow.Ellipsis,
    )
}

private class FoldingHeaderState : NestedScrollConnection {
    var height by mutableIntStateOf(0)
    var offset by mutableFloatStateOf(0f)
        private set

    val fraction: Float get() = if (height == 0) 0f else -offset / height
    val isFolded: Boolean get() = fraction >= 0.95f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val previous = offset
        offset = (offset + available.y).coerceIn(-height.toFloat(), 0f)
        return Offset(0f, offset - previous)
    }
}
