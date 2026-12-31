package com.apoorvdarshan.verceltics.ui.searchconsole

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.network.map
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.AppToolbarAction
import com.apoorvdarshan.verceltics.ui.components.CapsuleControl
import com.apoorvdarshan.verceltics.ui.components.ThemedAuthTextField
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.CaptionedLineChart
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceFlow
import com.apoorvdarshan.verceltics.ui.components.lines.DetailRow
import com.apoorvdarshan.verceltics.ui.components.lines.DisclosureRow
import com.apoorvdarshan.verceltics.ui.components.lines.DotRailRow
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.ExternalLinkIcon
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.FilledLine
import com.apoorvdarshan.verceltics.ui.components.lines.GroupItems
import com.apoorvdarshan.verceltics.ui.components.lines.LinePoint
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.MenuChip
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.MetricTrio
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.evenLinePoints
import com.apoorvdarshan.verceltics.ui.components.lines.railItems
import com.apoorvdarshan.verceltics.ui.sites.SiteLayout
import com.apoorvdarshan.verceltics.ui.sites.SiteWidthClass
import com.apoorvdarshan.verceltics.ui.sites.formatCompactAxisValue
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.theme.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One property: how it performs, its sitemaps, and Google's view of a single page. */
@Composable
internal fun SearchConsolePropertyDetail(
    state: SearchConsoleUiState,
    onRequestPropertySwitcher: () -> Unit,
    onSelectSection: (SearchConsoleDetailSection) -> Unit,
    onPerformanceQueryChange: (SearchConsolePerformanceQueryUi) -> Unit,
    onSelectPerformanceMetric: (SearchConsoleMetricUi) -> Unit,
    onPreviousPerformancePage: () -> Unit,
    onNextPerformancePage: () -> Unit,
    onInspectionUrlChange: (String) -> Unit,
    onInspect: () -> Unit,
    performanceActions: SearchConsolePerformanceActions,
    modifier: Modifier = Modifier,
) {
    val property = state.dashboard?.properties?.firstOrNull { it.siteUrl == state.selectedPropertyUrl }
    var showReportBuilder by rememberSaveable { mutableStateOf(false) }
    var showFilterEditor by rememberSaveable { mutableStateOf(false) }
    if (showReportBuilder) {
        PerformanceControlsDialog(
            query = state.performanceQuery,
            onApply = {
                showReportBuilder = false
                onPerformanceQueryChange(it)
            },
            onDismiss = { showReportBuilder = false },
        )
    }
    if (showFilterEditor) {
        FilterEditorDialog(
            filters = state.performanceQuery.filters,
            onApply = {
                showFilterEditor = false
                performanceActions.onApplyFilters(it)
            },
            onDismiss = { showFilterEditor = false },
        )
    }
    val performance = state.performance
    val query = state.performanceQuery
    val sortedRows = remember(performance?.breakdownRows, query.dimensions, query.sortField, query.sortAscending) {
        sortSearchConsoleBreakdown(
            performance?.breakdownRows.orEmpty(),
            query.dimensions,
            query.sortField,
            query.sortAscending,
        )
    }
    val breakdownPage = searchConsoleBreakdownPage(sortedRows, query.page, query.pageSize)
    val wideTable = LocalConfiguration.current.screenWidthDp >= 600 && LocalDensity.current.fontScale < 1.3f

    // Phones keep one column. Regular windows cap the report, put the four metrics on one row and
    // split inspection findings into two panes once both fit (iOS `AppAdaptiveTwoPane(430, 340)`).
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val regular = SiteWidthClass.of(maxWidth).isRegular
        val contentWidth = SiteLayout.contentWidth(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth)
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("searchConsole.detail"),
            contentPadding = SiteLayout.padding(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth, top = 0.dp, bottom = 40.dp),
        ) {
            item(key = "property") {
                PropertyHeader(
                    kind = (property?.siteUrl ?: state.selectedPropertyUrl.orEmpty()).propertyKind,
                    permission = property?.permission,
                    onSwitch = onRequestPropertySwitcher,
                )
            }
            item(key = "sections") {
                SegmentedChoice(
                    choices = SearchConsoleDetailSection.entries.map {
                        Choice(it, it.displayLabel, testTag = "searchConsole.section.${it.name.lowercase()}")
                    },
                    selected = state.selectedSection,
                    onSelected = onSelectSection,
                    modifier = Modifier.padding(top = 14.dp, bottom = 24.dp).widthIn(max = 520.dp),
                )
            }
            state.propertyError?.let { problem("Couldn’t load this property", it) }
            if (state.isLoadingProperty && state.propertyWorkspace == null) {
                item { LoadingRail(rows = 4, contentDescription = "Loading ${state.selectedSection.displayLabel.lowercase()}") }
                return@LazyColumn
            }
            when (state.selectedSection) {
                SearchConsoleDetailSection.PERFORMANCE -> performanceItems(
                    state = state,
                    breakdownPage = breakdownPage,
                    wideTable = wideTable,
                    regular = regular,
                    onOpenReportBuilder = { showReportBuilder = true },
                    onOpenFilterEditor = { showFilterEditor = true },
                    actions = performanceActions,
                    onSelectMetric = onSelectPerformanceMetric,
                    onPreviousPage = onPreviousPerformancePage,
                    onNextPage = onNextPerformancePage,
                )
                SearchConsoleDetailSection.SITEMAPS -> sitemapItems(
                    resource = state.propertyWorkspace?.sitemaps,
                    columns = SiteLayout.columns(maxWidth, contentWidth, minimum = 380.dp, spacing = 28.dp, maximumColumns = 3),
                )
                SearchConsoleDetailSection.INSPECT -> inspectionItems(
                    state = state,
                    onInspectionUrlChange = onInspectionUrlChange,
                    onInspect = onInspect,
                    twoPane = regular && contentWidth >= 430.dp + 340.dp + 16.dp,
                )
            }
        }
    }
}

