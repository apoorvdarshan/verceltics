package com.apoorvdarshan.verceltics.ui.pagespeed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.apoorvdarshan.verceltics.data.network.ProviderJsonValue
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedAudit
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedAuditOutcome
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedCruxHistory
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedCruxMetric
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedCruxRecord
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedCruxUnit
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedReport
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedReportField
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedStrategy
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedStrategyReport
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.CaptionedLineChart
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.DetailRow
import com.apoorvdarshan.verceltics.ui.components.lines.DisclosureRow
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.GroupItems
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LinePoint
import com.apoorvdarshan.verceltics.ui.components.lines.LinesPage
import com.apoorvdarshan.verceltics.ui.components.lines.MenuChip
import com.apoorvdarshan.verceltics.ui.components.lines.PartsLine
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RowDivider
import com.apoorvdarshan.verceltics.ui.components.lines.ScoreLine
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.metricColor
import com.apoorvdarshan.verceltics.ui.components.lines.quietTitle
import com.apoorvdarshan.verceltics.ui.sites.RawFieldExplorer
import com.apoorvdarshan.verceltics.ui.sites.SiteServiceFormat
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.theme.tabular
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

enum class PageSpeedAuditFilter { ALL, FAILED, NEEDS_WORK, PASSED, INFORMATIVE, NOT_APPLICABLE }

enum class PageSpeedAuditSort { IMPACT, TITLE }

/** Report controls that survive recomposition and rotation; data itself stays in the ViewModel. */
@Stable
class PageSpeedReportViewState(
    strategy: PageSpeedStrategy = PageSpeedStrategy.MOBILE,
    auditSearch: String = "",
    auditFilter: PageSpeedAuditFilter = PageSpeedAuditFilter.ALL,
    auditSort: PageSpeedAuditSort = PageSpeedAuditSort.IMPACT,
    historyMetric: String = "",
) {
    var strategy by mutableStateOf(strategy)
    var auditSearch by mutableStateOf(auditSearch)
    var auditFilter by mutableStateOf(auditFilter)
    var auditSort by mutableStateOf(auditSort)
    var auditLimit by mutableIntStateOf(AUDIT_BATCH)
    var historyMetric by mutableStateOf(historyMetric)
    var expandedAudit by mutableStateOf<String?>(null)
    var showRaw by mutableStateOf(false)

    companion object {
        const val AUDIT_BATCH = 40

        val Saver: Saver<PageSpeedReportViewState, Any> = Saver(
            save = {
                listOf(it.strategy.name, it.auditSearch, it.auditFilter.name, it.auditSort.name, it.historyMetric)
            },
            restore = { saved ->
                val values = saved as List<*>
                PageSpeedReportViewState(
                    strategy = runCatching { PageSpeedStrategy.valueOf(values[0] as String) }.getOrDefault(PageSpeedStrategy.MOBILE),
                    auditSearch = values[1] as String,
                    auditFilter = runCatching { PageSpeedAuditFilter.valueOf(values[2] as String) }.getOrDefault(PageSpeedAuditFilter.ALL),
                    auditSort = runCatching { PageSpeedAuditSort.valueOf(values[3] as String) }.getOrDefault(PageSpeedAuditSort.IMPACT),
                    historyMetric = values[4] as String,
                )
            },
        )
    }
}

@Composable
fun rememberPageSpeedReportViewState(): PageSpeedReportViewState =
    rememberSaveable(saver = PageSpeedReportViewState.Saver) { PageSpeedReportViewState() }

// MARK: - Pure presentation logic (unit tested)

internal fun PageSpeedAudit.matches(filter: PageSpeedAuditFilter): Boolean = when (filter) {
    PageSpeedAuditFilter.ALL -> true
    PageSpeedAuditFilter.FAILED -> outcome == PageSpeedAuditOutcome.FAILED || outcome == PageSpeedAuditOutcome.ERROR
    PageSpeedAuditFilter.NEEDS_WORK -> outcome == PageSpeedAuditOutcome.AVERAGE
    PageSpeedAuditFilter.PASSED -> outcome == PageSpeedAuditOutcome.PASSED
    PageSpeedAuditFilter.INFORMATIVE -> outcome == PageSpeedAuditOutcome.INFORMATIVE || outcome == PageSpeedAuditOutcome.MANUAL
    PageSpeedAuditFilter.NOT_APPLICABLE -> outcome == PageSpeedAuditOutcome.NOT_APPLICABLE
}

