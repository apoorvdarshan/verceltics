package com.apoorvdarshan.verceltics.ui.registrar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.registrar.RegistrarProvider
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.apiexplorer.ProviderApiWorkspace
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ConnectionRow
import com.apoorvdarshan.verceltics.ui.components.ConnectionRows
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.RefreshOrCancelAction
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.connectionProblem
import com.apoorvdarshan.verceltics.ui.components.focusSearch
import com.apoorvdarshan.verceltics.ui.components.lines.AccountRow
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.ButtonPair
import com.apoorvdarshan.verceltics.ui.components.lines.CodeRow
import com.apoorvdarshan.verceltics.ui.components.lines.DetailRow
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.GroupDivider
import com.apoorvdarshan.verceltics.ui.components.lines.GroupItems
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LifetimeLine
import com.apoorvdarshan.verceltics.ui.components.lines.LinesPage
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRunway
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RunwayLine
import com.apoorvdarshan.verceltics.ui.components.lines.RunwayRow
import com.apoorvdarshan.verceltics.ui.components.lines.RunwayScale
import com.apoorvdarshan.verceltics.ui.components.lines.RunwayStops
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.color
import com.apoorvdarshan.verceltics.ui.components.lines.pressableRow
import com.apoorvdarshan.verceltics.ui.components.lines.runwayColor
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlin.math.abs

/**
 * Registrar route for one provider id. Shows the connection form until that registrar is
 * connected, then the active account's domain portfolio and Pro-gated domain details. The account
 * menu switches between saved accounts, adds another one through the same protected form, and
 * removes the current or every account after confirmation. Back closes the detail, a dialog or
 * the add-account form before asking the app shell to leave the route.
 */
