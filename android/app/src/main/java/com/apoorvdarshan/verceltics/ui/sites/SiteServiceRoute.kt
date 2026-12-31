package com.apoorvdarshan.verceltics.ui.sites

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.sites.SiteProvider
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.RefreshOrCancelAction
import com.apoorvdarshan.verceltics.ui.components.focusSearch
import com.apoorvdarshan.verceltics.ui.components.lines.AccountRow
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.DotRailRow
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.ExternalLinkIcon
import com.apoorvdarshan.verceltics.ui.components.lines.LinesPage
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.MetricTrio
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RailTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.pressableRow
import com.apoorvdarshan.verceltics.ui.components.lines.quietTitle
import com.apoorvdarshan.verceltics.ui.components.lines.railItems
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.time.LocalDate

/** Every callback the site-service screens can raise; defaults keep previews and tests short. */
class SiteServiceScreenActions(
    val onBack: () -> Unit = {},
    val onConnect: (SiteServiceConnectionInputUi) -> Unit = {},
    val onConnectGoogle: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onSearchChange: (String) -> Unit = {},
    val onOpenDetail: (resourceId: String?) -> Unit = {},
    val onOpenExternal: (url: String) -> Unit = {},
    val onOpenCredentialPage: (url: String) -> Unit = {},
    val onRequestDisconnect: () -> Unit = {},
    val onDismissDisconnect: () -> Unit = {},
    val onConfirmDisconnect: () -> Unit = {},
    val onSwitchAccount: (accountId: String) -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onCancelAddAccount: () -> Unit = {},
    val onRequestRemoveAll: () -> Unit = {},
    val onDismissRemoveAll: () -> Unit = {},
    val onConfirmRemoveAll: () -> Unit = {},
    val onCloseDetail: () -> Unit = {},
    val onRefreshDetail: () -> Unit = {},
    val onSelectResource: (String) -> Unit = {},
    val onSelectRange: (SiteDetailRangePresetUi) -> Unit = {},
    val onCustomRange: (LocalDate, LocalDate) -> Unit = { _, _ -> },
    val onClarityDays: (Int) -> Unit = {},
    val onToggleClarityDimension: (String) -> Unit = {},
    val onShowRawResponses: (Boolean) -> Unit = {},
)

/**
 * Full route for one site service: connect form, overview with resources and search, refresh,
 * cached/offline states, confirmed disconnect, and the Pro-gated detail workspace.
 */
