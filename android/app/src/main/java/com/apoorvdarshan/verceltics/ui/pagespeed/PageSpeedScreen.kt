package com.apoorvdarshan.verceltics.ui.pagespeed

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apoorvdarshan.verceltics.data.account.SecretValue
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedCruxUnit
import com.apoorvdarshan.verceltics.data.pagespeed.PageSpeedMetricUnit
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ConnectingRow
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormHeader
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormPage
import com.apoorvdarshan.verceltics.ui.components.ConnectionPrivacyNote
import com.apoorvdarshan.verceltics.ui.components.ConnectionSteps
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.RefreshOrCancelAction
import com.apoorvdarshan.verceltics.ui.components.SecretField
import com.apoorvdarshan.verceltics.ui.components.SecretFieldController
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.ThemedAuthTextField
import com.apoorvdarshan.verceltics.ui.components.lines.AccountRow
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.DetailRow
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.GroupItems
import com.apoorvdarshan.verceltics.ui.components.lines.LabelValue
import com.apoorvdarshan.verceltics.ui.components.lines.LinesPage
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.PointRail
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.ScoreLine
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.quietTitle
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountMenu
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountOptionUi
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountRemoval
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountRemovalDialog
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountsUi
import com.apoorvdarshan.verceltics.ui.sites.SiteLayout
import com.apoorvdarshan.verceltics.ui.sites.adaptiveGridItems
import com.apoorvdarshan.verceltics.ui.sites.formatSiteTimestamp
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.util.Locale

/** Integration-neutral entry point; the app shell can provide its gateway and navigation callback. */
@Composable
fun PageSpeedRoot(
    gateway: PageSpeedUiGateway,
    onBack: () -> Unit,
    onConnectionChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val model: PageSpeedViewModel = viewModel(
        key = "pagespeed-${System.identityHashCode(gateway)}",
        factory = PageSpeedViewModel.Factory(gateway),
    )
    PageSpeedRoute(
        viewModel = model,
        onBack = onBack,
        onConnectionChanged = onConnectionChanged,
        modifier = modifier,
    )
}

@Composable
fun PageSpeedRoute(
    viewModel: PageSpeedViewModel,
    onBack: () -> Unit,
    onConnectionChanged: (Boolean) -> Unit = {},
    searchRequestId: Int = 0,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var lastHandledSearchRequestId by rememberSaveable { mutableIntStateOf(searchRequestId) }
    var siteFocusRequestId by rememberSaveable { mutableIntStateOf(0) }
    val routeBack = { if (!viewModel.handleBack()) onBack() }
    BackHandler(onBack = routeBack)
    LaunchedEffect(state.status) {
        if (state.status != PageSpeedConnectionStatus.RESTORING) {
            onConnectionChanged(state.isConnected)
        }
    }
    LaunchedEffect(searchRequestId) {
        if (searchRequestId > 0 && searchRequestId != lastHandledSearchRequestId) {
            lastHandledSearchRequestId = searchRequestId
            siteFocusRequestId += 1
        }
    }
    PageSpeedScreen(
        state = state,
        onBack = routeBack,
        onConnect = viewModel::connect,
        onRefresh = viewModel::refresh,
        onCancel = viewModel::cancelOperation,
        onRequestDisconnect = viewModel::requestDisconnectConfirmation,
        onDismissDisconnect = viewModel::dismissDisconnectConfirmation,
        onConfirmDisconnect = viewModel::confirmDisconnect,
        searchFocusRequestId = siteFocusRequestId,
        modifier = modifier,
        onSwitchAccount = viewModel::switchAccount,
        onAddAccount = viewModel::startAddingAccount,
        onCancelAddAccount = viewModel::cancelAddingAccount,
        onRequestRemoveAll = viewModel::requestRemoveAllConfirmation,
        onDismissRemoveAll = viewModel::dismissRemoveAllConfirmation,
        onConfirmRemoveAll = viewModel::confirmRemoveAll,
    )
}

