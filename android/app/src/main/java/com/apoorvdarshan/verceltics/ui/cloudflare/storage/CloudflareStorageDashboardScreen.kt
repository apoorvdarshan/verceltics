package com.apoorvdarshan.verceltics.ui.cloudflare.storage

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareD1CreateInput
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareD1Database
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareKVNamespace
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareR2Bucket
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareR2CreateInput
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareR2Jurisdictions
import com.apoorvdarshan.verceltics.data.sites.SiteDetailSupport.rows
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedActionButton
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.MenuField
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.hosting.ProviderTwoPane

/** The Storage and databases screen for one account (iOS `CloudflareStorageDashboardView`). */
@Composable
fun CloudflareStorageDashboardRoute(
    client: CloudflareRestClient,
    accountId: String,
    accountName: String,
    context: CloudflareOperationsContext,
    routeKey: String,
    modifier: Modifier = Modifier,
) {
    val viewModel = viewModel(key = routeKey) {
        CloudflareStorageDashboardViewModel(storageApi(client), accountId, client.mutations, allowsR2 = context.allowsR2)
    }
    LaunchedEffect(viewModel) { viewModel.onAppear() }
    CloudflareStorageRefreshEffect(context.refreshSignal) { viewModel.load(force = true) }
    CloudflareStorageDashboardScreen(
        viewModel = viewModel,
        accountName = accountName,
        onOpenD1 = { database -> context.navigate(CloudflareStorageRoutes.d1(accountId, database.uuid, database.name)) },
        onOpenKV = { namespace -> context.navigate(CloudflareStorageRoutes.kv(accountId, namespace.id, namespace.title)) },
        onOpenR2 = { bucket -> context.navigate(CloudflareStorageRoutes.r2(accountId, bucket.name, bucket.jurisdiction)) },
        modifier = modifier,
    )
}