private fun LazyListScope.problem(title: String, message: String, tone: StatusTone = StatusTone.DANGER) {
    item { Banner(message, Modifier.padding(bottom = 16.dp), title = title, tone = tone, isAssertive = tone == StatusTone.DANGER) }
}

@Composable
private fun PropertyHeader(kind: String, permission: String?, onSwitch: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val locale = LocalLocale.current.platformLocale
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            listOfNotNull(kind, permission?.lowercase(locale)).joinToString(", "),
            modifier = Modifier.weight(1f),
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        MenuChip(
            "Switch",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onSwitch()
            },
            modifier = Modifier.semantics { contentDescription = "Switch property" },
            testTag = "searchConsole.switchProperty",
        )
    }
}

// MARK: - Performance

private fun LazyListScope.performanceItems(
    state: SearchConsoleUiState,
    breakdownPage: SearchConsoleBreakdownPageUi,
    wideTable: Boolean,
    regular: Boolean,
    onOpenReportBuilder: () -> Unit,
    onOpenFilterEditor: () -> Unit,
    actions: SearchConsolePerformanceActions,
    onSelectMetric: (SearchConsoleMetricUi) -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
) {
    val query = state.performanceQuery
    item(key = "performance.controls") {
        PerformanceControls(
            query = query,
            returnedAggregation = state.performance?.returnedAggregationType,
            isLoading = state.isLoadingPerformance,
            actions = actions,
            onOpenReportBuilder = onOpenReportBuilder,
        )
    }
    state.performanceError?.let { problem("Couldn’t refresh performance", it) }
    val performance = when (val resource = state.propertyWorkspace?.performance) {
        null -> {
            item { EmptyState("No performance data yet", message = null) }
            return
        }
        is SearchConsoleResourceUi.Unavailable -> {
            problem("Couldn’t load performance", resource.message)
            return
        }
        is SearchConsoleResourceUi.Available -> resource.value
    }
    performance.timelineError?.let { problem("Couldn’t load the chart", it) }
    item(key = "performance.chart") {
        PerformanceTrend(
            performance = performance,
            metric = state.selectedPerformanceMetric,
            onSelectMetric = onSelectMetric,
            isUpdating = state.isLoadingPerformance,
            regular = regular,
        )
    }
    val unsettledSince = performance.firstIncompleteHour?.let(::formatSearchConsoleTimestamp) ?: performance.firstIncompleteDate
    unsettledSince?.let {
        item {
            Banner(
                title = "The latest numbers can still change",
                message = "Google marks results from $it onward as incomplete.",
                tone = StatusTone.NEUTRAL,
                modifier = Modifier.padding(top = 20.dp),
            )
        }
    }
    item(key = "breakdown.header") {
        BreakdownHeader(query, performance.breakdownRows.size, wideTable, onOpenFilterEditor, actions)
    }
    performance.breakdownError?.let { problem("Couldn’t load the breakdown", it) }
    if (performance.breakdownLimitReached) {
        problem(
            "Showing the first 100,000 rows",
            "Pick a shorter period or add a filter to see the rest.",
            StatusTone.WARNING,
        )
    }
    if (performance.breakdownRows.isEmpty()) {
        item {
            EmptyState(
                title = "No rows",
                message = "Google returned no ${query.dimensions.first().displayLabel.lowercase()} rows for this period.",
            )
        }
        return
    }
    if (wideTable) item(key = "breakdown.sort") { BreakdownTableHeader(query, actions.onToggleSort) }
    val lineMetric = query.lineMetric
    val largest = breakdownPage.rows.maxOfOrNull { row -> lineMetric?.let(row::value) ?: 0.0 } ?: 0.0
    itemsIndexed(
        breakdownPage.rows,
        key = { index, row -> "row-${breakdownPage.page}-$index-${row.keys.joinToString("\u0000")}" },
    ) { index, row ->
        val share = lineMetric?.takeIf { largest > 0.0 }?.let { (row.value(it) / largest).toFloat() }
        BreakdownRow(row, query, share, wideTable, Modifier.testTag("searchConsole.breakdown.row.$index"))
    }
    if (breakdownPage.hasPrevious || breakdownPage.hasNext) {
        item(key = "breakdown.pagination") {
            PerformancePagination(breakdownPage, state.isLoadingPerformance, onPreviousPage, onNextPage)
        }
    }
}