@Composable
fun SiteServiceRoute(
    viewModel: SiteServicesViewModel,
    providerId: String,
    onBack: () -> Unit,
    searchRequestId: Int = 0,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    var lastHandledSearchRequestId by rememberSaveable(providerId) { mutableIntStateOf(searchRequestId) }
    var searchFocusRequestId by rememberSaveable(providerId) { mutableIntStateOf(0) }
    val detailOpen = state.detail?.providerId == providerId

    DisposableEffect(viewModel, providerId) {
        viewModel.setActiveRoute(providerId)
        onDispose { if (viewModel.uiState.value.activeProviderId == providerId) viewModel.setActiveRoute(null) }
    }
    BackHandler {
        if (!viewModel.handleBack()) onBack()
    }
    // Detail workspaces are Pro: close one restored from saved state once access is locked.
    LaunchedEffect(proAccess.isConfirmedLocked, detailOpen) {
        if (proAccess.isConfirmedLocked && detailOpen) viewModel.closeDetail()
    }
    LaunchedEffect(searchRequestId) {
        if (searchRequestId > 0 && searchRequestId != lastHandledSearchRequestId) {
            lastHandledSearchRequestId = searchRequestId
            if (viewModel.uiState.value.detail?.providerId == providerId) {
                viewModel.closeDetail()
                withFrameNanos { }
            }
            searchFocusRequestId += 1
        }
    }
    fun openExternal(url: String) {
        if (!SiteServiceCopy.isHttpsUrl(url)) return
        runCatching { uriHandler.openUri(url) }
    }
    SiteServiceScreen(
        state = state,
        providerId = providerId,
        actions = SiteServiceScreenActions(
            onBack = { if (!viewModel.handleBack()) onBack() },
            onConnect = { input -> viewModel.connect(providerId, input) },
            onConnectGoogle = { viewModel.connectGoogle(providerId) },
            onRefresh = { viewModel.refresh(providerId) },
            onCancel = { viewModel.cancelOperation(providerId) },
            onSearchChange = viewModel::updateResourceSearch,
            onOpenDetail = { resourceId -> proAccess.requestPro { viewModel.openDetail(providerId, resourceId) } },
            onOpenExternal = { url -> proAccess.requestPro { openExternal(url) } },
            onOpenCredentialPage = ::openExternal,
            onRequestDisconnect = { viewModel.requestDisconnectConfirmation(providerId) },
            onDismissDisconnect = { viewModel.dismissDisconnectConfirmation(providerId) },
            onConfirmDisconnect = { viewModel.confirmDisconnect(providerId) },
            onSwitchAccount = { accountId -> viewModel.switchAccount(providerId, accountId) },
            onAddAccount = { viewModel.startAddingAccount(providerId) },
            onCancelAddAccount = { viewModel.cancelAddingAccount(providerId) },
            onRequestRemoveAll = { viewModel.requestRemoveAllConfirmation(providerId) },
            onDismissRemoveAll = { viewModel.dismissRemoveAllConfirmation(providerId) },
            onConfirmRemoveAll = { viewModel.confirmRemoveAll(providerId) },
            onCloseDetail = viewModel::closeDetail,
            onRefreshDetail = viewModel::refreshDetail,
            onSelectResource = viewModel::selectDetailResource,
            onSelectRange = viewModel::selectDetailRange,
            onCustomRange = { start, end -> viewModel.setCustomDetailRange(start, end) },
            onClarityDays = viewModel::setClarityDays,
            onToggleClarityDimension = viewModel::toggleClarityDimension,
            onShowRawResponses = viewModel::showRawResponses,
        ),
        searchFocusRequestId = searchFocusRequestId,
        modifier = modifier,
    )
}