@Composable
fun PageSpeedScreen(
    state: PageSpeedUiState,
    onBack: () -> Unit,
    onConnect: (siteUrl: String, apiKey: SecretValue) -> Unit,
    onRefresh: () -> Unit,
    onCancel: () -> Unit,
    onRequestDisconnect: () -> Unit,
    onDismissDisconnect: () -> Unit,
    onConfirmDisconnect: () -> Unit,
    searchFocusRequestId: Int = 0,
    modifier: Modifier = Modifier,
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onCancelAddAccount: () -> Unit = {},
    onRequestRemoveAll: () -> Unit = {},
    onDismissRemoveAll: () -> Unit = {},
    onConfirmRemoveAll: () -> Unit = {},
) {
    var siteUrl by rememberSaveable { mutableStateOf(state.savedSiteUrl.orEmpty()) }
    val apiKeyController = remember { SecretFieldController() }
    var hasApiKey by remember { mutableStateOf(false) }
    var localFormError by remember { mutableStateOf<String?>(null) }
    var searchNotice by rememberSaveable { mutableStateOf<String?>(null) }
    var lastHandledSearchFocusRequestId by rememberSaveable {
        mutableIntStateOf(searchFocusRequestId)
    }
    val siteUrlFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    // The API key field is visible for a first connect and while adding another site.
    if (state.showsConnectForm) {
        ProtectCredentialWindow()
    }

    DisposableEffect(Unit) {
        onDispose { apiKeyController.clear() }
    }
    LaunchedEffect(state.savedSiteUrl) {
        if (siteUrl.isBlank() && !state.isAddingAccount) siteUrl = state.savedSiteUrl.orEmpty()
    }
    // Adding a site starts from an empty URL instead of the active site's.
    LaunchedEffect(state.isAddingAccount) {
        if (state.isAddingAccount) {
            siteUrl = ""
            localFormError = null
        }
    }
    LaunchedEffect(searchFocusRequestId, state.status) {
        if (
            searchFocusRequestId > 0 &&
            searchFocusRequestId != lastHandledSearchFocusRequestId &&
            state.status != PageSpeedConnectionStatus.RESTORING
        ) {
            lastHandledSearchFocusRequestId = searchFocusRequestId
            if (state.showsConnectForm) {
                searchNotice = null
                siteUrlFocusRequester.requestFocus()
                keyboard?.show()
            } else {
                searchNotice = "PageSpeed audits one site at a time. Add or switch sites from the account menu."
            }
        }
    }
    LaunchedEffect(state.status, state.isAddingAccount) {
        if (state.status == PageSpeedConnectionStatus.CONNECTED && !state.isAddingAccount) {
            apiKeyController.clear()
            hasApiKey = false
        }
    }

    if (state.showDisconnectConfirmation) {
        val siteTitle = state.accounts.active?.title?.takeIf { state.accounts.hasMultiple }
        ThemedAlertDialog(
            title = if (siteTitle != null) "Remove $siteTitle?" else "Disconnect PageSpeed?",
            message = if (siteTitle != null) {
                "Its encrypted API key and saved audit are removed from this device. Your other sites stay connected."
            } else {
                "The encrypted API key and saved audit are removed from this device."
            },
            confirmText = if (siteTitle != null) "Remove site" else "Disconnect",
            confirmTone = ThemedActionTone.DESTRUCTIVE,
            dismissText = "Keep",
            onConfirm = onConfirmDisconnect,
            onDismissRequest = onDismissDisconnect,
            testTag = "pagespeed.disconnectDialog",
        )
    }
    if (state.showRemoveAllConfirmation) {
        SiteAccountRemovalDialog(
            removal = SiteAccountRemoval.ALL,
            serviceName = "PageSpeed",
            accountTitle = null,
            credentialNoun = "API key",
            enabled = state.operation != PageSpeedOperation.DISCONNECTING,
            onConfirm = onConfirmRemoveAll,
            onDismiss = onDismissRemoveAll,
            testTag = "pagespeed.removeAllDialog",
        )
    }

    val isRefreshing = state.operation == PageSpeedOperation.REFRESHING
    val back: @Composable () -> Unit = { BackAction(onBack, testTag = "pagespeed.back") }
    val actions: @Composable RowScope.() -> Unit = {
        if (state.isConnected && !state.isAddingAccount && state.canDisconnect) {
            SiteAccountMenu(
                provider = pageSpeedProvider(),
                accounts = state.accounts.takeIf { it.accounts.isNotEmpty() } ?: fallbackAccounts(state),
                addLabel = "Add another site",
                onSwitch = onSwitchAccount,
                onAdd = onAddAccount,
                onRemoveCurrent = onRequestDisconnect,
                onRemoveAll = onRequestRemoveAll,
                testTagPrefix = "pagespeed",
                enabled = state.operation == null || isRefreshing,
            )
        }
        RefreshOrCancelAction(
            isCancelable = isRefreshing || state.operation == PageSpeedOperation.CONNECTING,
            isWorking = state.operation != null,
            canRefresh = !state.isAddingAccount &&
                (state.status == PageSpeedConnectionStatus.CONNECTED || state.status == PageSpeedConnectionStatus.SAVED_UNAVAILABLE),
            onRefresh = onRefresh,
            onCancel = onCancel,
            refreshDescription = "Refresh audit",
            testTag = "pagespeed.refreshOrCancel",
        )
    }

    if (state.showsConnectForm && state.status != PageSpeedConnectionStatus.RESTORING) {
        Column(modifier.fillMaxSize().testTag("pagespeed.screen")) {
            AppToolbar(title = null, leading = back, trailing = actions)
            PageSpeedConnectionForm(
                state = state,
                siteUrl = siteUrl,
                onSiteUrlChange = {
                    siteUrl = it
                    localFormError = null
                },
                apiKeyController = apiKeyController,
                hasApiKey = hasApiKey,
                onApiKeyPresenceChange = {
                    hasApiKey = it
                    localFormError = null
                },
                error = localFormError ?: state.error,
                siteUrlFocusRequester = siteUrlFocusRequester,
                onConnect = {
                    val secret = apiKeyController.consume()
                    hasApiKey = false
                    when {
                        secret == null -> localFormError = "Enter a Google API key."
                        siteUrl.isBlank() -> localFormError = "Enter the full address, starting with https."
                        else -> onConnect(siteUrl, secret)
                    }
                },
                onCancel = onCancel,
                onCancelAdd = onCancelAddAccount,
                modifier = Modifier.weight(1f),
            )
        }
        return
    }

    BoxWithConstraints(modifier.fillMaxSize().testTag("pagespeed.screen")) {
        val sidePadding = SiteLayout.horizontalPadding(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth)
        LinesPage(
            title = state.dashboard?.siteName ?: "PageSpeed",
            navigation = back,
            actions = actions,
            horizontalPadding = sidePadding,
        ) {
            Column(Modifier.fillMaxSize()) {
                searchNotice?.let {
                    Banner(
                        it,
                        modifier = Modifier.padding(start = sidePadding, end = sidePadding, bottom = 12.dp),
                        tone = StatusTone.NEUTRAL,
                        testTag = "pagespeed.searchNotice",
                    )
                }
                if (state.status == PageSpeedConnectionStatus.RESTORING) {
                    LoadingRail(
                        rows = 4,
                        contentDescription = "Opening the saved audit",
                        modifier = Modifier.padding(horizontal = sidePadding).testTag("pagespeed.loading"),
                    )
                    return@Column
                }
                val isRecovery = state.status == PageSpeedConnectionStatus.SAVED_UNAVAILABLE
                AppPullToRefresh(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    enabled = state.operation == null || isRefreshing,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    testTag = if (isRecovery) "pagespeed.recovery.pullToRefresh" else "pagespeed.pullToRefresh",
                ) {
                    if (isRecovery) {
                        SavedConnectionRecovery(state, sidePadding, onRefresh, onRequestDisconnect)
                    } else {
                        Dashboard(state, onRefresh, onRequestDisconnect)
                    }
                }
            }
        }
    }
}

