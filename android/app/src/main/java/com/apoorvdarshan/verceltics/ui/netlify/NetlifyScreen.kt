package com.apoorvdarshan.verceltics.ui.netlify

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.apoorvdarshan.verceltics.data.account.SecretValue
import com.apoorvdarshan.verceltics.data.netlify.NetlifyLinks
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.apiexplorer.CompleteApiEntryCard
import com.apoorvdarshan.verceltics.ui.apiexplorer.ProviderApiWorkspace
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ConnectingRow
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormHeader
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormPage
import com.apoorvdarshan.verceltics.ui.components.ConnectionPrivacyNote
import com.apoorvdarshan.verceltics.ui.components.ConnectionRow
import com.apoorvdarshan.verceltics.ui.components.ConnectionSteps
import com.apoorvdarshan.verceltics.ui.components.CredentialPageButton
import com.apoorvdarshan.verceltics.ui.components.RefreshOrCancelAction
import com.apoorvdarshan.verceltics.ui.components.SecretField
import com.apoorvdarshan.verceltics.ui.components.SecretFieldController
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.connectionProblem
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.ButtonPair
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.color
import com.apoorvdarshan.verceltics.ui.components.lines.railItems
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.HostDashboard
import com.apoorvdarshan.verceltics.ui.hosting.HostHistoryRow
import com.apoorvdarshan.verceltics.ui.hosting.HostedItem
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAccountMenu
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAccountMenuActions
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAccountRemovalDialogs
import com.apoorvdarshan.verceltics.ui.hosting.ProviderContentMetrics
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.hosting.ProviderPage
import com.apoorvdarshan.verceltics.ui.hosting.SavedAccountRecovery
import com.apoorvdarshan.verceltics.ui.hosting.hostingStatusTone
import com.apoorvdarshan.verceltics.ui.hosting.lines
import com.apoorvdarshan.verceltics.ui.hosting.openHttpsLink
import com.apoorvdarshan.verceltics.ui.theme.Lines

@Composable
fun NetlifyRoute(
    viewModel: NetlifyViewModel,
    onBack: () -> Unit,
    searchRequestId: Int = 0,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val apiState by viewModel.apiWorkspace.state.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    var lastHandledSearchRequestId by rememberSaveable { mutableIntStateOf(searchRequestId) }
    var siteSearchFocusRequestId by rememberSaveable { mutableIntStateOf(0) }
    val routeBack = {
        if (!viewModel.handleBack()) onBack()
    }
    // Site details are Pro: close a site restored from saved state once access is locked.
    LaunchedEffect(proAccess.isConfirmedLocked, state.selectedSiteId) {
        if (proAccess.isConfirmedLocked && state.selectedSiteId != null) viewModel.closeSite()
    }
    // Full API is Pro too, and needs a live connection.
    LaunchedEffect(proAccess.isConfirmedLocked, apiState.isOpen, state.status) {
        if (apiState.isOpen && (proAccess.isConfirmedLocked || state.status == NetlifyConnectionStatus.DISCONNECTED)) {
            viewModel.closeApiWorkspace()
        }
    }
    DisposableEffect(viewModel) {
        viewModel.setRouteVisible(true)
        onDispose { viewModel.setRouteVisible(false) }
    }
    BackHandler(onBack = routeBack)
    LaunchedEffect(searchRequestId) {
        if (searchRequestId > 0 && searchRequestId != lastHandledSearchRequestId) {
            lastHandledSearchRequestId = searchRequestId
            viewModel.closeApiWorkspace()
            if (state.selectedSiteId != null) {
                viewModel.closeSite()
                withFrameNanos { }
            }
            siteSearchFocusRequestId += 1
        }
    }
    val openLink: (String) -> Unit = { url -> openHttpsLink(url) { uriHandler.openUri(it) } }
    if (apiState.isOpen && state.status == NetlifyConnectionStatus.CONNECTED) {
        ProviderApiWorkspace(
            controller = viewModel.apiWorkspace,
            onOpenLink = openLink,
            modifier = modifier,
        )
        return
    }

    NetlifyScreen(
        state = state,
        onBack = routeBack,
        onConnect = viewModel::connect,
        onRefresh = viewModel::refresh,
        onCancel = viewModel::cancelOperation,
        onOpenSite = { siteId -> proAccess.requestPro { viewModel.openSite(siteId) } },
        onRefreshSite = viewModel::refreshSelectedSite,
        onRequestDisconnect = viewModel::requestDisconnectConfirmation,
        onDismissDisconnect = viewModel::dismissDisconnectConfirmation,
        onConfirmDisconnect = viewModel::confirmDisconnect,
        searchFocusRequestId = siteSearchFocusRequestId,
        modifier = modifier,
        onOpenCompleteApi = { siteId -> proAccess.requestPro { viewModel.openApiWorkspace(siteId) } },
        // iOS gates provider links (dashboard, site and console) behind Pro like other tools.
        onOpenExternalLink = { url -> proAccess.requestPro { openLink(url) } },
        // Token help is needed before connecting, so it is never gated.
        onOpenCredentialsLink = { openLink(NetlifyLinks.CREDENTIALS_URL) },
        onRequestRedeploy = viewModel::requestRedeployConfirmation,
        onDismissRedeploy = viewModel::dismissRedeployConfirmation,
        onConfirmRedeploy = viewModel::confirmRedeploy,
        accountActions = NetlifyAccountActions(
            onSwitchAccount = viewModel::switchAccount,
            onAddAccount = viewModel::startAddingAccount,
            onCancelAddAccount = viewModel::cancelAddingAccount,
            onRequestRemoveAll = viewModel::requestRemoveAllConfirmation,
            onDismissRemoveAll = viewModel::dismissRemoveAllConfirmation,
            onConfirmRemoveAll = viewModel::confirmRemoveAll,
        ),
    )
}