@Composable
private fun PerformanceControls(
    query: SearchConsolePerformanceQueryUi,
    returnedAggregation: String?,
    isLoading: Boolean,
    actions: SearchConsolePerformanceActions,
    onOpenReportBuilder: () -> Unit,
) {
    var showsMore by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(bottom = 22.dp).testTag("searchConsole.performance.query")) {
        ChoiceChips(
            choices = SearchConsoleDatePresetUi.entries.map {
                Choice(it, it.displayLabel, testTag = "searchConsole.performance.preset.${it.name}")
            },
            selected = query.preset,
            onSelected = { if (it == SearchConsoleDatePresetUi.CUSTOM) onOpenReportBuilder() else actions.onSelectDatePreset(it) },
        )
        Row(
            Modifier.padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SearchTypeMenu(query.searchType, actions.onSelectSearchType)
            Text(
                dateRangeLabel(query),
                modifier = Modifier.weight(1f),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
            if (isLoading) LineProgress(color = Lines.colors.lineSites, contentDescription = "Updating performance")
        }
        DisclosureRow(
            title = "More options",
            isExpanded = showsMore,
            onToggle = { showsMore = !showsMore },
            testTag = "searchConsole.performance.advanced",
            modifier = Modifier.padding(top = 4.dp),
        )
        if (!showsMore) return@Column
        OptionGroup(
            title = "Data freshness",
            note = if (query.dataState == SearchConsoleDataStateUi.HOURLY_ALL) {
                "Hourly data adds the Hour dimension. Google keeps hourly rows for recent days only."
            } else {
                query.dataState.explanation
            },
        ) {
            ChoiceChips(
                choices = SearchConsoleDataStateUi.entries.map {
                    Choice(it, it.displayLabel, testTag = "searchConsole.performance.dataState.${it.name}")
                },
                selected = query.dataState,
                onSelected = actions.onSelectDataState,
            )
        }
        OptionGroup(
            title = "Aggregation",
            note = SearchConsoleAggregationUi.entries.mapNotNull(query::aggregationRestriction).distinct().joinToString(" ")
                .ifEmpty { "How Google groups the result rows." },
        ) {
            ChoiceFlow(
                values = SearchConsoleAggregationUi.entries,
                isSelected = { it == query.aggregation },
                label = { it.displayLabel },
                onSelect = actions.onSelectAggregation,
                enabled = query::canSelectAggregation,
                testTag = { "searchConsole.performance.aggregation.${it.name}" },
            )
            returnedAggregation?.let {
                Text(
                    "Google returned ${searchConsoleHumanized(it).lowercase()} aggregation",
                    modifier = Modifier.padding(top = 8.dp).testTag("searchConsole.performance.returnedAggregation"),
                    style = Lines.type.supporting,
                    color = Lines.colors.textSecondary,
                )
            }
        }
        SecondaryButton(
            "Open report builder",
            onClick = onOpenReportBuilder,
            modifier = Modifier.padding(top = 18.dp),
            testTag = "searchConsole.performance.reportBuilder",
        )
    }
}

/** A labelled choice inside a form or a disclosure. */
@Composable
internal fun OptionGroup(title: String, modifier: Modifier = Modifier, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(
            title,
            modifier = Modifier.semantics { heading() }.padding(bottom = 8.dp),
            style = Lines.type.rowTitle,
            color = Lines.colors.textPrimary,
        )
        content()
        note?.let { Text(it, Modifier.padding(top = 8.dp), style = Lines.type.supporting, color = Lines.colors.textSecondary) }
    }
}

@Composable
private fun SearchTypeMenu(selected: SearchConsoleSearchTypeUi, onSelect: (SearchConsoleSearchTypeUi) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        MenuChip(
            selected.displayLabel,
            onClick = { expanded = true },
            modifier = Modifier.semantics { contentDescription = "Search type, ${selected.displayLabel}" },
            testTag = "searchConsole.performance.searchType",
        )
        AppMenu(expanded, onDismissRequest = { expanded = false }) {
            SearchConsoleSearchTypeUi.entries.forEach { type ->
                AppMenuItem(
                    type.displayLabel,
                    onClick = {
                        expanded = false
                        onSelect(type)
                    },
                    isSelected = type == selected,
                    testTag = "searchConsole.performance.searchType.${type.name}",
                )
            }
        }
    }
}

private fun dateRangeLabel(query: SearchConsolePerformanceQueryUi, locale: Locale = Locale.getDefault()): String {
    val fallback = "${query.startDate} to ${query.endDate}"
    val start = runCatching { LocalDate.parse(query.startDate) }.getOrNull() ?: return fallback
    val end = runCatching { LocalDate.parse(query.endDate) }.getOrNull() ?: return fallback
    return "${DateTimeFormatter.ofPattern("MMM d", locale).format(start)} to " +
        DateTimeFormatter.ofPattern("MMM d, yyyy", locale).format(end)
}