@Composable
private fun pageSpeedProvider(): IntegrationProvider = remember { checkNotNull(IntegrationCatalog.provider("pageSpeed")) }

/** Menu sites when only a dashboard is known (fixtures and gateways without an index). */
private fun fallbackAccounts(state: PageSpeedUiState): SiteAccountsUi {
    val siteUrl = state.dashboard?.siteUrl ?: state.savedSiteUrl ?: return SiteAccountsUi.EMPTY
    val id = state.dashboard?.accountId ?: "current"
    return SiteAccountsUi(listOf(SiteAccountOptionUi(id, siteUrl.host)), id)
}

private val String.host: String get() = removePrefix("https://").removeSuffix("/")

@Composable
private fun PageSpeedConnectionForm(
    state: PageSpeedUiState,
    siteUrl: String,
    onSiteUrlChange: (String) -> Unit,
    apiKeyController: SecretFieldController,
    hasApiKey: Boolean,
    onApiKeyPresenceChange: (Boolean) -> Unit,
    error: String?,
    siteUrlFocusRequester: FocusRequester,
    onConnect: () -> Unit,
    onCancel: () -> Unit,
    onCancelAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isConnecting = state.operation == PageSpeedOperation.CONNECTING
    val canConnect = !isConnecting && hasApiKey && siteUrl.isNotBlank()
    val connect = {
        if (canConnect) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onConnect()
        }
    }
    ConnectionFormPage(modifier.testTag("pagespeed.connectionForm")) {
        ConnectionFormHeader(
            provider = pageSpeedProvider(),
            title = if (state.isAddingAccount) "Add another site" else "Connect PageSpeed",
            subtitle = if (state.isAddingAccount) {
                "Your current site stays connected. Entering a saved address again replaces only its key."
            } else {
                "Lab tests for mobile and desktop, plus what real Chrome visitors experience."
            },
        )
        error?.let { Banner(it, title = "Couldn’t connect", tone = StatusTone.DANGER, isAssertive = true) }
        ConnectionSteps(
            "How to connect",
            listOf(
                "Create a Google API key with PageSpeed Insights and Chrome UX Report turned on",
                "Enter a public https address to test",
                "Paste the key below and connect",
            ),
            color = Lines.colors.lineSites,
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ThemedAuthTextField(
                value = siteUrl,
                onValueChange = onSiteUrlChange,
                label = "Address of the page",
                enabled = !isConnecting,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().focusRequester(siteUrlFocusRequester).testTag("pagespeed.siteUrl"),
            )
            SecretField(
                controller = apiKeyController,
                label = "Google API key",
                testTag = "pagespeed.apiKey",
                onPresenceChange = onApiKeyPresenceChange,
                onDone = connect,
                enabled = !isConnecting,
            )
        }
        if (isConnecting) {
            ConnectingRow("Running the first audit", onCancel = onCancel, testTag = "pagespeed.cancelConnect")
        } else {
            PrimaryButton(
                if (state.isAddingAccount) "Add site" else "Connect PageSpeed",
                onClick = connect,
                enabled = canConnect,
                modifier = Modifier.fillMaxWidth(),
                testTag = "pagespeed.connect",
            )
        }
        if (state.isAddingAccount && !isConnecting) {
            SecondaryButton(
                "Back to ${(state.accounts.active?.title ?: state.savedSiteUrl)?.host ?: "the saved site"}",
                onClick = onCancelAdd,
                modifier = Modifier.fillMaxWidth(),
                testTag = "pagespeed.cancelAddAccount",
            )
        }
        ConnectionPrivacyNote("Your API key is encrypted, stays on this device and is left out of backups.")
    }
}