@Composable
fun RegistrarRoute(
    viewModel: RegistrarViewModel,
    providerId: String,
    onBack: () -> Unit,
    searchRequestId: Int = 0,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    val provider = RegistrarProvider.fromId(providerId)
    val providerState = state.provider(providerId)
    var lastHandledSearchRequestId by rememberSaveable(providerId) { mutableIntStateOf(searchRequestId) }
    var searchFocusRequestId by rememberSaveable(providerId) { mutableIntStateOf(0) }
    val routeBack = {
        if (!viewModel.handleBack(providerId)) onBack()
    }
    val openUrl: (String) -> Unit = { url ->
        if (isOpenableRegistrarUrl(url)) runCatching { uriHandler.openUri(url) }
    }
    val apiWorkspace = remember(viewModel, providerId) { viewModel.apiWorkspace(providerId) }
    val isApiOpen = apiWorkspace?.state?.collectAsStateWithLifecycle()?.value?.isOpen == true

    // Domain details are Pro: close a detail restored from saved state once access is locked.
    LaunchedEffect(proAccess.isConfirmedLocked, state.selectedDomainId) {
        if (proAccess.isConfirmedLocked && state.selectedDomainId != null) viewModel.closeDomain()
    }
    // Full API is Pro too, and needs a live connection.
    LaunchedEffect(proAccess.isConfirmedLocked, isApiOpen, providerState.status, providerState.isAddingAccount) {
        if (isApiOpen && (proAccess.isConfirmedLocked || providerState.showsConnectionForm)) {
            viewModel.closeApiWorkspace(providerId)
        }
    }
    DisposableEffect(viewModel, providerId) {
        viewModel.setVisibleProvider(providerId)
        onDispose { viewModel.clearVisibleProvider(providerId) }
    }
    BackHandler(onBack = routeBack)
    LaunchedEffect(providerId, providerState.status, providerState.showsConnectionForm, providerState.activeAccount?.id) {
        when {
            providerState.showsConnectionForm ->
                if (provider?.showsPublicIpv4Helper == true) viewModel.detectPublicIpv4(providerId, force = false)
            providerState.status == RegistrarConnectionStatus.CONNECTED -> viewModel.refreshIfStale(providerId)
        }
    }
    LaunchedEffect(searchRequestId) {
        if (searchRequestId > 0 && searchRequestId != lastHandledSearchRequestId) {
            lastHandledSearchRequestId = searchRequestId
            viewModel.closeApiWorkspace(providerId)
            viewModel.cancelAddingAccount(providerId)
            if (state.selectedDomainId != null) {
                viewModel.closeDomain()
                withFrameNanos { }
            }
            searchFocusRequestId += 1
        }
    }
    if (apiWorkspace != null && isApiOpen && providerState.status == RegistrarConnectionStatus.CONNECTED &&
        !providerState.isAddingAccount
    ) {
        ProviderApiWorkspace(controller = apiWorkspace, onOpenLink = openUrl, modifier = modifier)
        return
    }

    RegistrarScreen(
        state = state,
        providerId = providerId,
        onBack = routeBack,
        onConnect = viewModel::connect,
        onCancel = { viewModel.cancelOperation(providerId) },
        onRefresh = { viewModel.refresh(providerId) },
        onOpenDomain = { domainId -> proAccess.requestPro { viewModel.openDomain(providerId, domainId) } },
        onOpenDashboard = { provider?.let { registrar -> proAccess.requestPro { openUrl(registrar.dashboardUrl) } } },
        onOpenUrl = openUrl,
        onRequestDisconnect = { viewModel.requestDisconnectConfirmation(providerId) },
        onDismissDisconnect = viewModel::dismissDisconnectConfirmation,
        onConfirmDisconnect = viewModel::confirmDisconnect,
        onDetectPublicIpv4 = { viewModel.detectPublicIpv4(providerId) },
        searchFocusRequestId = searchFocusRequestId,
        modifier = modifier,
        onOpenCompleteApi = { domainId -> proAccess.requestPro { viewModel.openApiWorkspace(providerId, domainId) } },
        onSwitchAccount = { accountId -> viewModel.switchAccount(providerId, accountId) },
        onAddAccount = { viewModel.startAddingAccount(providerId) },
        onCancelAddAccount = { viewModel.cancelAddingAccount(providerId) },
        onRequestRemoveAll = { viewModel.requestRemoveAllAccounts(providerId) },
    )
}

