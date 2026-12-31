package com.apoorvdarshan.verceltics.ui.apiexplorer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.apicatalog.ProviderApiAccessFilter
import com.apoorvdarshan.verceltics.data.apicatalog.ProviderApiCatalog
import com.apoorvdarshan.verceltics.data.apicatalog.ProviderApiOperation
import com.apoorvdarshan.verceltics.data.apicatalog.filteredOperations
import com.apoorvdarshan.verceltics.data.apicatalog.isManaged
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.ExternalLinkIcon
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.MenuField
import com.apoorvdarshan.verceltics.ui.components.lines.MethodRow
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.OperationSummary
import com.apoorvdarshan.verceltics.ui.components.lines.ParameterField
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.groupItems
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAdaptivePage
import com.apoorvdarshan.verceltics.ui.hosting.ProviderLayout
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import java.text.NumberFormat

/**
 * iOS `ProviderFullAPICatalogView`: every official operation for one provider, searchable and
 * filterable by access and tag, plus the manual raw request entry.
 */
@Composable
fun ProviderFullApiCatalogScreen(
    state: ProviderApiWorkspaceState,
    onQueryChange: (String) -> Unit,
    onSelectTag: (String?) -> Unit,
    onSelectAccess: (ProviderApiAccessFilter) -> Unit,
    onOpenOperation: (String) -> Unit,
    onOpenManualExplorer: () -> Unit,
    onRetry: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val catalogState = state.catalog) {
        ProviderApiCatalogState.Loading -> LoadingRail(
            rows = 6,
            modifier = modifier.padding(horizontal = Rail.PageMargin).testTag("providerApi.loading"),
            contentDescription = "Loading operations",
        )
        is ProviderApiCatalogState.Failed -> EmptyState(
            "Catalog unavailable",
            catalogState.message,
            modifier.padding(horizontal = Rail.PageMargin),
            actionText = "Try again",
            onAction = onRetry,
            testTag = "providerApi.error",
            actionTestTag = "providerApi.retry",
        )
        is ProviderApiCatalogState.Loaded -> CatalogBody(
            catalog = catalogState.catalog,
            state = state,
            onQueryChange = onQueryChange,
            onSelectTag = onSelectTag,
            onSelectAccess = onSelectAccess,
            onOpenOperation = onOpenOperation,
            onOpenManualExplorer = onOpenManualExplorer,
            onOpenLink = onOpenLink,
            modifier = modifier,
        )
    }
}

@Composable
private fun CatalogBody(
    catalog: ProviderApiCatalog,
    state: ProviderApiWorkspaceState,
    onQueryChange: (String) -> Unit,
    onSelectTag: (String?) -> Unit,
    onSelectAccess: (ProviderApiAccessFilter) -> Unit,
    onOpenOperation: (String) -> Unit,
    onOpenManualExplorer: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier,
) {
    val tags = remember(catalog) { listOf(ALL_TAG) + catalog.sortedTags }
    val operations = remember(catalog, state.query, state.selectedTag, state.access) {
        catalog.filteredOperations(state.query, state.selectedTag, state.access)
    }
    ProviderListPage("providerApi.catalog", modifier) { _ ->
        item("summary") {
            DetailHeader(
                catalog.sourceDescription.ifBlank { catalog.title },
                metrics = listOf(
                    Metric("Operations", formatCount(catalog.operations.size), testTag = "providerApi.totalCount"),
                    Metric("Categories", formatCount(catalog.tagCount)),
                    Metric("Version", catalog.apiVersion),
                ),
                testTag = "providerApi.summary",
                actions = if (catalog.sourceUrl.startsWith("https://")) {
                    {
                        SecondaryButton(
                            "Definition",
                            onClick = { onOpenLink(catalog.sourceUrl) },
                            testTag = "providerApi.sourceLink",
                            trailing = { ExternalLinkIcon() },
                        )
                    }
                } else {
                    null
                },
            )
        }
        item("manual") {
            RowGroup {
                GroupRow(
                    "Write your own request",
                    subtitle = "For undocumented, beta or newly released routes",
                    showsChevron = true,
                    testTag = "providerApi.manualExplorer",
                    onClick = onOpenManualExplorer,
                )
            }
        }
        item("search") {
            ControlSearchField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = "Search operations, paths and tags",
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                testTag = "providerApi.search",
            )
        }
        item("access") {
            SegmentedChoice(
                choices = ProviderApiAccessFilter.entries.map { Choice(it, it.title, testTag = "providerApi.access.${it.name}") },
                selected = state.access,
                onSelected = onSelectAccess,
            )
        }
        item("tags") {
            ChoiceChips(
                choices = tags.map { Choice(it, it, testTag = "providerApi.tag.$it") },
                selected = state.selectedTag ?: ALL_TAG,
                onSelected = { tag -> onSelectTag(tag.takeUnless { it == ALL_TAG }) },
            )
        }
        item("heading") {
            SectionTitle(
                "Operations",
                Modifier.padding(top = 14.dp),
                count = formatCount(operations.size),
                countTestTag = "providerApi.operationCount",
            )
        }
        if (operations.isEmpty()) {
            item("empty") {
                EmptyState("No matching operations", "Change the search, the access filter or the tag.", testTag = "providerApi.empty")
            }
        } else {
            groupItems(operations, key = { "operation-${it.id}" }) { operation ->
                MethodRow(
                    operation.method,
                    operation.summary,
                    operation.path,
                    onClick = { onOpenOperation(operation.id) },
                    isDeprecated = operation.deprecated,
                    methodTint = operationTint(operation),
                    testTag = "providerApi.operation.${operation.id}",
                )
            }
        }
    }
}