@Composable
fun SiteServiceScreen(
    state: SiteServicesUiState,
    providerId: String,
    actions: SiteServiceScreenActions,
    modifier: Modifier = Modifier,
    searchFocusRequestId: Int = 0,
) {
    val service = state.service(providerId)
    val provider = remember(providerId) { siteCatalogProvider(providerId) }
    val detail = state.detail?.takeIf {
        it.providerId == providerId && service.dashboard != null && !service.isAddingAccount
    }
    val usesGoogle = SiteProvider.fromId(providerId)?.usesGoogleOAuth == true

    if (service.showDisconnectConfirmation) {
        SiteAccountRemovalDialog(
            removal = SiteAccountRemoval.CURRENT,
            serviceName = provider.displayName,
            accountTitle = service.accounts.active?.title ?: service.savedAccountName,
            credentialNoun = if (usesGoogle) "Google credential" else "credential",
            enabled = service.operation != SiteServiceOperation.DISCONNECTING,
            onConfirm = actions.onConfirmDisconnect,
            onDismiss = actions.onDismissDisconnect,
            testTag = "siteService.disconnectDialog",
        )
    }
    if (service.showRemoveAllConfirmation) {
        SiteAccountRemovalDialog(
            removal = SiteAccountRemoval.ALL,
            serviceName = provider.displayName,
            accountTitle = null,
            credentialNoun = if (usesGoogle) "Google credential" else "credential",
            enabled = service.operation != SiteServiceOperation.DISCONNECTING,
            onConfirm = actions.onConfirmRemoveAll,
            onDismiss = actions.onDismissRemoveAll,
            testTag = "siteService.removeAllDialog",
        )
    }

    val back: @Composable () -> Unit = { BackAction(actions.onBack, testTag = "siteService.back") }
    val trailing: @Composable RowScope.() -> Unit = {
        if (service.isConnected && !service.isAddingAccount && detail == null) {
            SiteAccountMenu(
                provider = provider,
                accounts = service.accounts.takeIf { it.accounts.isNotEmpty() } ?: fallbackAccounts(service),
                addLabel = SiteServiceCopy.addAccountLabel(providerId),
                onSwitch = actions.onSwitchAccount,
                onAdd = actions.onAddAccount,
                onRemoveCurrent = actions.onRequestDisconnect,
                onRemoveAll = actions.onRequestRemoveAll,
                testTagPrefix = "siteService",
                enabled = service.operation == null || service.operation == SiteServiceOperation.REFRESHING,
            )
        }
        RefreshOrCancelAction(
            isCancelable = service.operation == SiteServiceOperation.CONNECTING ||
                service.operation == SiteServiceOperation.AUTHORIZING ||
                service.operation == SiteServiceOperation.REFRESHING,
            isWorking = service.isBusy || (detail != null && (detail.isLoading || detail.isRefreshing)),
            canRefresh = service.isConnected && !service.isAddingAccount,
            onRefresh = if (detail != null) actions.onRefreshDetail else actions.onRefresh,
            onCancel = actions.onCancel,
            refreshDescription = "Refresh ${provider.displayName}",
            testTag = "siteService.refreshOrCancel",
        )
    }

    if (service.showsConnectForm && service.status != SiteServiceConnectionStatus.RESTORING) {
        Column(modifier.fillMaxSize().testTag("siteService.screen")) {
            AppToolbar(title = null, leading = back, trailing = trailing)
            SiteServiceConnectionForm(service, state.googleOAuthReadiness, providerId, actions, Modifier.weight(1f))
        }
        return
    }

    val resource = detail?.let { open -> service.dashboard?.resources?.firstOrNull { it.id == open.resourceId } }
    val showsRaw = detail?.showRawResponses == true
    BoxWithConstraints(modifier.fillMaxSize().testTag("siteService.screen")) {
        val sidePadding = SiteLayout.horizontalPadding(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth)
        // Keyed so every page opens with its title unfolded.
        key(detail != null, showsRaw) {
            LinesPage(
                title = when {
                    showsRaw -> "API response"
                    detail != null -> detail.payload?.title ?: resource?.name ?: service.dashboard?.accountName ?: provider.displayName
                    else -> provider.displayName
                },
                navigation = back,
                actions = trailing,
                horizontalPadding = sidePadding,
            ) {
                SiteServicePage(state, service, detail, providerId, actions, searchFocusRequestId, sidePadding)
            }
        }
    }
}

@Composable
private fun SiteServicePage(
    state: SiteServicesUiState,
    service: SiteServiceState,
    detail: SiteServiceDetailState?,
    providerId: String,
    actions: SiteServiceScreenActions,
    searchFocusRequestId: Int,
    sidePadding: Dp,
) {
    val isRefreshing = service.operation == SiteServiceOperation.REFRESHING
    when {
        service.status == SiteServiceConnectionStatus.RESTORING -> LoadingRail(
            rows = 4,
            contentDescription = "Opening saved ${siteCatalogProvider(providerId).displayName}",
            modifier = Modifier.padding(horizontal = sidePadding).testTag("siteService.restoring"),
        )
        detail?.showRawResponses == true && detail.payload != null -> RawFieldExplorer(
            responses = detail.payload.rawResponses,
            intro = "Secrets are removed. Everything else the service returned is here.",
            sidePadding = sidePadding,
            testTag = "siteService.raw",
        )
        detail != null -> AppPullToRefresh(
            isRefreshing = detail.isLoading || detail.isRefreshing,
            onRefresh = actions.onRefreshDetail,
            modifier = Modifier.fillMaxSize(),
            testTag = "siteService.detail.pullToRefresh",
        ) {
            SiteServiceDetailContent(service, detail, providerId, actions, Modifier.fillMaxSize())
        }
        else -> AppPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = actions.onRefresh,
            enabled = service.operation == null || isRefreshing,
            modifier = Modifier.fillMaxSize(),
            testTag = if (service.dashboard != null) "siteService.pullToRefresh" else "siteService.recovery.pullToRefresh",
        ) {
            if (service.dashboard != null) {
                SiteServiceOverview(service, service.dashboard, state.resourceSearch, providerId, actions, searchFocusRequestId)
            } else {
                SavedServiceRecovery(service, providerId, actions, sidePadding)
            }
        }
    }
}

