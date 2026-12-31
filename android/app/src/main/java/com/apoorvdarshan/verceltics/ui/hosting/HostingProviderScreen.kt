package com.apoorvdarshan.verceltics.ui.hosting

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.hosting.HostingCredentials
import com.apoorvdarshan.verceltics.data.hosting.HostingProvider
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.apiexplorer.CompleteApiEntryCard
import com.apoorvdarshan.verceltics.ui.apiexplorer.ProviderApiWorkspace
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ConnectionRow
import com.apoorvdarshan.verceltics.ui.components.ConnectionRows
import com.apoorvdarshan.verceltics.ui.components.RefreshOrCancelAction
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.connectionProblem
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.ButtonPair
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.color
import com.apoorvdarshan.verceltics.ui.components.lines.railItems
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.net.URI

/**
 * App-shell entry point for one generic hosting provider. Lists, search, refresh, connect and
 * disconnect are free; resource details and the provider console link require Verceltics Pro.
 */
@Composable
fun HostingProviderRoute(
    viewModel: HostingProvidersViewModel,
    providerId: String,
    onBack: () -> Unit,
    onRequestGoogleSignIn: (Set<String>) -> Unit = {},
    searchRequestId: Int = 0,
    modifier: Modifier = Modifier,
) {
    val providers by viewModel.uiState.collectAsStateWithLifecycle()
    val state = providers.provider(providerId)
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    var lastHandledSearchRequestId by rememberSaveable(providerId) { mutableIntStateOf(searchRequestId) }
    var searchFocusRequestId by rememberSaveable(providerId) { mutableIntStateOf(0) }
    val routeBack = {
        if (!viewModel.handleBack(providerId)) onBack()
    }
    val openLink: (String) -> Unit = { url -> openHttpsLink(url) { uriHandler.openUri(it) } }
    val apiWorkspace = remember(viewModel, providerId) { viewModel.apiWorkspace(providerId) }
    val isApiOpen = apiWorkspace?.state?.collectAsStateWithLifecycle()?.value?.isOpen == true

    // Resource details are Pro: close one restored from saved state once access is locked.
    LaunchedEffect(proAccess.isConfirmedLocked, state.selectedResourceId) {
        if (proAccess.isConfirmedLocked && state.selectedResourceId != null) viewModel.closeResource(providerId)
    }
    // Full API is Pro too, and needs a live connection.
    LaunchedEffect(proAccess.isConfirmedLocked, isApiOpen, state.status) {
        if (isApiOpen && (proAccess.isConfirmedLocked || state.status == HostingConnectionStatus.DISCONNECTED)) {
            viewModel.closeApiWorkspace(providerId)
        }
    }
    DisposableEffect(viewModel, providerId) {
        viewModel.setRouteVisible(providerId, true)
        onDispose { viewModel.setRouteVisible(providerId, false) }
    }
    BackHandler(onBack = routeBack)
    LaunchedEffect(searchRequestId) {
        if (searchRequestId > 0 && searchRequestId != lastHandledSearchRequestId) {
            lastHandledSearchRequestId = searchRequestId
            viewModel.closeApiWorkspace(providerId)
            if (state.selectedResourceId != null) {
                viewModel.closeResource(providerId)
                withFrameNanos { }
            }
            searchFocusRequestId += 1
        }
    }
    val signInRequest = state.googleSignInRequest
    LaunchedEffect(signInRequest?.id) {
        if (signInRequest != null) {
            viewModel.onGoogleSignInRequestHandled(providerId, signInRequest.id)
            onRequestGoogleSignIn(signInRequest.scopes)
        }
    }

    if (apiWorkspace != null && isApiOpen && state.status == HostingConnectionStatus.CONNECTED) {
        ProviderApiWorkspace(controller = apiWorkspace, onOpenLink = openLink, modifier = modifier)
        return
    }

    HostingProviderScreen(
        providerId = providerId,
        state = state,
        callbacks = HostingProviderScreenCallbacks(
            onBack = routeBack,
            onConnect = viewModel::connect,
            onRefresh = { viewModel.refresh(providerId) },
            onCancel = { viewModel.cancelOperation(providerId) },
            onOpenResource = { resourceId -> proAccess.requestPro { viewModel.openResource(providerId, resourceId) } },
            onRefreshResource = { viewModel.refreshSelectedResource(providerId) },
            onOpenDashboard = { url -> proAccess.requestPro { openLink(url) } },
            onOpenLink = openLink,
            onRequestDisconnect = { viewModel.requestDisconnectConfirmation(providerId) },
            onDismissDisconnect = { viewModel.dismissDisconnectConfirmation(providerId) },
            onConfirmDisconnect = { viewModel.confirmDisconnect(providerId) },
            onRequestPrimaryAction = { viewModel.requestPrimaryAction(providerId) },
            onDismissPrimaryAction = { viewModel.dismissPrimaryAction(providerId) },
            onConfirmPrimaryAction = { viewModel.confirmPrimaryAction(providerId) },
            onContinueWithGoogle = { viewModel.requestGoogleSignIn(providerId) },
            onOpenCompleteApi = { resourceId -> proAccess.requestPro { viewModel.openApiWorkspace(providerId, resourceId) } },
            onSwitchAccount = { accountId -> viewModel.switchAccount(providerId, accountId) },
            onAddAccount = { viewModel.startAddingAccount(providerId) },
            onCancelAddAccount = { viewModel.cancelAddingAccount(providerId) },
            onRequestRemoveAll = { viewModel.requestRemoveAllConfirmation(providerId) },
            onDismissRemoveAll = { viewModel.dismissRemoveAllConfirmation(providerId) },
            onConfirmRemoveAll = { viewModel.confirmRemoveAll(providerId) },
        ),
        searchFocusRequestId = searchFocusRequestId,
        modifier = modifier,
    )
}