private fun PageSpeedAuditOutcome.impactRank(): Int = when (this) {
    PageSpeedAuditOutcome.FAILED -> 0
    PageSpeedAuditOutcome.ERROR -> 1
    PageSpeedAuditOutcome.AVERAGE -> 2
    PageSpeedAuditOutcome.INFORMATIVE -> 3
    PageSpeedAuditOutcome.MANUAL -> 4
    PageSpeedAuditOutcome.PASSED -> 5
    PageSpeedAuditOutcome.NOT_APPLICABLE -> 6
}

/** Searches every visible audit field, like iOS' searchable provider table. */
internal fun visiblePageSpeedAudits(
    audits: List<PageSpeedAudit>,
    search: String,
    filter: PageSpeedAuditFilter,
    sort: PageSpeedAuditSort,
): List<PageSpeedAudit> {
    val needle = search.trim().lowercase(Locale.ROOT)
    val matching = audits.filter { audit ->
        audit.matches(filter) && (
            needle.isEmpty() || listOfNotNull(
                audit.id, audit.title, audit.description, audit.displayValue, audit.errorMessage,
                audit.scoreDisplayMode, audit.detailsType, audit.categoryIds.joinToString(" "),
            ).any { it.lowercase(Locale.ROOT).contains(needle) }
            )
    }
    return when (sort) {
        PageSpeedAuditSort.IMPACT -> matching.sortedWith(
            compareBy<PageSpeedAudit>({ it.outcome.impactRank() }, { it.score ?: 2.0 }, { it.title.lowercase(Locale.ROOT) }),
        )
        PageSpeedAuditSort.TITLE -> matching.sortedBy { it.title.lowercase(Locale.ROOT) }
    }
}

internal enum class CruxRating { GOOD, NEEDS_IMPROVEMENT, POOR }

private val CRUX_THRESHOLDS = mapOf(
    "largest_contentful_paint" to (2_500.0 to 4_000.0),
    "interaction_to_next_paint" to (200.0 to 500.0),
    "cumulative_layout_shift" to (0.1 to 0.25),
    "first_contentful_paint" to (1_800.0 to 3_000.0),
    "experimental_time_to_first_byte" to (800.0 to 1_800.0),
    "first_input_delay" to (100.0 to 300.0),
)

/** Google's published Core Web Vitals thresholds for a p75 value. */
internal fun cruxRating(key: String, p75: Double): CruxRating? {
    val (good, poor) = CRUX_THRESHOLDS[key] ?: return null
    return when {
        p75 <= good -> CruxRating.GOOD
        p75 <= poor -> CruxRating.NEEDS_IMPROVEMENT
        else -> CruxRating.POOR
    }
}

internal fun formatCruxValue(value: Double, unit: PageSpeedCruxUnit, locale: Locale = Locale.getDefault()): String =
    when (unit) {
        PageSpeedCruxUnit.UNITLESS -> String.format(locale, "%.2f", value)
        PageSpeedCruxUnit.MILLISECONDS -> if (value >= 1_000) {
            String.format(locale, "%.2f s", value / 1_000)
        } else {
            "${NumberFormat.getIntegerInstance(locale).format(value.roundToInt())} ms"
        }
    }

internal fun cruxBinLabel(
    start: Double,
    end: Double?,
    unit: PageSpeedCruxUnit,
    index: Int,
    binCount: Int,
): String {
    val range = if (end == null) {
        "over ${formatCruxValue(start, unit)}"
    } else if (start <= 0.0) {
        "under ${formatCruxValue(end, unit)}"
    } else {
        "${formatCruxValue(start, unit)} to ${formatCruxValue(end, unit)}"
    }
    val name = if (binCount == 3) listOf("Good", "Needs improvement", "Poor")[index] else null
    return listOfNotNull(name, range).joinToString(", ")
}