/** Accounts for the menu when only a dashboard is known (fixtures and restores without an index). */
private fun fallbackAccounts(service: SiteServiceState): SiteAccountsUi {
    val dashboard = service.dashboard
    val id = dashboard?.accountId ?: "current"
    val title = dashboard?.accountName ?: service.savedAccountName ?: return SiteAccountsUi.EMPTY
    return SiteAccountsUi(listOf(SiteAccountOptionUi(id, title, dashboard?.accountDetail)), id)
}

// MARK: - Overview

/**
 * The service's headline numbers, then its sites or monitors as stops on the account's line.
 * Regular windows put rows side by side; expanded ones move the numbers into a pane beside them.
 */
@Composable
private fun SiteServiceOverview(
    service: SiteServiceState,
    dashboard: SiteServiceDashboardUi,
    search: String,
    providerId: String,
    actions: SiteServiceScreenActions,
    searchFocusRequestId: Int,
) {
    val haptic = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    var lastHandledFocus by rememberSaveable(providerId) { mutableIntStateOf(0) }
    val resources = remember(dashboard.resources, search, providerId) {
        SiteServiceFormat.filteredResources(providerId, dashboard.resources, search)
    }
    LaunchedEffect(searchFocusRequestId) {
        if (searchFocusRequestId > 0 && searchFocusRequestId != lastHandledFocus) {
            lastHandledFocus = searchFocusRequestId
            listState.focusSearch(focusRequester, keyboard)
        }
    }
    val openDetail: (String?) -> Unit = { resourceId ->
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        actions.onOpenDetail(resourceId)
    }
    // One site needs no search, unless the app-wide Search action asked for it.
    val showsSearch = dashboard.resources.size > 1 || search.isNotEmpty() || searchFocusRequestId > 0
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val spacing = 28.dp
        val contentWidth = SiteLayout.contentWidth(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth)
        if (SiteWidthClass.of(maxWidth) == SiteWidthClass.EXPANDED) {
            val listWidth = contentWidth - SiteLayout.SidePaneWidth - spacing
            val columns = SiteLayout.columns(maxWidth, listWidth, minimum = 310.dp, spacing = spacing, maximumColumns = 3)
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = SiteLayout.horizontalPadding(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth)),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                LazyColumn(
                    modifier = Modifier.width(SiteLayout.SidePaneWidth).fillMaxHeight().testTag("siteService.overview.summaryPane"),
                    contentPadding = PaddingValues(bottom = 40.dp),
                ) {
                    summaryItems(service, dashboard, providerId, actions)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("siteService.overview"),
                    contentPadding = PaddingValues(bottom = 40.dp),
                ) {
                    resourceItems(service, dashboard, resources, search, providerId, actions, openDetail, focusRequester, showsSearch, columns)
                }
            }
        } else {
            val columns = SiteLayout.columns(maxWidth, contentWidth, minimum = 310.dp, spacing = spacing, maximumColumns = 3)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().testTag("siteService.overview"),
                contentPadding = SiteLayout.padding(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth, top = 0.dp, bottom = 40.dp),
            ) {
                summaryItems(service, dashboard, providerId, actions)
                resourceItems(service, dashboard, resources, search, providerId, actions, openDetail, focusRequester, showsSearch, columns)
            }
        }
    }
}

