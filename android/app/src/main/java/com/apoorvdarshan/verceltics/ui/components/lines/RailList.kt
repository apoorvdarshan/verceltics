package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Rail rows in one or more [columns]. Every column is its own continuous line; the first one
 * continues from the account stop above when [startsAbove] is true. [row] must apply its modifier
 * to the [RailRow] so rows side by side end their lines at the same height.
 */
fun <T> LazyListScope.railItems(
    items: List<T>,
    key: (T) -> String,
    columns: Int = 1,
    startsAbove: Boolean = false,
    row: @Composable (item: T, position: RailPosition, modifier: Modifier) -> Unit,
) {
    if (columns <= 1) {
        itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
            row(item, RailPosition.of(index, items.size, startsAbove), Modifier)
        }
        return
    }
    itemsIndexed(items.chunked(columns), key = { _, rowItems -> key(rowItems.first()) }) { rowIndex, rowItems ->
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            rowItems.forEachIndexed { column, item ->
                val index = rowIndex * columns + column
                val position = RailPosition.of(
                    hasLineAbove = rowIndex > 0 || (startsAbove && column == 0),
                    hasLineBelow = index + columns < items.size,
                )
                row(item, position, Modifier.weight(1f).fillMaxHeight())
            }
            repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