/** Four metrics that switch the line below them. */
@Composable
private fun PerformanceTrend(
    performance: SearchConsolePerformanceUi,
    metric: SearchConsoleMetricUi,
    onSelectMetric: (SearchConsoleMetricUi) -> Unit,
    isUpdating: Boolean,
    regular: Boolean,
) {
    val isHourly = performance.timelineIsHourly || performance.timeline.firstOrNull()?.label?.contains('T') == true
    val cadence = if (isHourly) "Hourly" else "Daily"
    Column(Modifier.fillMaxWidth().testTag("searchConsole.performance.chartCard")) {
        MetricTrio(
            metrics = SearchConsoleMetricUi.entries.map {
                Metric(it.displayLabel, it.format(performance.total(it)), testTag = "searchConsole.performance.metric.${it.name}")
            },
            selectedIndex = metric.ordinal,
            onSelected = { onSelectMetric(SearchConsoleMetricUi.entries[it]) },
            columns = if (regular) 4 else 2,
        )
        if (performance.timeline.size < 2) {
            Text(
                if (isUpdating) "Loading ${cadence.lowercase()} data." else "Google has no ${cadence.lowercase()} data for this property and period.",
                modifier = Modifier.padding(top = 24.dp),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
            return@Column
        }
        val points = remember(performance.timeline, metric) {
            evenLinePoints(performance.timeline.map { formatSearchConsoleTimelineLabel(it.label) to it.metricValue(metric) })
        }
        val isPosition = metric == SearchConsoleMetricUi.POSITION
        val best = points.filter { it.value > 0.0 || !isPosition }.let { shown ->
            if (isPosition) shown.minByOrNull(LinePoint::value) else shown.maxByOrNull(LinePoint::value)
        } ?: points.last()
        CaptionedLineChart(
            points = points,
            color = metric.color,
            formatValue = metric::format,
            formatAxis = { if (metric == SearchConsoleMetricUi.CTR) metric.format(it) else formatCompactAxisValue(it) },
            idleValue = metric.format(best.value),
            idleNote = if (isPosition) "at best on ${best.detail}, lower is better" else "at the peak on ${best.detail}",
            contentDescription = "$cadence ${metric.displayLabel} chart. ${points.size} points. " +
                "Overall ${metric.format(searchConsoleHeadlineValue(performance.timeline, metric))}.",
            testTag = "searchConsole.performance.chart",
            height = if (regular) 280.dp else 210.dp,
            isInverted = isPosition,
            modifier = Modifier.padding(top = 24.dp),
        )
    }
}

private fun SearchConsolePerformanceUi.total(metric: SearchConsoleMetricUi): Double = when (metric) {
    SearchConsoleMetricUi.CLICKS -> clicks
    SearchConsoleMetricUi.IMPRESSIONS -> impressions
    SearchConsoleMetricUi.CTR -> ctr
    SearchConsoleMetricUi.POSITION -> position
}

private fun SearchConsoleBreakdownRowUi.value(metric: SearchConsoleMetricUi): Double = when (metric) {
    SearchConsoleMetricUi.CLICKS -> clicks
    SearchConsoleMetricUi.IMPRESSIONS -> impressions
    SearchConsoleMetricUi.CTR -> ctr
    SearchConsoleMetricUi.POSITION -> position
}

private val SearchConsoleSortFieldUi.metric: SearchConsoleMetricUi
    get() = when (this) {
        SearchConsoleSortFieldUi.DIMENSION, SearchConsoleSortFieldUi.CLICKS -> SearchConsoleMetricUi.CLICKS
        SearchConsoleSortFieldUi.IMPRESSIONS -> SearchConsoleMetricUi.IMPRESSIONS
        SearchConsoleSortFieldUi.CTR -> SearchConsoleMetricUi.CTR
        SearchConsoleSortFieldUi.POSITION -> SearchConsoleMetricUi.POSITION
    }

/** The metric whose size the row lines show. A rank has no length, so sorting by it draws none. */
private val SearchConsolePerformanceQueryUi.lineMetric: SearchConsoleMetricUi?
    get() = sortField.metric.takeIf { it != SearchConsoleMetricUi.POSITION }

@Composable
private fun BreakdownHeader(
    query: SearchConsolePerformanceQueryUi,
    rowCount: Int,
    wideTable: Boolean,
    onOpenFilterEditor: () -> Unit,
    actions: SearchConsolePerformanceActions,
) {
    Column(Modifier.padding(top = SectionGap, bottom = 12.dp)) {
        SectionTitle("Breakdown", supporting = "${compactWholeNumber(rowCount.toLong())} ${if (rowCount == 1) "row" else "rows"}")
        ChoiceChips(
            choices = SearchConsoleDimensionUi.entries.map {
                Choice<SearchConsoleDimensionUi?>(it, it.displayLabel, testTag = "searchConsole.breakdown.dimension.${it.name}")
            },
            // Several dimensions at once are a combination, not one of these.
            selected = query.dimensions.singleOrNull(),
            onSelected = { it?.let(actions.onSelectDimension) },
        )
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuChip(
                if (query.filters.isEmpty()) "Filter" else "Filters (${query.filters.size})",
                onClick = onOpenFilterEditor,
                testTag = "searchConsole.breakdown.filter",
            )
            DimensionsMenu(query.dimensions, actions.onToggleDimension)
            if (!wideTable) SortMenu(query, actions.onToggleSort)
        }
        if (query.dimensions.size > 1) {
            Text(
                "Grouped by ${query.dimensions.joinToString(" and ") { it.displayLabel.lowercase() }}",
                modifier = Modifier.padding(top = 6.dp),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
        }
        query.filters.forEachIndexed { index, filter ->
            FilterRow(filter, onRemove = { actions.onRemoveFilter(index) }, Modifier.testTag("searchConsole.breakdown.filterChip.$index"))
        }
    }
}

@Composable
private fun DimensionsMenu(selected: List<SearchConsoleDimensionUi>, onToggle: (SearchConsoleDimensionUi) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        MenuChip(
            if (selected.size > 1) "Group by ${selected.size}" else "Group by",
            onClick = { expanded = true },
            testTag = "searchConsole.breakdown.dimensionsMenu",
        )
        AppMenu(expanded, onDismissRequest = { expanded = false }) {
            SearchConsoleDimensionUi.entries.forEach { dimension ->
                val isChecked = dimension in selected
                AppMenuItem(
                    dimension.displayLabel,
                    onClick = { onToggle(dimension) },
                    isSelected = isChecked,
                    modifier = Modifier.semantics { this.selected = isChecked },
                    testTag = "searchConsole.breakdown.dimensionToggle.${dimension.name}",
                )
            }
        }
    }
}