@Composable
private fun binColor(index: Int, count: Int): Color = when {
    count == 3 -> listOf(Lines.colors.success, Lines.colors.warning, Lines.colors.danger)[index]
    else -> listOf(Lines.colors.success, Lines.colors.warning, Lines.colors.danger, Lines.colors.lineHosting, Lines.colors.lineSites)[index % 5]
}

private val CruxRating?.color: Color
    @Composable get() = when (this) {
        CruxRating.NEEDS_IMPROVEMENT -> Lines.colors.warning
        CruxRating.POOR -> Lines.colors.danger
        CruxRating.GOOD, null -> Lines.colors.textPrimary
    }

@Composable
internal fun cruxValueColor(key: String, p75: Double): Color = cruxRating(key, p75).color

private fun outcomeLabel(outcome: PageSpeedAuditOutcome): String = when (outcome) {
    PageSpeedAuditOutcome.FAILED -> "Failed"
    PageSpeedAuditOutcome.AVERAGE -> "Needs work"
    PageSpeedAuditOutcome.PASSED -> "Passed"
    PageSpeedAuditOutcome.INFORMATIVE -> "Informative"
    PageSpeedAuditOutcome.NOT_APPLICABLE -> "Not applicable"
    PageSpeedAuditOutcome.MANUAL -> "Manual check"
    PageSpeedAuditOutcome.ERROR -> "Error"
}

private fun filterLabel(filter: PageSpeedAuditFilter): String = when (filter) {
    PageSpeedAuditFilter.ALL -> "All"
    PageSpeedAuditFilter.FAILED -> "Failed"
    PageSpeedAuditFilter.NEEDS_WORK -> "Needs work"
    PageSpeedAuditFilter.PASSED -> "Passed"
    PageSpeedAuditFilter.INFORMATIVE -> "Informative"
    PageSpeedAuditFilter.NOT_APPLICABLE -> "Not applicable"
}

private fun formatReportTimestamp(value: String): String {
    val instant = runCatching { java.time.Instant.parse(value) }.getOrNull()
        ?: runCatching { java.time.OffsetDateTime.parse(value).toInstant() }.getOrNull()
        ?: return value
    return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(instant)
}

private fun periodLabel(date: LocalDate?): String =
    date?.let { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()).format(it) } ?: "Unknown period"

/** Lighthouse markdown links `[text](url)` read better as plain text in a dense table. */
private fun plainMarkdown(text: String): String =
    text.replace(Regex("\\[([^\\]]+)]\\((https?://[^)]+)\\)"), "$1").replace("`", "")

// MARK: - Lazy list content

