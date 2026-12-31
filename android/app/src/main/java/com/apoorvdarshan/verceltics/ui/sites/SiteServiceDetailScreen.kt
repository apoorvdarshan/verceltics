package com.apoorvdarshan.verceltics.ui.sites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.network.ProviderJsonValue
import com.apoorvdarshan.verceltics.data.sites.ClarityDimensionOptions
import com.apoorvdarshan.verceltics.data.sites.SiteDetailSection
import com.apoorvdarshan.verceltics.data.sites.SiteDetailSeries
import com.apoorvdarshan.verceltics.data.sites.SiteDetailTable
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.CaptionedLineChart
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceFlow
import com.apoorvdarshan.verceltics.ui.components.lines.DetailRow
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.ExternalLinkIcon
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.FilledLine
import com.apoorvdarshan.verceltics.ui.components.lines.GroupItems
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LinePoint
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.MenuChip
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.MetricTrio
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.evenLinePoints
import com.apoorvdarshan.verceltics.ui.components.lines.midSentence
import com.apoorvdarshan.verceltics.ui.components.lines.quietTitle
import com.apoorvdarshan.verceltics.ui.searchconsole.formatSearchConsoleTimelineLabel
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.theme.tabular
import java.text.Collator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToLong

private const val TABLE_ROW_BATCH = 200

/** Providers whose detail workspace is driven by a date range (iOS `usesDateRange`). */
internal fun usesDateRange(providerId: String): Boolean =
    providerId in setOf("googleAnalytics", "plausible", "umami", "uptimeRobot", "betterStack")

@Composable
internal fun SiteServiceDetailContent(
    service: SiteServiceState,
    detail: SiteServiceDetailState,
    providerId: String,
    actions: SiteServiceScreenActions,
    modifier: Modifier,
) {
    val resources = service.dashboard?.resources.orEmpty()
    val resource = resources.firstOrNull { it.id == detail.resourceId }
    val payload = detail.payload
    val tableSearch = remember(payload) { mutableStateMapOf<String, String>() }
    val tableSort = remember(payload) { mutableStateMapOf<String, Pair<String, Boolean>>() }
    val tableLimit = remember(payload) { mutableStateMapOf<String, Int>() }
    val searchSnapshot = tableSearch.toMap()
    val sortSnapshot = tableSort.toMap()
    val limitSnapshot = tableLimit.toMap()
    val tableViews = remember(payload, searchSnapshot, sortSnapshot, limitSnapshot) {
        payload?.tables.orEmpty().associate { table ->
            table.id to tableView(
                table,
                searchSnapshot[table.id].orEmpty(),
                sortSnapshot[table.id],
                limitSnapshot[table.id] ?: TABLE_ROW_BATCH,
            )
        }
    }

    fun LazyListScope.controlItems() {
        item("header") { ReportSource(detail, providerId) }
        item("controls") { ReportControls(detail, resources, providerId, actions) }
        detail.error?.let { message ->
            item("error") {
                Banner(
                    message,
                    modifier = Modifier.padding(bottom = 16.dp),
                    title = "Couldn’t load this report",
                    tone = StatusTone.DANGER,
                    actionText = "Try again",
                    onAction = actions.onRefreshDetail,
                    isAssertive = true,
                    testTag = "siteService.detail.error",
                )
            }
        }
    }

    fun LazyListScope.reportItems(sectionColumns: Int) {
        when {
            detail.isLoading && payload == null -> item("loading") {
                LoadingRail(rows = 4, contentDescription = "Loading the report", modifier = Modifier.testTag("siteService.detail.loading"))
            }
            payload != null -> payloadItems(payload, tableViews, tableSearch, tableSort, tableLimit, actions, sectionColumns)
            detail.error == null -> item("empty") {
                EmptyState("Nothing to show yet", "The service didn’t return a report for this site.")
            }
        }
        item("open-provider") {
            SecondaryButton(
                "Open ${siteCatalogProvider(providerId).displayName}",
                onClick = { actions.onOpenExternal(externalUrl(providerId, resource)) },
                modifier = Modifier.padding(top = 28.dp),
                testTag = "siteService.detail.openProvider",
                trailing = { ExternalLinkIcon(tint = Lines.colors.textSecondary) },
            )
        }
    }

    // Phones keep one list. Regular windows cap the workspace (iOS `catalogMaxWidth`) with an
    // adaptive section grid; expanded windows put the report controls in a side pane.
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val spacing = 28.dp
        val sidePadding = SiteLayout.horizontalPadding(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth)
        val contentWidth = maxWidth - sidePadding * 2
        if (SiteWidthClass.of(maxWidth) == SiteWidthClass.EXPANDED) {
            val reportWidth = contentWidth - SiteLayout.SidePaneWidth - spacing
            val columns = SiteLayout.columns(maxWidth, reportWidth, minimum = 310.dp, spacing = spacing, maximumColumns = 3)
            Row(Modifier.fillMaxSize().padding(horizontal = sidePadding), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                LazyColumn(
                    modifier = Modifier.width(SiteLayout.SidePaneWidth).fillMaxHeight().testTag("siteService.detail.controlsPane"),
                    contentPadding = PaddingValues(bottom = 40.dp),
                ) { controlItems() }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("siteService.detail"),
                    contentPadding = PaddingValues(bottom = 40.dp),
                ) { reportItems(columns) }
            }
        } else {
            val columns = SiteLayout.columns(maxWidth, contentWidth, minimum = 310.dp, spacing = spacing, maximumColumns = 3)
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("siteService.detail"),
                contentPadding = PaddingValues(start = sidePadding, end = sidePadding, bottom = 40.dp),
            ) {
                controlItems()
                reportItems(columns)
            }
        }
    }
}