/** Callbacks for [HostingProviderScreen]. Defaults keep previews and UI tests concise. */
class HostingProviderScreenCallbacks(
    val onBack: () -> Unit = {},
    val onConnect: (HostingCredentials) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onOpenResource: (resourceId: String) -> Unit = {},
    val onRefreshResource: () -> Unit = {},
    /** Pro-gated provider console link (iOS "Dashboard"). */
    val onOpenDashboard: (url: String) -> Unit = {},
    /** Ungated links: credential help pages and the resource's own public URL. */
    val onOpenLink: (url: String) -> Unit = {},
    val onRequestDisconnect: () -> Unit = {},
    val onDismissDisconnect: () -> Unit = {},
    val onConfirmDisconnect: () -> Unit = {},
    val onRequestPrimaryAction: () -> Unit = {},
    val onDismissPrimaryAction: () -> Unit = {},
    val onConfirmPrimaryAction: () -> Unit = {},
    val onContinueWithGoogle: () -> Unit = {},
    /** Pro-gated iOS "Complete API": the dashboard passes null, a resource detail its id. */
    val onOpenCompleteApi: (resourceId: String?) -> Unit = {},
    /** Account menu (iOS `ProviderAccountMenu`). */
    val onSwitchAccount: (accountId: String) -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onCancelAddAccount: () -> Unit = {},
    val onRequestRemoveAll: () -> Unit = {},
    val onDismissRemoveAll: () -> Unit = {},
    val onConfirmRemoveAll: () -> Unit = {},
)

