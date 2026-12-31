package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** One event of a log on a thin grey line: [tone] colours its dot, and its text when it failed. */
@Composable
fun LogRailRow(
    position: RailPosition,
    title: String,
    time: String?,
    message: String?,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    maxLines: Int = 4,
) {
    val rail = Lines.colors.surfaceRaised
    val dot = tone.color
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val x = railX(7.dp.toPx())
                val center = LogDotCenter.toPx()
                val width = 3.dp.toPx()
                val gap = 8.dp.toPx()
                if (position.hasLineAbove) drawLine(rail, Offset(x, 0f), Offset(x, center - gap), width)
                if (position.hasLineBelow) drawLine(rail, Offset(x, center + gap), Offset(x, size.height), width)
                drawCircle(dot, 4.5.dp.toPx(), Offset(x, center))
            }
            .padding(start = 28.dp, bottom = if (position.hasLineBelow) 18.dp else 0.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                title,
                modifier = Modifier.weight(1f).alignByBaseline(),
                style = Lines.type.small.copy(fontWeight = FontWeight.SemiBold),
                color = if (tone == StatusTone.DANGER) Lines.colors.danger else Lines.colors.textPrimary,
            )
            time?.let {
                Text(it, Modifier.alignByBaseline(), style = Lines.type.smallest, color = Lines.colors.textTertiary)
            }
        }
        message?.let {
            SelectionContainer {
                Text(
                    it,
                    modifier = Modifier.padding(top = 3.dp),
                    style = Lines.type.code,
                    color = Lines.colors.textSecondary,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Middle of the title's 17 high line. */
private val LogDotCenter = 8.5.dp
