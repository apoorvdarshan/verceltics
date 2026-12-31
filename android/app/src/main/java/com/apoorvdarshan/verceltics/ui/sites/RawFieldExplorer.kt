package com.apoorvdarshan.verceltics.ui.sites

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.network.ProviderJsonValue
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.FieldRow
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.RowDivider
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class RawLeaf(val path: String, val value: ProviderJsonValue)

/** Every leaf of a response with its path, keys in order. */
internal fun flattenRaw(value: ProviderJsonValue, path: String = "$", output: MutableList<RawLeaf> = ArrayList()): List<RawLeaf> {
    when (value) {
        is ProviderJsonValue.Obj -> {
            if (value.fields.isEmpty()) output += RawLeaf(path, value)
            value.fields.keys.sorted().forEach { key -> flattenRaw(value.fields.getValue(key), "$path.$key", output) }
        }
        is ProviderJsonValue.Arr -> {
            if (value.items.isEmpty()) output += RawLeaf(path, value)
            value.items.forEachIndexed { index, child -> flattenRaw(child, "$path[$index]", output) }
        }
        else -> output += RawLeaf(path, value)
    }
    return output
}

/** Longer values, such as inline screenshots, are cut so one field cannot fill the page. */
private const val VALUE_LIMIT = 2_000

/**
 * Every returned field per endpoint, searchable by path and value. Responses can hold tens of
 * thousands of fields, so they are read off the main thread.
 */
@Composable
internal fun RawFieldExplorer(
    responses: Map<String, ProviderJsonValue>,
    intro: String,
    sidePadding: Dp,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val endpoints = remember(responses) { responses.keys.sorted() }
    var endpoint by rememberSaveable { mutableStateOf(endpoints.firstOrNull().orEmpty()) }
    var search by rememberSaveable { mutableStateOf("") }
    val chosen = endpoint.takeIf { it in endpoints } ?: endpoints.firstOrNull().orEmpty()
    val fields by produceState<List<Pair<String, String>>?>(initialValue = null, responses, chosen) {
        value = null
        value = withContext(Dispatchers.Default) {
            responses[chosen]?.let(::flattenRaw).orEmpty().map { leaf ->
                val text = SiteServiceFormat.display(leaf.value)
                leaf.path to if (text.length > VALUE_LIMIT) "${text.take(VALUE_LIMIT)}… (${text.length - VALUE_LIMIT} more characters)" else text
            }
        }
    }
    val needle = search.trim()
    val visible = remember(fields, needle) {
        fields.orEmpty().filter { (path, value) ->
            needle.isEmpty() || path.contains(needle, ignoreCase = true) || value.contains(needle, ignoreCase = true)
        }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(testTag),
        contentPadding = PaddingValues(start = sidePadding, end = sidePadding, bottom = 40.dp),
    ) {
        item(key = "intro") {
            Text(intro, Modifier.padding(bottom = 16.dp), style = Lines.type.body, color = Lines.colors.textSecondary)
        }
        item(key = "endpoints") {
            ChoiceChips(
                choices = endpoints.map { Choice(it, it, testTag = "$testTag.endpoint.$it") },
                selected = chosen,
                onSelected = { endpoint = it },
            )
        }
        item(key = "search") {
            ControlSearchField(
                value = search,
                onValueChange = { search = it.take(200) },
                placeholder = "Search paths and values",
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                testTag = "$testTag.search",
            )
        }
        if (fields == null) {
            item(key = "loading") { LoadingRail(rows = 4, contentDescription = "Reading fields", modifier = Modifier.padding(top = 14.dp)) }
        } else {
            item(key = "count") {
                Text(
                    "${visible.size} ${if (visible.size == 1) "field" else "fields"}",
                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                    style = Lines.type.supporting,
                    color = Lines.colors.textSecondary,
                )
            }
        }
        // Paths are not guaranteed unique (a key may itself contain "." or "["), so key by position.
        items(visible.size, key = { "$chosen-$it" }) { index ->
            if (index > 0) RowDivider()
            FieldRow(visible[index].first, visible[index].second)
        }
    }
}
