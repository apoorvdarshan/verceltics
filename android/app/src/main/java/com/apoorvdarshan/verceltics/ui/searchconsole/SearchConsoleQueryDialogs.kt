package com.apoorvdarshan.verceltics.ui.searchconsole

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.network.map
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedAuthTextField
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceFlow
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.time.LocalDate

/**
 * Report builder: custom dates, page size and every control in one place. It applies the same
 * Google rules as the on-page chips, so choosing Hour or hourly data stays consistent.
 */
@Composable
internal fun PerformanceControlsDialog(
    query: SearchConsolePerformanceQueryUi,
    onApply: (SearchConsolePerformanceQueryUi) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(query) { mutableStateOf(query) }
    var startDate by remember(query) { mutableStateOf(query.startDate) }
    var endDate by remember(query) { mutableStateOf(query.endDate) }
    var validationError by remember(query) { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current

    SheetPage(
        title = "Build a report",
        onDismiss = onDismiss,
        testTag = "searchConsole.performanceControls",
        spacing = 8.dp,
        footer = {
            PrimaryButton(
                "Run report",
                onClick = {
                    val candidate = runCatching {
                        val start = LocalDate.parse(startDate.trim())
                        val end = LocalDate.parse(endDate.trim())
                        require(!start.isAfter(end))
                        draft.copy(startDate = start.toString(), endDate = end.toString(), page = 0).normalizedForGoogle()
                    }.getOrNull()
                    if (candidate == null) {
                        validationError = "Use dates like 2026-01-31, with the start on or before the end."
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onApply(candidate)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "searchConsole.performanceControls.apply",
            )
        },
    ) {
        validationError?.let { Banner(it, title = "Check the dates", tone = StatusTone.DANGER, isAssertive = true) }
        OptionGroup("Period") {
            ChoiceFlow(
                values = SearchConsoleDatePresetUi.entries,
                isSelected = { it == draft.preset },
                label = { it.displayLabel },
                onSelect = { preset ->
                    draft = if (preset == SearchConsoleDatePresetUi.CUSTOM) {
                        draft.copy(preset = preset, page = 0)
                    } else {
                        draft.withPreset(preset)
                    }
                    startDate = draft.startDate
                    endDate = draft.endDate
                },
            )
            if (draft.preset == SearchConsoleDatePresetUi.CUSTOM) {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemedAuthTextField(
                        value = startDate,
                        onValueChange = { startDate = it.take(10); validationError = null },
                        label = "Start date (YYYY-MM-DD)",
                        modifier = Modifier.fillMaxWidth().testTag("searchConsole.performanceControls.startDate"),
                    )
                    ThemedAuthTextField(
                        value = endDate,
                        onValueChange = { endDate = it.take(10); validationError = null },
                        label = "End date (YYYY-MM-DD)",
                        modifier = Modifier.fillMaxWidth().testTag("searchConsole.performanceControls.endDate"),
                    )
                    Text(
                        "Google reports dates in Pacific Time. Both dates are included.",
                        style = Lines.type.supporting,
                        color = Lines.colors.textSecondary,
                    )
                }
            }
        }
        OptionGroup("Search type") {
            ChoiceFlow(
                values = SearchConsoleSearchTypeUi.entries,
                isSelected = { it == draft.searchType },
                label = { it.displayLabel },
                onSelect = { draft = draft.withSearchType(it) },
            )
        }
        OptionGroup("Data freshness", note = draft.dataState.explanation) {
            ChoiceFlow(
                values = SearchConsoleDataStateUi.entries,
                isSelected = { it == draft.dataState },
                label = { it.displayLabel },
                onSelect = { draft = draft.withDataState(it) },
            )
        }
        OptionGroup(
            "Aggregation",
            note = SearchConsoleAggregationUi.entries.mapNotNull(draft::aggregationRestriction).distinct().joinToString(" ")
                .ifEmpty { null },
        ) {
            ChoiceFlow(
                values = SearchConsoleAggregationUi.entries,
                isSelected = { it == draft.aggregation },
                label = { it.displayLabel },
                onSelect = { draft = draft.withAggregation(it) },
                enabled = draft::canSelectAggregation,
            )
        }
        OptionGroup("Group rows by") {
            ChoiceFlow(
                values = SearchConsoleDimensionUi.entries,
                isSelected = { it in draft.dimensions },
                label = { it.displayLabel },
                onSelect = { draft = draft.withToggledDimension(it) },
                role = Role.Checkbox,
            )
        }
        OptionGroup("Filters") { FilterComposer(draft.filters, onChange = { draft = draft.withFilters(it) }) }
        OptionGroup("Sort by") {
            ChoiceFlow(
                values = SearchConsoleSortFieldUi.entries,
                isSelected = { it == draft.sortField },
                label = { it.displayLabel(draft.dimensions) },
                onSelect = { draft = draft.copy(sortField = it, page = 0) },
            )
            SegmentedChoice(
                choices = listOf(Choice(false, "Descending"), Choice(true, "Ascending")),
                selected = draft.sortAscending,
                onSelected = { draft = draft.copy(sortAscending = it, page = 0) },
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        OptionGroup("Rows per page") {
            SegmentedChoice(
                choices = listOf(25, 50, 100).map { Choice(it, "$it") },
                selected = draft.pageSize,
                onSelected = { draft = draft.copy(pageSize = it, page = 0) },
            )
        }
    }
}

/** iOS `SearchConsoleFilterEditor`: AND filters that load only after Apply. */
@Composable
internal fun FilterEditorDialog(
    filters: List<SearchConsoleFilterUi>,
    onApply: (List<SearchConsoleFilterUi>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(filters) { mutableStateOf(filters) }
    SheetPage(
        title = "Filters",
        supporting = "Rows must match all of them.",
        onDismiss = onDismiss,
        testTag = "searchConsole.filterEditor",
        footer = {
            PrimaryButton(
                "Apply filters",
                onClick = { onApply(draft) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "searchConsole.filterEditor.apply",
            )
            if (draft.isNotEmpty()) {
                SecondaryButton(
                    "Clear all",
                    onClick = { draft = emptyList() },
                    modifier = Modifier.fillMaxWidth(),
                    isDestructive = true,
                    testTag = "searchConsole.filterEditor.clear",
                )
            }
        },
    ) { FilterComposer(draft, onChange = { draft = it }) }
}

@Composable
private fun FilterComposer(filters: List<SearchConsoleFilterUi>, onChange: (List<SearchConsoleFilterUi>) -> Unit) {
    var dimension by remember { mutableStateOf(SearchConsoleDimensionUi.QUERY) }
    var operator by remember { mutableStateOf(SearchConsoleFilterOperatorUi.CONTAINS) }
    var expression by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (filters.isEmpty()) {
            Text("No filters yet. Every row is included.", style = Lines.type.supporting, color = Lines.colors.textSecondary)
        }
        filters.forEachIndexed { index, filter ->
            FilterRow(filter, onRemove = { onChange(filters.filterIndexed { itemIndex, _ -> itemIndex != index }) })
        }
        ChoiceFlow(
            values = SearchConsoleDimensionUi.entries.filter(SearchConsoleDimensionUi::isFilterable),
            isSelected = { it == dimension },
            label = { it.displayLabel },
            onSelect = { dimension = it },
        )
        ChoiceFlow(
            values = SearchConsoleFilterOperatorUi.entries,
            isSelected = { it == operator },
            label = { it.displayLabel },
            onSelect = { operator = it },
        )
        ThemedAuthTextField(
            value = expression,
            onValueChange = { expression = it.take(4_096) },
            label = "Text or regular expression",
            modifier = Modifier.fillMaxWidth().testTag("searchConsole.filterEditor.expression"),
        )
        SecondaryButton(
            "Add filter",
            onClick = {
                val trimmed = expression.trim()
                if (trimmed.isNotEmpty() && filters.size < 32) {
                    onChange(filters + SearchConsoleFilterUi(dimension, operator, trimmed))
                    expression = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = expression.isNotBlank() && filters.size < 32,
            testTag = "searchConsole.filterEditor.add",
        )
    }
}
