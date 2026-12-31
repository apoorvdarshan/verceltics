package com.apoorvdarshan.verceltics.ui.cloudflare

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareCredential
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareReadOnlyPagesDetail
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareReadOnlyWorkerDetail
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareReadOnlyZoneDetail
import com.apoorvdarshan.verceltics.ui.cloudflare.tools.CloudflareAdvancedToolsUi
import com.apoorvdarshan.verceltics.ui.cloudflare.tools.CloudflareToolsHost
import com.apoorvdarshan.verceltics.ui.cloudflare.tools.CloudflareToolsRouteEffects
import com.apoorvdarshan.verceltics.ui.cloudflare.tools.CloudflareToolsViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.tools.cloudflareAdvancedTools
import com.apoorvdarshan.verceltics.ui.cloudflare.tools.cloudflareToolsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.tools.rememberCloudflareToolsViewModel
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ConnectionRow
import com.apoorvdarshan.verceltics.ui.components.RefreshOrCancelAction
import com.apoorvdarshan.verceltics.ui.components.connectionProblem
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAccountMenu
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAccountMenuActions
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAccountRemovalDialogs
import com.apoorvdarshan.verceltics.ui.hosting.ProviderPage
import com.apoorvdarshan.verceltics.ui.hosting.SavedAccountRecovery
import com.apoorvdarshan.verceltics.ui.hosting.countLabel