internal fun LazyListScope.pageSpeedFullReportItems(
    report: PageSpeedReport,
    view: PageSpeedReportViewState,
) {
    report.warnings.forEachIndexed { index, warning ->
        item(key = "report-warning-$index") { Banner(warning, Modifier.padding(top = SectionGap), title = "Part of the report is missing") }
    }
    val available = report.strategies.map(PageSpeedStrategyReport::strategy)
    val strategyReport = report.strategy(view.strategy) ?: report.strategies.firstOrNull()
    item(key = "report-devices") {
        Column(Modifier.padding(top = SectionGap)) {
            SectionTitle("Full Lighthouse report", supporting = strategyReport?.let { "${it.audits.size} audits" })
            if (available.size > 1) {
                SegmentedChoice(
                    choices = PageSpeedStrategy.entries.filter(available::contains).map {
                        Choice(it, it.label, testTag = "pagespeed.report.device.${it.wireValue}")
                    },
                    selected = strategyReport?.strategy ?: view.strategy,
                    onSelected = { strategy ->
                        view.strategy = strategy
                        view.auditLimit = PageSpeedReportViewState.AUDIT_BATCH
                        view.expandedAudit = null
                    },
                    modifier = Modifier.padding(bottom = 20.dp).widthIn(max = 520.dp),
                )
            }
        }
    }
    if (strategyReport == null) {
        item(key = "report-no-lighthouse") {
            Banner("Google did not return a readable Lighthouse report for this audit.", tone = StatusTone.NEUTRAL)
        }
    } else {
        item(key = "report-categories-${strategyReport.strategy}") { CategoryScores(strategyReport) }
        item(key = "report-metadata-${strategyReport.strategy}") { ReportMetadata(strategyReport) }
    }
    item(key = "report-crux") { FieldData(report.crux) }
    item(key = "report-history") { FieldHistory(report.cruxHistory, view) }
    if (strategyReport != null) auditItems(strategyReport, view)
    if (report.rawResponses.isNotEmpty()) {
        item(key = "report-raw") {
            FilledGroup(Modifier.padding(top = SectionGap)) {
                GroupRow(
                    "Full API response",
                    subtitle = "Every field Google returned",
                    showsChevron = true,
                    testTag = "pagespeed.report.raw",
                    onClick = { view.showRaw = true },
                )
            }
        }
    }
}

@Composable
private fun CategoryScores(report: PageSpeedStrategyReport) {
    Column(Modifier.testTag("pagespeed.report.categories"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        report.categories.forEach { category ->
            val score = category.score?.let { it * 100 }
            ScoreLine(category.title, score, score?.roundToInt()?.toString() ?: "No score")
        }
    }
}

@Composable
private fun ReportMetadata(report: PageSpeedStrategyReport) {
    var isExpanded by rememberSaveable { mutableStateOf(true) }
    Column(Modifier.padding(top = 20.dp).testTag("pagespeed.report.metadata")) {
        DisclosureRow("How the test ran", isExpanded, onToggle = { isExpanded = !isExpanded })
        if (!isExpanded) return@Column
        SelectionContainer {
            FilledGroup { GroupItems(report.metadata) { ReportField(it) } }
        }
        if (report.runWarnings.isNotEmpty()) {
            Banner(report.runWarnings.joinToString("\n"), Modifier.padding(top = 12.dp), title = "Lighthouse had warnings")
        }
    }
}

@Composable
private fun ReportField(field: PageSpeedReportField) {
    DetailRow(
        field.label.quietTitle(),
        when (field.key) {
            "fetchTime", "analysisUTCTimestamp" -> formatReportTimestamp(field.value)
            else -> field.value
        },
        valueStyle = if (field.key.contains("Url") || field.key.contains("Agent")) Lines.type.code else Lines.type.body,
    )
}

@Composable
private fun NoData(text: String) {
    Text(text, style = Lines.type.supporting, color = Lines.colors.textSecondary)
}

@Composable
private fun FieldData(record: PageSpeedCruxRecord?) {
    Column(Modifier.padding(top = SectionGap).testTag("pagespeed.report.crux")) {
        val hasPeriod = record?.firstDate != null && record.lastDate != null
        SectionTitle(
            "What real visitors get",
            supporting = if (hasPeriod) "Chrome visits, ${periodLabel(record.firstDate)} to ${periodLabel(record.lastDate)}" else null,
        )
        if (record == null) {
            NoData("Chrome has no visitor data for this page yet. The lab results above still apply.")
            return@Column
        }
        Column(verticalArrangement = Arrangement.spacedBy(26.dp)) { record.metrics.forEach { FieldMetric(it) } }
        if (record.key.isNotEmpty()) {
            SelectionContainer(Modifier.padding(top = 24.dp)) { FilledGroup { GroupItems(record.key) { ReportField(it) } } }
        }
    }
}

@Composable
private fun FieldMetric(metric: PageSpeedCruxMetric) {
    Column(Modifier.fillMaxWidth().testTag("pagespeed.report.crux.${metric.key}"), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                metric.label.quietTitle(),
                modifier = Modifier.weight(1f).alignByBaseline(),
                style = Lines.type.rowTitle,
                color = Lines.colors.textPrimary,
            )
            metric.p75?.let { p75 ->
                Text(
                    formatCruxValue(p75, metric.unit),
                    modifier = Modifier.alignByBaseline(),
                    style = Lines.type.rowTitle,
                    color = cruxRating(metric.key, p75).color,
                )
            }
        }
        if (metric.histogram.isNotEmpty()) {
            Distribution(
                metric.histogram.mapIndexed { index, bin ->
                    Triple(
                        cruxBinLabel(bin.start, bin.end, metric.unit, index, metric.histogram.size),
                        bin.density ?: 0.0,
                        binColor(index, metric.histogram.size),
                    )
                },
            )
        }
        if (metric.fractions.isNotEmpty()) {
            Distribution(
                metric.fractions.mapIndexed { index, (name, value) ->
                    Triple(PageSpeedReportFormat.humanized(name).quietTitle(), value, metricColor(index))
                },
            )
        }
        val others = metric.percentiles.filter { it.first != "p75" }
        if (others.isNotEmpty()) NoData(others.joinToString(", ") { (name, value) -> "$name ${formatCruxValue(value, metric.unit)}" })
    }
}