/** Account menu callbacks for [NetlifyScreen] (iOS `ProviderAccountMenu`). */
class NetlifyAccountActions(
    val onSwitchAccount: (accountId: String) -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onCancelAddAccount: () -> Unit = {},
    val onRequestRemoveAll: () -> Unit = {},
    val onDismissRemoveAll: () -> Unit = {},
    val onConfirmRemoveAll: () -> Unit = {},
)

@Composable
fun NetlifyScreen(
    state: NetlifyUiState,
    onBack: () -> Unit,
    onConnect: (SecretValue) -> Unit,
    onRefresh: () -> Unit,
    onCancel: () -> Unit,
    onOpenSite: (String) -> Unit,
    onRefreshSite: () -> Unit,
    onRequestDisconnect: () -> Unit,
    onDismissDisconnect: () -> Unit,
    onConfirmDisconnect: () -> Unit,
    searchFocusRequestId: Int = 0,
    modifier: Modifier = Modifier,
    /** Pro-gated iOS "Complete API": the dashboard passes null, a site detail its id. */
    onOpenCompleteApi: (siteId: String?) -> Unit = {},
    /** Pro-gated provider links: the Netlify dashboard, a site's URL and its overview page. */
    onOpenExternalLink: (url: String) -> Unit = {},
    /** Ungated: Netlify's personal access token page, shown while connecting. */
    onOpenCredentialsLink: () -> Unit = {},
    onRequestRedeploy: () -> Unit = {},
    onDismissRedeploy: () -> Unit = {},
    onConfirmRedeploy: () -> Unit = {},
    accountActions: NetlifyAccountActions = NetlifyAccountActions(),
) {
    val haptic = LocalHapticFeedback.current
    val selectedSite = state.selectedSite
    if (state.showRedeployConfirmation && selectedSite != null) {
        // iOS: confirmationDialog("Redeploy <site>?") — "This sends a real write request to Netlify."
        ThemedAlertDialog(
            title = "Redeploy ${selectedSite.name}?",
            message = "This sends a real write request to Netlify.",
            confirmText = "Redeploy",
            dismissText = "Cancel",
            enabled = !state.isRedeploying,
            onConfirm = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onConfirmRedeploy()
            },
            onDismissRequest = onDismissRedeploy,
            testTag = "netlify.redeployDialog",
        )
    }
    ProviderAccountRemovalDialogs(
        providerName = "Netlify",
        currentAccountName = state.accounts.firstOrNull { it.isActive }?.displayName
            ?: state.dashboard?.account?.displayName
            ?: state.savedAccount?.displayName,
        showRemoveCurrent = state.showDisconnectConfirmation,
        showRemoveAll = state.showRemoveAllConfirmation,
        accountCount = state.accounts.size,
        enabled = state.operation != NetlifyOperation.DISCONNECTING,
        onConfirmRemoveCurrent = onConfirmDisconnect,
        onDismissRemoveCurrent = onDismissDisconnect,
        onConfirmRemoveAll = accountActions.onConfirmRemoveAll,
        onDismissRemoveAll = accountActions.onDismissRemoveAll,
        testTagPrefix = "netlify",
        removeCurrentMessage = "The encrypted personal token and saved Netlify inventory for this account are removed from this device only.",
    )

    val back: @Composable () -> Unit = { BackAction(onBack, testTag = "netlify.back") }
    val inSite = state.selectedSiteId != null && !state.showsConnectionForm
    val actions: @Composable RowScope.() -> Unit = {
        if (state.isConnected && !inSite && !state.showsConnectionForm) {
            ProviderAccountMenu(
                provider = netlifyProvider(),
                accounts = state.accounts,
                actions = ProviderAccountMenuActions(
                    onSwitchAccount = accountActions.onSwitchAccount,
                    onAddAccount = accountActions.onAddAccount,
                    onRemoveCurrent = onRequestDisconnect,
                    onRemoveAll = accountActions.onRequestRemoveAll,
                ),
                testTagPrefix = "netlify",
                enabled = !state.isBusy,
            )
        }
        RefreshOrCancelAction(
            isCancelable = state.operation == NetlifyOperation.CONNECTING || state.operation == NetlifyOperation.REFRESHING,
            isWorking = state.operation != null || state.isLoadingSite,
            canRefresh = state.isConnected && !state.showsConnectionForm,
            onRefresh = { if (state.selectedSiteId == null) onRefresh() else onRefreshSite() },
            onCancel = onCancel,
            refreshDescription = "Refresh Netlify",
            testTag = "netlify.refreshOrCancel",
        )
    }

    if (state.showsConnectionForm && state.status != NetlifyConnectionStatus.RESTORING) {
        Column(modifier.fillMaxSize().testTag("netlify.screen")) {
            AppToolbar(title = null, leading = back, trailing = actions)
            NetlifyConnectionForm(
                state = state,
                onConnect = onConnect,
                onCancel = onCancel,
                onOpenCredentialsLink = onOpenCredentialsLink,
                modifier = Modifier.weight(1f),
                onCancelAddAccount = accountActions.onCancelAddAccount,
            )
        }
        return
    }

    ProviderPage(
        title = if (!inSite) "Netlify" else selectedSite?.name ?: "Site details",
        modifier = modifier.testTag("netlify.screen"),
        navigation = back,
        actions = actions,
        titleTestTag = if (inSite) "netlify.siteTitle" else null,
    ) { metrics ->
        when {
            state.status == NetlifyConnectionStatus.RESTORING -> LoadingRail(
                rows = 5,
                modifier = Modifier.padding(horizontal = metrics.horizontalPadding),
                contentDescription = "Opening saved Netlify workspace",
            )
            state.status == NetlifyConnectionStatus.SAVED_UNAVAILABLE -> SavedAccountRecovery(
                provider = netlifyProvider(),
                accountName = state.savedAccount?.displayName,
                error = state.error,
                notice = state.notice,
                sidePadding = metrics.horizontalPadding,
                isBusy = state.isBusy,
                isRefreshing = state.operation == NetlifyOperation.REFRESHING,
                removeLabel = netlifyRemoveLabel(state),
                tag = "netlify",
                onRefresh = onRefresh,
                onDisconnect = onRequestDisconnect,
            )
            state.selectedSiteId != null -> NetlifySiteDetail(
                state = state,
                onOpenCompleteApi = { onOpenCompleteApi(state.selectedSiteId) },
                onOpenExternalLink = onOpenExternalLink,
                onRequestRedeploy = onRequestRedeploy,
                onRefreshSite = onRefreshSite,
            )
            else -> NetlifyDashboard(
                state = state,
                metrics = metrics,
                onOpenSite = onOpenSite,
                onOpenCompleteApi = { onOpenCompleteApi(null) },
                onOpenDashboard = { onOpenExternalLink(NetlifyLinks.DASHBOARD_URL) },
                onDisconnect = onRequestDisconnect,
                onRefresh = onRefresh,
                searchFocusRequestId = searchFocusRequestId,
            )
        }
    }
}

