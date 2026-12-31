package com.apoorvdarshan.verceltics.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.VercelAnalyticsBreakdownUi
import com.apoorvdarshan.verceltics.ui.VercelAnalyticsDataUi
import com.apoorvdarshan.verceltics.ui.VercelAnalyticsEnvironment
import com.apoorvdarshan.verceltics.ui.VercelAnalyticsRange
import com.apoorvdarshan.verceltics.ui.VercelAnalyticsUiState
import com.apoorvdarshan.verceltics.ui.VercelDeploymentUi
import com.apoorvdarshan.verceltics.ui.VercelProjectUi
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.RefreshAction
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.DeploymentRailRow
import com.apoorvdarshan.verceltics.ui.components.lines.DeploymentStop
import com.apoorvdarshan.verceltics.ui.components.lines.DetailRow
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.ExternalLinkIcon
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.GroupItems
import com.apoorvdarshan.verceltics.ui.components.lines.LinesPage
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.MenuChip
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RailTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.Share
import com.apoorvdarshan.verceltics.ui.components.lines.ShareRows
import com.apoorvdarshan.verceltics.ui.components.lines.SiteLink
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.metricColor
import com.apoorvdarshan.verceltics.ui.components.lines.pressableRow
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.vercel.VercelAnalyticsSkeleton
import com.apoorvdarshan.verceltics.ui.vercel.VercelAnalyticsTrend
import com.apoorvdarshan.verceltics.ui.vercel.VercelChartMetric
import com.apoorvdarshan.verceltics.ui.vercel.VercelLayout
import com.apoorvdarshan.verceltics.ui.vercel.formatVercelCount
import com.apoorvdarshan.verceltics.ui.vercel.formatVercelMetric
import com.apoorvdarshan.verceltics.ui.vercel.isVercelAliasDomain
import com.apoorvdarshan.verceltics.ui.vercel.prettyVercelFrameworkName
import com.apoorvdarshan.verceltics.ui.vercel.vercelBreakdownLabel
import com.apoorvdarshan.verceltics.ui.vercel.vercelColumnsDescription
import com.apoorvdarshan.verceltics.ui.vercel.vercelCountryFlag
import com.apoorvdarshan.verceltics.ui.vercel.vercelDeploymentStop
import com.apoorvdarshan.verceltics.ui.vercel.vercelRelativeTime
import com.apoorvdarshan.verceltics.ui.vercel.vercelShortRelativeTime
import com.apoorvdarshan.verceltics.ui.vercel.vercelStaleAnalyticsMessage
import com.apoorvdarshan.verceltics.ui.vercel.vercelStateText
import com.apoorvdarshan.verceltics.ui.vercel.vercelUtmRequirement
import com.apoorvdarshan.verceltics.ui.vercel.vercelWebsiteUrl
import com.apoorvdarshan.verceltics.ui.vercel.vercelWindowWidthDp
import java.util.Locale

/**
 * Project analytics (iOS `AnalyticsView`): the site link and pickers that stay usable while
 * loading, the trend, recent deployments, breakdowns, project details and domains.
 *
 * Like iOS `.refreshable`, pulling down reloads the report and project context. Regular-width
 * windows (600dp and wider) center the page at 1100dp and lay the sections out in two or three
 * columns; phones keep one column.
 */