private fun LazyListScope.summaryItems(
    service: SiteServiceState,
    dashboard: SiteServiceDashboardUi,
    providerId: String,
    actions: SiteServiceScreenActions,
) {
    service.error?.let { message ->
        item("error") {
            Banner(
                message,
                modifier = Modifier.padding(bottom = 16.dp),
                title = "Couldn’t refresh ${siteCatalogProvider(providerId).displayName}",
                actionText = "Try again",
                onAction = actions.onRefresh,
                actionEnabled = !service.isBusy,
                isAssertive = true,
                testTag = "siteService.refreshError",
            )
        }
    }
    service.notice?.let { message -> item("notice") { Banner(message, Modifier.padding(bottom = 16.dp), tone = StatusTone.NEUTRAL) } }
    if (dashboard.warnings.isNotEmpty()) {
        item("warnings") {
            Banner(
                dashboard.warnings.take(3).joinToString("\n"),
                modifier = Modifier.padding(bottom = 16.dp),
                title = "Some data is missing",
                testTag = "siteService.warnings",
            )
        }
    }
    val metrics = SiteServiceFormat.headlineMetrics(dashboard, limit = 3)
    if (metrics.isNotEmpty()) {
        item("metrics") {
            MetricTrio(
                metrics.map { Metric(it.label.quietTitle(), SiteServiceFormat.metric(it)) },
                modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
            )
        }
    }
}

private fun LazyListScope.resourceItems(
    service: SiteServiceState,
    dashboard: SiteServiceDashboardUi,
    resources: List<SiteResourceUi>,
    search: String,
    providerId: String,
    actions: SiteServiceScreenActions,
    onOpen: (String?) -> Unit,
    focusRequester: FocusRequester,
    showsSearch: Boolean,
    columns: Int,
) {
    val provider = siteCatalogProvider(providerId)
    val plural = SiteServiceCopy.resourceNoun(providerId, 2).lowercase()
    if (showsSearch) {
        item("search") {
            val keyboard = LocalSoftwareKeyboardController.current
            ControlSearchField(
                value = search,
                onValueChange = actions.onSearchChange,
                placeholder = "Search $plural",
                focusRequester = focusRequester,
                onSearch = { keyboard?.hide() },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
                testTag = "siteService.search",
            )
        }
    }
    item("summary") {
        AccountRow(
            title = SiteServiceCopy.accountName(dashboard, provider) ?: dashboard.accountDetail ?: provider.displayName,
            summary = dashboard.accountDetail?.takeIf { SiteServiceCopy.accountName(dashboard, provider) != null }
                ?: SiteServiceCopy.resourceCount(providerId, dashboard.loadedResourceCount),
            position = RailPosition.of(hasLineAbove = false, hasLineBelow = resources.isNotEmpty()),
            lineColor = Lines.colors.lineSites,
            modifier = Modifier
                .testTag("siteService.summary")
                .pressableRow(onClickLabel = "Open the ${provider.displayName} report") { onOpen(null) },
        ) { ProviderLogo(provider, Modifier.size(22.dp)) }
    }
    if (resources.isEmpty()) {
        item("empty") {
            EmptyState(
                title = if (search.isBlank()) "No $plural yet" else "No matches",
                message = if (search.isBlank()) "${provider.displayName} returned nothing for this account." else "Nothing matches “$search”.",
                actionText = if (search.isBlank()) "Refresh" else "Clear search",
                onAction = { if (search.isBlank()) actions.onRefresh() else actions.onSearchChange("") },
                testTag = "siteService.empty",
            )
        }
    } else {
        railItems(resources, { "resource-${it.id}" }, columns, startsAbove = true) { resource, position, modifier ->
            ResourceRow(resource, position, modifier) { onOpen(resource.id) }
        }
    }
    if (dashboard.resourcesTruncatedForDisplay) {
        item("truncated") {
            SupportingText(
                "Showing ${dashboard.resources.size} of ${dashboard.loadedResourceCount} $plural. Search to find the rest.",
                modifier = Modifier.padding(top = 8.dp),
                maxLines = 3,
            )
        }
    }
    item("footer") {
        val haptic = LocalHapticFeedback.current
        Column(Modifier.padding(top = 24.dp)) {
            SecondaryButton(
                "Open ${provider.displayName}",
                onClick = { actions.onOpenExternal(SiteServiceCopy.providerDashboardUrl(providerId)) },
                testTag = "siteService.openProvider",
                trailing = { ExternalLinkIcon(tint = Lines.colors.textSecondary) },
            )
            TextAction(
                if (service.accounts.hasMultiple) "Remove this account" else "Disconnect ${provider.displayName}",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Reject)
                    actions.onRequestDisconnect()
                },
                enabled = !service.isBusy,
                color = Lines.colors.danger,
                testTag = "siteService.disconnect",
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                when (dashboard.cacheState) {
                    SiteServiceCacheState.LIVE -> "Updated "
                    SiteServiceCacheState.CACHED_FRESH -> "Saved copy from "
                    SiteServiceCacheState.CACHED_STALE -> "Older saved copy from "
                } + formatSiteTimestamp(dashboard.fetchedAtMillis),
                modifier = Modifier.padding(top = 4.dp),
                style = Lines.type.small,
                color = Lines.colors.textTertiary,
            )
        }
    }
}