@Composable
private fun SavedConnectionRecovery(state: PageSpeedUiState, sidePadding: Dp, onRefresh: () -> Unit, onDisconnect: () -> Unit) {
    val isRefreshing = state.operation == PageSpeedOperation.REFRESHING
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("pagespeed.savedUnavailable")
            .padding(start = sidePadding, end = sidePadding, bottom = 32.dp)
            .widthIn(max = 560.dp),
    ) {
        AccountRow(
            title = state.savedSiteUrl?.host ?: "Saved site",
            summary = "Saved on this device, but not loading",
            position = RailPosition.ONLY,
            lineColor = Lines.colors.lineSites,
        ) { ProviderLogo(pageSpeedProvider(), Modifier.size(22.dp)) }
        state.error?.let {
            Banner(it, Modifier.padding(top = 10.dp), title = "Couldn’t load the audit", tone = StatusTone.DANGER, isAssertive = true)
        }
        state.notice?.let { Banner(it, Modifier.padding(top = 12.dp), tone = StatusTone.NEUTRAL) }
        PrimaryButton(
            if (isRefreshing) "Trying again" else "Try again",
            onClick = onRefresh,
            enabled = !state.isBusy,
            isBusy = isRefreshing,
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
            testTag = "pagespeed.recovery.refresh",
        )
        if (state.canDisconnect) {
            SecondaryButton(
                if (state.accounts.hasMultiple) "Remove this site" else "Disconnect PageSpeed",
                onClick = onDisconnect,
                enabled = !state.isBusy,
                isDestructive = true,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                testTag = "pagespeed.recovery.disconnect",
            )
        }
    }
}

