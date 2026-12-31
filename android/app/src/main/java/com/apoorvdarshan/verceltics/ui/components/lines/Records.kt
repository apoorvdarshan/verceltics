package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** One field of an API response: its path in the workspace's colour, then the value. */
@Composable
fun FieldRow(path: String, value: String, modifier: Modifier = Modifier, color: Color = Lines.colors.lineSites) {
    SelectionContainer {
        Column(modifier.fillMaxWidth().padding(vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(path, style = Lines.type.code, color = color)
            Text(value, style = Lines.type.code, color = Lines.colors.textPrimary)
        }
    }
}

/** A hairline across the page, between records that have no line of their own. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Lines.colors.divider))
}