/** A line split by share, and what each part means. Densities are 0 to 1. */
@Composable
private fun Distribution(parts: List<Triple<String, Double, Color>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PartsLine(
            parts.map { (_, value, color) -> value.toFloat() to color },
            contentDescription = parts.joinToString(", ") { (label, value, _) -> "$label ${percent(value)}" },
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            parts.forEach { (label, value, color) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).background(color, CircleShape))
                    Text(label, Modifier.weight(1f), style = Lines.type.small, color = Lines.colors.textSecondary)
                    Text(percent(value), style = Lines.type.small.tabular, color = Lines.colors.textPrimary)
                }
            }
        }
    }
}

private fun percent(value: Double): String = String.format(Locale.getDefault(), "%.1f%%", value * 100)

@Composable
private fun FieldHistory(history: PageSpeedCruxHistory?, view: PageSpeedReportViewState) {
    Column(Modifier.padding(top = SectionGap).testTag("pagespeed.report.history")) {
        SectionTitle("Over time", supporting = history?.let { "${it.periods.size} periods of real visits" })
        val charted = history?.metrics.orEmpty().filter { metric -> metric.p75s.any { it != null } }
        if (history == null || charted.isEmpty()) {
            NoData("Chrome has no visitor history for this page.")
            return@Column
        }
        val selected = charted.firstOrNull { it.key == view.historyMetric } ?: charted.first()
        ChoiceChips(
            choices = charted.map {
                Choice(it.key, it.label.substringBefore(" (").quietTitle(), testTag = "pagespeed.report.history.metric.${it.key}")
            },
            selected = selected.key,
            onSelected = { view.historyMetric = it },
        )
        val points = remember(history, selected) {
            history.periods.mapIndexedNotNull { index, period ->
                val value = selected.p75s.getOrNull(index) ?: return@mapIndexedNotNull null
                val label = period.lastDate?.let { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()).format(it) } ?: "Period ${index + 1}"
                LinePoint(index / (history.periods.size - 1f).coerceAtLeast(1f), value, label, detail = periodLabel(period.lastDate))
            }
        }
        val latest = points.last()
        CaptionedLineChart(
            points = points,
            color = Lines.colors.lineSites,
            formatValue = { formatCruxValue(it, selected.unit) },
            idleValue = formatCruxValue(latest.value, selected.unit),
            idleNote = "in the period to ${latest.detail}",
            contentDescription = "${selected.label} across ${points.size} periods of Chrome visits",
            testTag = "pagespeed.report.history.chart",
            modifier = Modifier.padding(top = 18.dp),
        )
        val lastPeriod = selected.p75s.indexOfLast { it != null }
        if (selected.histogram.any { it.densities.getOrNull(lastPeriod) != null }) {
            Box(Modifier.padding(top = 20.dp)) {
                Distribution(
                    selected.histogram.mapIndexed { index, bin ->
                        Triple(
                            cruxBinLabel(bin.start, bin.end, selected.unit, index, selected.histogram.size),
                            bin.densities.getOrNull(lastPeriod) ?: 0.0,
                            binColor(index, selected.histogram.size),
                        )
                    },
                )
            }
        }
    }
}