private class MetricGroupUi(val title: String, val supporting: String, val prefix: String)

private val MetricGroups = listOf(
    MetricGroupUi("Mobile test", "Lighthouse on a mid-range phone", "pagespeed.mobile."),
    MetricGroupUi("Desktop test", "Lighthouse on a desktop computer", "pagespeed.desktop."),
    MetricGroupUi("Real visitors", "Three in four Chrome visits do at least this well", "crux."),
)

/**
 * The two performance scores first, then each test's own numbers. Phones keep one column; regular
 * windows cap the audit (iOS `dashboardMaxWidth`) and put the tests side by side.
 */
@Composable
private fun Dashboard(state: PageSpeedUiState, onRefresh: () -> Unit, onDisconnect: () -> Unit) {
    val dashboard = requireNotNull(state.dashboard)
    val proAccess = LocalProAccess.current
    val reportView = rememberPageSpeedReportViewState()
    val report = dashboard.report
    if (reportView.showRaw && report != null && proAccess.isUnlocked) {
        PageSpeedRawExplorerDialog(report, onDismiss = { reportView.showRaw = false })
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val contentWidth = SiteLayout.contentWidth(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth)
        val groupColumns = SiteLayout.columns(maxWidth, contentWidth, minimum = 310.dp, spacing = 28.dp, maximumColumns = 3)
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("pagespeed.dashboard"),
            contentPadding = SiteLayout.padding(maxWidth, Rail.PageMargin, SiteLayout.DashboardMaxWidth, top = 0.dp, bottom = 40.dp),
        ) {
            state.error?.let { message ->
                item(key = "refresh-error") {
                    Banner(message, Modifier.padding(bottom = 16.dp), title = "Couldn’t refresh the audit", isAssertive = true)
                }
            }
            state.notice?.let { message ->
                item(key = "notice") { Banner(message, Modifier.padding(bottom = 16.dp), tone = StatusTone.NEUTRAL) }
            }
            if (dashboard.warnings.isNotEmpty()) {
                item(key = "warnings") {
                    Banner(dashboard.warnings.joinToString("\n"), Modifier.padding(bottom = 16.dp), title = "Part of this audit is missing")
                }
            }
            item(key = "hero") { AuditSummary(dashboard) }
            if (proAccess.isUnlocked) {
                val groups = MetricGroups.mapNotNull { group ->
                    // Performance already leads the page.
                    dashboard.metrics.filter { it.key.startsWith(group.prefix) && !it.key.endsWith(".performance") }
                        .takeIf { it.isNotEmpty() }?.let { group to it }
                }
                adaptiveGridItems(groups, groupColumns, key = { it.first.prefix }, spacing = 28.dp) { (group, metrics) ->
                    MetricGroup(group, metrics)
                }
                if (report == null) {
                    item(key = "full-report-pending") { FullReportPending(isBusy = state.isBusy, onRunAudit = onRefresh) }
                } else {
                    pageSpeedFullReportItems(report, reportView)
                }
            } else {
                // The two scores stay free; the full lab and field breakdown is Pro.
                item(key = "full-audit-locked") { FullAuditLocked(onUnlock = { proAccess.requestPro {} }) }
            }
            item(key = "actions") {
                TextAction(
                    if (state.accounts.hasMultiple) "Remove this site" else "Disconnect PageSpeed",
                    onClick = onDisconnect,
                    enabled = !state.isBusy,
                    color = Lines.colors.danger,
                    testTag = "pagespeed.dashboard.disconnect",
                    modifier = Modifier.padding(top = 28.dp),
                )
            }
        }
    }
}