/**
 * iOS `ProviderAPIOperationView`: parameters, content type and body template for one operation,
 * then "Review request" into the raw explorer.
 */
@Composable
fun ProviderApiOperationScreen(
    operation: ProviderApiOperation,
    draft: ProviderApiOperationDraft,
    managedHeaders: Set<String>,
    hasMissingRequired: Boolean,
    onParameterChange: (parameterId: String, value: String) -> Unit,
    onBodyChange: (String) -> Unit,
    onContentTypeChange: (String) -> Unit,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    ProviderAdaptivePage(maximumContentWidth = ProviderLayout.DetailMaxWidth, modifier = modifier.fillMaxSize()) { page ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(page.contentPadding(top = 4.dp, bottom = 40.dp))
                .testTag("providerApi.operationDetail"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OperationSummary(
                method = operation.method,
                path = operation.path,
                category = operation.primaryTag,
                description = operation.description,
                isDeprecated = operation.deprecated,
                methodTint = operationTint(operation),
                pathTestTag = "providerApi.operationPath",
            )
            if (operation.parameters.isNotEmpty()) {
                RowSection("Parameters", count = operation.parameters.size) {
                    operation.parameters.forEach { parameter ->
                        ParameterField(
                            name = parameter.name,
                            location = parameter.location.wireValue,
                            type = parameter.type,
                            description = parameter.description,
                            isRequired = parameter.required,
                            value = draft.values[parameter.id].orEmpty(),
                            options = parameter.enumValues,
                            onValueChange = { onParameterChange(parameter.id, it) },
                            modifier = Modifier.testTag("providerApi.parameter.${parameter.id}"),
                            fixedValue = when {
                                !parameter.isManaged(managedHeaders) -> null
                                parameter.name.equals("Content-Type", ignoreCase = true) -> "Set with the request’s content type"
                                else -> "Attached privately by Verceltics"
                            },
                            testTag = "providerApi.parameterValue.${parameter.id}",
                        )
                    }
                }
            }
            val hasBody = operation.bodyTemplate.isNotEmpty() || operation.requestBodyRequired
            if (operation.contentTypes.isNotEmpty() || hasBody) {
                RowSection(
                    "Request body",
                    supporting = "Required".takeIf { operation.requestBodyRequired },
                ) {
                    GroupBlock {
                        if (operation.contentTypes.isNotEmpty()) {
                            MenuField(
                                label = "Content type",
                                options = operation.contentTypes,
                                selected = draft.contentType,
                                optionLabel = { it },
                                onSelect = onContentTypeChange,
                                testTag = "providerApi.contentType",
                            )
                        }
                        if (hasBody) {
                            FormField(
                                value = draft.body,
                                onValueChange = onBodyChange,
                                label = "Body",
                                singleLine = false,
                                minLines = 7,
                                maxLines = 18,
                                isCode = true,
                                testTag = "providerApi.operationBody",
                            )
                        }
                    }
                }
            }
            PrimaryButton(
                text = when {
                    hasMissingRequired -> "Fill required fields"
                    operation.isMutation -> "Review write request"
                    else -> "Review request"
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onReview()
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                enabled = !hasMissingRequired,
                testTag = "providerApi.review",
            )
        }
    }
}

internal const val ALL_TAG = "All"

internal fun formatCount(value: Int): String = NumberFormat.getIntegerInstance().format(value)
