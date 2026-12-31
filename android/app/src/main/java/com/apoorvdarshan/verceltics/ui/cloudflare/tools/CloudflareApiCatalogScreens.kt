package com.apoorvdarshan.verceltics.ui.cloudflare.tools

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareAuthMode
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareOpenApiCatalog
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareOpenApiOperation
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareOperationFilter
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareToolsFormat
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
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
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.groupItems
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.pagespeed.matches

/** Wraps catalog screens with loading and retry states (iOS `CloudflareLoadingView`/`ErrorView`). */
@Composable
internal fun CatalogLoadGate(
    load: CloudflareToolLoad<CloudflareOpenApiCatalog>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (CloudflareOpenApiCatalog) -> Unit,
) {
    when (load) {
        is CloudflareToolLoad.Loaded -> content(load.value)
        is CloudflareToolLoad.Failed -> EmptyState(
            "Couldn’t load the API catalog",
            load.message,
            modifier.padding(horizontal = Rail.PageMargin),
            actionText = "Try again",
            onAction = onRetry,
            testTag = "cloudflare.catalog.error",
        )
        CloudflareToolLoad.Idle, CloudflareToolLoad.Loading -> LoadingRail(
            rows = 6,
            modifier = modifier.padding(horizontal = Rail.PageMargin),
            contentDescription = "Loading Cloudflare’s official API catalog",
        )
    }
}

/** Port of iOS `CloudflareFullAPICatalogView`. */
@Composable
internal fun CloudflareApiCatalogScreen(
    catalog: CloudflareOpenApiCatalog,
    onOpenTag: (String) -> Unit,
    onOpenOperation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(CloudflareOperationFilter.ALL) }
    val results = remember(catalog, query, filter) {
        if (query.isBlank()) emptyList() else catalog.search(query, filter)
    }
    val tags = remember(catalog, filter) { catalog.visibleTags(filter) }
    ProviderListPage(
        "cloudflare.catalog",
        modifier,
    ) { _ ->
        item("header") { CatalogHeader(catalog) }
        item("search") {
            ControlSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search official operations",
                modifier = Modifier.fillMaxWidth(),
                testTag = "cloudflare.catalog.search",
            )
        }
        item("filter") {
            SegmentedChoice(
                choices = CloudflareOperationFilter.entries.map { Choice(it, it.label, testTag = "cloudflare.catalog.filter.${it.label}") },
                selected = filter,
                onSelected = { filter = it },
            )
        }
        if (query.isBlank()) {
            item("tags-heading") {
                SectionTitle("Products", Modifier.padding(top = 18.dp), count = CloudflareToolsFormat.count(tags.size))
            }
            if (tags.isEmpty()) {
                item("tags-empty") {
                    RowGroup { GroupNote("No product groups", "No Cloudflare product groups match this read/write filter.") }
                }
            }
            groupItems(tags, key = { "tag-${it.name}" }) { tag ->
                GroupRow(
                    tag.name,
                    subtitle = "${tag.operationCount} operations, ${tag.writeCount} writes",
                    showsChevron = true,
                    testTag = "cloudflare.catalog.tag.${tag.name}",
                    onClick = { onOpenTag(tag.name) },
                )
            }
        } else if (results.isEmpty()) {
            item("no-results") {
                EmptyState("No matches", "Search by product, endpoint, permission, method or path.")
            }
        } else {
            item("results-heading") {
                SectionTitle("Matches", Modifier.padding(top = 18.dp), count = CloudflareToolsFormat.count(results.size))
            }
            operationRows(results, onOpenOperation)
        }
    }
}

@Composable
private fun CatalogHeader(catalog: CloudflareOpenApiCatalog) {
    DetailHeader(
        "From Cloudflare’s OpenAPI ${catalog.openApiVersion} schema, revision ${catalog.sourceCommit.take(8)}. BSD-3-Clause © Cloudflare",
        metrics = listOf(
            Metric("Operations", CloudflareToolsFormat.count(catalog.operationCount)),
            Metric("Products", CloudflareToolsFormat.count(catalog.tagCount)),
            Metric("Paths", CloudflareToolsFormat.count(catalog.pathCount)),
        ),
        testTag = "cloudflare.catalog.header",
    )
}

private fun LazyListScope.operationRows(operations: List<CloudflareOpenApiOperation>, onOpenOperation: (String) -> Unit) {
    groupItems(operations, key = { "operation-${it.id}" }) { operation ->
        MethodRow(
            operation.method.name,
            operation.summary,
            operation.path,
            onClick = { onOpenOperation(operation.id) },
            isDeprecated = operation.deprecated,
            testTag = "cloudflare.catalog.operation.${operation.id}",
        )
    }
}

