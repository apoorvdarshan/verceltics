package com.apoorvdarshan.verceltics.ui.searchconsole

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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormHeader
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormPage
import com.apoorvdarshan.verceltics.ui.components.ConnectionPrivacyNote
import com.apoorvdarshan.verceltics.ui.components.ConnectionRow
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.RefreshOrCancelAction
import com.apoorvdarshan.verceltics.ui.components.SheetFrame
import com.apoorvdarshan.verceltics.ui.components.connectionProblem
import com.apoorvdarshan.verceltics.ui.components.focusSearch
import com.apoorvdarshan.verceltics.ui.components.lines.AccountRow
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.DotRailRow
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.LinesPage
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.MetricTrio
import com.apoorvdarshan.verceltics.ui.components.lines.PlaceholderBar
import com.apoorvdarshan.verceltics.ui.components.lines.PointRail
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RailTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.breathing
import com.apoorvdarshan.verceltics.ui.components.lines.metricColor
import com.apoorvdarshan.verceltics.ui.components.lines.pressableRow
import com.apoorvdarshan.verceltics.ui.components.lines.railItems
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountMenu
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountOptionUi
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountRemoval
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountRemovalDialog
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountsUi
import com.apoorvdarshan.verceltics.ui.sites.SiteLayout
import com.apoorvdarshan.verceltics.ui.sites.SiteWidthClass
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Search Console as a stop on the Sites line. */
@Composable
fun SearchConsoleConnectionCard(
    state: SearchConsoleUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    position: RailPosition = RailPosition.ONLY,
) {
    val provider = remember { searchConsoleProvider() }
    val dashboard = state.dashboard
    val cacheDescription = when (dashboard?.cacheState) {
        SearchConsoleCacheState.LIVE -> "live data"
        SearchConsoleCacheState.CACHED_FRESH -> "recent saved data"
        SearchConsoleCacheState.CACHED_STALE -> "stale saved data"
        null -> when (state.status) {
            SearchConsoleConnectionStatus.SAVED_UNAVAILABLE -> "saved connection needs attention"
            SearchConsoleConnectionStatus.RESTORING -> "checking saved connection"
            SearchConsoleConnectionStatus.DISCONNECTED -> "no saved connection"
            SearchConsoleConnectionStatus.CONNECTED -> "connection data unavailable"
        }
    }
    ConnectionRow(
        provider = provider,
        summary = dashboard?.loadedPropertyCount?.let { if (it == 1) "1 property" else "$it properties" }
            ?: state.savedAccount?.displayName ?: state.error ?: when (state.status) {
                SearchConsoleConnectionStatus.SAVED_UNAVAILABLE -> "Open to recover this connection"
                SearchConsoleConnectionStatus.RESTORING -> "Checking saved connection"
                SearchConsoleConnectionStatus.DISCONNECTED -> "Not connected"
                SearchConsoleConnectionStatus.CONNECTED -> "Open Search Console"
            },
        problem = connectionProblem(
            isUnavailable = state.status == SearchConsoleConnectionStatus.SAVED_UNAVAILABLE,
            hasError = state.error != null,
            isPartial = dashboard?.isPartial == true || !dashboard?.warnings.isNullOrEmpty(),
            isStale = dashboard?.cacheState == SearchConsoleCacheState.CACHED_STALE,
        ),
        state = "${searchConsoleConnectionCardStatus(state)}, $cacheDescription",
        onClick = onClick,
        testTag = "workspace.sites.searchConsoleConnection",
        modifier = modifier,
        position = position,
    )
}

internal fun searchConsoleConnectionCardStatus(state: SearchConsoleUiState): String =
    when (state.status) {
        SearchConsoleConnectionStatus.CONNECTED -> if (
            state.error != null ||
            state.dashboard == null ||
            state.dashboard.isPartial ||
            state.dashboard.warnings.isNotEmpty() ||
            state.dashboard.cacheState == SearchConsoleCacheState.CACHED_STALE
        ) {
            "Attention"
        } else {
            "Connected"
        }
        SearchConsoleConnectionStatus.SAVED_UNAVAILABLE -> "Attention"
        SearchConsoleConnectionStatus.RESTORING -> "Restoring"
        SearchConsoleConnectionStatus.DISCONNECTED -> "Disconnected"
    }

/** On-page performance controls (iOS chips, menus and column headers). */
class SearchConsolePerformanceActions(
    val onSelectDatePreset: (SearchConsoleDatePresetUi) -> Unit = {},
    val onSelectSearchType: (SearchConsoleSearchTypeUi) -> Unit = {},
    val onSelectDimension: (SearchConsoleDimensionUi) -> Unit = {},
    val onToggleDimension: (SearchConsoleDimensionUi) -> Unit = {},
    val onSelectDataState: (SearchConsoleDataStateUi) -> Unit = {},
    val onSelectAggregation: (SearchConsoleAggregationUi) -> Unit = {},
    val onApplyFilters: (List<SearchConsoleFilterUi>) -> Unit = {},
    val onRemoveFilter: (Int) -> Unit = {},
    val onToggleSort: (SearchConsoleSortFieldUi) -> Unit = {},
)