/** Netlify as a stop on the Hosting line. */
@Composable
fun NetlifyConnectionCard(
    state: NetlifyUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    position: RailPosition = RailPosition.ONLY,
) {
    val siteCount = state.dashboard?.loadedSiteCount
    ConnectionRow(
        provider = netlifyProvider(),
        summary = siteCount?.let { if (it == 1) "1 site" else "$it sites" }
            ?: state.savedAccount?.email ?: state.error ?: "Saved connection",
        problem = connectionProblem(
            isUnavailable = state.status == NetlifyConnectionStatus.SAVED_UNAVAILABLE,
            hasError = state.error != null,
            isPartial = state.dashboard?.isPartial == true || !state.dashboard?.warnings.isNullOrEmpty(),
        ),
        state = if (state.status == NetlifyConnectionStatus.RESTORING) "Restoring" else "Connected",
        onClick = onClick,
        testTag = "workspace.hosting.netlifyConnection",
        modifier = modifier,
        position = position,
    )
}

@Composable
private fun NetlifyConnectionForm(
    state: NetlifyUiState,
    onConnect: (SecretValue) -> Unit,
    onCancel: () -> Unit,
    onOpenCredentialsLink: () -> Unit,
    modifier: Modifier = Modifier,
    /** Shown while adding another account: returns to the active account's dashboard. */
    onCancelAddAccount: () -> Unit = {},
) {
    val isAddingAccount = state.isConnected && state.isAddingAccount
    val controller = remember { SecretFieldController() }
    var hasToken by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    DisposableEffect(Unit) { onDispose(controller::clear) }
    LaunchedEffect(state.status) {
        if (state.status == NetlifyConnectionStatus.CONNECTED) {
            controller.clear()
            hasToken = false
        }
    }
    fun submit() {
        val token = controller.consume() ?: run {
            localError = "Enter a Netlify personal access token."
            return
        }
        hasToken = false
        onConnect(token)
    }
    ConnectionFormPage(modifier.testTag("netlify.connectionForm")) {
        ConnectionFormHeader(
            provider = netlifyProvider(),
            title = if (isAddingAccount) "Add Netlify account" else "Connect Netlify",
            subtitle = netlifyProvider().description,
        )
        (localError ?: state.error)?.let { Banner(it, title = "Couldn’t connect", tone = StatusTone.DANGER, isAssertive = true) }
        state.notice?.let { Banner(it, tone = StatusTone.NEUTRAL) }
        ConnectionSteps(
            "How to connect",
            NETLIFY_CONNECT_STEPS,
            color = Lines.colors.lineHosting,
            modifier = Modifier.testTag("netlify.connectSteps"),
        )
        CredentialPageButton("Open Netlify credentials", onClick = onOpenCredentialsLink, testTag = "netlify.credentialLink")
        SecretField(
            controller = controller,
            label = "Personal access token",
            accessibilityLabel = "Netlify personal access token",
            testTag = "netlify.token",
            onPresenceChange = {
                hasToken = it
                localError = null
            },
            onDone = ::submit,
            enabled = state.operation != NetlifyOperation.CONNECTING,
        )
        if (state.operation == NetlifyOperation.CONNECTING) {
            ConnectingRow("Checking the token with Netlify", onCancel = onCancel, testTag = "netlify.cancel")
        } else {
            PrimaryButton(
                if (isAddingAccount) "Add account" else "Connect Netlify",
                enabled = hasToken,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    submit()
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "netlify.connect",
            )
            if (isAddingAccount) {
                SecondaryButton(
                    "Back to saved account",
                    onClick = onCancelAddAccount,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "netlify.cancelAddAccount",
                )
            }
        }
        ConnectionPrivacyNote(NETLIFY_CREDENTIAL_STORAGE_MESSAGE)
    }
}