@Composable
fun HostingProviderScreen(
    providerId: String,
    state: HostingProviderUiState,
    callbacks: HostingProviderScreenCallbacks,
    searchFocusRequestId: Int = 0,
    modifier: Modifier = Modifier,
) {
    val provider = HostingProvider.fromId(providerId)
    val catalogProvider = IntegrationCatalog.provider(providerId)
    if (provider == null || catalogProvider == null) {
        ProviderPage("Hosting", modifier, navigation = { BackAction(callbacks.onBack, testTag = "hosting.back") }) { metrics ->
            Banner(
                "This hosting provider is not supported.",
                Modifier.padding(horizontal = metrics.horizontalPadding),
                tone = StatusTone.DANGER,
                isAssertive = true,
            )
        }
        return
    }
    val haptic = LocalHapticFeedback.current
    val selected = state.selectedResource

    ProviderAccountRemovalDialogs(
        providerName = provider.displayName,
        currentAccountName = state.accounts.firstOrNull { it.isActive }?.displayName
            ?: state.dashboard?.account?.displayName
            ?: state.savedAccount?.displayName,
        showRemoveCurrent = state.showDisconnectConfirmation,
        showRemoveAll = state.showRemoveAllConfirmation,
        accountCount = state.accounts.size,
        enabled = state.operation != HostingOperation.DISCONNECTING,
        onConfirmRemoveCurrent = callbacks.onConfirmDisconnect,
        onDismissRemoveCurrent = callbacks.onDismissDisconnect,
        onConfirmRemoveAll = callbacks.onConfirmRemoveAll,
        onDismissRemoveAll = callbacks.onDismissRemoveAll,
        testTagPrefix = "hosting.$providerId",
        removeCurrentMessage = if (provider == HostingProvider.FIREBASE) {
            "The saved Firebase Hosting project, its Google sign-in and its inventory are removed from this device only."
        } else {
            "The encrypted credentials and saved ${provider.displayName} inventory for this account are removed from this device only."
        },
    )
    val actionLabel = provider.primaryActionLabel
    if (state.showActionConfirmation && selected != null && actionLabel != null) {
        ThemedAlertDialog(
            title = "$actionLabel ${selected.name}?",
            message = "This sends a real write request to ${provider.displayName}.",
            confirmText = actionLabel,
            dismissText = "Cancel",
            enabled = !state.isPerformingAction,
            onConfirm = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                callbacks.onConfirmPrimaryAction()
            },
            onDismissRequest = callbacks.onDismissPrimaryAction,
            testTag = "hosting.$providerId.actionDialog",
        )
    }

    val tag = "hosting.$providerId"
    val inDetail = state.status == HostingConnectionStatus.CONNECTED && selected != null && !state.showsConnectionForm
    val back: @Composable () -> Unit = { BackAction(callbacks.onBack, testTag = "hosting.back") }
    val actions: @Composable RowScope.() -> Unit = {
        if (state.isConnected && !inDetail && !state.showsConnectionForm) {
            ProviderAccountMenu(
                provider = catalogProvider,
                accounts = state.accounts,
                actions = ProviderAccountMenuActions(
                    onSwitchAccount = callbacks.onSwitchAccount,
                    onAddAccount = callbacks.onAddAccount,
                    onRemoveCurrent = callbacks.onRequestDisconnect,
                    onRemoveAll = callbacks.onRequestRemoveAll,
                ),
                testTagPrefix = tag,
                enabled = !state.isBusy,
            )
        }
        RefreshOrCancelAction(
            isCancelable = !inDetail && (state.operation == HostingOperation.CONNECTING || state.operation == HostingOperation.REFRESHING),
            isWorking = state.operation != null || (state.isLoadingResource && inDetail),
            canRefresh = state.isConnected && !state.showsConnectionForm,
            onRefresh = if (inDetail) callbacks.onRefreshResource else callbacks.onRefresh,
            onCancel = callbacks.onCancel,
            refreshDescription = "Refresh ${provider.displayName}",
            testTag = "hosting.refreshOrCancel",
        )
    }

    if (state.showsConnectionForm && state.status != HostingConnectionStatus.RESTORING) {
        Column(modifier.fillMaxSize().testTag("$tag.screen")) {
            AppToolbar(title = null, leading = back, trailing = actions)
            HostingConnectionForm(
                provider = provider,
                catalogProvider = catalogProvider,
                state = state,
                onConnect = callbacks.onConnect,
                onCancel = callbacks.onCancel,
                onOpenLink = callbacks.onOpenLink,
                modifier = Modifier.weight(1f),
                onCancelAddAccount = callbacks.onCancelAddAccount,
            )
        }
        return
    }

    ProviderPage(
        title = if (inDetail) selected.name else provider.displayName,
        modifier = modifier.testTag("$tag.screen"),
        navigation = back,
        actions = actions,
    ) { metrics ->
        when {
            state.status == HostingConnectionStatus.RESTORING -> LoadingRail(
                rows = 5,
                modifier = Modifier.padding(horizontal = metrics.horizontalPadding),
                contentDescription = "Opening saved ${provider.displayName} workspace",
            )
            state.status == HostingConnectionStatus.SAVED_UNAVAILABLE -> SavedAccountRecovery(
                provider = catalogProvider,
                accountName = state.savedAccount?.displayName,
                error = state.error,
                notice = state.notice,
                sidePadding = metrics.horizontalPadding,
                isBusy = state.isBusy,
                isRefreshing = state.operation == HostingOperation.REFRESHING,
                removeLabel = hostingRemoveLabel(provider, state),
                tag = tag,
                onRefresh = callbacks.onRefresh,
                onDisconnect = callbacks.onRequestDisconnect,
                onContinueWithGoogle = callbacks.onContinueWithGoogle.takeIf { state.needsGoogle(provider) },
            )
            selected != null -> HostingResourceDetail(provider, state, selected, callbacks)
            else -> key(providerId) {
                HostingDashboard(provider, catalogProvider, state, callbacks, metrics, searchFocusRequestId)
            }
        }
    }
}