@Composable
private fun AuditSummary(dashboard: PageSpeedDashboardUi) {
    fun metric(key: String) = dashboard.metrics.firstOrNull { it.key == key }
    Column(Modifier.testTag("pagespeed.hero")) {
        Text(
            when (dashboard.cacheState) {
                PageSpeedCacheState.LIVE -> "PageSpeed, tested "
                PageSpeedCacheState.CACHED_FRESH -> "PageSpeed, saved audit from "
                PageSpeedCacheState.CACHED_STALE -> "PageSpeed, older saved audit from "
            } + formatSiteTimestamp(dashboard.fetchedAtMillis),
            modifier = Modifier.padding(bottom = 22.dp),
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            listOf("Mobile performance" to "pagespeed.mobile.performance", "Desktop performance" to "pagespeed.desktop.performance")
                .forEach { (label, key) ->
                    val score = metric(key)
                    ScoreLine(label, score?.value, score?.let(::formatMetric) ?: "No score")
                }
        }
        metric("crux.largest_contentful_paint")?.let {
            LabelValue(
                modifier = Modifier.padding(top = 18.dp),
                label = { Text("Main content for real visitors", style = Lines.type.body, color = Lines.colors.textSecondary) },
                value = {
                    Text(formatMetric(it), style = Lines.type.rowTitle, color = cruxValueColor("largest_contentful_paint", it.value))
                },
            )
        }
        val missing = listOfNotNull(
            "mobile test".takeIf { dashboard.sources.mobile != PageSpeedSourceUiState.AVAILABLE },
            "desktop test".takeIf { dashboard.sources.desktop != PageSpeedSourceUiState.AVAILABLE },
            "visitor data".takeIf { dashboard.sources.crux != PageSpeedSourceUiState.AVAILABLE },
        )
        if (missing.isNotEmpty()) {
            StatusText("No ${missing.joinToString(" or ")} this time", StatusTone.WARNING, Modifier.padding(top = 16.dp).testTag("pagespeed.sources"))
        }
    }
}

@Composable
private fun MetricGroup(group: MetricGroupUi, metrics: List<PageSpeedMetricUi>) {
    val (scores, timings) = metrics.partition { it.unit == PageSpeedMetricUnit.SCORE }
    Column(Modifier.padding(top = SectionGap).testTag("pagespeed.metrics.${group.prefix}")) {
        SectionTitle(group.title, supporting = group.supporting)
        if (scores.isNotEmpty()) {
            Column(Modifier.padding(bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                scores.forEach { ScoreLine(it.name, it.value, formatMetric(it)) }
            }
        }
        if (timings.isNotEmpty()) {
            FilledGroup {
                GroupItems(timings) {
                    val cruxKey = it.key.substringAfter("crux.", "")
                    DetailRow(it.name, formatMetric(it), valueColor = cruxValueColor(cruxKey, it.value))
                }
            }
        }
    }
}

/** Google names field metrics by abbreviation, so those read from their key instead. */
private val PageSpeedMetricUi.name: String
    get() = (if (key.startsWith("crux.")) key.removePrefix("crux.").replace('_', ' ') else label)
        .replaceFirstChar(Char::uppercaseChar)
        .let { if (it == "Seo") "SEO" else it.quietTitle() }

@Composable
private fun FullAuditLocked(onUnlock: () -> Unit) {
    Column(Modifier.padding(top = SectionGap).testTag("pagespeed.fullAudit.locked")) {
        SectionTitle("The full audit")
        PointRail(
            listOf(
                "Every Lighthouse audit for mobile and desktop",
                "What real Chrome visitors get, and how it changed over 40 periods",
                "The complete API response",
            ),
            color = Lines.colors.lineSites,
        )
        PrimaryButton(
            "Unlock with Pro",
            onClick = onUnlock,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            testTag = "pagespeed.fullAudit.unlock",
        )
    }
}

private fun formatMetric(metric: PageSpeedMetricUi): String {
    metric.formattedValue?.takeIf(String::isNotBlank)?.let { return it }
    return when (metric.unit) {
        PageSpeedMetricUnit.SCORE -> "%.0f".format(Locale.US, metric.value)
        PageSpeedMetricUnit.MILLISECONDS -> formatCruxValue(metric.value, PageSpeedCruxUnit.MILLISECONDS)
        PageSpeedMetricUnit.RATIO -> formatCruxValue(metric.value, PageSpeedCruxUnit.UNITLESS)
    }
}

@Composable
private fun ProtectCredentialWindow() {
    val context = LocalView.current.context
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity) {
        val window = activity?.window
        val wasAlreadySecure = window?.let {
            it.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        } ?: false
        if (!wasAlreadySecure) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (!wasAlreadySecure) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