@Composable
fun CloudflareStorageDashboardScreen(
    viewModel: CloudflareStorageDashboardViewModel,
    accountName: String,
    onOpenD1: (CloudflareD1Database) -> Unit,
    onOpenKV: (CloudflareKVNamespace) -> Unit,
    onOpenR2: (CloudflareR2Bucket) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    var query by rememberSaveable { mutableStateOf("") }
    CloudflareConfirmationHost(viewModel)

    state.creation?.let { creation ->
        CloudflareStorageCreateSheet(
            creation = creation,
            error = state.creationError,
            isSaving = CloudflareStorageDashboardViewModel.CREATE_WORKING_ID in working,
            onDismiss = viewModel::dismissCreation,
            onCreateD1 = viewModel::requestCreateD1,
            onCreateKV = viewModel::requestCreateKV,
            onCreateR2 = viewModel::requestCreateR2,
        )
    }

    val databases = state.databases.filter { query.isBlank() || it.name.contains(query, true) || it.uuid.contains(query, true) || it.jurisdiction?.contains(query, true) == true }
    val namespaces = state.namespaces.filter { query.isBlank() || it.title.contains(query, true) || it.id.contains(query, true) }
    val buckets = state.buckets.filter {
        query.isBlank() || it.name.contains(query, true) || it.location?.contains(query, true) == true ||
            it.jurisdiction?.contains(query, true) == true || it.storageClass?.contains(query, true) == true
    }

    val d1Panel: @Composable () -> Unit = {
        StorageSectionPanel(
            key = "d1",
            title = "D1 databases",
            count = databases.size,
            emptyTitle = "No D1 databases",
            emptyMessage = "Create a serverless SQL database for this account.",
            onCreate = { proAccess.requestPro { viewModel.openCreation(CloudflareStorageCreation.D1) } },
        ) {
            databases.forEach { database ->
                GroupRow(
                    database.name,
                    subtitle = CloudflareStorageDashboardViewModel.d1Subtitle(database),
                    showsChevron = true,
                    testTag = "cloudflare.storage.d1.${database.uuid}",
                    onClick = { onOpenD1(database) },
                )
            }
        }
    }
    val kvPanel: @Composable () -> Unit = {
        StorageSectionPanel(
            key = "kv",
            title = "Workers KV",
            count = namespaces.size,
            emptyTitle = "No KV namespaces",
            emptyMessage = "Create a namespace to store globally distributed key-value data.",
            onCreate = { proAccess.requestPro { viewModel.openCreation(CloudflareStorageCreation.KV) } },
        ) {
            namespaces.forEach { namespace ->
                GroupRow(
                    namespace.title,
                    subtitle = namespace.id,
                    showsChevron = true,
                    testTag = "cloudflare.storage.kv.${namespace.id}",
                    onClick = { onOpenKV(namespace) },
                )
            }
        }
    }
    val r2Panel: @Composable () -> Unit = {
        if (!viewModel.allowsR2) {
            RowGroup(testTag = "cloudflare.storage.section.r2") {
                GroupNote(
                    "R2 requires a scoped token",
                    CLOUDFLARE_R2_REQUIRES_TOKEN_MESSAGE,
                    testTag = "cloudflare.storage.r2.requiresToken",
                )
            }
        } else {
            StorageSectionPanel(
                key = "r2",
                title = "R2 buckets",
                    count = buckets.size,
                emptyTitle = "No R2 buckets",
                emptyMessage = "Create an object-storage bucket for this account.",
                onCreate = { proAccess.requestPro { viewModel.openCreation(CloudflareStorageCreation.R2) } },
            ) {
                buckets.forEach { bucket ->
                    GroupRow(
                        bucket.name,
                        subtitle = CloudflareStorageDashboardViewModel.r2Subtitle(bucket),
                        showsChevron = true,
                        testTag = "cloudflare.storage.r2.${bucket.name}",
                        onClick = { onOpenR2(bucket) },
                    )
                }
            }
        }
    }

    ProviderListPage(
        "cloudflare.storage.dashboard",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = { viewModel.load(force = true) },
    ) { page ->
        item("header") { StorageHeader(accountName, state) }
        item("notice") { CloudflareWriteNotice() }
        banner?.let { item("banner") { CloudflareActionResultBanner(it, viewModel::dismissBanner) } }
        if (state.warnings.isNotEmpty()) item("warnings") { StorageWarnings(state.warnings) }
        item("search") {
            ControlSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search storage",
                modifier = Modifier.fillMaxWidth(),
                testTag = "cloudflare.storage.search",
            )
        }
        if (state.isLoading) {
            item("loading") { LoadingRail(rows = 3, contentDescription = "Loading storage") }
        } else if (query.isNotBlank() && databases.isEmpty() && namespaces.isEmpty() && buckets.isEmpty()) {
            item("no-results") {
                EmptyState("No matches", "Nothing in storage matches “$query”.")
            }
        } else if (page.fitsTwoPanes(primaryMinimumWidth = 380.dp, secondaryMinimumWidth = 380.dp)) {
            // iOS `AppAdaptiveTwoPane(primaryMinimumWidth: 380, secondaryMinimumWidth: 380)`.
            item("sections-two-pane") {
                ProviderTwoPane(
                    twoPanes = true,
                    primary = { d1Panel() },
                    secondary = {
                        kvPanel()
                        r2Panel()
                    },
                )
            }
        } else {
            item("section-d1") { d1Panel() }
            item("section-kv") { kvPanel() }
            item(if (viewModel.allowsR2) "section-r2" else "r2-requires-token") { r2Panel() }
        }
    }
}

@Composable
private fun StorageSectionPanel(
    key: String,
    title: String,
    count: Int,
    emptyTitle: String,
    emptyMessage: String,
    onCreate: () -> Unit,
    rows: @Composable () -> Unit,
) {
    RowSection(
        title,
        count = count,
        actionText = "Create",
        onAction = onCreate,
        actionTestTag = "cloudflare.storage.create.$key",
        testTag = "cloudflare.storage.section.$key",
    ) {
        if (count == 0) GroupNote(emptyTitle, emptyMessage) else rows()
    }
}

@Composable
private fun StorageHeader(accountName: String, state: CloudflareStorageDashboardState) {
    DetailHeader(
        accountName,
        metrics = listOf(
            Metric("D1", state.databases.size.toString()),
            Metric("KV", state.namespaces.size.toString()),
            Metric("R2", state.buckets.size.toString()),
        ),
        testTag = "cloudflare.storage.header",
    )
}

@Composable
private fun StorageWarnings(warnings: List<String>) {
    Banner(warnings.joinToString("\n"), title = "Some storage didn’t load", testTag = "cloudflare.storage.warnings")
}

private val JURISDICTIONS = listOf("default", "eu", "fedramp")
private val LOCATION_HINTS = listOf("automatic") + CloudflareR2Jurisdictions.LOCATION_HINTS