@Composable
fun CloudflareRoute(
    viewModel: CloudflareViewModel,
    onBack: () -> Unit,
    searchRequestId: Int = 0,
    modifier: Modifier = Modifier,
    toolsViewModel: CloudflareToolsViewModel? = null,
    // Hook for the Cloudflare storage port ("Storage and databases"); the Advanced row is hidden while null.
    onOpenStorage: ((accountId: String) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val operationsStack by viewModel.operationsNavigator.stack.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val tools = toolsViewModel ?: rememberCloudflareToolsViewModel(viewModel)
    val toolsState by tools.uiState.collectAsStateWithLifecycle()
    var lastHandledSearchRequestId by rememberSaveable { mutableIntStateOf(0) }
    val routeBack = {
        if (!viewModel.handleBack()) onBack()
    }
    // Zone, Pages and Worker details and every operations screen are Pro: close ones restored from
    // saved state once access is locked.
    LaunchedEffect(proAccess.isConfirmedLocked, state.selectedResource, operationsStack.isEmpty()) {
        if (proAccess.isConfirmedLocked && (state.selectedResource != null || operationsStack.isNotEmpty())) {
            viewModel.closeResource()
        }
    }
    CloudflareToolsRouteEffects(tools, toolsState.isOpen, state, proAccess)
    val detailTitle = operationsStack.lastOrNull()?.title
        ?: state.selectedResource?.let { selection -> resourceDisplayName(state, selection) }
    val showsOperations = detailTitle != null && state.status == CloudflareConnectionStatus.CONNECTED &&
        state.dashboard != null
    DisposableEffect(viewModel) {
        viewModel.setRouteVisible(true)
        onDispose { viewModel.setRouteVisible(false) }
    }
    BackHandler(onBack = routeBack)
    LaunchedEffect(searchRequestId) {
        if (searchRequestId > 0 && searchRequestId != lastHandledSearchRequestId) {
            lastHandledSearchRequestId = searchRequestId
            if (state.selectedResource != null || operationsStack.isNotEmpty()) viewModel.closeResource()
            tools.closeAll()
        }
    }
    // Tools hold per-login results: switching or removing a login closes them (operations clear in the VM).
    val activeLoginId = state.dashboard?.profile?.savedAccountId ?: state.savedProfile?.savedAccountId
    var lastActiveLoginId by rememberSaveable { mutableStateOf(activeLoginId) }
    LaunchedEffect(activeLoginId) {
        if (activeLoginId != lastActiveLoginId) {
            if (lastActiveLoginId != null) tools.closeAll()
            lastActiveLoginId = activeLoginId
        }
    }
    // Keeps the dashboard's scroll position and search while a Cloudflare tool is on top.
    val dashboardStateHolder = rememberSaveableStateHolder()
    if (toolsState.isOpen && state.status == CloudflareConnectionStatus.CONNECTED && state.dashboard != null) {
        CloudflareToolsHost(viewModel = tools, context = cloudflareToolsContext(state), modifier = modifier)
        return
    }
    dashboardStateHolder.SaveableStateProvider("cloudflare.dashboard") { CloudflareScreen(
        state = state,
        onBack = routeBack,
        onConnect = viewModel::connect,
        onRefresh = {
            if (showsOperations) viewModel.operationsNavigator.requestRefresh() else viewModel.refresh()
        },
        onCancel = viewModel::cancelOperation,
        onSelectAccount = viewModel::selectAccount,
        onOpenResource = { kind, id -> proAccess.requestPro { viewModel.openResource(kind, id) } },
        onRequestDisconnect = viewModel::requestDisconnectConfirmation,
        onDismissDisconnect = viewModel::dismissDisconnectConfirmation,
        onConfirmDisconnect = viewModel::confirmDisconnect,
        searchRequestId = searchRequestId,
        modifier = modifier,
        accountActions = CloudflareAccountActions(
            onSwitchLogin = viewModel::switchLogin,
            onAddAccount = viewModel::startAddingAccount,
            onCancelAddAccount = viewModel::cancelAddingAccount,
            onRequestRemoveAll = viewModel::requestRemoveAllConfirmation,
            onDismissRemoveAll = viewModel::dismissRemoveAllConfirmation,
            onConfirmRemoveAll = viewModel::confirmRemoveAll,
        ),
        advancedTools = cloudflareAdvancedTools(
            tools,
            state,
            proAccess,
            onOpenStorage ?: { _ -> viewModel.openStorage(); Unit },
        ),
        detailTitle = detailTitle,
        detailContent = { contentModifier ->
            CloudflareOperationsHost(
                navigator = viewModel.operationsNavigator,
                client = viewModel.operationsClient,
                dashboard = state.dashboard,
                selectedResource = state.selectedResource,
                onCloseResource = viewModel::closeResource,
                onInventoryChanged = viewModel::refresh,
                modifier = contentModifier,
            )
        },
    ) }
}

/** Account menu callbacks for [CloudflareScreen] (iOS `ProviderAccountMenu`), over saved logins. */
class CloudflareAccountActions(
    val onSwitchLogin: (savedAccountId: String) -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onCancelAddAccount: () -> Unit = {},
    val onRequestRemoveAll: () -> Unit = {},
    val onDismissRemoveAll: () -> Unit = {},
    val onConfirmRemoveAll: () -> Unit = {},
)

private fun resourceDisplayName(state: CloudflareUiState, selection: CloudflareResourceSelection): String {
    val inventory = state.dashboard?.inventory
    return when (selection.kind) {
        CloudflareResourceKind.ZONE -> inventory?.zones?.firstOrNull { it.id == selection.id }?.name
        CloudflareResourceKind.PAGES -> inventory?.pagesProjects?.firstOrNull { it.id == selection.id }?.name
        CloudflareResourceKind.WORKER -> inventory?.workers?.firstOrNull { it.id == selection.id }?.id
    } ?: resourceTitle(selection.kind)
}

@Composable
fun CloudflareScreen(
    state: CloudflareUiState,
    onBack: () -> Unit,
    onConnect: (CloudflareCredential) -> Unit,
    onRefresh: () -> Unit,
    onCancel: () -> Unit,
    onSelectAccount: (String) -> Unit,
    onOpenResource: (CloudflareResourceKind, String) -> Unit,
    onRequestDisconnect: () -> Unit,
    onDismissDisconnect: () -> Unit,
    onConfirmDisconnect: () -> Unit,
    searchRequestId: Int = 0,
    modifier: Modifier = Modifier,
    advancedTools: CloudflareAdvancedToolsUi? = null,
    /** Title for the open operations screen; null when the dashboard is showing. */
    detailTitle: String? = null,
    /** Live zone/Pages/Worker/storage operations; tests and previews fall back to read-only detail. */
    detailContent: (@Composable (Modifier) -> Unit)? = null,
    accountActions: CloudflareAccountActions = CloudflareAccountActions(),
) {
    val isDashboard = state.selectedResource == null
    val showsOperations = detailContent != null && detailTitle != null &&
        state.status == CloudflareConnectionStatus.CONNECTED && state.dashboard != null &&
        !state.showsConnectionForm
    ProviderAccountRemovalDialogs(
        providerName = "Cloudflare",
        currentAccountName = state.savedLogins.firstOrNull { it.isActive }?.displayName
            ?: state.dashboard?.profile?.displayName
            ?: state.savedProfile?.displayName,
        showRemoveCurrent = state.showDisconnectConfirmation,
        showRemoveAll = state.showRemoveAllConfirmation,
        accountCount = state.savedLogins.size,
        enabled = state.operation != CloudflareOperation.DISCONNECTING,
        onConfirmRemoveCurrent = onConfirmDisconnect,
        onDismissRemoveCurrent = onDismissDisconnect,
        onConfirmRemoveAll = accountActions.onConfirmRemoveAll,
        onDismissRemoveAll = accountActions.onDismissRemoveAll,
        testTagPrefix = "cloudflare",
        removeCurrentMessage = "The encrypted Cloudflare credential and saved Cloudflare inventory for this login are removed from this device only.",
    )

    val back: @Composable () -> Unit = { BackAction(onBack, testTag = "cloudflare.back") }
    val actions: @Composable RowScope.() -> Unit = {
        if (state.isConnected && !state.showsConnectionForm && !showsOperations && isDashboard) {
            ProviderAccountMenu(
                provider = cloudflareProvider(),
                accounts = state.savedLogins,
                actions = ProviderAccountMenuActions(
                    onSwitchAccount = accountActions.onSwitchLogin,
                    onAddAccount = accountActions.onAddAccount,
                    onRemoveCurrent = onRequestDisconnect,
                    onRemoveAll = accountActions.onRequestRemoveAll,
                ),
                testTagPrefix = "cloudflare",
                enabled = !state.isBusy,
            )
        }
        RefreshOrCancelAction(
            isCancelable = state.operation == CloudflareOperation.CONNECTING ||
                state.operation == CloudflareOperation.REFRESHING ||
                state.operation == CloudflareOperation.SWITCHING_ACCOUNT,
            isWorking = state.operation != null,
            canRefresh = state.isConnected && !state.showsConnectionForm,
            onRefresh = onRefresh,
            onCancel = onCancel,
            refreshDescription = "Refresh Cloudflare",
            testTag = "cloudflare.refreshOrCancel",
        )
    }

    if (state.showsConnectionForm && state.status != CloudflareConnectionStatus.RESTORING) {
        Column(modifier.fillMaxSize().testTag("cloudflare.screen")) {
            AppToolbar(title = null, leading = back, trailing = actions)
            CloudflareConnectionForm(
                state = state,
                onConnect = onConnect,
                onCancel = onCancel,
                onCancelAddAccount = accountActions.onCancelAddAccount,
                modifier = Modifier.weight(1f),
            )
        }
        return
    }

    ProviderPage(
        title = when {
            showsOperations -> requireNotNull(detailTitle)
            state.selectedResource != null -> resourceDisplayName(state, state.selectedResource)
            else -> "Cloudflare"
        },
        modifier = modifier.testTag("cloudflare.screen"),
        navigation = back,
        actions = actions,
    ) { metrics ->
        when {
            state.status == CloudflareConnectionStatus.RESTORING -> LoadingRail(
                rows = 5,
                modifier = Modifier.padding(horizontal = metrics.horizontalPadding),
                contentDescription = "Opening saved Cloudflare workspace",
            )
            state.status == CloudflareConnectionStatus.SAVED_UNAVAILABLE -> SavedAccountRecovery(
                provider = cloudflareProvider(),
                accountName = state.savedProfile?.displayName,
                error = state.error,
                notice = state.notice,
                sidePadding = metrics.horizontalPadding,
                isBusy = state.isBusy,
                isRefreshing = state.operation == CloudflareOperation.REFRESHING,
                removeLabel = cloudflareRemoveLabel(state),
                tag = "cloudflare",
                onRefresh = onRefresh,
                onDisconnect = onRequestDisconnect,
            )
            showsOperations -> requireNotNull(detailContent)(Modifier.fillMaxSize())
            !isDashboard -> CloudflareReadOnlyDetail(state)
            else -> CloudflareDashboard(
                state = state,
                metrics = metrics,
                onSelectAccount = onSelectAccount,
                onOpenResource = onOpenResource,
                onDisconnect = onRequestDisconnect,
                searchRequestId = searchRequestId,
                advancedTools = advancedTools,
                onRefresh = onRefresh,
            )
        }
    }
}

/** The selected zone, project or Worker as far as the inventory knows it. */
@Composable
private fun CloudflareReadOnlyDetail(state: CloudflareUiState) {
    val dashboard = requireNotNull(state.dashboard)
    val selection = requireNotNull(state.selectedResource)
    val inventory = dashboard.inventory
    val context = remember(dashboard) {
        CloudflareOperationsContext(null, dashboard.selectedAccountId, dashboard.selectedAccount?.name, 0, {}, {}, {}, {})
    }
    Box(Modifier.fillMaxSize().testTag("cloudflare.resourceDetail")) {
        when (selection.kind) {
            CloudflareResourceKind.ZONE -> inventory?.zones?.firstOrNull { it.id == selection.id }
                ?.let { CloudflareReadOnlyZoneDetail(it, context) }
            CloudflareResourceKind.PAGES -> inventory?.pagesProjects?.firstOrNull { it.id == selection.id }
                ?.let { CloudflareReadOnlyPagesDetail(it, context) }
            CloudflareResourceKind.WORKER -> inventory?.workers?.firstOrNull { it.id == selection.id }
                ?.let { CloudflareReadOnlyWorkerDetail(it, context) }
        }
    }
}

@Composable
internal fun cloudflareProvider(): IntegrationProvider = remember { checkNotNull(IntegrationCatalog.provider("cloudflare")) }

/** Cloudflare as a stop on the Hosting line. */
@Composable
fun CloudflareConnectionCard(
    state: CloudflareUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    position: RailPosition = RailPosition.ONLY,
) {
    val inventory = state.dashboard?.inventory
    ConnectionRow(
        provider = cloudflareProvider(),
        summary = inventory?.let { "${countLabel(it.loadedZoneCount, "zones")}, ${countLabel(it.loadedWorkerCount, "workers")}" }
            ?: state.savedProfile?.displayName ?: state.error ?: "Saved connection",
        problem = connectionProblem(
            isUnavailable = state.status == CloudflareConnectionStatus.SAVED_UNAVAILABLE,
            hasError = state.error != null,
            isPartial = state.dashboard?.isPartial == true || !state.dashboard?.warnings.isNullOrEmpty() ||
                !inventory?.warnings.isNullOrEmpty(),
        ),
        state = if (state.status == CloudflareConnectionStatus.RESTORING) "Restoring" else "Connected",
        onClick = onClick,
        testTag = "workspace.hosting.cloudflareConnection",
        modifier = modifier,
        position = position,
    )
}

private fun resourceTitle(kind: CloudflareResourceKind): String = when (kind) {
    CloudflareResourceKind.ZONE -> "Zone details"
    CloudflareResourceKind.PAGES -> "Pages details"
    CloudflareResourceKind.WORKER -> "Worker details"
}