/** Choosing the current field again turns its direction around. */
@Composable
private fun SortMenu(query: SearchConsolePerformanceQueryUi, onToggleSort: (SearchConsoleSortFieldUi) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        MenuChip(
            "Sort by ${query.sortField.displayLabel(query.dimensions).let { if (it == "CTR") it else it.lowercase() }}",
            onClick = { expanded = true },
            testTag = "searchConsole.breakdown.sortMenu",
        )
        AppMenu(expanded, onDismissRequest = { expanded = false }) {
            SearchConsoleSortFieldUi.entries.forEach { field ->
                val isActive = field == query.sortField
                AppMenuItem(
                    field.displayLabel(query.dimensions),
                    onClick = {
                        expanded = false
                        onToggleSort(field)
                    },
                    trailing = if (isActive) ({ SortArrow(query.sortAscending) }) else null,
                    modifier = Modifier.sortSemantics(isActive, query.sortAscending),
                    testTag = "searchConsole.breakdown.sort.${field.name}",
                )
            }
        }
    }
}

@Composable
private fun SortArrow(isAscending: Boolean, modifier: Modifier = Modifier) {
    Icon(
        if (isAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
        contentDescription = null,
        modifier = modifier.size(16.dp),
        tint = Lines.colors.textPrimary,
    )
}

private fun Modifier.sortSemantics(isActive: Boolean, isAscending: Boolean): Modifier = semantics {
    selected = isActive
    stateDescription = when {
        !isActive -> "Not sorted"
        isAscending -> "Sorted ascending"
        else -> "Sorted descending"
    }
}

private val TableColumns = listOf(
    SearchConsoleSortFieldUi.CLICKS to 90.dp,
    SearchConsoleSortFieldUi.IMPRESSIONS to 116.dp,
    SearchConsoleSortFieldUi.CTR to 80.dp,
    SearchConsoleSortFieldUi.POSITION to 90.dp,
)

@Composable
private fun BreakdownTableHeader(query: SearchConsolePerformanceQueryUi, onToggleSort: (SearchConsoleSortFieldUi) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SortHeader(SearchConsoleSortFieldUi.DIMENSION, query, onToggleSort, Modifier.weight(1f), Arrangement.Start)
        TableColumns.forEach { (field, width) -> SortHeader(field, query, onToggleSort, Modifier.width(width), Arrangement.End) }
    }
}

@Composable
private fun SortHeader(
    field: SearchConsoleSortFieldUi,
    query: SearchConsolePerformanceQueryUi,
    onToggleSort: (SearchConsoleSortFieldUi) -> Unit,
    modifier: Modifier,
    arrangement: Arrangement.Horizontal,
) {
    val isActive = query.sortField == field
    Row(
        modifier = modifier
            .testTag("searchConsole.breakdown.sort.${field.name}")
            .clip(Lines.shapes.control)
            .clickable(role = Role.Button) { onToggleSort(field) }
            .sortSemantics(isActive, query.sortAscending)
            .heightIn(min = 48.dp),
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            field.displayLabel(query.dimensions),
            style = Lines.type.small,
            color = if (isActive) Lines.colors.textPrimary else Lines.colors.textSecondary,
            maxLines = 1,
        )
        if (isActive) SortArrow(query.sortAscending, Modifier.padding(start = 2.dp))
    }
}