@Composable
fun RegistrarScreen(
    state: RegistrarUiState,
    providerId: String,
    onBack: () -> Unit,
    onConnect: (RegistrarConnectRequest) -> Unit,
    onCancel: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDomain: (String) -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onRequestDisconnect: () -> Unit,
    onDismissDisconnect: () -> Unit,
    onConfirmDisconnect: () -> Unit,
    onDetectPublicIpv4: () -> Unit,
    modifier: Modifier = Modifier,
    searchFocusRequestId: Int = 0,
    nowMillis: Long = System.currentTimeMillis(),
    /** Pro-gated iOS "Complete API": the dashboard passes null, a domain detail its id. */
    onOpenCompleteApi: (domainId: String?) -> Unit = {},
    /** Account menu: make another saved account of this registrar active. */
    onSwitchAccount: (accountId: String) -> Unit = {},
    /** Account menu: open the connection form for another account without disconnecting. */
    onAddAccount: () -> Unit = {},
    /** Leaves the add-account form for the active account's portfolio. */
    onCancelAddAccount: () -> Unit = {},
    /** Account menu: ask to remove every saved account of this registrar. */
    onRequestRemoveAll: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val provider = RegistrarProvider.fromId(providerId)
    val catalog = remember(providerId) { catalogProvider(providerId) }
    val providerState = state.provider(providerId)
    val selectedDomain = state.selectedDomain(providerId)
    val removal = state.removalConfirmation?.takeIf { it.providerId == providerId }

    if (provider != null && removal != null) {
        val copy = registrarRemovalCopy(provider, removal)
        ThemedAlertDialog(
            title = copy.title,
            message = copy.message,
            confirmText = copy.confirmText,
            confirmTone = ThemedActionTone.DESTRUCTIVE,
            dismissText = copy.dismissText,
            enabled = providerState.operation != RegistrarOperation.DISCONNECTING,
            onConfirm = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onConfirmDisconnect()
            },
            onDismissRequest = onDismissDisconnect,
            testTag = "registrar.disconnectDialog",
        )
    }

    val showsAccountMenu = provider != null && catalog != null && selectedDomain == null &&
        providerState.isConnected && !providerState.isAddingAccount && providerState.savedAccounts.isNotEmpty()
    val showsForm = provider != null && catalog != null &&
        providerState.status != RegistrarConnectionStatus.RESTORING && providerState.showsConnectionForm
    // Survives the trip into a domain and back.
    val dashboardListState = rememberLazyListState()
    val back: @Composable () -> Unit = { BackAction(onBack, testTag = "registrar.back") }
    val actions: @Composable RowScope.() -> Unit = {
        if (showsAccountMenu) {
            RegistrarAccountMenu(
                provider = provider,
                catalogProvider = catalog,
                providerState = providerState,
                onSwitchAccount = onSwitchAccount,
                onAddAccount = onAddAccount,
                onRemoveCurrent = onRequestDisconnect,
                onRemoveAll = onRequestRemoveAll,
            )
        }
        RefreshOrCancelAction(
            isCancelable = providerState.operation == RegistrarOperation.CONNECTING ||
                providerState.operation == RegistrarOperation.REFRESHING,
            isWorking = providerState.operation != null,
            canRefresh = providerState.isConnected && !providerState.isAddingAccount,
            onRefresh = onRefresh,
            onCancel = onCancel,
            refreshDescription = "Refresh domains",
            testTag = "registrar.refreshOrCancel",
        )
    }

    if (showsForm) {
        Column(modifier.fillMaxSize().testTag("registrar.screen")) {
            // The form opens with its own title.
            AppToolbar(title = null, leading = back, trailing = actions)
            RegistrarConnectionForm(
                provider = provider,
                catalogProvider = catalog,
                providerState = providerState,
                restoreError = state.restoreError.takeUnless { providerState.isAddingAccount },
                publicIpv4 = state.publicIpv4,
                onConnect = onConnect,
                onCancel = onCancel,
                onOpenUrl = onOpenUrl,
                onDetectPublicIpv4 = onDetectPublicIpv4,
                modifier = Modifier.weight(1f),
                isAddingAccount = providerState.isAddingAccount,
                onCancelAddAccount = onCancelAddAccount,
            )
        }
        return
    }

    BoxWithConstraints(modifier.fillMaxSize().testTag("registrar.screen")) {
        val layout = if (selectedDomain == null) {
            RegistrarLayout.dashboard(maxWidth.value)
        } else {
            RegistrarLayout.detail(maxWidth.value)
        }
        // Keyed so a domain opens with its title unfolded.
        key(selectedDomain?.id) {
            LinesPage(
                title = selectedDomain?.name ?: provider?.displayName ?: "Registrars",
                navigation = back,
                actions = actions,
                horizontalPadding = layout.sidePaddingDp.dp,
            ) {
                when {
                    provider == null || catalog == null ->
                        EmptyState("Connection unavailable", message = null, testTag = "registrar.unsupported")
                    providerState.status == RegistrarConnectionStatus.RESTORING -> LoadingRunway(
                        contentDescription = "Opening saved ${provider.displayName} domains",
                        modifier = Modifier.padding(horizontal = layout.sidePaddingDp.dp).testTag("registrar.loading"),
                    )
                    providerState.status == RegistrarConnectionStatus.SAVED_UNAVAILABLE -> RegistrarSavedRecovery(
                        provider = provider,
                        catalogProvider = catalog,
                        providerState = providerState,
                        layout = layout,
                        onRefresh = onRefresh,
                        onDisconnect = onRequestDisconnect,
                    )
                    selectedDomain != null -> RegistrarDomainDetail(
                        provider = provider,
                        domain = selectedDomain,
                        nowMillis = nowMillis,
                        layout = layout,
                        isRefreshing = providerState.operation == RegistrarOperation.REFRESHING,
                        onRefresh = onRefresh,
                        onOpenUrl = onOpenUrl,
                        onOpenDashboard = onOpenDashboard,
                        onOpenCompleteApi = { onOpenCompleteApi(selectedDomain.id) },
                    )
                    else -> RegistrarDashboard(
                        provider = provider,
                        catalogProvider = catalog,
                        providerState = providerState,
                        nowMillis = nowMillis,
                        layout = layout,
                        listState = dashboardListState,
                        onOpenDomain = onOpenDomain,
                        onOpenDashboard = onOpenDashboard,
                        onOpenCompleteApi = { onOpenCompleteApi(null) },
                        onRetry = onRefresh,
                        onDisconnect = onRequestDisconnect,
                        searchFocusRequestId = searchFocusRequestId,
                    )
                }
            }
        }
    }
}