@Composable
fun SearchConsoleRoute(
    viewModel: SearchConsoleViewModel,
    onBack: () -> Unit,
    searchRequestId: Int = 0,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val routeBack = {
        if (!viewModel.handleBack()) onBack()
    }
    DisposableEffect(viewModel) {
        viewModel.setRouteVisible(true)
        onDispose { viewModel.setRouteVisible(false) }
    }
    LaunchedEffect(searchRequestId) {
        viewModel.handleSearchRequest(searchRequestId)
    }
    // Property reports are Pro: close a property restored from saved state once access is locked.
    LaunchedEffect(proAccess.isConfirmedLocked, state.selectedPropertyUrl) {
        if (proAccess.isConfirmedLocked && state.selectedPropertyUrl != null) viewModel.closeProperty()
    }
    BackHandler(onBack = routeBack)
    val performanceActions = remember(viewModel) {
        SearchConsolePerformanceActions(
            onSelectDatePreset = viewModel::selectDatePreset,
            onSelectSearchType = viewModel::selectSearchType,
            onSelectDimension = viewModel::selectBreakdownDimension,
            onToggleDimension = viewModel::toggleBreakdownDimension,
            onSelectDataState = viewModel::selectDataState,
            onSelectAggregation = viewModel::selectAggregation,
            onApplyFilters = viewModel::applyPerformanceFilters,
            onRemoveFilter = viewModel::removePerformanceFilter,
            onToggleSort = viewModel::toggleBreakdownSort,
        )
    }
    SearchConsoleScreen(
        state = state,
        onBack = routeBack,
        onConnect = viewModel::connect,
        onRefresh = viewModel::refresh,
        onCancel = viewModel::cancelOperation,
        onSearchChange = viewModel::updatePropertySearch,
        onOpenProperty = { siteUrl -> proAccess.requestPro { viewModel.openProperty(siteUrl) } },
        onRequestPropertySwitcher = viewModel::requestPropertySwitcher,
        onDismissPropertySwitcher = viewModel::dismissPropertySwitcher,
        onPropertySearchFocused = viewModel::acknowledgePropertySearchFocus,
        onRefreshProperty = viewModel::refreshSelectedProperty,
        onSelectSection = viewModel::selectSection,
        onPerformanceQueryChange = viewModel::applyPerformanceQuery,
        onSelectPerformanceMetric = viewModel::selectPerformanceMetric,
        onPreviousPerformancePage = viewModel::previousPerformancePage,
        onNextPerformancePage = viewModel::nextPerformancePage,
        onInspectionUrlChange = viewModel::updateInspectionUrl,
        onInspect = viewModel::inspectUrl,
        onRequestDisconnect = viewModel::requestDisconnectConfirmation,
        onDismissDisconnect = viewModel::dismissDisconnectConfirmation,
        onConfirmDisconnect = viewModel::confirmDisconnect,
        performanceActions = performanceActions,
        onRetryPropertySummaries = viewModel::retryPropertySummaries,
        onSwitchAccount = viewModel::switchAccount,
        onAddAccount = viewModel::startAddingAccount,
        onCancelAddAccount = viewModel::cancelAddingAccount,
        onRequestRemoveAll = viewModel::requestRemoveAllConfirmation,
        onDismissRemoveAll = viewModel::dismissRemoveAllConfirmation,
        onConfirmRemoveAll = viewModel::confirmRemoveAll,
        modifier = modifier,
    )
}