private fun jurisdictionLabel(value: String, defaultLabel: String) = when (value) {
    "default" -> defaultLabel
    "eu" -> "European Union"
    "fedramp" -> "FedRAMP"
    else -> value.uppercase()
}

/** iOS `CloudflareD1CreateView`, `CloudflareKVNamespaceCreateView` and `CloudflareR2CreateView`. */
@Composable
private fun CloudflareStorageCreateSheet(
    creation: CloudflareStorageCreation,
    error: String?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onCreateD1: (CloudflareD1CreateInput) -> Unit,
    onCreateKV: (String) -> Unit,
    onCreateR2: (CloudflareR2CreateInput) -> Unit,
) {
    var name by rememberSaveable(creation) { mutableStateOf("") }
    var jurisdiction by rememberSaveable(creation) { mutableStateOf("default") }
    var locationHint by rememberSaveable(creation) { mutableStateOf("automatic") }
    var replication by rememberSaveable(creation) { mutableStateOf("disabled") }
    var storageClass by rememberSaveable(creation) { mutableStateOf("Standard") }
    val title = when (creation) {
        CloudflareStorageCreation.D1 -> "Create D1 database"
        CloudflareStorageCreation.KV -> "Create KV namespace"
        CloudflareStorageCreation.R2 -> "Create R2 bucket"
    }
    SheetPage(title, onDismiss = { if (!isSaving) onDismiss() }, testTag = "cloudflare.storage.createSheet") {
        when (creation) {
            CloudflareStorageCreation.D1 -> {
                FormField(
                    name,
                    { name = it },
                    "Name",
                    placeholder = "application-db",
                    testTag = "cloudflare.storage.create.name",
                )
                MenuField(
                    "Jurisdiction",
                    JURISDICTIONS,
                    jurisdiction,
                    { jurisdictionLabel(it, "Automatic") },
                    { jurisdiction = it },
                )
                MenuField(
                    "Primary location",
                    LOCATION_HINTS,
                    locationHint,
                    { if (it == "automatic") "Automatic" else it.uppercase() },
                    { locationHint = it },
                    enabled = jurisdiction == "default",
                )
                MenuField(
                    "Read replicas",
                    listOf("disabled", "auto"),
                    replication,
                    { if (it == "auto") "Automatic" else "Disabled" },
                    { replication = it },
                )
            }
            CloudflareStorageCreation.KV -> {
                FormField(
                    name,
                    { name = it },
                    "Title",
                    placeholder = "APPLICATION_CACHE",
                    testTag = "cloudflare.storage.create.name",
                )
            }
            CloudflareStorageCreation.R2 -> {
                FormField(
                    name,
                    { name = it },
                    "Name",
                    placeholder = "application-assets",
                    supportingText = "3 to 63 lowercase letters, numbers or hyphens.",
                    testTag = "cloudflare.storage.create.name",
                )
                MenuField(
                    "Jurisdiction",
                    JURISDICTIONS,
                    jurisdiction,
                    { jurisdictionLabel(it, "Default") },
                    { jurisdiction = it },
                )
                MenuField(
                    "Location hint",
                    LOCATION_HINTS,
                    locationHint,
                    { if (it == "automatic") "Automatic" else it.uppercase() },
                    { locationHint = it },
                    enabled = jurisdiction == "default",
                )
                MenuField(
                    "Storage class",
                    listOf("Standard", "InfrequentAccess"),
                    storageClass,
                    CloudflareR2Jurisdictions::storageClassLabel,
                    { storageClass = it },
                )
            }
        }
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        CloudflareWriteNotice()
        ThemedActionButton(
            text = "Create",
            onClick = {
                val trimmed = name.trim()
                val scoped = jurisdiction.takeUnless { it == "default" }
                val hint = locationHint.takeIf { jurisdiction == "default" && it != "automatic" }
                when (creation) {
                    CloudflareStorageCreation.D1 -> onCreateD1(CloudflareD1CreateInput(trimmed, scoped, hint, replication))
                    CloudflareStorageCreation.KV -> onCreateKV(trimmed)
                    CloudflareStorageCreation.R2 -> onCreateR2(CloudflareR2CreateInput(trimmed, scoped, hint, storageClass))
                }
            },
            enabled = name.isNotBlank(),
            isBusy = isSaving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            testTag = "cloudflare.storage.create.submit",
        )
    }
}