@Composable
private fun ResourceRow(resource: SiteResourceUi, position: RailPosition, modifier: Modifier, onClick: () -> Unit) {
    DotRailRow(
        position = position,
        lineColor = Lines.colors.lineSites,
        modifier = modifier
            .testTag("siteService.resource.${resource.id}")
            .pressableRow(onClickLabel = "Open ${resource.name}", onClick = onClick),
    ) {
        RailTitle(resource.name)
        val problem = resource.status?.let { it to SiteServiceFormat.tone(it).statusTone }
            ?.takeIf { (_, tone) -> tone == StatusTone.WARNING || tone == StatusTone.DANGER }
        val address = resource.subtitle?.takeIf { it.startsWith("https://") }?.removePrefix("https://")?.trimEnd('/')
        if (address != null && address != resource.name) SupportingText(address)
        if (resource.metrics.isNotEmpty()) SupportingText(SiteServiceFormat.metricsLine(resource.metrics.take(2)), maxLines = 2)
        problem?.let { (status, tone) -> StatusText(status, tone, Modifier.padding(top = 5.dp)) }
    }
}

@Composable
private fun SavedServiceRecovery(service: SiteServiceState, providerId: String, actions: SiteServiceScreenActions, sidePadding: Dp) {
    val provider = siteCatalogProvider(providerId)
    val isRefreshing = service.operation == SiteServiceOperation.REFRESHING
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("siteService.savedUnavailable")
            .padding(start = sidePadding, end = sidePadding, bottom = 32.dp)
            .widthIn(max = 560.dp),
    ) {
        AccountRow(
            title = service.savedAccountName ?: "Saved ${provider.displayName} account",
            summary = "Saved on this device, but not loading",
            position = RailPosition.ONLY,
            lineColor = Lines.colors.lineSites,
        ) { ProviderLogo(provider, Modifier.size(22.dp)) }
        service.error?.let {
            Banner(it, Modifier.padding(top = 10.dp), title = "Couldn’t load ${provider.displayName}", tone = StatusTone.DANGER, isAssertive = true)
        }
        service.notice?.let { Banner(it, Modifier.padding(top = 12.dp), tone = StatusTone.NEUTRAL) }
        PrimaryButton(
            if (isRefreshing) "Trying again" else "Try again",
            onClick = actions.onRefresh,
            enabled = !service.isBusy,
            isBusy = isRefreshing,
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
            testTag = "siteService.recovery.refresh",
        )
        SecondaryButton(
            if (service.accounts.hasMultiple) "Remove this account" else "Disconnect ${provider.displayName}",
            onClick = actions.onRequestDisconnect,
            enabled = !service.isBusy,
            isDestructive = true,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            testTag = "siteService.disconnect",
        )
    }
}

/** Opens a resource's own HTTPS page when it has one, else the provider dashboard. */
internal fun externalUrl(providerId: String, resource: SiteResourceUi?): String =
    resource?.url?.takeIf(SiteServiceCopy::isHttpsUrl) ?: SiteServiceCopy.providerDashboardUrl(providerId)