private fun HostingProviderUiState.needsGoogle(provider: HostingProvider): Boolean =
    googleSignInRequired && provider == HostingProvider.FIREBASE

private fun hostingRemoveLabel(provider: HostingProvider, state: HostingProviderUiState): String =
    if (state.accounts.size > 1) "Remove this account" else "Disconnect ${provider.displayName}"

@Composable
fun HostingProviderConnectionCards(
    state: HostingProvidersUiState,
    onOpenProvider: (providerId: String) -> Unit,
    modifier: Modifier = Modifier,
    position: RailPosition = RailPosition.ONLY,
) {
    ConnectionRows(state.connectedProviderIds, position, modifier) { providerId, rowPosition ->
        val provider = HostingProvider.fromId(providerId)
        val catalogProvider = IntegrationCatalog.provider(providerId)
        if (provider != null && catalogProvider != null) {
            val providerState = state.provider(providerId)
            ConnectionRow(
                provider = catalogProvider,
                summary = connectionCardSubtitle(provider, providerState),
                problem = connectionProblem(
                    isUnavailable = providerState.status == HostingConnectionStatus.SAVED_UNAVAILABLE,
                    hasError = providerState.error != null,
                    isPartial = !providerState.dashboard?.warnings.isNullOrEmpty(),
                ),
                state = connectionCardStatus(providerState),
                onClick = { onOpenProvider(providerId) },
                testTag = "workspace.hosting.${providerId}Connection",
                position = rowPosition,
            )
        }
    }
}

internal fun connectionCardSubtitle(provider: HostingProvider, state: HostingProviderUiState): String =
    state.dashboard?.let { dashboard ->
        countLabel(dashboard.loadedResourceCount, provider.resourceTitle).lowercase()
    } ?: state.savedAccount?.email ?: state.error ?: "Saved connection"

internal fun connectionCardStatus(state: HostingProviderUiState): String = when (state.status) {
    HostingConnectionStatus.CONNECTED -> if (
        state.error != null || state.dashboard?.warnings?.isNotEmpty() == true
    ) {
        "Attention"
    } else {
        "Connected"
    }
    HostingConnectionStatus.SAVED_UNAVAILABLE -> "Attention"
    HostingConnectionStatus.RESTORING -> "Restoring"
    HostingConnectionStatus.DISCONNECTED -> "Disconnected"
}