@Composable
private fun NetlifyDashboard(
    state: NetlifyUiState,
    metrics: ProviderContentMetrics,
    onOpenSite: (String) -> Unit,
    onOpenCompleteApi: () -> Unit,
    onOpenDashboard: () -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    searchFocusRequestId: Int,
) {
    val dashboard = requireNotNull(state.dashboard)
    val items = remember(dashboard.sites) { dashboard.sites.map(NetlifySiteUi::toHostedItem) }
    HostDashboard(
        provider = netlifyProvider(),
        tag = "netlify",
        accountName = dashboard.account.displayName,
        avatarUrl = dashboard.account.avatarUrl,
        itemsTitle = "Sites",
        items = items,
        filter = { query -> if (query.isBlank()) items else dashboard.sites.filter { it.matches(query.trim()) }.map(NetlifySiteUi::toHostedItem) },
        isStale = dashboard.cacheState == NetlifyCacheState.CACHED_STALE,
        metrics = metrics,
        isRefreshing = state.operation == NetlifyOperation.REFRESHING,
        isBusy = state.operation != null,
        removeLabel = netlifyRemoveLabel(state),
        searchPlaceholder = "Search Netlify sites",
        searchFocusRequestId = searchFocusRequestId,
        onRefresh = onRefresh,
        onOpen = onOpenSite,
        onOpenDashboard = onOpenDashboard,
        onOpenCompleteApi = onOpenCompleteApi,
        onDisconnect = onDisconnect,
    ) {
        state.error?.let {
            item("error") {
                Banner(
                    it,
                    Modifier.padding(vertical = 8.dp),
                    title = "Couldn’t refresh Netlify",
                    tone = StatusTone.DANGER,
                    actionText = "Try again",
                    onAction = onRefresh,
                    isAssertive = true,
                )
            }
        }
        state.notice?.let { item("notice") { Banner(it, Modifier.padding(vertical = 8.dp), tone = StatusTone.NEUTRAL) } }
        if (dashboard.isPartial || dashboard.warnings.isNotEmpty()) {
            item("inventory-warning") {
                Banner(inventoryDisclosure(dashboard), Modifier.padding(vertical = 8.dp), title = "Some sites may be missing")
            }
        }
    }
}