/** Port of iOS `CloudflareAPITagView`. */
@Composable
internal fun CloudflareApiTagScreen(
    catalog: CloudflareOpenApiCatalog,
    tag: String,
    onOpenOperation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable(tag) { mutableStateOf("") }
    var filter by rememberSaveable(tag) { mutableStateOf(CloudflareOperationFilter.ALL) }
    val operations = remember(catalog, tag) { catalog.operationsForTag(tag) }
    val visible = remember(operations, query, filter) { operations.filter { filter.includes(it) && it.matches(query) } }
    ProviderListPage(
        "cloudflare.catalog.tagScreen",
        modifier,
    ) { _ ->
        item("search") {
            ControlSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search ${operations.size} operations",
                modifier = Modifier.fillMaxWidth(),
                testTag = "cloudflare.catalog.tag.search",
            )
        }
        item("filter") {
            SegmentedChoice(
                choices = CloudflareOperationFilter.entries.map { Choice(it, it.label, testTag = "cloudflare.catalog.tag.filter.${it.label}") },
                selected = filter,
                onSelected = { filter = it },
            )
        }
        if (visible.isEmpty()) {
            item("empty") {
                EmptyState("No matches", "Change the search or the read and write filter.")
            }
        } else {
            operationRows(visible, onOpenOperation)
        }
    }
}

/** Port of iOS `CloudflareGeneratedOperationView`. */
@Composable
internal fun CloudflareApiOperationScreen(
    operation: CloudflareOpenApiOperation,
    editor: CloudflareOperationEditorUi?,
    onUpdateValue: (String, String) -> Unit,
    onUpdateBody: (String) -> Unit,
    onUpdateContentType: (String) -> Unit,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
    authMode: CloudflareAuthMode = CloudflareAuthMode.API_TOKEN,
) {
    if (editor == null || editor.operationId != operation.id) {
        LoadingRail(rows = 4, modifier = modifier.padding(horizontal = Rail.PageMargin), contentDescription = "Preparing request")
        return
    }
    ProviderListPage(
        "cloudflare.catalog.operationScreen",
        modifier,
    ) { _ ->
        item("header") {
            OperationSummary(
                method = operation.method.name,
                path = operation.path,
                category = operation.primaryTag,
                description = operation.description,
                isDeprecated = operation.deprecated,
            )
        }
        if (!operation.supports(authMode)) {
            item("credential") {
                Banner(
                    catalogCredentialWarning(authMode),
                    tone = StatusTone.DANGER,
                    testTag = "cloudflare.catalog.credentialWarning",
                    isAssertive = true,
                )
            }
        }
        if (operation.permissions.isNotEmpty()) {
            item("permissions") {
                RowSection("Token permissions", supporting = "Any one of these grants access") {
                    operation.permissions.forEach { GroupRow(it) }
                }
            }
        }
        if (operation.parameters.isNotEmpty()) {
            item("parameters") {
                RowSection("Parameters", count = operation.parameters.size) {
                    operation.parameters.forEach { parameter ->
                        ParameterField(
                            name = parameter.name,
                            location = parameter.location.wireName,
                            type = parameter.typeLabel,
                            description = parameter.description,
                            isRequired = parameter.required,
                            value = editor.values[parameter.key].orEmpty(),
                            options = parameter.enumOptions,
                            onValueChange = { onUpdateValue(parameter.key, it) },
                            testTag = "cloudflare.catalog.parameter.${parameter.key}",
                        )
                    }
                }
            }
        }
        if (operation.contentTypes.isNotEmpty()) {
            item("body") {
                RowSection("Request body") {
                    if (operation.contentTypes.size == 1) ValueRow("Content type", editor.contentType, isCode = true)
                    if (operation.contentTypes.size > 1 || !operation.isMultipart) {
                        GroupBlock {
                            if (operation.contentTypes.size > 1) {
                                MenuField(
                                    label = "Content type",
                                    options = operation.contentTypes,
                                    selected = editor.contentType,
                                    optionLabel = { it.ifEmpty { "None" } },
                                    onSelect = onUpdateContentType,
                                    testTag = "cloudflare.catalog.contentType",
                                )
                            }
                            if (!operation.isMultipart) {
                                FormField(
                                    value = editor.body,
                                    onValueChange = onUpdateBody,
                                    label = "Body",
                                    singleLine = false,
                                    minLines = 7,
                                    isCode = true,
                                    testTag = "cloudflare.catalog.body",
                                )
                            }
                        }
                    }
                    if (operation.isMultipart) {
                        operation.multipartFields.forEach { field ->
                            ValueRow(field.name, if (field.required) "Required" else (field.format ?: field.type ?: "Field"))
                        }
                        GroupNote(null, "The API explorer builds this upload from fields and files.")
                    }
                }
            }
        }
        item("review") {
            PrimaryButton(
                text = "Review request",
                onClick = onReview,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                enabled = operation.supports(authMode),
                testTag = "cloudflare.catalog.review",
            )
        }
    }
}

/** iOS `CloudflareGeneratedOperationView.credentialWarning`. */
internal fun catalogCredentialWarning(authMode: CloudflareAuthMode): String = when (authMode) {
    CloudflareAuthMode.GLOBAL_API_KEY ->
        "Cloudflare’s schema marks this endpoint as API-token only. Add a scoped token with the permissions shown below."
    CloudflareAuthMode.API_TOKEN ->
        "Cloudflare’s schema does not list API-token authentication for this endpoint. Switch to a Global API Key account."
}