@Composable
private fun HostingDashboard(
    provider: HostingProvider,
    catalogProvider: IntegrationProvider,
    state: HostingProviderUiState,
    callbacks: HostingProviderScreenCallbacks,
    metrics: ProviderContentMetrics,
    searchFocusRequestId: Int,
) {
    val dashboard = requireNotNull(state.dashboard)
    val tag = "hosting.${provider.id}"
    fun items(resources: List<HostingResourceUi>) = resources.map {
        HostedItem(it.id, it.name, resourceCaption(it), it.status, testTag = "$tag.resource.${it.id}")
    }
    HostDashboard(
        provider = catalogProvider,
        tag = tag,
        accountName = dashboard.account.displayName,
        avatarUrl = state.accounts.firstOrNull { it.isActive }?.avatarUrl,
        itemsTitle = provider.resourceTitle,
        items = remember(dashboard.resources) { items(dashboard.resources) },
        filter = { query -> items(filterResources(dashboard.resources, query)) },
        isStale = dashboard.cacheState == HostingCacheState.CACHED_STALE,
        metrics = metrics,
        isRefreshing = state.operation == HostingOperation.REFRESHING,
        isBusy = state.operation != null,
        removeLabel = hostingRemoveLabel(provider, state),
        searchPlaceholder = "Search ${provider.displayName}",
        searchFocusRequestId = searchFocusRequestId,
        onRefresh = callbacks.onRefresh,
        onOpen = callbacks.onOpenResource,
        onOpenDashboard = { callbacks.onOpenDashboard(dashboard.dashboardUrl) },
        onOpenCompleteApi = { callbacks.onOpenCompleteApi(null) },
        onDisconnect = callbacks.onRequestDisconnect,
    ) {
        state.error?.let { message ->
            item("error") {
                val needsGoogle = state.needsGoogle(provider)
                Banner(
                    message,
                    Modifier.padding(vertical = 8.dp),
                    title = "Couldn’t refresh ${provider.displayName}",
                    tone = StatusTone.DANGER,
                    actionText = if (needsGoogle) "Continue with Google" else "Try again",
                    onAction = if (needsGoogle) callbacks.onContinueWithGoogle else callbacks.onRefresh,
                    actionEnabled = !state.isBusy,
                    actionTestTag = if (needsGoogle) "$tag.continueWithGoogle" else "$tag.retry",
                    isAssertive = true,
                )
            }
        }
        state.notice?.let { item("notice") { Banner(it, Modifier.padding(vertical = 8.dp), tone = StatusTone.NEUTRAL) } }
        if (dashboard.warnings.isNotEmpty()) {
            item("inventory-warning") {
                Banner(
                    dashboard.warnings.joinToString(" "),
                    Modifier.padding(vertical = 8.dp),
                    title = "Some ${provider.resourceTitle.lowercase()} may be missing",
                )
            }
        }
    }
}

@Composable
private fun HostingResourceDetail(
    provider: HostingProvider,
    state: HostingProviderUiState,
    resource: HostingResourceUi,
    callbacks: HostingProviderScreenCallbacks,
) {
    val tag = "hosting.${provider.id}"
    val workspace = state.resourceWorkspace?.takeIf { it.resourceId == resource.id }
    val history = provider.historyTitle.lowercase()
    ProviderListPage("$tag.resourceDetail", isRefreshing = state.isLoadingResource, onRefresh = callbacks.onRefreshResource, spacing = 0.dp) { metrics ->
        item("header") {
            DetailHeader(
                resourceCaption(resource) ?: provider.displayName,
                status = resource.status,
                statusColor = resource.status?.let { hostingStatusTone(it).lines.color } ?: Lines.colors.success,
                actions = { HostingResourceActions(provider, state, resource, callbacks) },
            )
        }
        state.actionMessage?.let {
            item("action-success") { Banner(it, Modifier.padding(top = 16.dp), title = "Request accepted", tone = StatusTone.HEALTHY) }
        }
        state.actionError?.let {
            item("action-error") {
                Banner(it, Modifier.padding(top = 16.dp), title = "Request failed", tone = StatusTone.DANGER, isAssertive = true)
            }
        }
        state.resourceError?.let {
            item("resource-error") {
                Banner(it, Modifier.padding(top = 16.dp), title = "Couldn’t load $history", tone = StatusTone.DANGER, isAssertive = true)
            }
        }
        item("history-heading") {
            SectionTitle(
                provider.historyTitle,
                Modifier.padding(top = SectionGap),
                count = workspace?.deployments?.size?.takeIf { it > 0 }?.toString(),
            )
        }
        when {
            workspace == null && state.isLoadingResource -> item("history-loading") {
                LoadingRail(rows = 4, contentDescription = "Loading $history")
            }
            workspace == null -> Unit
            workspace.deployments.isEmpty() -> item("history-empty") {
                SupportingText(
                    "${provider.displayName} didn’t return any $history here.",
                    Modifier.testTag("$tag.historyEmpty"),
                    maxLines = 3,
                )
            }
            else -> railItems(
                workspace.deployments,
                key = { "deployment-${it.id}" },
                columns = if (metrics.isRegular) 2 else 1,
            ) { deployment, position, modifier ->
                HostHistoryRow(
                    title = deployment.title,
                    status = deployment.status,
                    position = position,
                    testTag = "$tag.deployment.${deployment.id}",
                    modifier = modifier,
                    commitMessage = deployment.commitMessage,
                    branch = deployment.branch,
                    createdAtMillis = deployment.createdAtMillis,
                )
            }
        }
        item("complete-api") {
            CompleteApiEntryCard(
                onClick = { callbacks.onOpenCompleteApi(resource.id) },
                testTag = "$tag.resourceCompleteApi",
                modifier = Modifier.padding(top = SectionGap),
                title = "Full ${provider.displayName} API",
            )
        }
    }
}