private fun NetlifySiteUi.toHostedItem() = HostedItem(
    id = id,
    name = name,
    caption = subtitle?.takeIf(String::isNotBlank) ?: "Netlify site",
    status = status?.takeIf(String::isNotBlank),
    testTag = "netlify.site.$id",
)

private fun NetlifySiteUi.matches(query: String): Boolean =
    listOfNotNull(name, subtitle, url, status).any { it.contains(query, ignoreCase = true) }

@Composable
private fun netlifyProvider(): IntegrationProvider = remember { checkNotNull(IntegrationCatalog.provider("netlify")) }

private fun netlifyRemoveLabel(state: NetlifyUiState): String =
    if (state.accounts.size > 1) "Remove this account" else "Disconnect Netlify"

@Composable
private fun NetlifySiteDetail(
    state: NetlifyUiState,
    onOpenCompleteApi: () -> Unit,
    onOpenExternalLink: (String) -> Unit,
    onRequestRedeploy: () -> Unit,
    onRefreshSite: () -> Unit,
) {
    val site = state.selectedSite
    val workspace = state.selectedSiteWorkspace?.takeIf { it.siteId == state.selectedSiteId }
    val details = workspace?.details
    ProviderListPage("netlify.siteDetail", isRefreshing = state.isLoadingSite, onRefresh = onRefreshSite, spacing = 0.dp) { _ ->
        item("site-summary") {
            DetailHeader(
                site?.subtitle?.takeIf(String::isNotBlank) ?: "Netlify site",
                status = site?.status?.takeIf(String::isNotBlank),
                statusColor = site?.status?.let { hostingStatusTone(it).lines.color } ?: Lines.colors.success,
                statusTestTag = "netlify.siteStatus",
                actions = site?.let { { NetlifySiteActions(it, state.isRedeploying, onOpenExternalLink, onRequestRedeploy) } },
            )
        }
        notice("redeploy-success", state.redeployMessage, "Request accepted", StatusTone.HEALTHY, "netlify.redeploySuccess")
        notice("redeploy-error", state.redeployError, "Couldn’t redeploy", StatusTone.DANGER, "netlify.redeployError")
        notice("site-error", state.siteError, "Couldn’t load this site", StatusTone.DANGER)
        if (state.isLoadingSite && workspace == null) {
            item("loading") { LoadingRail(rows = 4, Modifier.padding(top = SectionGap), contentDescription = "Loading site deployments") }
        }
        if (details is NetlifyResourceUi.Unavailable) notice("details-unavailable", details.message, "Site settings didn’t load", StatusTone.WARNING)
        if (details is NetlifyResourceUi.Available) {
            details.value.publishedDeployment?.let { deployment ->
                item("published-deployment-heading") { SectionTitle("Published now", Modifier.padding(top = SectionGap)) }
                item("published-deployment") {
                    NetlifyDeploymentRow(deployment, RailPosition.ONLY, "netlify.publishedDeployment.${deployment.id}")
                }
            }
        }
        workspace?.let { loaded ->
            history("deploy", "Deployments", loaded.deployments, "No deployments yet.", NetlifyDeploymentUi::id) { deployment, position ->
                NetlifyDeploymentRow(deployment, position, "netlify.deploy.${deployment.id}")
            }
            history("build", "Builds", loaded.builds, "No builds yet.", NetlifyBuildUi::id) { build, position ->
                HostHistoryRow(
                    title = build.commitSha?.take(10) ?: "Build ${build.id.take(10)}",
                    status = when (build.isDone) {
                        true -> if (build.error == null) "Complete" else "Failed"
                        false -> "Building"
                        null -> "Unknown"
                    },
                    position = position,
                    testTag = "netlify.build.${build.id}",
                    note = build.error,
                    createdAtMillis = build.createdAtMillis,
                )
            }
        }
        if (details is NetlifyResourceUi.Available) {
            item("domains") {
                RowSection("Domains", Modifier.padding(top = 18.dp), count = details.value.domains.size) {
                    if (details.value.domains.isEmpty()) GroupNote(null, "This site has no domains.")
                    details.value.domains.forEach { ValueRow(it.kind.sentenceCase(), it.name) }
                }
            }
            item("build-controls") {
                val settings = details.value.buildControls?.let(::buildSettings).orEmpty()
                RowSection("Build settings", Modifier.padding(top = 18.dp)) {
                    if (settings.isEmpty()) GroupNote(null, "Netlify returned no build settings.")
                    settings.forEach { (label, value, isCode) -> ValueRow(label, value, isCode = isCode) }
                }
            }
        }
        item("complete-api") {
            CompleteApiEntryCard(onOpenCompleteApi, "netlify.siteCompleteApi", Modifier.padding(top = SectionGap), title = "Full Netlify API")
        }
    }
}