private fun LazyListScope.auditItems(report: PageSpeedStrategyReport, view: PageSpeedReportViewState) {
    val visible = visiblePageSpeedAudits(report.audits, view.auditSearch, view.auditFilter, view.auditSort)
    item(key = "audits-header-${report.strategy}") {
        Column(Modifier.padding(top = SectionGap, bottom = 6.dp).testTag("pagespeed.report.audits")) {
            SectionTitle(
                "Audits",
                supporting = if (visible.size == report.audits.size) report.strategy.label else "${visible.size} of ${report.audits.size}",
                trailing = { AuditSortMenu(view) },
            )
            ControlSearchField(
                value = view.auditSearch,
                onValueChange = {
                    view.auditSearch = it.take(200)
                    view.auditLimit = PageSpeedReportViewState.AUDIT_BATCH
                },
                placeholder = "Search audits",
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                testTag = "pagespeed.report.audits.search",
            )
            ChoiceChips(
                choices = PageSpeedAuditFilter.entries.map { filter ->
                    Choice(
                        filter,
                        "${filterLabel(filter)} ${report.audits.count { it.matches(filter) }}",
                        testTag = "pagespeed.report.audits.filter.${filter.name}",
                    )
                },
                selected = view.auditFilter,
                onSelected = {
                    view.auditFilter = it
                    view.auditLimit = PageSpeedReportViewState.AUDIT_BATCH
                },
            )
            if (visible.isEmpty()) {
                Box(Modifier.padding(top = 14.dp)) {
                    NoData(if (view.auditSearch.isBlank()) "No audits in this group." else "No audits match “${view.auditSearch}”.")
                }
            }
        }
    }
    val shown = visible.take(view.auditLimit)
    itemsIndexed(shown, key = { _, audit -> "audit-${report.strategy}-${audit.id}" }) { index, audit ->
        if (index > 0) RowDivider()
        AuditRow(
            audit = audit,
            isExpanded = view.expandedAudit == audit.id,
            onToggle = { view.expandedAudit = if (view.expandedAudit == audit.id) null else audit.id },
        )
    }
    if (visible.size > view.auditLimit) {
        item(key = "audits-more-${report.strategy}") {
            TextAction(
                "Show ${minOf(PageSpeedReportViewState.AUDIT_BATCH, visible.size - view.auditLimit)} more",
                onClick = { view.auditLimit += PageSpeedReportViewState.AUDIT_BATCH },
                testTag = "pagespeed.report.audits.more",
            )
        }
    }
}

@Composable
private fun AuditSortMenu(view: PageSpeedReportViewState) {
    var expanded by remember { mutableStateOf(false) }
    val labels = listOf(PageSpeedAuditSort.IMPACT to "By impact", PageSpeedAuditSort.TITLE to "By name")
    Box {
        MenuChip(
            labels.first { it.first == view.auditSort }.second,
            onClick = { expanded = true },
            modifier = Modifier.semantics { contentDescription = "Sort audits" },
            testTag = "pagespeed.report.audits.sort",
        )
        AppMenu(expanded, onDismissRequest = { expanded = false }) {
            labels.forEach { (sort, label) ->
                AppMenuItem(
                    label,
                    isSelected = sort == view.auditSort,
                    onClick = {
                        expanded = false
                        view.auditSort = sort
                    },
                    testTag = "pagespeed.report.audits.sort.${sort.name.lowercase(Locale.ROOT)}",
                )
            }
        }
    }
}