@Composable
internal fun VercelAnalyticsScreen(
    project: VercelProjectUi,
    state: VercelAnalyticsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRangeSelected: (VercelAnalyticsRange) -> Unit,
    onEnvironmentSelected: (VercelAnalyticsEnvironment) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDeployment: (VercelDeploymentUi) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    gridState: LazyGridState = rememberLazyGridState(),
) {
    // The breakdowns below the chart count what the chart shows.
    var metric by rememberSaveable { mutableStateOf(VercelChartMetric.VISITORS) }
    BoxWithConstraints(modifier.fillMaxSize().testTag("workspace.hosting.analytics")) {
        val fontScale = LocalDensity.current.fontScale
        val metrics = VercelLayout.page(
            availableWidthDp = maxWidth.value,
            windowWidthDp = vercelWindowWidthDp(),
            compactPaddingDp = 20f,
            maxContentWidthDp = VercelLayout.ANALYTICS_MAX_WIDTH_DP,
        )
        val columns = VercelLayout.analyticsPanelColumns(metrics)
        val chartHeight = if (metrics.isRegular || fontScale >= 1.3f) 300.dp else 230.dp
        LinesPage(
            title = project.name,
            horizontalPadding = metrics.horizontalPadding,
            navigation = {
                BackAction(onBack, "workspace.hosting.analytics.back", contentDescription = "Back to Vercel projects")
            },
            actions = {
                RefreshAction(
                    isWorking = state.isWorking,
                    onClick = onRefresh,
                    contentDescription = "Refresh project analytics",
                    workingDescription = "Refreshing project analytics",
                    testTag = "workspace.hosting.analytics.refresh",
                )
            },
        ) {
            AppPullToRefresh(
                isRefreshing = state.isWorking,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
                testTag = "workspace.hosting.analytics.pullToRefresh",
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("workspace.hosting.analytics.grid")
                        .semantics { stateDescription = vercelColumnsDescription(columns) },
                    contentPadding = PaddingValues(
                        start = metrics.horizontalPadding,
                        end = metrics.horizontalPadding,
                        bottom = 40.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(40.dp),
                ) {
                    fullWidth("header") { AnalyticsHeader(project, state, onRangeSelected, onEnvironmentSelected, onOpenUrl) }
                    when {
                        state.isLoading && !state.hasVisibleContent -> fullWidth("loading") {
                            VercelAnalyticsSkeleton(chartHeight, Modifier.padding(top = 28.dp))
                        }

                        state.error != null && !state.hasVisibleContent -> fullWidth("error-state") {
                            EmptyState(
                                title = "Couldn’t load data",
                                message = state.error,
                                actionText = "Try again",
                                onAction = onRefresh,
                                testTag = "workspace.hosting.analytics.errorState",
                            )
                        }

                        else -> analyticsContent(
                            project = project,
                            state = state,
                            metric = metric,
                            onMetricSelected = { metric = it },
                            chartHeight = chartHeight,
                            metricColumns = if (shouldUseStackedVercelLayout(metrics.contentWidthDp, fontScale)) 2 else 3,
                            onRefresh = onRefresh,
                            onOpenDeployment = onOpenDeployment,
                            onOpenUrl = onOpenUrl,
                        )
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

private fun LazyGridScope.analyticsContent(
    project: VercelProjectUi,
    state: VercelAnalyticsUiState,
    metric: VercelChartMetric,
    onMetricSelected: (VercelChartMetric) -> Unit,
    chartHeight: Dp,
    metricColumns: Int,
    onRefresh: () -> Unit,
    onOpenDeployment: (VercelDeploymentUi) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    when (analyticsFeedbackPresentation(state.error, state.unavailableMessage)) {
        AnalyticsFeedbackPresentation.ERROR -> fullWidth("error") {
            Banner(
                title = "Analytics refresh failed",
                message = vercelStaleAnalyticsMessage(
                    error = checkNotNull(state.error),
                    rangeLabel = state.displayedRange?.controlLabel,
                    environmentLabel = state.displayedEnvironment?.controlLabel,
                ),
                actionText = "Try again",
                onAction = onRefresh,
                testTag = "workspace.hosting.analytics.error",
                modifier = Modifier.padding(top = 24.dp),
            )
        }

        AnalyticsFeedbackPresentation.UNAVAILABLE -> fullWidth("unavailable") {
            Banner(
                title = "Analytics unavailable",
                message = checkNotNull(state.unavailableMessage),
                tone = StatusTone.NEUTRAL,
                testTag = "workspace.hosting.analytics.unavailable",
                modifier = Modifier.padding(top = 24.dp),
            )
        }

        null -> Unit
    }

    val data = state.data.takeIf { state.unavailableMessage == null }
    if (data != null) {
        fullWidth("trend") {
            VercelAnalyticsTrend(data, metric, onMetricSelected, chartHeight, metricColumns, Modifier.padding(top = 28.dp))
        }
    }

    item(key = "deployments") { Deployments(state, onOpenDeployment) }

    if (data != null) {
        val (filled, empty) = analyticsBreakdownSections(data, state.hasLongAnalyticsHistory).partition { it.items.isNotEmpty() }
        filled.forEach { section -> item(key = "breakdown-${section.title}") { Breakdown(section, metric) } }
        if (empty.isNotEmpty()) item(key = "breakdown-empty") { EmptyBreakdowns(empty) }
    }

    item(key = "project-overview") { ProjectDetails(project, state) }
    item(key = "domains") { Domains(state.domains, onOpenUrl) }
    state.lastUpdatedMillis?.let { updatedAt ->
        fullWidth("updated") {
            val locale = LocalLocale.current.platformLocale
            Text(
                "Updated ${vercelRelativeTime(updatedAt).replaceFirstChar { it.lowercase(locale) }}",
                modifier = Modifier.padding(top = 24.dp).testTag("workspace.hosting.analytics.updated"),
                style = Lines.type.small,
                color = Lines.colors.textTertiary,
            )
        }
    }
}

@Composable
private fun AnalyticsHeader(
    project: VercelProjectUi,
    state: VercelAnalyticsUiState,
    onRangeSelected: (VercelAnalyticsRange) -> Unit,
    onEnvironmentSelected: (VercelAnalyticsEnvironment) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    Column {
        val domain = project.primaryDomain
        val url = vercelWebsiteUrl(domain)
        if (domain != null && url != null) {
            SiteLink(domain, onClick = { onOpenUrl(url) }, testTag = "workspace.hosting.analytics.domainLink")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            AnalyticsMenu(
                value = state.selectedRange.controlLabel,
                contentDescription = "Analytics range, ${state.selectedRange.controlLabel}",
                testTag = "workspace.hosting.analytics.range",
                entries = VercelAnalyticsRange.entries.map { range ->
                    AnalyticsMenuEntry(
                        label = range.menuLabel,
                        isSelected = range == state.selectedRange,
                        isLocked = range.requiresLongHistory && !state.hasLongAnalyticsHistory,
                        testTag = "workspace.hosting.analytics.range.${range.shortLabel}",
                        onSelect = { onRangeSelected(range) },
                    )
                },
            )
            AnalyticsMenu(
                value = state.selectedEnvironment.controlLabel,
                contentDescription = "Deployment environment, ${state.selectedEnvironment.controlLabel}",
                testTag = "workspace.hosting.analytics.environment",
                entries = VercelAnalyticsEnvironment.entries.map { environment ->
                    AnalyticsMenuEntry(
                        label = environment.menuLabel,
                        isSelected = environment == state.selectedEnvironment,
                        isLocked = false,
                        testTag = "workspace.hosting.analytics.environment.${environment.name.lowercase(Locale.ROOT)}",
                        onSelect = { onEnvironmentSelected(environment) },
                    )
                },
            )
        }
    }
}

private data class AnalyticsMenuEntry(
    val label: String,
    val isSelected: Boolean,
    val isLocked: Boolean,
    val testTag: String,
    val onSelect: () -> Unit,
)

@Composable
private fun AnalyticsMenu(
    value: String,
    contentDescription: String,
    testTag: String,
    entries: List<AnalyticsMenuEntry>,
) {
    var expanded by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box {
        MenuChip(
            text = value,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                expanded = true
            },
            modifier = Modifier.semantics { this.contentDescription = contentDescription },
            testTag = testTag,
        )
        AppMenu(expanded, onDismissRequest = { expanded = false }) {
            entries.forEach { entry ->
                AppMenuItem(
                    text = entry.label,
                    isSelected = entry.isSelected,
                    trailing = if (entry.isLocked && !entry.isSelected) {
                        {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp).testTag("${entry.testTag}.lock"),
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.semantics {
                        selected = entry.isSelected
                        stateDescription = listOfNotNull(
                            "Selected".takeIf { entry.isSelected },
                            "May need a Vercel plan with longer history".takeIf { entry.isLocked },
                        ).joinToString(", ")
                    },
                    testTag = entry.testTag,
                    onClick = {
                        expanded = false
                        entry.onSelect()
                    },
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, testTag: String, trailing: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = SectionGap).testTag(testTag)) {
        SectionTitle(title, trailing = trailing)
        content()
    }
}

@Composable
private fun SectionNote(text: String) = Text(text, style = Lines.type.supporting, color = Lines.colors.textSecondary)

@Composable
private fun Deployments(state: VercelAnalyticsUiState, onOpenDeployment: (VercelDeploymentUi) -> Unit) {
    Section("Deployments", testTag = "workspace.hosting.analytics.deployments") {
        val deployments = state.recentDeployments.take(5)
        when {
            deployments.isNotEmpty() -> deployments.forEachIndexed { index, deployment ->
                DeploymentRow(deployment, RailPosition.of(index, deployments.size), onOpenDeployment)
            }

            state.isContextLoading && !state.hasLoadedContext -> LoadingRail(rows = 3, contentDescription = "Loading deployments")
            else -> SectionNote("No deployments yet")
        }
    }
}

@Composable
private fun DeploymentRow(deployment: VercelDeploymentUi, position: RailPosition, onOpen: (VercelDeploymentUi) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val stop = vercelDeploymentStop(deployment.state)
    DeploymentRailRow(
        position = position,
        isPreview = !deployment.target.equals("production", ignoreCase = true),
        stop = stop,
        modifier = Modifier
            .testTag("workspace.hosting.analytics.deployment.${deployment.id}")
            .pressableRow(onClickLabel = "Open deployment") {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onOpen(deployment)
            },
    ) {
        RailTitle(deployment.title, maxLines = 2)
        Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SupportingText(
                listOfNotNull(deployment.target.sentenceCase(), deployment.branch?.let { "from $it" }).joinToString(" "),
                modifier = Modifier.weight(1f),
            )
            // Quiet when healthy: a finished deployment shows its age, any other one its state.
            if (stop == DeploymentStop.DONE) {
                deployment.createdAtMillis?.let { SupportingText(vercelShortRelativeTime(it)) }
            } else {
                SupportingText(
                    vercelStateText(deployment.state),
                    color = when (stop) {
                        DeploymentStop.FAILED -> Lines.colors.danger
                        DeploymentStop.BUILDING -> Lines.colors.lineHosting
                        else -> Lines.colors.textSecondary
                    },
                )
            }
        }
    }
}

@Composable
private fun ProjectDetails(project: VercelProjectUi, state: VercelAnalyticsUiState) {
    val details = state.projectDetails ?: project
    Section("Project", testTag = "workspace.hosting.analytics.overview") {
        FilledGroup {
            GroupItems(
                listOfNotNull(
                    "Scope" to ((details.scope ?: project.scope)?.name ?: "Personal"),
                    "Framework" to ((details.framework ?: project.framework)?.let(::prettyVercelFrameworkName) ?: "Not set"),
                    (details.repository ?: project.repository)?.let { "Repository" to it },
                ),
            ) { (label, value) -> DetailRow(label, value) }
        }
    }
}

@Composable
private fun Domains(domains: List<String>, onOpenUrl: (String) -> Unit) {
    if (domains.isEmpty()) return
    Section("Domains", testTag = "workspace.hosting.analytics.domains") {
        FilledGroup {
            GroupItems(domains.take(8)) { domain ->
                val url = vercelWebsiteUrl(domain)
                DetailRow(
                    label = if (isVercelAliasDomain(domain)) "Vercel alias" else "Custom domain",
                    value = domain,
                    trailing = url?.let { { ExternalLinkIcon() } },
                    onClick = url?.let { { onOpenUrl(it) } },
                    testTag = "workspace.hosting.analytics.domain.$domain",
                )
            }
        }
    }
}

internal enum class AnalyticsFeedbackPresentation {
    ERROR,
    UNAVAILABLE,
}

/** A refresh failure takes precedence over a retained unavailable result, so only one banner shows. */
internal fun analyticsFeedbackPresentation(
    error: String?,
    unavailableMessage: String?,
): AnalyticsFeedbackPresentation? = when {
    error != null -> AnalyticsFeedbackPresentation.ERROR
    unavailableMessage != null -> AnalyticsFeedbackPresentation.UNAVAILABLE
    else -> null
}

internal data class AnalyticsBreakdownSection(
    val title: String,
    val items: List<VercelAnalyticsBreakdownUi>,
    val emptyLabel: String = "",
    val isCountry: Boolean = false,
    /** What the Vercel plan needs before this list can have data. */
    val requirement: String? = null,
)

internal fun analyticsBreakdownSections(
    data: VercelAnalyticsDataUi,
    hasLongAnalyticsHistory: Boolean,
): List<AnalyticsBreakdownSection> = listOf(
    AnalyticsBreakdownSection("Pages", data.pages),
    AnalyticsBreakdownSection("Referrers", data.referrers, emptyLabel = "Direct"),
    AnalyticsBreakdownSection("Countries", data.countries, isCountry = true),
    AnalyticsBreakdownSection("Devices", data.devices.map { it.copy(key = it.key.sentenceCase()) }),
    AnalyticsBreakdownSection("Browsers", data.browsers),
    AnalyticsBreakdownSection("Operating systems", data.operatingSystems),
    AnalyticsBreakdownSection("Routes", data.routes),
    AnalyticsBreakdownSection("Hostnames", data.hostnames),
    AnalyticsBreakdownSection("UTM parameters", data.utmSources, requirement = vercelUtmRequirement(hasLongAnalyticsHistory)),
    AnalyticsBreakdownSection("Events", data.events, requirement = "Needs Vercel Pro"),
    AnalyticsBreakdownSection("Flags", data.flags),
    AnalyticsBreakdownSection("Query parameters", data.queryParameters),
)

@Composable
private fun Breakdown(section: AnalyticsBreakdownSection, metric: VercelChartMetric) {
    val showsViews = metric == VercelChartMetric.PAGE_VIEWS
    fun VercelAnalyticsBreakdownUi.count(): Long = if (showsViews) pageViews else visitors
    val largest = section.items.maxOf { it.count() }.coerceAtLeast(1L).toFloat()
    val locale = LocalLocale.current.platformLocale
    Section(
        section.title,
        testTag = "workspace.hosting.analytics.breakdown.${section.title.lowercase(Locale.ROOT).replace(' ', '-')}",
        trailing = { Text(if (showsViews) "Page views" else "Visitors", style = Lines.type.small, color = Lines.colors.textSecondary) },
    ) {
        ShareRows(
            shares = section.items.sortedByDescending { it.count() }.map { item ->
                val label = vercelBreakdownLabel(item.key, section.emptyLabel, section.isCountry, locale)
                val flag = if (section.isCountry) vercelCountryFlag(item.key) else ""
                Share(
                    label = if (flag.isEmpty()) label else "$flag  $label",
                    value = formatVercelCount(item.count()),
                    fraction = item.count() / largest,
                    contentDescription = "$label, ${formatVercelMetric(item.pageViews)} views, " +
                        "${formatVercelMetric(item.visitors)} visitors",
                )
            },
            color = if (showsViews) metricColor(metric.ordinal) else Lines.colors.lineHosting,
            key = section.title,
        )
    }
}

/** Lists without data, with what their data needs, instead of one empty section each. */
@Composable
private fun EmptyBreakdowns(sections: List<AnalyticsBreakdownSection>) {
    Section("No data yet", testTag = "workspace.hosting.analytics.breakdown.empty") {
        FilledGroup {
            GroupItems(sections) {
                DetailRow(it.title, it.requirement ?: "Nothing in this period", valueColor = Lines.colors.textTertiary, valueStyle = Lines.type.supporting)
            }
        }
    }
}