/** Where the report comes from and how fresh it is. */
@Composable
private fun ReportSource(detail: SiteServiceDetailState, providerId: String) {
    val provider = siteCatalogProvider(providerId)
    val isUpdating = detail.isRefreshing || detail.payload?.isPartial == true
    Row(
        Modifier.padding(bottom = 18.dp).semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ProviderLogo(provider, Modifier.size(18.dp))
        Text(
            when {
                isUpdating -> "${provider.displayName}, updating"
                detail.payload != null -> "${provider.displayName}, updated ${formatSiteTimestamp(detail.payload.fetchedAtMillis)}"
                else -> provider.displayName
            },
            modifier = Modifier.weight(1f),
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        if (isUpdating) LineProgress(color = Lines.colors.lineSites)
    }
}

@Composable
private fun ReportControls(
    detail: SiteServiceDetailState,
    resources: List<SiteResourceUi>,
    providerId: String,
    actions: SiteServiceScreenActions,
) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = 26.dp).testTag("siteService.detail.controls"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (resources.size > 1) ResourcePicker(detail.resourceId, resources, actions.onSelectResource)
        when {
            providerId == "clarity" -> ClarityControls(detail.query, actions)
            usesDateRange(providerId) -> DateRangeControls(detail.query, actions)
            else -> Text(
                "Bing reports all the history it has for this site.",
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ResourcePicker(selectedId: String?, resources: List<SiteResourceUi>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = resources.firstOrNull { it.id == selectedId } ?: resources.first()
    Box {
        MenuChip(
            selected.name,
            onClick = { expanded = true },
            modifier = Modifier.semantics { contentDescription = "Site, ${selected.name}" },
            testTag = "siteService.detail.resourcePicker",
        )
        AppMenu(expanded, onDismissRequest = { expanded = false }) {
            resources.forEach { resource ->
                AppMenuItem(
                    resource.name,
                    isSelected = resource.id == selected.id,
                    onClick = {
                        expanded = false
                        onSelect(resource.id)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangeControls(query: SiteServiceDetailQueryUi, actions: SiteServiceScreenActions) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    SegmentedChoice(
        choices = SiteDetailRangePresetUi.entries.map { Choice(it, it.label, testTag = "siteService.detail.range.${it.name}") },
        selected = query.preset,
        onSelected = actions.onSelectRange,
        modifier = Modifier.widthIn(max = 520.dp),
    )
    if (query.preset == SiteDetailRangePresetUi.CUSTOM) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuChip("From ${dayLabel(query.customStartDate)}", { editing = "start" }, testTag = "siteService.detail.customStart")
            MenuChip("To ${dayLabel(query.customEndDate)}", { editing = "end" }, testTag = "siteService.detail.customEnd")
        }
    }
    editing?.let { which ->
        val start = LocalDate.parse(query.customStartDate)
        val end = LocalDate.parse(query.customEndDate)
        val initial = if (which == "start") start else end
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(LocalDate.now())
            },
        )
        DatePickerDialog(
            onDismissRequest = { editing = null },
            confirmButton = {
                TextAction("Apply", onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        if (which == "start") actions.onCustomRange(picked, maxOf(picked, end)) else actions.onCustomRange(minOf(start, picked), picked)
                    }
                    editing = null
                })
            },
            dismissButton = { TextAction("Cancel", onClick = { editing = null }, color = Lines.colors.textSecondary) },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun dayLabel(isoDate: String): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(LocalDate.parse(isoDate))

@Composable
private fun ClarityControls(query: SiteServiceDetailQueryUi, actions: SiteServiceScreenActions) {
    SegmentedChoice(
        choices = listOf(1 to "24 hours", 2 to "48 hours", 3 to "72 hours").map { (days, label) ->
            Choice(days, label, testTag = "siteService.detail.clarityDays.$days")
        },
        selected = query.clarityDays,
        onSelected = actions.onClarityDays,
        modifier = Modifier.widthIn(max = 520.dp),
    )
    Text("Split by up to 3 dimensions", style = Lines.type.supporting, color = Lines.colors.textSecondary)
    ChoiceFlow(
        values = ClarityDimensionOptions,
        isSelected = { it in query.clarityDimensions },
        label = { it },
        onSelect = actions.onToggleClarityDimension,
        enabled = { it in query.clarityDimensions || query.clarityDimensions.size < 3 },
        role = Role.Checkbox,
        testTag = { "siteService.detail.clarityDimension.$it" },
    )
}

private fun LazyListScope.payloadItems(
    payload: SiteServiceDetailUi,
    tableViews: Map<String, TableView>,
    tableSearch: MutableMap<String, String>,
    tableSort: MutableMap<String, Pair<String, Boolean>>,
    tableLimit: MutableMap<String, Int>,
    actions: SiteServiceScreenActions,
    sectionColumns: Int,
) {
    if (payload.warnings.isNotEmpty()) {
        item("warnings") {
            Banner(payload.warnings.joinToString("\n"), Modifier.padding(bottom = 24.dp), title = "Part of this report is missing")
        }
    }
    adaptiveGridItems(payload.sections, sectionColumns, key = { "section-${it.id}" }, spacing = 28.dp) { ReportSection(it) }
    items(payload.series, key = { "series-${it.id}" }) { ReportSeries(it) }
    payload.tables.forEach { table ->
        val view = tableViews[table.id] ?: return@forEach
        item("table-${table.id}") {
            TableHeader(
                table = table,
                view = view,
                search = tableSearch[table.id].orEmpty(),
                sort = tableSort[table.id],
                onSearch = {
                    tableSearch[table.id] = it
                    tableLimit[table.id] = TABLE_ROW_BATCH
                },
                onSort = { column ->
                    tableLimit[table.id] = TABLE_ROW_BATCH
                    if (column == null) {
                        tableSort.remove(table.id)
                    } else {
                        val current = tableSort[table.id]
                        tableSort[table.id] = column to if (current?.first == column) !current.second else true
                    }
                },
            )
        }
        items(view.rowIndices.size, key = { "table-${table.id}-row-${view.rowIndices[it]}" }) { position ->
            RecordRow(table.rows[view.rowIndices[position]], view)
        }
        if (view.hasMore) {
            item("table-${table.id}-more") {
                TextAction("Show $TABLE_ROW_BATCH more", onClick = { tableLimit[table.id] = (tableLimit[table.id] ?: TABLE_ROW_BATCH) + TABLE_ROW_BATCH })
            }
        }
        table.nextCursor?.takeIf(String::isNotBlank)?.let { cursor ->
            item("table-${table.id}-cursor") {
                Text(cursor, Modifier.padding(top = 8.dp), style = Lines.type.supporting, color = Lines.colors.warning)
            }
        }
    }
    if (payload.rawResponses.isNotEmpty() && !payload.isPartial) {
        item("raw") {
            FilledGroup(Modifier.padding(top = SectionGap)) {
                GroupRow(
                    "Full API response",
                    subtitle = "Every field the service returned, with secrets removed",
                    showsChevron = true,
                    testTag = "siteService.detail.raw",
                    onClick = { actions.onShowRawResponses(true) },
                )
            }
        }
    }
}

/** "Overview, 2026-06-16 – 2026-07-15" repeats the period picked above, so only the name stays. */
private val SiteDetailSection.name: String get() = title.replace(Regex(",? \\d{4}-\\d{2}-\\d{2}.*$"), "").quietTitle()

/** Numbers stand on their own lines; everything else is a label and its value. */
@Composable
private fun ReportSection(section: SiteDetailSection) {
    val (numbers, facts) = section.fields.partition { it.value is ProviderJsonValue.Num }
    val showsMetrics = numbers.size in 1..6
    Column(Modifier.fillMaxWidth().padding(bottom = SectionGap)) {
        SectionTitle(section.name)
        if (section.fields.isEmpty()) {
            Text("Nothing was returned for this section.", style = Lines.type.supporting, color = Lines.colors.textSecondary)
        }
        if (showsMetrics) {
            MetricTrio(
                numbers.map { Metric(it.label.quietTitle(), SiteServiceFormat.display(it.value)) },
                columns = minOf(3, numbers.size).let { if (numbers.size == 4) 2 else it },
            )
        }
        val rows = if (showsMetrics) facts else section.fields
        if (rows.isNotEmpty()) {
            SelectionContainer(Modifier.padding(top = if (showsMetrics) 20.dp else 0.dp)) {
                FilledGroup { GroupItems(rows) { DetailRow(it.label.quietTitle(), SiteServiceFormat.display(it.value)) } }
            }
        }
    }
}

@Composable
private fun ReportSeries(series: SiteDetailSeries) {
    val metricKeys = remember(series) {
        (series.metricLabels.keys + series.points.flatMap { it.values.keys }).toSortedSet().toList()
    }
    var chosen by rememberSaveable(series.id) { mutableStateOf(metricKeys.firstOrNull().orEmpty()) }
    val selected = chosen.takeIf { it in metricKeys } ?: metricKeys.firstOrNull().orEmpty()
    fun label(key: String) = (series.metricLabels[key] ?: SiteServiceFormat.humanized(key)).quietTitle()
    val points = remember(series, selected) {
        evenLinePoints(series.points.mapNotNull { point -> point.values[selected]?.let { formatSearchConsoleTimelineLabel(point.x) to it } })
    }
    Column(Modifier.fillMaxWidth().padding(bottom = SectionGap).testTag("siteService.detail.series.${series.id}")) {
        SectionTitle(series.title.quietTitle(), supporting = if (metricKeys.size > 1) null else label(selected))
        if (metricKeys.size > 1) {
            ChoiceChips(
                choices = metricKeys.map { Choice(it, label(it)) },
                selected = selected,
                onSelected = { chosen = it },
                modifier = Modifier.padding(bottom = 18.dp),
            )
        }
        val peak = points.maxByOrNull(LinePoint::value)
        if (peak == null) {
            Text("No points for this metric in this period.", style = Lines.type.supporting, color = Lines.colors.textSecondary)
            return@Column
        }
        val format: (Double) -> String = {
            SiteServiceFormat.display(ProviderJsonValue.Num.of(if (it >= 100) it.roundToLong().toDouble() else it))
        }
        CaptionedLineChart(
            points = points,
            color = Lines.colors.lineSites,
            formatValue = format,
            formatAxis = ::formatCompactAxisValue,
            idleValue = format(peak.value),
            idleNote = "at the peak on ${peak.detail}",
            contentDescription = "${series.title}, ${label(selected)}. ${points.size} points, peak ${format(peak.value)}.",
            testTag = "siteService.detail.series.${series.id}.chart",
        )
    }
}

/** What a table shows: the rows that match, and how each row reads. */
internal class TableView(
    val columns: List<String>,
    val rowIndices: List<Int>,
    val hasMore: Boolean,
    /** The first numeric column, shown at the end of the row with a line for its size. */
    val valueColumn: String? = null,
    val largestValue: Double = 0.0,
)

/** Searches and sorts by row index only, so large tables are never copied (iOS `visibleRowSlice`). */
internal fun tableView(
    table: SiteDetailTable,
    search: String,
    sort: Pair<String, Boolean>?,
    limit: Int,
): TableView {
    val returned = table.rows.flatMapTo(HashSet()) { it.keys }
    val columns = table.columns + (returned - table.columns.toSet()).sorted()
    val needle = search.trim().lowercase()
    val scanLimit = if (sort == null) limit + 1 else Int.MAX_VALUE
    val indices = ArrayList<Int>()
    for (index in table.rows.indices) {
        val row = table.rows[index]
        val matches = needle.isEmpty() || row.any { (key, value) ->
            key.lowercase().contains(needle) || SiteServiceFormat.display(value).lowercase().contains(needle)
        }
        if (matches) indices += index
        if (indices.size >= scanLimit) break
    }
    if (sort != null) {
        val (column, ascending) = sort
        val collator = Collator.getInstance()
        indices.sortWith { left, right ->
            val comparison = SiteServiceFormat.compare(
                table.rows[left][column] ?: ProviderJsonValue.Null,
                table.rows[right][column] ?: ProviderJsonValue.Null,
                collator,
            )
            when {
                comparison == 0 -> left.compareTo(right)
                ascending -> comparison
                else -> -comparison
            }
        }
    }
    val shown = indices.take(limit)
    val valueColumn = columns.drop(1).firstOrNull { column ->
        val values = shown.mapNotNull { table.rows[it][column] }.filter { it !is ProviderJsonValue.Null }
        values.isNotEmpty() && values.all { value -> value.doubleOrNull?.let { it >= 0 } == true }
    }
    val largest = valueColumn?.let { column -> shown.maxOf { table.rows[it][column]?.doubleOrNull ?: 0.0 } } ?: 0.0
    return TableView(columns, shown, indices.size > limit, valueColumn, largest)
}

@Composable
private fun TableHeader(
    table: SiteDetailTable,
    view: TableView,
    search: String,
    sort: Pair<String, Boolean>?,
    onSearch: (String) -> Unit,
    onSort: (String?) -> Unit,
) {
    Column(Modifier.fillMaxWidth().testTag("siteService.detail.table.${table.id}")) {
        SectionTitle(
            table.title.quietTitle(),
            supporting = "${table.rows.size} ${if (table.rows.size == 1) "row" else "rows"}",
            trailing = if (table.rows.size > 1) ({ TableSortMenu(table.title, view.columns, sort, onSort) }) else null,
        )
        if (table.rows.size > 5) {
            ControlSearchField(
                value = search,
                onValueChange = onSearch,
                placeholder = "Search rows",
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                testTag = "siteService.detail.tableSearch.${table.id}",
            )
        }
        if (view.rowIndices.isEmpty()) {
            Text(
                if (search.isBlank()) "No rows returned." else "No rows match your search.",
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
        } else if (view.valueColumn != null) {
            Row(Modifier.padding(bottom = 2.dp)) {
                Text(columnLabel(view.columns.first()), Modifier.weight(1f), style = Lines.type.small, color = Lines.colors.textTertiary)
                Text(columnLabel(view.valueColumn), style = Lines.type.small, color = Lines.colors.textTertiary)
            }
        }
    }
}

private fun columnLabel(column: String): String = SiteServiceFormat.humanized(column.substringAfter(':')).quietTitle()

@Composable
private fun TableSortMenu(title: String, columns: List<String>, sort: Pair<String, Boolean>?, onSort: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    fun choose(column: String?) {
        expanded = false
        onSort(column)
    }
    Box {
        MenuChip(
            sort?.let { (column, _) -> columnLabel(column) } ?: "Sort",
            onClick = { expanded = true },
            modifier = Modifier.semantics { contentDescription = "Sort $title" },
        )
        AppMenu(expanded, onDismissRequest = { expanded = false }) {
            AppMenuItem("As returned", onClick = { choose(null) }, isSelected = sort == null)
            columns.forEach { column ->
                AppMenuItem(
                    columnLabel(column),
                    onClick = { choose(column) },
                    supporting = if (sort?.first == column) (if (sort.second) "Ascending" else "Descending") else null,
                    isSelected = sort?.first == column,
                )
            }
        }
    }
}

/** A table row as a sentence of the page: its name, its main number as a line, the rest below. */
@Composable
private fun RecordRow(row: Map<String, ProviderJsonValue>, view: TableView) {
    val value = view.valueColumn?.let { row[it]?.doubleOrNull }
    val rest = view.columns.drop(1).filter { it != view.valueColumn && row[it] != null }
    val (numbers, texts) = rest.partition { row[it] is ProviderJsonValue.Num }
    SelectionContainer {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    SiteServiceFormat.display(row[view.columns.first()] ?: ProviderJsonValue.Null),
                    modifier = Modifier.weight(1f).alignByBaseline(),
                    style = Lines.type.body,
                    color = Lines.colors.textPrimary,
                )
                view.valueColumn?.let { row[it] }?.let {
                    Text(
                        SiteServiceFormat.display(it),
                        modifier = Modifier.alignByBaseline(),
                        style = Lines.type.supporting.tabular,
                        color = Lines.colors.textSecondary,
                    )
                }
            }
            if (value != null && view.largestValue > 0) {
                FilledLine((value / view.largestValue).toFloat(), Lines.colors.lineSites, Modifier.padding(top = 7.dp))
            }
            val facts = listOfNotNull(
                numbers.takeIf { it.isNotEmpty() }?.joinToString(", ") { "${SiteServiceFormat.display(row.getValue(it))} ${columnLabel(it).midSentence()}" },
            ) + texts.map { "${columnLabel(it)}: ${SiteServiceFormat.display(row.getValue(it))}" }
            facts.forEach {
                Text(it, Modifier.padding(top = 5.dp), style = Lines.type.small, color = Lines.colors.textSecondary)
            }
        }
    }
}

private val ProviderJsonValue.doubleOrNull: Double?
    get() = (this as? ProviderJsonValue.Num)?.decimal?.toDouble()