private fun LazyListScope.notice(key: String, message: String?, title: String, tone: StatusTone, testTag: String? = null) {
    if (message == null) return
    item(key) {
        Banner(message, Modifier.padding(top = 16.dp), title = title, tone = tone, testTag = testTag, isAssertive = tone == StatusTone.DANGER)
    }
}

private fun <T> LazyListScope.history(
    key: String,
    title: String,
    collection: NetlifyCollectionUi<T>,
    emptyText: String,
    id: (T) -> String,
    row: @Composable (T, RailPosition) -> Unit,
) {
    item("$key-heading") {
        SectionTitle(title, Modifier.padding(top = SectionGap), count = collection.items.size.takeIf { it > 0 }?.toString())
    }
    collection.warning?.let { item("$key-warning") { Banner(it, Modifier.padding(bottom = 8.dp)) } }
    if (collection.items.isEmpty()) {
        item("$key-empty") { SupportingText(emptyText) }
    } else {
        railItems(collection.items, key = { "$key-${id(it)}" }) { item, position, modifier -> Box(modifier) { row(item, position) } }
    }
}

@Composable
private fun NetlifyDeploymentRow(deployment: NetlifyDeploymentUi, position: RailPosition, testTag: String) = HostHistoryRow(
    title = deployment.title,
    status = deployment.status,
    position = position,
    testTag = testTag,
    commitMessage = deployment.commitMessage,
    branch = deployment.branch,
    createdAtMillis = deployment.createdAtMillis,
)

