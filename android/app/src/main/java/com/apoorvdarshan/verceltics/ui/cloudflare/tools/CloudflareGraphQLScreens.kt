package com.apoorvdarshan.verceltics.ui.cloudflare.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareGraphQLDataset
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareGraphQLDatasets
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareGraphQLScope
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareToolsFormat
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.CodeBlock
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.MenuField
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.groupItems
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.pagespeed.matches
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Port of iOS `CloudflareGraphQLDatasetCatalogView`. */
@Composable
internal fun CloudflareGraphQLDatasetScreen(
    state: CloudflareDatasetsUiState,
    zones: List<CloudflareToolsZone>,
    onSelectScope: (CloudflareGraphQLScope) -> Unit,
    onSelectZone: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenDataset: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(state.datasets, query) { state.datasets.filter { it.matches(query) } }
    ProviderListPage(
        "cloudflare.graphql",
        modifier,
        isRefreshing = state.isLoading,
        onRefresh = onRetry,
    ) { _ ->
        item("scope") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "What your current Cloudflare plan can query, with its limits.",
                    style = Lines.type.supporting,
                    color = Lines.colors.textSecondary,
                )
                SegmentedChoice(
                    choices = CloudflareGraphQLScope.entries
                        .filter { it != CloudflareGraphQLScope.ZONE || zones.isNotEmpty() }
                        .map { Choice(it, it.label, testTag = "cloudflare.graphql.scope.${it.label}") },
                    selected = state.scope,
                    onSelected = onSelectScope,
                )
                if (state.scope == CloudflareGraphQLScope.ZONE && zones.isNotEmpty()) {
                    MenuField(
                        label = "Zone",
                        options = zones.sortedBy { it.name.lowercase() },
                        selected = zones.firstOrNull { it.id == state.zoneId },
                        optionLabel = CloudflareToolsZone::name,
                        onSelect = { onSelectZone(it.id) },
                        placeholder = "Choose a zone",
                        testTag = "cloudflare.graphql.zone",
                    )
                }
                ControlSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search datasets and fields",
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cloudflare.graphql.search",
                )
            }
        }
        if (state.error != null && state.datasets.isNotEmpty()) {
            item("refresh-error") {
                Banner(
                    state.error,
                    title = "Couldn’t refresh the datasets",
                    tone = StatusTone.DANGER,
                    actionText = "Try again",
                    onAction = onRetry,
                    isAssertive = true,
                )
            }
        }
        when {
            state.isLoading && state.datasets.isEmpty() -> item("loading") {
                LoadingRail(rows = 6, contentDescription = "Discovering GraphQL datasets")
            }
            state.error != null && state.datasets.isEmpty() -> item("error") {
                EmptyState(
                    "Couldn’t load the datasets",
                    state.error,
                    actionText = "Try again",
                    onAction = onRetry,
                    testTag = "cloudflare.graphql.error",
                )
            }
            filtered.isEmpty() -> item("empty") {
                EmptyState(
                    if (query.isBlank()) "No datasets" else "No matches",
                    if (query.isBlank()) "Cloudflare returned no datasets for this scope." else "No datasets or fields match “$query”.",
                )
            }
            else -> {
                item("heading") {
                    SectionTitle("Datasets", Modifier.padding(top = 18.dp), count = CloudflareToolsFormat.count(filtered.size))
                }
                groupItems(filtered, key = { "dataset-${it.name}" }) { DatasetRow(it, onOpenDataset) }
            }
        }
    }
}

@Composable
private fun DatasetRow(dataset: CloudflareGraphQLDataset, onOpenDataset: (String) -> Unit) {
    GroupRow(
        dataset.name,
        subtitle = if (dataset.isLocked) {
            "Not enabled on this plan"
        } else {
            "${dataset.availableFields.size} fields, ${CloudflareGraphQLDatasets.durationLabel(dataset.maxDuration)} max window"
        },
        isCode = true,
        showsChevron = true,
        testTag = "cloudflare.graphql.dataset.${dataset.name}",
        onClick = { onOpenDataset(dataset.name) },
    )
}

/** Port of iOS `CloudflareGraphQLDatasetDetailView`. */
@Composable
internal fun CloudflareGraphQLDatasetDetailScreen(
    dataset: CloudflareGraphQLDataset,
    onOpenQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ProviderListPage(
        "cloudflare.graphql.detail",
        modifier,
    ) { _ ->
        item("header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusText(
                    if (dataset.isLocked) "Not on this plan" else "Enabled",
                    if (dataset.isLocked) Lines.colors.warning else Lines.colors.success,
                )
                CodeBlock(dataset.name)
                if (dataset.description.isNotEmpty()) {
                    Text(dataset.description, style = Lines.type.supporting, color = Lines.colors.textSecondary)
                }
            }
        }
        item("limits") {
            RowSection("Plan limits") {
                ValueRow("Maximum window", CloudflareGraphQLDatasets.durationLabel(dataset.maxDuration))
                ValueRow("Retention", CloudflareGraphQLDatasets.durationLabel(dataset.notOlderThan))
                ValueRow(
                    "Maximum records",
                    dataset.maxPageSize?.let { CloudflareToolsFormat.number(it.toBigDecimal()) } ?: "Not returned",
                )
                ValueRow(
                    "Fields per query",
                    dataset.maxNumberOfFields?.let { CloudflareToolsFormat.number(it.toBigDecimal()) } ?: "Not returned",
                )
            }
        }
        item("fields") {
            Column(Modifier.padding(top = 18.dp)) {
                SectionTitle("Fields", count = CloudflareToolsFormat.count(dataset.availableFields.size))
                CodeBlock(dataset.availableFields.joinToString("\n").ifEmpty { "No fields returned" })
            }
        }
        item("open") {
            PrimaryButton(
                text = "Open generated query",
                onClick = onOpenQuery,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                enabled = !dataset.isLocked,
                testTag = "cloudflare.graphql.openQuery",
            )
        }
    }
}