@Composable
private fun AuditRow(audit: PageSpeedAudit, isExpanded: Boolean, onToggle: () -> Unit) {
    val outcome = audit.outcome
    val color = when (outcome) {
        PageSpeedAuditOutcome.PASSED -> Lines.colors.success
        PageSpeedAuditOutcome.AVERAGE -> Lines.colors.warning
        PageSpeedAuditOutcome.FAILED, PageSpeedAuditOutcome.ERROR -> Lines.colors.danger
        else -> Lines.colors.textTertiary
    }
    Column(
        Modifier
            .fillMaxWidth()
            .testTag("pagespeed.report.audit.${audit.id}")
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = "${outcomeLabel(outcome)}, ${if (isExpanded) "expanded" else "collapsed"}" }
            .padding(vertical = 13.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.padding(top = 6.dp).size(10.dp).background(color, CircleShape))
            Column(Modifier.weight(1f)) {
                Text(
                    plainMarkdown(audit.title),
                    style = Lines.type.body,
                    color = Lines.colors.textPrimary,
                    maxLines = if (isExpanded) 6 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                audit.displayValue?.let { Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary) }
            }
            audit.score?.let {
                Text(
                    (it * 100).roundToInt().toString(),
                    style = Lines.type.rowTitle,
                    color = if (outcome == PageSpeedAuditOutcome.PASSED) Lines.colors.textPrimary else color,
                )
            }
        }
        if (!isExpanded) return@Column
        SelectionContainer(Modifier.padding(start = 22.dp, top = 10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                audit.description?.let { Text(plainMarkdown(it), style = Lines.type.supporting, color = Lines.colors.textSecondary) }
                audit.errorMessage?.let { Text(it, style = Lines.type.supporting, color = Lines.colors.danger) }
                audit.warnings.forEach { Text(it, style = Lines.type.supporting, color = Lines.colors.warning) }
                val facts = listOfNotNull(
                    "ID ${audit.id}",
                    "Result ${outcomeLabel(outcome).lowercase(Locale.ROOT)}",
                    audit.scoreDisplayMode?.let { "Mode $it" },
                    audit.numericValue?.let { value ->
                        "Value ${SiteServiceFormat.display(ProviderJsonValue.Num.of(value))}${audit.numericUnit?.let { " $it" }.orEmpty()}"
                    },
                    audit.detailsType?.let { type -> "Details $type${audit.detailsItemCount?.let { ", $it items" }.orEmpty()}" },
                    audit.categoryIds.takeIf(List<String>::isNotEmpty)?.let { "Categories ${it.joinToString(", ")}" },
                )
                Column { facts.forEach { Text(it, style = Lines.type.code, color = Lines.colors.textTertiary) } }
            }
        }
    }
}

/** Every returned leaf, per endpoint, on a page of its own. */
@Composable
internal fun PageSpeedRawExplorerDialog(report: PageSpeedReport, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LinesPage(
            title = "API response",
            modifier = Modifier.background(Lines.colors.canvas),
            navigation = { BackAction(onDismiss, testTag = "pagespeed.raw.close") },
        ) {
            RawFieldExplorer(
                responses = report.rawResponses,
                intro = "Google’s answers as returned. Your API key is never part of them.",
                sidePadding = Rail.PageMargin,
                testTag = "pagespeed.raw",
            )
        }
    }
}

/** Missing full report (restored cache or Pro preview): run the live audit to build it. */
@Composable
internal fun FullReportPending(isBusy: Boolean, onRunAudit: () -> Unit) {
    Column(Modifier.padding(top = SectionGap).testTag("pagespeed.report.pending")) {
        SectionTitle("Full Lighthouse report")
        Text(
            "Saved audits keep only the scores. Run a new one for every audit, how the test ran, and what real Chrome visitors get.",
            style = Lines.type.body,
            color = Lines.colors.textSecondary,
        )
        PrimaryButton(
            if (isBusy) "Auditing" else "Run a new audit",
            onClick = onRunAudit,
            enabled = !isBusy,
            isBusy = isBusy,
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
            testTag = "pagespeed.report.run",
        )
    }
}

internal object PageSpeedReportFormat {
    fun humanized(key: String): String = com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedReportParser.humanizedKey(key)
}