/** Connected registrars as stops on the Registrars line, each with its domains' expiries. */
@Composable
fun RegistrarConnectionCards(
    state: RegistrarUiState,
    onOpenProvider: (providerId: String) -> Unit,
    modifier: Modifier = Modifier,
    position: RailPosition = RailPosition.FIRST,
    nowMillis: Long = System.currentTimeMillis(),
) {
    ConnectionRows(
        items = state.connectedProviderIds.mapNotNull(::catalogProvider),
        position = position,
        modifier = modifier.testTag("workspace.registrars.connections"),
    ) { provider, rowPosition ->
        val providerState = state.provider(provider.id)
        val dashboard = providerState.dashboard
        val summary = remember(dashboard, nowMillis / MINUTE_MILLIS) {
            dashboard?.let { RegistrarPortfolioSummary.of(it.domains, nowMillis) }
        }
        val accountCount = providerState.savedAccounts.size
        ConnectionRow(
            provider = provider,
            summary = when {
                dashboard != null && summary != null -> listOfNotNull(
                    summary.description,
                    "one of $accountCount accounts".takeIf { accountCount > 1 },
                ).joinToString(", ")
                else -> providerState.savedAccount?.displayName ?: providerState.error ?: "Saved connection"
            },
            problem = connectionProblem(
                isUnavailable = providerState.status == RegistrarConnectionStatus.SAVED_UNAVAILABLE,
                hasError = providerState.error != null,
                isPartial = dashboard?.isPartial == true,
            ),
            value = summary?.nextExpiryDays?.let(::registrarExpiryLabel),
            state = when {
                providerState.status == RegistrarConnectionStatus.RESTORING -> "Restoring"
                providerState.operation == RegistrarOperation.REFRESHING -> "Refreshing"
                else -> "Connected"
            },
            onClick = { onOpenProvider(provider.id) },
            testTag = "workspace.registrars.connection.${provider.id}",
            position = rowPosition,
        ) {
            val days = dashboard?.domains.orEmpty().mapNotNull { it.daysLeft(nowMillis) }
            if (days.isNotEmpty()) RunwayStops(days, Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun RegistrarSavedRecovery(
    provider: RegistrarProvider,
    catalogProvider: IntegrationProvider,
    providerState: RegistrarProviderUiState,
    layout: RegistrarScreenLayout,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("registrar.savedUnavailable")
            .padding(horizontal = layout.sidePaddingDp.dp)
            .padding(bottom = 32.dp)
            .widthIn(max = 560.dp),
    ) {
        AccountRow(
            title = providerState.savedAccount?.displayName ?: "Saved ${provider.displayName} account",
            summary = "Saved on this device, but not loading",
            position = RailPosition.ONLY,
            lineColor = Lines.colors.lineRegistrars,
        ) { ProviderLogo(catalogProvider, Modifier.size(22.dp)) }
        providerState.error?.let {
            Banner(it, Modifier.padding(top = 10.dp), title = "Couldn’t load your domains", tone = StatusTone.DANGER, isAssertive = true)
        }
        providerState.notice?.let { Banner(it, Modifier.padding(top = 12.dp), tone = StatusTone.NEUTRAL) }
        Text(
            "The encrypted connection stays on this device until you remove it.",
            modifier = Modifier.padding(top = 16.dp, bottom = 20.dp),
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        PrimaryButton(
            if (providerState.operation == RegistrarOperation.REFRESHING) "Trying again" else "Try again",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onRefresh()
            },
            enabled = !providerState.isBusy,
            isBusy = providerState.operation == RegistrarOperation.REFRESHING,
            modifier = Modifier.fillMaxWidth(),
            testTag = "registrar.recovery.refresh",
        )
        SecondaryButton(
            if (providerState.savedAccounts.size > 1) "Remove current account" else "Disconnect",
            onClick = onDisconnect,
            enabled = !providerState.isBusy,
            isDestructive = true,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            testTag = "registrar.disconnect",
        )
    }
}

@Composable
private fun RegistrarDashboard(
    provider: RegistrarProvider,
    catalogProvider: IntegrationProvider,
    providerState: RegistrarProviderUiState,
    nowMillis: Long,
    layout: RegistrarScreenLayout,
    listState: LazyListState,
    onOpenDomain: (String) -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenCompleteApi: () -> Unit,
    onRetry: () -> Unit,
    onDisconnect: () -> Unit,
    searchFocusRequestId: Int,
) {
    val dashboard = requireNotNull(providerState.dashboard)
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    // Like iOS (the dashboard is re-created per account), each account starts with an empty search.
    var query by rememberSaveable(provider.id, dashboard.account.id) { mutableStateOf("") }
    var lastHandledSearchFocusRequestId by rememberSaveable(provider.id) { mutableIntStateOf(0) }
    val summary = remember(dashboard.domains, nowMillis / MINUTE_MILLIS) {
        RegistrarPortfolioSummary.of(dashboard.domains, nowMillis)
    }
    val visibleDomains = remember(dashboard.domains, query) {
        filterRegistrarDomains(dashboard.domains, query).bySoonestExpiry()
    }

    LaunchedEffect(searchFocusRequestId) {
        if (searchFocusRequestId > 0 && searchFocusRequestId != lastHandledSearchFocusRequestId) {
            lastHandledSearchFocusRequestId = searchFocusRequestId
            listState.focusSearch(searchFocusRequester, keyboard)
        }
    }

    AppPullToRefresh(
        isRefreshing = providerState.operation == RegistrarOperation.REFRESHING,
        onRefresh = onRetry,
        modifier = Modifier.fillMaxSize(),
        testTag = "registrar.pullToRefresh",
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("registrar.dashboard"),
            state = listState,
            contentPadding = PaddingValues(
                start = layout.sidePaddingDp.dp,
                end = layout.sidePaddingDp.dp,
                bottom = 40.dp,
            ),
        ) {
            item("portfolio") { PortfolioHeader(catalogProvider, dashboard.account.displayName, summary) }
            providerState.error?.let { message ->
                item("error") {
                    val savedChangeFailed = providerState.failedOperation == RegistrarOperation.DISCONNECTING ||
                        providerState.failedOperation == RegistrarOperation.SWITCHING
                    Banner(
                        title = if (savedChangeFailed) "Couldn’t change the saved accounts" else "Couldn’t refresh domains",
                        message = message,
                        tone = if (savedChangeFailed) StatusTone.DANGER else StatusTone.WARNING,
                        actionText = if (savedChangeFailed) null else "Try again",
                        onAction = onRetry,
                        isAssertive = true,
                        testTag = if (savedChangeFailed) "registrar.changeError" else "registrar.refreshError",
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
            providerState.notice?.let { message ->
                item("notice") { Banner(message, Modifier.padding(top = 16.dp), tone = StatusTone.NEUTRAL) }
            }
            if (dashboard.isPartial) {
                item("partial") {
                    Banner(
                        title = "Some domains may be missing",
                        message = dashboard.warnings.joinToString(" ")
                            .ifBlank { "${provider.displayName} returned only part of this portfolio." },
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
            item("search") {
                ControlSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search domains",
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    testTag = "registrar.search",
                    focusRequester = searchFocusRequester,
                    onSearch = { keyboard?.hide() },
                )
            }
            if (visibleDomains.isEmpty()) {
                item("empty") {
                    EmptyState(
                        title = if (query.isBlank()) "No domains yet" else "No matches",
                        message = if (query.isBlank()) {
                            "${provider.displayName} didn’t return any domains for this account."
                        } else {
                            "Nothing matches “${query.trim()}”."
                        },
                        actionText = if (query.isBlank()) null else "Clear search",
                        onAction = { query = "" },
                        testTag = "registrar.empty",
                    )
                }
            } else {
                runway(visibleDomains, layout.columns, nowMillis) { domain ->
                    keyboard?.hide()
                    onOpenDomain(domain.id)
                }
            }
            item("actions") {
                ButtonPair(Modifier.padding(top = 30.dp).widthIn(max = 470.dp)) { buttonModifier ->
                    SecondaryButton(
                        "Open ${provider.displayName}",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onOpenDashboard()
                        },
                        modifier = buttonModifier,
                        testTag = "registrar.openDashboard",
                    )
                    SecondaryButton(
                        "Full API",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onOpenCompleteApi()
                        },
                        modifier = buttonModifier,
                        testTag = "registrar.completeApi",
                    )
                }
            }
            item("footer") {
                Column(Modifier.padding(top = 14.dp)) {
                    TextAction(
                        registrarRemoveCurrentLabel(provider, providerState.savedAccounts.size),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onDisconnect()
                        },
                        enabled = !providerState.isBusy,
                        color = Lines.colors.danger,
                        testTag = "registrar.disconnect",
                    )
                    Text(
                        registrarUpdatedLabel(dashboard.cacheState, dashboard.fetchedAtMillis),
                        modifier = Modifier.padding(top = 4.dp).testTag("registrar.cacheState"),
                        style = Lines.type.small,
                        color = Lines.colors.textTertiary,
                    )
                }
            }
        }
    }
}

/** What needs doing, then whose domains these are. */
@Composable
private fun PortfolioHeader(catalogProvider: IntegrationProvider, accountName: String, summary: RegistrarPortfolioSummary) {
    Column(Modifier.testTag("registrar.portfolio")) {
        Text(
            summary.headline,
            modifier = Modifier.padding(bottom = 6.dp).testTag("registrar.expiryHealth"),
            style = Lines.type.title,
            color = Lines.colors.textPrimary,
        )
        AccountRow(
            title = accountName,
            summary = summary.description,
            position = RailPosition.ONLY,
            lineColor = Lines.colors.lineRegistrars,
        ) { ProviderLogo(catalogProvider, Modifier.size(22.dp)) }
    }
}

/** Every domain on one time scale, the next to expire first. Each column repeats the scale. */
private fun LazyListScope.runway(
    domains: List<RegistrarDomainUi>,
    columns: Int,
    nowMillis: Long,
    onOpen: (RegistrarDomainUi) -> Unit,
) {
    item("scale") {
        Row(
            Modifier.padding(top = 26.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(RegistrarLayout.DOMAIN_SPACING_DP.dp),
        ) {
            repeat(columns.coerceAtMost(domains.size)) { RunwayScale(Modifier.weight(1f)) }
            repeat(columns - domains.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    if (columns <= 1) {
        items(domains, key = RegistrarDomainUi::id) { domain -> DomainRow(domain, nowMillis) { onOpen(domain) } }
        return
    }
    items(domains.chunked(columns), key = { row -> "domains:${row.first().id}" }) { row ->
        Row(
            modifier = Modifier.testTag("registrar.domainGridRow"),
            horizontalArrangement = Arrangement.spacedBy(RegistrarLayout.DOMAIN_SPACING_DP.dp),
        ) {
            row.forEach { domain -> DomainRow(domain, nowMillis, Modifier.weight(1f)) { onOpen(domain) } }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun DomainRow(domain: RegistrarDomainUi, nowMillis: Long, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val daysLeft = domain.daysLeft(nowMillis)
    RunwayRow(
        name = domain.name,
        value = registrarExpiryLabel(daysLeft),
        daysLeft = daysLeft,
        exceptions = domain.exceptions,
        modifier = modifier
            .testTag("registrar.domain.${domain.id}")
            .pressableRow(onClickLabel = "Open ${domain.name} details") {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            }
            .padding(vertical = Rail.RowPadding),
    )
}

@Composable
private fun RegistrarDomainDetail(
    provider: RegistrarProvider,
    domain: RegistrarDomainUi,
    nowMillis: Long,
    layout: RegistrarScreenLayout,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenCompleteApi: () -> Unit,
) {
    AppPullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
        testTag = "registrar.detail.pullToRefresh",
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("registrar.domainDetail"),
            contentPadding = PaddingValues(
                start = layout.sidePaddingDp.dp,
                end = layout.sidePaddingDp.dp,
                bottom = 40.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(SectionGap),
        ) {
            item("lifetime") { DomainLifetime(provider, domain, nowMillis, onOpenUrl, onOpenDashboard) }
            if (layout.columns >= 2) {
                // iOS: settings and nameservers side by side on regular width.
                item("panels") {
                    Row(
                        modifier = Modifier.testTag("registrar.detail.panels"),
                        horizontalArrangement = Arrangement.spacedBy(RegistrarLayout.DETAIL_SPACING_DP.dp),
                    ) {
                        DomainSettings(provider, domain, Modifier.weight(1f))
                        DomainNameservers(provider, domain, Modifier.weight(1f))
                    }
                }
            } else {
                item("properties") { DomainSettings(provider, domain) }
                item("nameservers") { DomainNameservers(provider, domain) }
            }
            item("complete-api") {
                FilledGroup {
                    GroupRow(
                        title = "Full ${provider.displayName} API",
                        subtitle = "Search every read and write operation and see the raw response.",
                        showsChevron = true,
                        onClick = onOpenCompleteApi,
                        testTag = "registrar.detail.completeApi",
                    )
                }
            }
        }
    }
}

/** Days left in the page's largest number, then the domain's whole life on one line. */
@Composable
private fun DomainLifetime(
    provider: RegistrarProvider,
    domain: RegistrarDomainUi,
    nowMillis: Long,
    onOpenUrl: (String) -> Unit,
    onOpenDashboard: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val daysLeft = domain.daysLeft(nowMillis)
    val needsAttention = daysLeft != null && daysLeft <= ATTENTION_DAYS
    val domainUrl = remember(domain.name) { registrarDomainUrl(domain.name) }
    Column {
        FlowRow(
            modifier = Modifier
                .testTag("registrar.detail.expiry")
                .semantics(mergeDescendants = true) { },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (daysLeft != null) {
                Text(
                    formatCount(abs(daysLeft.toLong())),
                    modifier = Modifier.alignByBaseline(),
                    style = Lines.type.hero,
                    color = if (needsAttention) runwayColor(daysLeft) else Lines.colors.textPrimary,
                )
            }
            Text(
                when {
                    daysLeft == null -> "No expiry date"
                    daysLeft == -1 -> "day since it expired"
                    daysLeft < 0 -> "days since it expired"
                    daysLeft == 1 -> "day left"
                    else -> "days left"
                },
                modifier = Modifier.alignByBaseline(),
                style = Lines.type.section.copy(fontWeight = FontWeight.Medium),
                color = Lines.colors.textSecondary,
            )
        }
        val elapsed = domain.elapsedLifetime(nowMillis)
        if (elapsed != null) {
            LifetimeLine(elapsed, daysLeft, Modifier.padding(top = 18.dp))
        } else if (daysLeft != null) {
            RunwayLine(daysLeft, Modifier.padding(top = 18.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            domain.createdAtMillis?.let { LifetimeDate("Registered", it, Alignment.Start) }
            domain.expiresAtMillis?.let {
                LifetimeDate(if (daysLeft != null && daysLeft < 0) "Expired" else "Expires", it, Alignment.End)
            }
        }
        ButtonPair(Modifier.padding(top = 26.dp).widthIn(max = 470.dp)) { buttonModifier ->
            if (domainUrl != null) {
                SecondaryButton(
                    "Open website",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onOpenUrl(domainUrl)
                    },
                    modifier = buttonModifier,
                    testTag = "registrar.detail.openDomain",
                )
            }
            SecondaryButton(
                "Open ${provider.displayName}",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onOpenDashboard()
                },
                modifier = buttonModifier,
                testTag = "registrar.detail.openRegistrar",
            )
        }
    }
}

/** How much of the registration has passed, between 0 and 1. */
private fun RegistrarDomainUi.elapsedLifetime(nowMillis: Long): Float? {
    val created = createdAtMillis ?: return null
    val expires = expiresAtMillis?.takeIf { it > created } ?: return null
    return ((nowMillis - created).toFloat() / (expires - created)).coerceIn(0f, 1f)
}

@Composable
private fun LifetimeDate(label: String, millis: Long, alignment: Alignment.Horizontal) {
    Column(Modifier.semantics(mergeDescendants = true) { }, horizontalAlignment = alignment) {
        Text(label, style = Lines.type.small, color = Lines.colors.textSecondary)
        Text(
            formatRegistrarDate(millis),
            style = Lines.type.supporting.copy(fontWeight = FontWeight.Medium),
            color = Lines.colors.textPrimary,
        )
    }
}

@Composable
private fun DomainSettings(provider: RegistrarProvider, domain: RegistrarDomainUi, modifier: Modifier = Modifier) {
    val status = domain.status?.takeIf(String::isNotBlank)
    val rows = listOf(
        "Auto-renew" to registrarBooleanText(domain.autoRenew),
        "Transfer lock" to registrarBooleanText(domain.locked),
        "WHOIS privacy" to registrarBooleanText(domain.privacyEnabled),
        "Registrar" to provider.displayName,
    )
    Column(modifier.testTag("registrar.detail.properties")) {
        SectionTitle("Settings")
        FilledGroup {
            status?.let {
                DetailRow("Status", it.sentenceCase(), valueColor = registrarStatusTone(it).valueColor)
                GroupDivider()
            }
            GroupItems(rows) { (label, value) -> DetailRow(label, value) }
        }
    }
}

/** A value turns red or amber only when something is wrong. */
private val StatusTone.valueColor: Color
    @Composable get() = if (this == StatusTone.WARNING || this == StatusTone.DANGER) color else Lines.colors.textPrimary

@Composable
private fun DomainNameservers(provider: RegistrarProvider, domain: RegistrarDomainUi, modifier: Modifier = Modifier) {
    Column(modifier.testTag("registrar.detail.nameservers")) {
        SectionTitle("Nameservers")
        if (domain.nameservers.isEmpty()) {
            Text(
                registrarMissingNameserversHint(provider),
                modifier = Modifier.testTag("registrar.detail.nameservers.empty"),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
        } else {
            FilledGroup { GroupItems(domain.nameservers) { CodeRow(it) } }
        }
    }
}

private const val MINUTE_MILLIS = 60_000L