@Composable
private fun HostingResourceActions(
    provider: HostingProvider,
    state: HostingProviderUiState,
    resource: HostingResourceUi,
    callbacks: HostingProviderScreenCallbacks,
) {
    val haptic = LocalHapticFeedback.current
    val tag = "hosting.${provider.id}"
    ButtonPair(Modifier.widthIn(max = 560.dp)) { button ->
        resource.url?.let { url ->
            SecondaryButton("Open site", { callbacks.onOpenLink(url) }, button, isCompact = true, testTag = "$tag.openResource")
        }
        SecondaryButton(
            "Dashboard",
            { callbacks.onOpenDashboard(resource.dashboardUrl) },
            button,
            isCompact = true,
            testTag = "$tag.openResourceDashboard",
        )
        provider.primaryActionLabel?.let { label ->
            SecondaryButton(
                label,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    callbacks.onRequestPrimaryAction()
                },
                modifier = button,
                enabled = !state.isPerformingAction,
                isBusy = state.isPerformingAction,
                isCompact = true,
                testTag = "$tag.primaryAction",
            )
        }
    }
}

// region Pure presentation helpers (unit tested)

/** iOS `AppStatusTone.status(_:)`. */
internal enum class HostingStatusTone {
    SUCCESS,
    WARNING,
    DANGER,
    PROGRESS,
    NEUTRAL,
}

internal fun hostingStatusTone(status: String): HostingStatusTone {
    val value = status.lowercase()
    fun any(vararg needles: String) = needles.any { it in value }
    return when {
        any(
            "inactive", "deactiv", "expired", "disabled", "deleted", "blocked", "fail", "error", "cancel",
            "suspend", "fatal", "stopped", "offline",
        ) -> HostingStatusTone.DANGER
        any("build", "progress", "initial") -> HostingStatusTone.PROGRESS
        any("pending", "queued", "starting", "warning", "paused", "not ready", "incomplete") -> HostingStatusTone.WARNING
        any("active", "ready", "success", "live", "running", "published", "succeed", "complete") -> HostingStatusTone.SUCCESS
        else -> HostingStatusTone.NEUTRAL
    }
}

/** iOS dashboard search: name, subtitle, status and kind (plus region on Android). */
internal fun filterResources(resources: List<HostingResourceUi>, query: String): List<HostingResourceUi> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return resources
    return resources.filter { resource ->
        listOfNotNull(resource.name, resource.subtitle, resource.status, resource.kind, resource.region)
            .any { it.contains(normalized, ignoreCase = true) }
    }
}

/** iOS resource row caption: kind, region, subtitle. */
internal fun resourceCaption(resource: HostingResourceUi): String? =
    listOfNotNull(resource.kind, resource.region, resource.subtitle)
        .filter(String::isNotBlank)
        .joinToString(", ")
        .takeIf(String::isNotEmpty)

internal fun countLabel(count: Int, pluralTitle: String): String {
    val plural = pluralTitle.lowercase()
    val noun = if (count == 1) {
        when (plural) {
            "build jobs" -> "build job"
            else -> plural.removeSuffix("s")
        }
    } else {
        plural
    }
    return "$count $noun"
}

/** Only absolute HTTPS links leave the app; anything else is ignored. */
internal fun openHttpsLink(url: String, open: (String) -> Unit) {
    val uri = runCatching { URI(url) }.getOrNull() ?: return
    if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank() || uri.userInfo != null) return
    runCatching { open(url) }
}

// endregion