@Composable
fun SearchConsoleScreen(
    state: SearchConsoleUiState,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onCancel: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenProperty: (String) -> Unit,
    onRequestPropertySwitcher: () -> Unit = {},
    onDismissPropertySwitcher: () -> Unit = {},
    onPropertySearchFocused: () -> Unit = {},
    onRefreshProperty: () -> Unit,
    onSelectSection: (SearchConsoleDetailSection) -> Unit,
    onPerformanceQueryChange: (SearchConsolePerformanceQueryUi) -> Unit = {},
    onSelectPerformanceMetric: (SearchConsoleMetricUi) -> Unit = {},
    onPreviousPerformancePage: () -> Unit = {},
    onNextPerformancePage: () -> Unit = {},
    onInspectionUrlChange: (String) -> Unit,
    onInspect: () -> Unit,
    onRequestDisconnect: () -> Unit,
    onDismissDisconnect: () -> Unit,
    onConfirmDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
    performanceActions: SearchConsolePerformanceActions = SearchConsolePerformanceActions(),
    onRetryPropertySummaries: () -> Unit = {},
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onCancelAddAccount: () -> Unit = {},
    onRequestRemoveAll: () -> Unit = {},
    onDismissRemoveAll: () -> Unit = {},
    onConfirmRemoveAll: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val propertySearchFocusRequester = remember { FocusRequester() }
    val dashboardListState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(
        state.shouldFocusPropertySearch,
        state.showPropertySwitcher,
        state.dashboard,
    ) {
        if (state.shouldFocusPropertySearch && state.dashboard != null) {
            if (state.showPropertySwitcher) {
                // The field sits in a sheet that is still opening.
                withFrameNanos { }
                runCatching { propertySearchFocusRequester.requestFocus() }
            } else {
                dashboardListState.focusSearch(propertySearchFocusRequester, keyboard)
            }
            onPropertySearchFocused()
        }
    }
    if (state.showPropertySwitcher) {
        PropertySwitcherDialog(
            state = state,
            focusRequester = propertySearchFocusRequester,
            onSearchChange = onSearchChange,
            onOpenProperty = onOpenProperty,
            onDismiss = onDismissPropertySwitcher,
        )
    }
    if (state.showDisconnectConfirmation) {
        SiteAccountRemovalDialog(
            removal = SiteAccountRemoval.CURRENT,
            serviceName = "Google Search Console",
            accountTitle = state.accounts.active?.title ?: (state.dashboard?.account ?: state.savedAccount)?.displayName,
            credentialNoun = "Google credential",
            enabled = state.operation != SearchConsoleOperation.DISCONNECTING,
            onConfirm = onConfirmDisconnect,
            onDismiss = onDismissDisconnect,
            testTag = "searchConsole.disconnectDialog",
        )
    }
    if (state.showRemoveAllConfirmation) {
        SiteAccountRemovalDialog(
            removal = SiteAccountRemoval.ALL,
            serviceName = "Google Search Console",
            accountTitle = null,
            credentialNoun = "Google credential",
            enabled = state.operation != SearchConsoleOperation.DISCONNECTING,
            onConfirm = onConfirmRemoveAll,
            onDismiss = onDismissRemoveAll,
            testTag = "searchConsole.removeAllDialog",
        )
    }

    val isPropertyOpen = state.selectedPropertyUrl != null
    val isRefreshing = state.operation == SearchConsoleOperation.REFRESHING
    val back: @Composable () -> Unit = { BackAction(onBack, testTag = "searchConsole.back") }
    val actions: @Composable RowScope.() -> Unit = {
        if (state.isConnected && !state.isAddingAccount && !isPropertyOpen) {
            SiteAccountMenu(
                provider = searchConsoleProvider(),
                accounts = state.accounts.takeIf { it.accounts.isNotEmpty() } ?: fallbackAccounts(state),
                addLabel = "Add Google account",
                onSwitch = onSwitchAccount,
                onAdd = onAddAccount,
                onRemoveCurrent = onRequestDisconnect,
                onRemoveAll = onRequestRemoveAll,
                testTagPrefix = "searchConsole",
                enabled = state.operation == null || isRefreshing,
            )
        }
        RefreshOrCancelAction(
            isCancelable = isRefreshing || state.operation == SearchConsoleOperation.AUTHORIZING,
            isWorking = state.operation != null || state.isLoadingProperty,
            canRefresh = state.isConnected && !state.isAddingAccount,
            onRefresh = if (isPropertyOpen) onRefreshProperty else onRefresh,
            onCancel = onCancel,
            refreshDescription = "Refresh Search Console",
            testTag = "searchConsole.refreshOrCancel",
        )
    }

    if (state.showsConnectPanel && state.status != SearchConsoleConnectionStatus.RESTORING) {
        Column(modifier.fillMaxSize().testTag("searchConsole.screen")) {
            AppToolbar(title = null, leading = back, trailing = actions)
            SearchConsoleConnectionPanel(
                readiness = state.oauthReadiness,
                isAuthorizing = state.operation == SearchConsoleOperation.AUTHORIZING,
                error = state.error,
                notice = state.notice,
                onConnect = onConnect,
                addingAccount = state.isAddingAccount,
                currentAccountName = state.accounts.active?.title ?: state.dashboard?.account?.displayName,
                onCancelAdd = onCancelAddAccount,
                modifier = Modifier.weight(1f),
            )
        }
        return
    }

    BoxWithConstraints(modifier.fillMaxSize().testTag("searchConsole.screen")) {
        val sidePadding = SiteLayout.horizontalPadding(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth)
        // Keyed so a property opens with its title unfolded.
        key(isPropertyOpen) {
            LinesPage(
                title = state.selectedPropertyUrl?.let { url ->
                    state.dashboard?.properties?.firstOrNull { it.siteUrl == url }?.displayName ?: url
                } ?: "Search Console",
                navigation = back,
                actions = actions,
                horizontalPadding = sidePadding,
            ) {
                when {
                    state.status == SearchConsoleConnectionStatus.RESTORING -> LoadingRail(
                        rows = 4,
                        contentDescription = "Opening saved Search Console properties",
                        modifier = Modifier.padding(horizontal = sidePadding),
                    )
                    isPropertyOpen -> AppPullToRefresh(
                        isRefreshing = state.isLoadingProperty,
                        onRefresh = onRefreshProperty,
                        enabled = state.operation == null,
                        modifier = Modifier.fillMaxSize(),
                        testTag = "searchConsole.detail.pullToRefresh",
                    ) {
                        SearchConsolePropertyDetail(
                            state = state,
                            onRequestPropertySwitcher = onRequestPropertySwitcher,
                            onSelectSection = onSelectSection,
                            onPerformanceQueryChange = onPerformanceQueryChange,
                            onSelectPerformanceMetric = onSelectPerformanceMetric,
                            onPreviousPerformancePage = onPreviousPerformancePage,
                            onNextPerformancePage = onNextPerformancePage,
                            onInspectionUrlChange = onInspectionUrlChange,
                            onInspect = onInspect,
                            performanceActions = performanceActions,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    else -> AppPullToRefresh(
                        isRefreshing = isRefreshing,
                        onRefresh = onRefresh,
                        enabled = state.operation == null || isRefreshing,
                        modifier = Modifier.fillMaxSize(),
                        testTag = if (state.dashboard != null) "searchConsole.pullToRefresh" else "searchConsole.recovery.pullToRefresh",
                    ) {
                        if (state.dashboard != null) {
                            SearchConsoleDashboard(
                                state = state,
                                dashboard = state.dashboard,
                                onSearchChange = onSearchChange,
                                searchFocusRequester = propertySearchFocusRequester,
                                listState = dashboardListState,
                                onOpenProperty = onOpenProperty,
                                onRequestDisconnect = onRequestDisconnect,
                                onRetrySummaries = onRetryPropertySummaries,
                            )
                        } else {
                            SavedConnectionRecovery(state, sidePadding, onRefresh, onRequestDisconnect)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchConsoleConnectionPanel(
    readiness: SearchConsoleOAuthReadinessUi,
    isAuthorizing: Boolean,
    error: String?,
    notice: String?,
    onConnect: () -> Unit,
    addingAccount: Boolean,
    currentAccountName: String?,
    onCancelAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    ConnectionFormPage(modifier.testTag("searchConsole.connectionPanel")) {
        ConnectionFormHeader(
            provider = searchConsoleProvider(),
            title = if (addingAccount) "Add a Google account" else "Connect Search Console",
            subtitle = if (addingAccount) {
                "Your current account stays connected. Signing in to a saved account refreshes it in place."
            } else {
                "See how Google Search finds, indexes and shows your sites."
            },
        )
        error?.let { Banner(it, title = "Couldn’t connect", tone = StatusTone.DANGER, isAssertive = true) }
        notice?.let { Banner(it, tone = StatusTone.NEUTRAL) }
        PointRail(
            listOf("Every property you have verified", "28 days of search performance", "Sitemaps and URL inspection"),
            color = Lines.colors.lineSites,
        )
        when (readiness) {
            SearchConsoleOAuthReadinessUi.Ready -> PrimaryButton(
                if (isAuthorizing) "Waiting for Google" else "Continue with Google",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onConnect()
                },
                enabled = !isAuthorizing,
                isBusy = isAuthorizing,
                modifier = Modifier.fillMaxWidth(),
                testTag = "searchConsole.connect",
            )
            is SearchConsoleOAuthReadinessUi.ConfigurationNeeded -> Banner(
                title = "Google sign-in is unavailable",
                message = readiness.message,
                testTag = "searchConsole.configurationNeeded",
            )
        }
        if (addingAccount) {
            SecondaryButton(
                "Back to ${currentAccountName ?: "the saved account"}",
                onClick = onCancelAdd,
                modifier = Modifier.fillMaxWidth(),
                testTag = "searchConsole.cancelAddAccount",
            )
        }
        ConnectionPrivacyNote("Access is read-only. Google’s sign-in tokens stay encrypted on this device.")
    }
}

/** Menu accounts when only a dashboard is known (fixtures and gateways without an index). */
private fun fallbackAccounts(state: SearchConsoleUiState): SiteAccountsUi {
    val account = state.dashboard?.account ?: state.savedAccount ?: return SiteAccountsUi.EMPTY
    return SiteAccountsUi(listOf(SiteAccountOptionUi(account.id, account.displayName)), account.id)
}

/**
 * Totals across every property, then the properties as stops on the account's line. Regular
 * windows put rows side by side; expanded ones move the totals into a pane next to the list.
 */
@Composable
private fun SearchConsoleDashboard(
    state: SearchConsoleUiState,
    dashboard: SearchConsoleDashboardUi,
    onSearchChange: (String) -> Unit,
    searchFocusRequester: FocusRequester,
    listState: LazyListState,
    onOpenProperty: (String) -> Unit,
    onRequestDisconnect: () -> Unit,
    onRetrySummaries: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val openProperty: (String) -> Unit = { siteUrl ->
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        onOpenProperty(siteUrl)
    }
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
                    modifier = Modifier.width(SiteLayout.SidePaneWidth).fillMaxHeight().testTag("searchConsole.dashboard.summaryPane"),
                    contentPadding = PaddingValues(bottom = 40.dp),
                ) {
                    summaryItems(state, dashboard, onRetrySummaries)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("searchConsole.dashboard"),
                    contentPadding = PaddingValues(bottom = 40.dp),
                ) {
                    propertyItems(state, dashboard, onSearchChange, searchFocusRequester, openProperty, onRequestDisconnect, columns)
                }
            }
        } else {
            val columns = SiteLayout.columns(maxWidth, contentWidth, minimum = 310.dp, spacing = spacing, maximumColumns = 3)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().testTag("searchConsole.dashboard"),
                contentPadding = SiteLayout.padding(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth, top = 0.dp, bottom = 40.dp),
            ) {
                summaryItems(state, dashboard, onRetrySummaries)
                propertyItems(state, dashboard, onSearchChange, searchFocusRequester, openProperty, onRequestDisconnect, columns)
            }
        }
    }
}

private fun LazyListScope.summaryItems(state: SearchConsoleUiState, dashboard: SearchConsoleDashboardUi, onRetrySummaries: () -> Unit) {
    state.error?.let { message ->
        item { Banner(message, Modifier.padding(bottom = 16.dp), title = "Couldn’t refresh", isAssertive = true) }
    }
    state.notice?.let { message -> item { Banner(message, Modifier.padding(bottom = 16.dp), tone = StatusTone.NEUTRAL) } }
    item { OverviewTotals(state.overviewTotals, state.isLoadingPropertySummaries, dashboard.cacheState) }
    state.propertySummaryError?.let { message ->
        item {
            Banner(
                title = "Some totals are missing",
                message = message,
                actionText = "Try again",
                onAction = onRetrySummaries,
                actionEnabled = !state.isLoadingPropertySummaries,
                testTag = "searchConsole.overview.error",
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
    if (dashboard.isPartial || dashboard.warnings.isNotEmpty()) {
        item {
            Banner(
                title = "Some properties may be missing",
                message = dashboard.warnings.firstOrNull() ?: "Google returned only part of this account’s properties.",
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

private fun LazyListScope.propertyItems(
    state: SearchConsoleUiState,
    dashboard: SearchConsoleDashboardUi,
    onSearchChange: (String) -> Unit,
    searchFocusRequester: FocusRequester,
    onOpenProperty: (String) -> Unit,
    onRequestDisconnect: () -> Unit,
    columns: Int,
) {
    val properties = state.visibleProperties
    item(key = "search") {
        ControlSearchField(
            value = state.propertySearch,
            onValueChange = onSearchChange,
            placeholder = "Search properties",
            focusRequester = searchFocusRequester,
            testTag = "searchConsole.propertySearch",
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
        )
    }
    item(key = "account") {
        AccountRow(
            title = dashboard.account.displayName,
            summary = "${dashboard.loadedPropertyCount} verified " +
                if (dashboard.loadedPropertyCount == 1) "property" else "properties",
            position = RailPosition.of(hasLineAbove = false, hasLineBelow = properties.isNotEmpty()),
            lineColor = Lines.colors.lineSites,
        ) { ProviderLogo(searchConsoleProvider(), Modifier.size(22.dp)) }
    }
    if (properties.isEmpty()) {
        item(key = "empty") {
            EmptyState(
                title = if (state.propertySearch.isBlank()) "No verified properties" else "No matches",
                message = if (state.propertySearch.isBlank()) {
                    "Verify a site in Google Search Console and it appears here."
                } else {
                    "Nothing matches “${state.propertySearch}”."
                },
                actionText = if (state.propertySearch.isBlank()) null else "Clear search",
                onAction = { onSearchChange("") },
            )
        }
    } else {
        railItems(properties, SearchConsolePropertyUi::siteUrl, columns, startsAbove = true) { property, position, modifier ->
            PropertyRow(
                property = property,
                summary = state.propertySummaries[property.siteUrl],
                isLoadingSummary = state.isLoadingPropertySummaries,
                position = position,
                modifier = modifier,
            ) { onOpenProperty(property.siteUrl) }
        }
    }
    item(key = "footer") {
        Column(Modifier.padding(top = 24.dp)) {
            TextAction(
                if (state.accounts.hasMultiple) "Remove this Google account" else "Disconnect Google account",
                onClick = onRequestDisconnect,
                color = Lines.colors.danger,
                testTag = "searchConsole.disconnect",
            )
            Text(
                when (dashboard.cacheState) {
                    SearchConsoleCacheState.LIVE -> "Updated "
                    SearchConsoleCacheState.CACHED_FRESH -> "Saved copy from "
                    SearchConsoleCacheState.CACHED_STALE -> "Older saved copy from "
                } + formatTimestamp(dashboard.fetchedAtMillis),
                modifier = Modifier.padding(top = 4.dp).testTag("searchConsole.cacheState"),
                style = Lines.type.small,
                color = Lines.colors.textTertiary,
            )
        }
    }
}

/** The last 28 days across every verified property. */
@Composable
private fun OverviewTotals(totals: SearchConsoleOverviewTotalsUi?, isLoading: Boolean, cacheState: SearchConsoleCacheState) {
    Column(Modifier.fillMaxWidth().testTag("searchConsole.overview.totals")) {
        Row(
            Modifier.padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Last 28 days", style = Lines.type.supporting, color = Lines.colors.textSecondary)
            if (isLoading) {
                LineProgress(color = Lines.colors.lineSites)
                if (totals != null) {
                    Text(
                        "${totals.loadedProperties} of ${totals.properties} properties",
                        style = Lines.type.small,
                        color = Lines.colors.textTertiary,
                    )
                }
            }
        }
        if (totals == null) {
            Text(
                when {
                    isLoading -> "Loading clicks, impressions, sitemaps and index status."
                    cacheState == SearchConsoleCacheState.LIVE -> "Google has no totals for these properties yet."
                    else -> "Totals load with the next refresh."
                },
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
            return@Column
        }
        MetricTrio(
            listOf(
                Metric("Clicks", compactNumber(totals.clicks)),
                Metric("Impressions", compactNumber(totals.impressions)),
                Metric("CTR", formatPercent(totals.ctr)),
            ),
        )
        val sitemaps = "${compactWholeNumber(totals.sitemaps.toLong())} ${if (totals.sitemaps == 1) "sitemap" else "sitemaps"}"
        Text(
            totals.position?.let { "Average position ${formatDecimal(it)}, $sitemaps" } ?: sitemaps,
            modifier = Modifier.padding(top = 12.dp),
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        if (totals.isPartial && !isLoading) {
            StatusText("Some properties didn’t load", StatusTone.WARNING, Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun PropertyRow(
    property: SearchConsolePropertyUi,
    summary: SearchConsolePropertySummaryUi?,
    isLoadingSummary: Boolean,
    position: RailPosition,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    DotRailRow(
        position = position,
        lineColor = Lines.colors.lineSites,
        modifier = modifier
            .testTag("searchConsole.property.${property.siteUrl}")
            .pressableRow(onClickLabel = "Open property", onClick = onClick),
    ) {
        RailTitle(property.displayName, value = summary?.clicks?.let { "${compactNumber(it)} clicks" })
        if (summary == null) {
            SupportingText("${property.siteUrl.propertyKind}, ${property.permission.lowercase(Locale.getDefault())}")
            if (isLoadingSummary) PlaceholderBar(width = 160.dp, modifier = Modifier.padding(top = 8.dp).breathing())
            return@DotRailRow
        }
        Column(Modifier.testTag("searchConsole.property.summary.${property.siteUrl}")) {
            val performance = listOfNotNull(
                summary.impressions?.let { "${compactNumber(it)} impressions" },
                summary.ctr?.let { "${formatPercent(it)} CTR" },
                summary.position?.let { "position ${formatDecimal(it)}" },
            )
            if (performance.isNotEmpty()) SupportingText(performance.joinToString(", "), maxLines = 2)
            val verdict = summary.indexVerdict
            val index = summary.indexStatus ?: verdict?.let(::searchConsoleHumanized)
            if (index != null && verdict != null && searchConsoleVerdictColor(verdict) != Lines.colors.success) {
                StatusText(index, searchConsoleVerdictColor(verdict), Modifier.padding(top = 5.dp))
            } else {
                val facts = listOfNotNull(
                    index,
                    summary.sitemapCount?.let { if (it == 1) "1 sitemap" else "$it sitemaps" },
                    summary.lastCrawlTime?.let { "crawled ${formatSearchConsoleTimelineLabel(it)}" },
                )
                if (facts.isNotEmpty()) SupportingText(facts.joinToString(", ").replaceFirstChar(Char::uppercase), maxLines = 2)
            }
            if (summary.isPartial) {
                StatusText(
                    summary.warnings.firstOrNull() ?: "Some of the last 28 days didn’t load",
                    StatusTone.WARNING,
                    Modifier.padding(top = 5.dp),
                )
            }
        }
    }
}

internal val String.propertyKind: String
    get() = if (startsWith("sc-domain:")) "Domain property" else "URL-prefix property"

@Composable
private fun PropertySwitcherDialog(
    state: SearchConsoleUiState,
    focusRequester: FocusRequester,
    onSearchChange: (String) -> Unit,
    onOpenProperty: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    SheetFrame(
        title = "Switch property",
        onDismiss = onDismiss,
        testTag = "searchConsole.propertySwitcher",
    ) {
        ControlSearchField(
            value = state.propertySearch,
            onValueChange = onSearchChange,
            placeholder = "Search properties",
            modifier = Modifier.fillMaxWidth().padding(horizontal = Rail.PageMargin),
            testTag = "searchConsole.propertySwitcher.search",
            focusRequester = focusRequester,
        )
        if (state.visibleProperties.isEmpty()) {
            EmptyState(
                title = if (state.propertySearch.isBlank()) "No verified properties" else "No matches",
                message = if (state.propertySearch.isBlank()) null else "Nothing matches “${state.propertySearch}”.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(start = Rail.PageMargin, end = Rail.PageMargin, top = 14.dp, bottom = 24.dp),
            ) {
                railItems(state.visibleProperties, SearchConsolePropertyUi::siteUrl) { property, position, modifier ->
                    PropertyRow(property, state.propertySummaries[property.siteUrl], isLoadingSummary = false, position, modifier) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onOpenProperty(property.siteUrl)
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedConnectionRecovery(state: SearchConsoleUiState, sidePadding: Dp, onRefresh: () -> Unit, onRequestDisconnect: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val isRefreshing = state.operation == SearchConsoleOperation.REFRESHING
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = sidePadding, end = sidePadding, bottom = 32.dp)
            .widthIn(max = 560.dp),
    ) {
        AccountRow(
            title = state.savedAccount?.displayName ?: "Saved Google account",
            summary = "Saved on this device, but not loading",
            position = RailPosition.ONLY,
            lineColor = Lines.colors.lineSites,
        ) { ProviderLogo(searchConsoleProvider(), Modifier.size(22.dp)) }
        state.error?.let {
            Banner(it, Modifier.padding(top = 10.dp), title = "Couldn’t load your properties", tone = StatusTone.DANGER, isAssertive = true)
        }
        state.notice?.let { Banner(it, Modifier.padding(top = 12.dp), tone = StatusTone.NEUTRAL) }
        PrimaryButton(
            if (isRefreshing) "Trying again" else "Try again",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onRefresh()
            },
            enabled = state.operation == null,
            isBusy = isRefreshing,
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
            testTag = "searchConsole.retry",
        )
        SecondaryButton(
            if (state.accounts.hasMultiple) "Remove this Google account" else "Disconnect Google account",
            onClick = onRequestDisconnect,
            isDestructive = true,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            testTag = "searchConsole.recovery.disconnect",
        )
    }
}

// MARK: - Formatting

internal fun searchConsoleProvider() = checkNotNull(
    IntegrationCatalog.all.firstOrNull { it.id == "googleSearchConsole" },
) { "Google Search Console is missing from the integration catalog." }

internal fun compactNumber(value: Double): String {
    val absolute = kotlin.math.abs(value)
    return when {
        absolute >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        absolute >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        else -> compactWholeNumber(value.roundToLong())
    }
}

internal fun compactWholeNumber(value: Long): String = String.format(Locale.US, "%,d", value)

internal fun formatPercent(value: Double): String = String.format(Locale.US, "%.1f%%", value * 100.0)

internal fun formatDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)

internal fun formatTimestamp(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

/** iOS `SearchConsoleFormatting.verdictTone`. */
@Composable
internal fun searchConsoleVerdictColor(value: String?): Color {
    val normalized = value?.lowercase(Locale.ROOT) ?: return Lines.colors.warning
    return when {
        listOf("fail", "blocked", "not", "error").any(normalized::contains) -> Lines.colors.danger
        listOf("pass", "allowed", "success", "indexed").any(normalized::contains) -> Lines.colors.success
        else -> Lines.colors.warning
    }
}

internal val SearchConsoleDetailSection.displayLabel: String
    get() = when (this) {
        SearchConsoleDetailSection.PERFORMANCE -> "Performance"
        SearchConsoleDetailSection.SITEMAPS -> "Sitemaps"
        SearchConsoleDetailSection.INSPECT -> "Inspect"
    }

internal val SearchConsoleDatePresetUi.displayLabel: String
    get() = when (this) {
        SearchConsoleDatePresetUi.DAYS_7 -> "7 days"
        SearchConsoleDatePresetUi.DAYS_28 -> "28 days"
        SearchConsoleDatePresetUi.DAYS_90 -> "3 months"
        SearchConsoleDatePresetUi.DAYS_180 -> "6 months"
        SearchConsoleDatePresetUi.DAYS_365 -> "12 months"
        SearchConsoleDatePresetUi.DAYS_480 -> "16 months"
        SearchConsoleDatePresetUi.CUSTOM -> "Custom"
    }

internal val SearchConsoleSearchTypeUi.displayLabel: String
    get() = when (this) {
        SearchConsoleSearchTypeUi.WEB -> "Web"
        SearchConsoleSearchTypeUi.IMAGE -> "Image"
        SearchConsoleSearchTypeUi.VIDEO -> "Video"
        SearchConsoleSearchTypeUi.NEWS -> "News"
        SearchConsoleSearchTypeUi.DISCOVER -> "Discover"
        SearchConsoleSearchTypeUi.GOOGLE_NEWS -> "Google News"
    }

internal val SearchConsoleDataStateUi.displayLabel: String
    get() = when (this) {
        SearchConsoleDataStateUi.FINAL -> "Final only"
        SearchConsoleDataStateUi.ALL -> "All available"
        SearchConsoleDataStateUi.HOURLY_ALL -> "Hourly"
    }

/** iOS `SearchConsoleDataState.explanation`. */
internal val SearchConsoleDataStateUi.explanation: String
    get() = when (this) {
        SearchConsoleDataStateUi.FINAL -> "Only fully processed Search Console data."
        SearchConsoleDataStateUi.ALL -> "Includes fresh rows that Google may still update."
        SearchConsoleDataStateUi.HOURLY_ALL -> "Fresh hourly rows, including incomplete data."
    }

internal val SearchConsoleAggregationUi.displayLabel: String
    get() = when (this) {
        SearchConsoleAggregationUi.AUTO -> "Automatic"
        SearchConsoleAggregationUi.BY_PAGE -> "By page"
        SearchConsoleAggregationUi.BY_PROPERTY -> "By property"
        SearchConsoleAggregationUi.BY_NEWS_SHOWCASE_PANEL -> "News Showcase panel"
    }

internal val SearchConsoleDimensionUi.displayLabel: String
    get() = when (this) {
        SearchConsoleDimensionUi.DATE -> "Date"
        SearchConsoleDimensionUi.HOUR -> "Hour"
        SearchConsoleDimensionUi.QUERY -> "Query"
        SearchConsoleDimensionUi.PAGE -> "Page"
        SearchConsoleDimensionUi.COUNTRY -> "Country"
        SearchConsoleDimensionUi.DEVICE -> "Device"
        SearchConsoleDimensionUi.SEARCH_APPEARANCE -> "Search appearance"
    }

internal fun SearchConsoleDimensionUi.isFilterable(): Boolean =
    this != SearchConsoleDimensionUi.DATE && this != SearchConsoleDimensionUi.HOUR

internal val SearchConsoleFilterOperatorUi.displayLabel: String
    get() = when (this) {
        SearchConsoleFilterOperatorUi.CONTAINS -> "Contains"
        SearchConsoleFilterOperatorUi.EQUALS -> "Exactly matches"
        SearchConsoleFilterOperatorUi.NOT_CONTAINS -> "Does not contain"
        SearchConsoleFilterOperatorUi.NOT_EQUALS -> "Does not match"
        SearchConsoleFilterOperatorUi.INCLUDING_REGEX -> "Matches regex"
        SearchConsoleFilterOperatorUi.EXCLUDING_REGEX -> "Does not match regex"
    }

internal fun SearchConsoleSortFieldUi.displayLabel(dimensions: List<SearchConsoleDimensionUi>): String = when (this) {
    SearchConsoleSortFieldUi.DIMENSION -> dimensions.firstOrNull()?.displayLabel ?: "Dimension"
    SearchConsoleSortFieldUi.CLICKS -> "Clicks"
    SearchConsoleSortFieldUi.IMPRESSIONS -> "Impressions"
    SearchConsoleSortFieldUi.CTR -> "CTR"
    SearchConsoleSortFieldUi.POSITION -> "Position"
}

internal val SearchConsoleMetricUi.displayLabel: String
    get() = when (this) {
        SearchConsoleMetricUi.CLICKS -> "Clicks"
        SearchConsoleMetricUi.IMPRESSIONS -> "Impressions"
        SearchConsoleMetricUi.CTR -> "CTR"
        SearchConsoleMetricUi.POSITION -> "Average position"
    }

/** The metrics in the trio's colours. */
internal val SearchConsoleMetricUi.color: Color
    @Composable get() = metricColor(ordinal)

internal fun SearchConsoleMetricUi.format(value: Double): String = when (this) {
    SearchConsoleMetricUi.CLICKS,
    SearchConsoleMetricUi.IMPRESSIONS,
    -> compactNumber(value)
    SearchConsoleMetricUi.CTR -> formatPercent(value)
    SearchConsoleMetricUi.POSITION -> formatDecimal(value)
}