@Composable
private fun NetlifySiteActions(
    site: NetlifySiteUi,
    isRedeploying: Boolean,
    onOpenExternalLink: (String) -> Unit,
    onRequestRedeploy: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    fun act(action: () -> Unit) = {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        action()
    }
    ButtonPair(Modifier.widthIn(max = 560.dp)) { button ->
        site.url?.takeIf { it.startsWith("https://", ignoreCase = true) }?.let { url ->
            SecondaryButton("Open site", act { onOpenExternalLink(url) }, button, isCompact = true, testTag = "netlify.openSite")
        }
        SecondaryButton(
            "Dashboard",
            act { onOpenExternalLink(NetlifyLinks.siteDashboardUrl(site.name)) },
            button,
            isCompact = true,
            testTag = "netlify.openSiteDashboard",
        )
        SecondaryButton(
            "Redeploy",
            act(onRequestRedeploy),
            button,
            enabled = !isRedeploying,
            isBusy = isRedeploying,
            isCompact = true,
            testTag = "netlify.redeploy",
        )
    }
}

private data class BuildSetting(val label: String, val value: String, val isCode: Boolean = false)

private val gitProviders = mapOf("github" to "GitHub", "gitlab" to "GitLab", "bitbucket" to "Bitbucket")

private fun buildSettings(controls: NetlifyBuildControlsUi): List<BuildSetting> = listOfNotNull(
    BuildSetting("Builds", when (controls.buildsStopped) { true -> "Stopped"; false -> "On"; null -> "Unknown" }),
    controls.provider?.let { BuildSetting("Git provider", gitProviders[it.lowercase()] ?: it) },
    controls.repositoryUrl?.let { BuildSetting("Repository", it) },
    controls.repositoryPath?.let { BuildSetting("Repository path", it, isCode = true) },
    controls.repositoryBranch?.let { BuildSetting("Production branch", it) },
    controls.allowedBranches.takeIf { it.isNotEmpty() }?.let { BuildSetting("Allowed branches", it.joinToString(", ")) },
    controls.baseDirectory?.let { BuildSetting("Base directory", it, isCode = true) },
    controls.publishDirectory?.let { BuildSetting("Publish directory", it, isCode = true) },
    controls.functionsDirectory?.let { BuildSetting("Functions directory", it, isCode = true) },
    controls.buildCommand?.let { BuildSetting("Build command", it, isCode = true) },
)

private fun inventoryDisclosure(dashboard: NetlifyDashboardUi): String = buildList {
    addAll(dashboard.warnings)
    if (!dashboard.providerInventoryComplete && dashboard.warnings.isEmpty()) {
        add("Netlify returned a partial site inventory.")
    }
}.joinToString(" ")

// region iOS copy (AccountProvider.netlify / HostingProviderCredentialView)

internal val NETLIFY_CONNECT_STEPS: List<String> = listOf(
    "Open Netlify’s token or API key page",
    "Create a token with the access you want Verceltics to use",
    "Paste the token below and connect",
)

internal const val NETLIFY_CREDENTIAL_STORAGE_MESSAGE: String =
    "Credentials are encrypted and stay on this device. Verceltics sends them only to Netlify’s official API."

// endregion