/** A result row: its value, a line for its size, and the other numbers. */
@Composable
private fun BreakdownRow(
    row: SearchConsoleBreakdownRowUi,
    query: SearchConsolePerformanceQueryUi,
    share: Float?,
    wideTable: Boolean,
    modifier: Modifier,
) {
    val label = remember(row, query.dimensions) { searchConsoleDimensionValue(row.keys, query.dimensions) }
    val color = query.sortField.metric.color
    Column(modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SelectionContainer(Modifier.weight(1f).alignByBaseline()) {
                Text(
                    label,
                    style = Lines.type.body,
                    color = Lines.colors.textPrimary,
                    maxLines = if (wideTable) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (wideTable) {
                TableColumns.forEach { (field, width) ->
                    Text(
                        field.metric.format(row.value(field.metric)),
                        modifier = Modifier.width(width).alignByBaseline(),
                        textAlign = TextAlign.End,
                        style = Lines.type.supporting.tabular,
                        color = if (field == query.sortField) Lines.colors.textPrimary else Lines.colors.textSecondary,
                        maxLines = 1,
                    )
                }
            } else {
                Text(
                    query.sortField.metric.format(row.value(query.sortField.metric)),
                    modifier = Modifier.alignByBaseline(),
                    style = Lines.type.supporting.copy(fontWeight = FontWeight.SemiBold).tabular,
                    color = Lines.colors.textPrimary,
                    maxLines = 1,
                )
            }
        }
        share?.let { FilledLine(it, color, Modifier.padding(top = 7.dp)) }
        if (!wideTable) {
            Text(
                SearchConsoleMetricUi.entries.filter { it != query.sortField.metric }.joinToString(", ") { metric ->
                    val value = metric.format(row.value(metric))
                    when (metric) {
                        SearchConsoleMetricUi.CLICKS -> "$value clicks"
                        SearchConsoleMetricUi.IMPRESSIONS -> "$value impressions"
                        SearchConsoleMetricUi.CTR -> "$value CTR"
                        SearchConsoleMetricUi.POSITION -> "position $value"
                    }
                },
                modifier = Modifier.padding(top = 7.dp),
                style = Lines.type.small,
                color = Lines.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun PerformancePagination(page: SearchConsoleBreakdownPageUi, isLoading: Boolean, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "${compactWholeNumber(page.firstRow.toLong())} to ${compactWholeNumber(page.lastRow.toLong())} " +
                    "of ${compactWholeNumber(page.totalRows.toLong())}",
                style = Lines.type.supporting,
                color = Lines.colors.textPrimary,
            )
            Text(
                "Page ${page.page + 1} of ${page.totalPages.coerceAtLeast(1)}",
                style = Lines.type.small,
                color = Lines.colors.textSecondary,
            )
        }
        CapsuleControl(
            onClick = onPrevious,
            modifier = Modifier.size(48.dp),
            enabled = page.hasPrevious && !isLoading,
            testTag = "searchConsole.performance.previousPage",
        ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous report page") }
        CapsuleControl(
            onClick = onNext,
            modifier = Modifier.size(48.dp),
            enabled = page.hasNext && !isLoading,
            testTag = "searchConsole.performance.nextPage",
        ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next report page") }
    }
}

// MARK: - Sitemaps

private fun LazyListScope.sitemapItems(resource: SearchConsoleResourceUi<List<SearchConsoleSitemapUi>>?, columns: Int) {
    val available = when (resource) {
        null -> {
            item { EmptyState("No sitemap data yet", message = null) }
            return
        }
        is SearchConsoleResourceUi.Unavailable -> {
            problem("Couldn’t load sitemaps", resource.message)
            return
        }
        is SearchConsoleResourceUi.Available -> resource
    }
    available.warning?.let { problem("Some sitemaps are missing", it, StatusTone.WARNING) }
    val sitemaps = available.value.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.path })
    if (sitemaps.isEmpty()) {
        item { EmptyState("No sitemaps submitted", "Submit one in Search Console to help Google find your pages.") }
        return
    }
    item { SitemapTotals(sitemaps) }
    railItems(sitemaps, SearchConsoleSitemapUi::path, columns) { sitemap, position, modifier -> SitemapRow(sitemap, position, modifier) }
}

@Composable
private fun SitemapTotals(sitemaps: List<SearchConsoleSitemapUi>) {
    val submitted = sitemaps.sumOf { sitemap -> sitemap.contents.sumOf(SearchConsoleSitemapContentUi::submitted) }
    val indexed = sitemaps.sumOf { sitemap -> sitemap.contents.sumOf { it.indexed ?: 0L } }
    val issues = sitemaps.sumOf { it.errors + it.warnings }
    Column(Modifier.padding(bottom = 16.dp).testTag("searchConsole.sitemaps.summary")) {
        MetricTrio(
            listOf(
                Metric("Submitted", compactNumber(submitted.toDouble())),
                Metric("Indexed", compactNumber(indexed.toDouble())),
                Metric("Issues", compactWholeNumber(issues)),
            ),
        )
        Text(
            if (sitemaps.size == 1) "URLs from 1 sitemap" else "URLs from ${compactWholeNumber(sitemaps.size.toLong())} sitemaps",
            modifier = Modifier.padding(top = 12.dp),
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
    }
}

@Composable
private fun SitemapRow(sitemap: SearchConsoleSitemapUi, position: RailPosition, modifier: Modifier) {
    var isExpanded by rememberSaveable(sitemap.path) { mutableStateOf(false) }
    val problem = when {
        sitemap.errors > 0 -> countLabel(sitemap.errors, "error") to StatusTone.DANGER
        sitemap.warnings > 0 -> countLabel(sitemap.warnings, "warning") to StatusTone.WARNING
        sitemap.isPending -> "Waiting for Google to process it" to StatusTone.PROGRESS
        else -> null
    }
    DotRailRow(position, Lines.colors.lineSites, modifier.testTag("searchConsole.sitemap.${sitemap.path}")) {
        SelectionContainer {
            Text(
                sitemap.path,
                style = Lines.type.rowTitle,
                color = Lines.colors.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SupportingText(
            listOfNotNull(
                sitemap.kind,
                sitemap.lastDownloaded?.let { "read ${formatSearchConsoleTimelineLabel(it)}" },
            ).joinToString(", "),
        )
        problem?.let { (text, tone) -> StatusText(text, tone, Modifier.padding(top = 5.dp)) }
        DisclosureRow(
            title = "Details",
            isExpanded = isExpanded,
            onToggle = { isExpanded = !isExpanded },
            testTag = "searchConsole.sitemap.details.${sitemap.path}",
        )
        if (!isExpanded) return@DotRailRow
        FilledGroup {
            GroupItems(
                listOf(
                    "Type" to sitemap.kind,
                    "Pending" to if (sitemap.isPending) "Yes" else "No",
                    "Last submitted" to formatSearchConsoleTimestamp(sitemap.lastSubmitted),
                    "Last read" to formatSearchConsoleTimestamp(sitemap.lastDownloaded),
                    "Warnings" to compactWholeNumber(sitemap.warnings),
                    "Errors" to compactWholeNumber(sitemap.errors),
                ) + sitemap.contents.map { content ->
                    val indexed = content.indexed?.let { ", ${compactWholeNumber(it)} indexed" }.orEmpty()
                    searchConsoleHumanized(content.type) to "${compactWholeNumber(content.submitted)} submitted$indexed"
                },
            ) { (label, value) -> DetailRow(label, value) }
        }
        if (sitemap.contents.isEmpty()) {
            Text(
                "Google didn’t include content counts for this sitemap.",
                modifier = Modifier.padding(top = 10.dp),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
        }
    }
}

private val SearchConsoleSitemapUi.kind: String
    get() = if (isIndex) "Sitemap index" else searchConsoleHumanized(type ?: "Sitemap")

private fun countLabel(count: Long, noun: String): String = "${compactWholeNumber(count)} $noun${if (count == 1L) "" else "s"}"

// MARK: - URL inspection

private fun LazyListScope.inspectionItems(
    state: SearchConsoleUiState,
    onInspectionUrlChange: (String) -> Unit,
    onInspect: () -> Unit,
    twoPane: Boolean,
) {
    item(key = "inspection.input") {
        Column(Modifier.padding(bottom = 12.dp).widthIn(max = 620.dp)) {
            SectionTitle("Inspect a page", supporting = "See how Google last crawled and indexed it.")
            ThemedAuthTextField(
                value = state.inspectionUrl,
                onValueChange = onInspectionUrlChange,
                label = "Full address of the page",
                modifier = Modifier.fillMaxWidth().testTag("searchConsole.inspectionUrl"),
                enabled = !state.isInspecting,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search, autoCorrectEnabled = false),
            )
            PrimaryButton(
                if (state.isInspecting) "Inspecting" else "Inspect page",
                onClick = onInspect,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                enabled = state.inspectionUrl.isNotBlank() && !state.isInspecting,
                isBusy = state.isInspecting,
                testTag = "searchConsole.inspect",
            )
        }
    }
    state.inspectionError?.let { problem("Couldn’t inspect this page", it) }
    val inspection = state.inspection ?: return
    item(key = "inspection.summary") { InspectionSummary(inspection, state.inspectionUrl) }
    if (twoPane) {
        item(key = "inspection.panes") {
            Row(Modifier.testTag("searchConsole.inspection.twoPane"), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Column(Modifier.weight(1.2f)) {
                    IndexStatus(inspection)
                    inspection.amp?.let { AmpFindings(it) }
                }
                Column(Modifier.weight(1f)) { Enhancements(inspection) }
            }
        }
    } else {
        item(key = "inspection.index") { IndexStatus(inspection) }
        inspection.amp?.let { amp -> item(key = "inspection.amp") { AmpFindings(amp) } }
        item(key = "inspection.enhancements") { Column { Enhancements(inspection) } }
    }
}

@Composable
private fun InspectionSummary(inspection: SearchConsoleInspectionUi, fallbackUrl: String) {
    val uriHandler = LocalUriHandler.current
    val haptic = LocalHapticFeedback.current
    Column(Modifier.padding(top = SectionGap - 12.dp).testTag("searchConsole.inspection.summary")) {
        inspection.coverageState?.let { Text(it, style = Lines.type.title, color = Lines.colors.textPrimary) }
        SelectionContainer {
            Text(
                inspection.inspectedUrl ?: fallbackUrl,
                modifier = Modifier.padding(top = 6.dp),
                style = Lines.type.code,
                color = Lines.colors.textSecondary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        inspection.inspectionResultLink?.let { link ->
            SecondaryButton(
                "Open in Search Console",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    uriHandler.openUri(link)
                },
                modifier = Modifier.padding(top = 16.dp),
                testTag = "searchConsole.inspection.openResult",
                trailing = { ExternalLinkIcon(tint = Lines.colors.textSecondary) },
            )
        }
    }
}

@Composable
private fun IndexStatus(inspection: SearchConsoleInspectionUi) {
    InspectionSection("Index status", inspection.verdict, "searchConsole.inspection.index") {
        if (!inspection.hasIndexStatus) {
            Note("Google returned no index status for this page.")
            return@InspectionSection
        }
        Findings(
            "Coverage" to inspection.coverageState,
            "Indexing" to inspection.indexingState?.let(::searchConsoleHumanized),
            "Robots.txt" to inspection.robotsTxtState?.let(::searchConsoleHumanized),
            "Page fetch" to inspection.pageFetchState?.let(::searchConsoleHumanized),
            "Crawled as" to inspection.crawledAs?.let(::searchConsoleHumanized),
            "Last crawl" to formatSearchConsoleTimestamp(inspection.lastCrawlTime),
            "Google’s canonical address" to inspection.googleCanonical,
            "Your canonical address" to inspection.userCanonical,
            "Sitemaps" to inspection.sitemaps.joinToString("\n").ifEmpty { "None reported" },
            "Pages that link here" to inspection.referringUrls.joinToString("\n").ifEmpty { "None reported" },
        )
    }
}

@Composable
private fun AmpFindings(amp: SearchConsoleAmpInspectionUi) {
    InspectionSection("AMP", amp.verdict, "searchConsole.inspection.amp") {
        Findings(
            "AMP address" to amp.ampUrl,
            "Index status" to amp.indexStatusVerdict?.let(::searchConsoleHumanized),
            "Indexing" to amp.indexingState?.let(::searchConsoleHumanized),
            "Robots.txt" to amp.robotsTxtState?.let(::searchConsoleHumanized),
            "Page fetch" to amp.pageFetchState?.let(::searchConsoleHumanized),
            "Last crawl" to formatSearchConsoleTimestamp(amp.lastCrawlTime),
        )
        IssueList(amp.issues)
    }
}

@Composable
private fun Enhancements(inspection: SearchConsoleInspectionUi) {
    if (inspection.hasMobileResult) {
        InspectionSection("Mobile usability", inspection.mobileVerdict, "searchConsole.inspection.mobile") {
            IssueList(inspection.issues.filter { it.area == SearchConsoleInspectionAreaUi.MOBILE })
        }
    }
    if (inspection.hasRichResults) RichResults(inspection)
    if (inspection.amp == null && !inspection.hasMobileResult && !inspection.hasRichResults) {
        InspectionSection("Enhancements", verdict = null, testTag = "searchConsole.inspection.enhancements") {
            Note("Google returned no AMP, mobile usability or rich result findings for this page.")
        }
    }
}

@Composable
private fun RichResults(inspection: SearchConsoleInspectionUi) {
    InspectionSection("Rich results", inspection.richResultsVerdict, "searchConsole.inspection.richResults") {
        if (inspection.richResultTypes.isEmpty()) Note("Google found no rich result types on this page.")
        inspection.richResultTypes.forEachIndexed { index, type ->
            Column(Modifier.padding(top = if (index == 0) 0.dp else 18.dp).testTag("searchConsole.inspection.richType.${type.type}")) {
                Text(searchConsoleHumanized(type.type), style = Lines.type.rowTitle, color = Lines.colors.textPrimary)
                Text(
                    "${countLabel(type.items.size.toLong(), "item")}, ${countLabel(type.issueCount.toLong(), "issue")}",
                    style = Lines.type.supporting,
                    color = if (type.issueCount > 0) Lines.colors.warning else Lines.colors.textSecondary,
                )
                type.items.forEachIndexed { itemIndex, item ->
                    SelectionContainer {
                        Text(
                            item.name ?: "Item ${itemIndex + 1}",
                            modifier = Modifier.padding(top = 8.dp),
                            style = Lines.type.body,
                            color = Lines.colors.textPrimary,
                        )
                    }
                    if (item.issues.isNotEmpty()) IssueList(item.issues)
                }
            }
        }
    }
}

@Composable
private fun InspectionSection(title: String, verdict: String?, testTag: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(top = SectionGap).testTag(testTag)) {
        SectionTitle(
            title,
            trailing = verdict?.let { { StatusText(searchConsoleHumanized(it), searchConsoleVerdictColor(it)) } },
        )
        content()
    }
}

/** Findings Google left out read "Not reported". */
@Composable
private fun Findings(vararg rows: Pair<String, String?>) {
    SelectionContainer {
        FilledGroup { GroupItems(rows.toList()) { (label, value) -> DetailRow(label, value ?: "Not reported") } }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = Lines.type.supporting, color = Lines.colors.textSecondary)
}

@Composable
private fun IssueList(issues: List<SearchConsoleInspectionIssueUi>) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (issues.isEmpty()) StatusText("No issues reported", StatusTone.HEALTHY)
        issues.forEach { issue ->
            val isSevere = issue.severity?.lowercase(Locale.ROOT)?.let { severity ->
                listOf("error", "fail", "critical", "invalid").any(severity::contains)
            } == true
            SelectionContainer {
                Column {
                    StatusText(
                        issue.severity?.let(::searchConsoleHumanized) ?: "Issue",
                        if (isSevere) StatusTone.DANGER else StatusTone.WARNING,
                    )
                    Text(issue.title, Modifier.padding(top = 3.dp), style = Lines.type.body, color = Lines.colors.textPrimary)
                    issue.detail?.takeIf(String::isNotBlank)?.let {
                        Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary)
                    }
                }
            }
        }
    }
}

/** An applied filter in words, with a way to take it off. */
@Composable
internal fun FilterRow(filter: SearchConsoleFilterUi, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${filter.dimension.displayLabel} ${filter.operator.displayLabel.lowercase()} “${filter.expression}”",
            modifier = Modifier.weight(1f),
            style = Lines.type.supporting,
            color = Lines.colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        AppToolbarAction(onClick = onRemove) {
            Icon(Icons.Rounded.Close, contentDescription = "Remove filter", Modifier.size(20.dp), tint = Lines.colors.textSecondary)
        }
    }
}
