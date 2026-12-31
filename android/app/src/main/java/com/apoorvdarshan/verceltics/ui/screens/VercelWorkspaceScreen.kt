package com.apoorvdarshan.verceltics.ui.screens

import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.domain.Workspace
import com.apoorvdarshan.verceltics.ui.VercelAccountUi
import com.apoorvdarshan.verceltics.ui.VercelConnectionMutation
import com.apoorvdarshan.verceltics.ui.VercelConnectionStatus
import com.apoorvdarshan.verceltics.ui.VercelConnectionViewModel
import com.apoorvdarshan.verceltics.ui.VercelDashboardUi
import com.apoorvdarshan.verceltics.ui.VercelProjectUi
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.components.AccountMenuButton
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuDivider
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.RefreshAction
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.lines.AccountRow
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.ButtonPair
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.LinesPage
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.pageMargin
import com.apoorvdarshan.verceltics.ui.components.lines.railItems
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.vercel.LocalVercelAvatarSource
import com.apoorvdarshan.verceltics.ui.vercel.LocalVercelFaviconSource
import com.apoorvdarshan.verceltics.ui.vercel.VercelAccountAvatar
import com.apoorvdarshan.verceltics.ui.vercel.VercelAccountMenuSection
import com.apoorvdarshan.verceltics.ui.vercel.VercelAccountRemoval
import com.apoorvdarshan.verceltics.ui.vercel.VercelAccountRemovalDialog
import com.apoorvdarshan.verceltics.ui.vercel.VercelAccountRemovalMenuItems
import com.apoorvdarshan.verceltics.ui.vercel.VercelAddAccountScreen
import com.apoorvdarshan.verceltics.ui.vercel.VercelAvatarSource
import com.apoorvdarshan.verceltics.ui.vercel.VercelDeploymentDetailScreen
import com.apoorvdarshan.verceltics.ui.vercel.VercelFaviconSource
import com.apoorvdarshan.verceltics.ui.vercel.VercelLayout
import com.apoorvdarshan.verceltics.ui.vercel.VercelProjectAction
import com.apoorvdarshan.verceltics.ui.vercel.VercelProjectRow
import com.apoorvdarshan.verceltics.ui.vercel.VercelProjectsFirstLoad
import com.apoorvdarshan.verceltics.ui.vercel.VercelSavedAccountsList
import com.apoorvdarshan.verceltics.ui.vercel.isOpenableVercelUrl
import com.apoorvdarshan.verceltics.ui.vercel.vercelColumnsDescription
import com.apoorvdarshan.verceltics.ui.vercel.vercelProjectActions
import com.apoorvdarshan.verceltics.ui.vercel.vercelWindowWidthDp
import com.apoorvdarshan.verceltics.ui.vercel.visibleVercelProjects
import kotlinx.coroutines.launch

/** Where to create a project when the account has none (iOS `EmptyStateView` "Open Vercel"). */
internal const val VERCEL_NEW_PROJECT_URL = "https://vercel.com/new"

/**
 * Native Hosting root for the Vercel provider.
 *
 * The screen restores the saved encrypted Vercel accounts without moving or rewriting them. When
 * no account exists it delegates to the same disconnected workspace composition used by iOS. The
 * toolbar account menu lists every saved Vercel account (switch, add, remove current, remove all)
 * above the other hosting providers, like iOS `ProviderAccountMenu`.
 *
 * [refreshRequestId] (bumped when the app returns to the foreground) only reloads projects older
 * than the 15-minute freshness window; the toolbar and pull-to-refresh always reload.
 * [onProjectsFirstLoaded] runs once per process, the first time projects load successfully.
 */
@Composable
fun VercelWorkspaceScreen(
    vercelConnectionViewModel: VercelConnectionViewModel,
    searchRequestId: Int,
    refreshRequestId: Int,
    onConnectProvider: (IntegrationProvider) -> Unit,
    connectedProviderContent: (@Composable () -> Unit)? = null,
    connectedProviderIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier,
    onProjectsFirstLoaded: () -> Unit = {},
) {
    val state by vercelConnectionViewModel.uiState.collectAsStateWithLifecycle()
    val analyticsState by vercelConnectionViewModel.analyticsState.collectAsStateWithLifecycle()
    val deploymentState by vercelConnectionViewModel.deploymentState.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var selectedProjectId by rememberSaveable { mutableStateOf<String?>(null) }
    // The account the open project belongs to, so a switch elsewhere closes it.
    var selectedProjectAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDeploymentId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRemovalSaved by rememberSaveable { mutableStateOf<String?>(null) }
    var lastHandledRefreshRequestId by rememberSaveable { mutableIntStateOf(0) }
    var lastHandledSearchRequestId by rememberSaveable { mutableIntStateOf(0) }
    var unavailableSearchNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val currentOnProjectsFirstLoaded by rememberUpdatedState(onProjectsFirstLoaded)
    val faviconSource = remember(vercelConnectionViewModel) {
        object : VercelFaviconSource {
            override suspend fun load(domain: String) = vercelConnectionViewModel.loadFavicon(domain)

            override fun cached(domain: String) = vercelConnectionViewModel.cachedFavicon(domain)
        }
    }
    val avatarSource = remember(vercelConnectionViewModel) {
        object : VercelAvatarSource {
            override suspend fun load(url: String) = vercelConnectionViewModel.loadAvatar(url)

            override fun cached(url: String) = vercelConnectionViewModel.cachedAvatar(url)
        }
    }
    // Survives the trip into a deployment and back, like an iOS navigation stack.
    val analyticsGridState = rememberSaveable(selectedProjectId, saver = LazyGridState.Saver) { LazyGridState() }
    val openUrl: (String) -> Unit = { url ->
        if (isOpenableVercelUrl(url)) runCatching { uriHandler.openUri(url) }
    }
    val pendingRemoval = VercelAccountRemoval.fromSaved(pendingRemovalSaved)

    fun closeProject() {
        selectedDeploymentId = null
        selectedProjectId = null
        selectedProjectAccountId = null
        vercelConnectionViewModel.closeProjectAnalytics()
    }

    fun openProject(project: VercelProjectUi) {
        selectedProjectId = project.id
        selectedProjectAccountId = state.activeAccountId
        vercelConnectionViewModel.openProjectAnalytics(project)
    }

    LaunchedEffect(refreshRequestId) {
        if (refreshRequestId > 0 && refreshRequestId != lastHandledRefreshRequestId) {
            lastHandledRefreshRequestId = refreshRequestId
            vercelConnectionViewModel.refreshIfStale()
        }
    }

    LaunchedEffect(state.status, state.dashboard?.projects?.size, state.error) {
        if (
            shouldNotifyProjectsFirstLoaded(state.status, state.dashboard?.projects?.size ?: 0, state.error) &&
            VercelProjectsFirstLoad.consume()
        ) {
            currentOnProjectsFirstLoaded()
        }
    }

    LaunchedEffect(searchRequestId, state.status, state.isSearchAvailable) {
        if (state.status != VercelConnectionStatus.RESTORING &&
            searchRequestId > 0 && searchRequestId != lastHandledSearchRequestId
        ) {
            lastHandledSearchRequestId = searchRequestId
            if (state.isSearchAvailable) {
                unavailableSearchNotice = null
                withFrameNanos { }
                if (selectedProjectId != null) {
                    closeProject()
                    withFrameNanos { }
                }
                searchFocusRequester.requestFocus()
                withFrameNanos { }
                keyboard?.show()
            } else if (state.status == VercelConnectionStatus.SAVED_UNAVAILABLE) {
                unavailableSearchNotice =
                    "Project search is unavailable while the saved Vercel dashboard is offline. Retry the connection first."
            }
        }
    }

    LaunchedEffect(state.status, state.dashboard?.projects) {
        val projectId = selectedProjectId ?: return@LaunchedEffect
        val projectStillExists = state.dashboard?.projects?.any { it.id == projectId }
        if (shouldClearSavedProjectSelection(state.status, projectStillExists)) closeProject()
    }

    // A project opened under one account closes once another account becomes active.
    LaunchedEffect(state.activeAccountId, selectedProjectId) {
        if (
            shouldCloseProjectForAccount(
                selectedProjectId = selectedProjectId,
                projectAccountId = selectedProjectAccountId,
                activeAccountId = state.activeAccountId,
            )
        ) {
            closeProject()
        }
    }

    // A removal confirmation restored from saved state disappears once its account is gone.
    LaunchedEffect(pendingRemoval, state.status, state.savedAccounts) {
        val removal = pendingRemoval ?: return@LaunchedEffect
        if (!isPendingRemovalStillValid(removal, state.status, state.savedAccounts)) pendingRemovalSaved = null
    }

    // Project analytics is Pro: close a project restored from saved state once access is locked.
    LaunchedEffect(proAccess.isConfirmedLocked, selectedProjectId) {
        if (proAccess.isConfirmedLocked && selectedProjectId != null) closeProject()
    }

    val selectedProject = selectedProjectId?.let { projectId ->
        state.dashboard?.projects?.firstOrNull { it.id == projectId }
    }
    val selectedDeployment = selectedDeploymentId?.let { deploymentId ->
        analyticsState.recentDeployments.firstOrNull { it.id == deploymentId }
    }
    val isAddingAccount = state.isAddingAccount && (
        state.status == VercelConnectionStatus.CONNECTED || state.status == VercelConnectionStatus.SAVED_UNAVAILABLE
        )

    LaunchedEffect(selectedProject?.id) {
        selectedProject?.let(vercelConnectionViewModel::openProjectAnalytics)
    }

    LaunchedEffect(selectedDeployment?.id) {
        selectedDeployment?.let(vercelConnectionViewModel::openDeployment)
    }

    // A deployment restored from saved state disappears once fresh project context omits it.
    LaunchedEffect(selectedDeploymentId, analyticsState.hasLoadedContext, analyticsState.isContextLoading) {
        if (
            selectedDeploymentId != null && selectedDeployment == null &&
            analyticsState.hasLoadedContext && !analyticsState.isContextLoading
        ) {
            selectedDeploymentId = null
            vercelConnectionViewModel.closeDeployment()
        }
    }

    BackHandler(enabled = !isAddingAccount && selectedProject != null && selectedDeployment == null) { closeProject() }
    BackHandler(enabled = !isAddingAccount && selectedProject != null && selectedDeployment != null) {
        selectedDeploymentId = null
        vercelConnectionViewModel.closeDeployment()
    }

    pendingRemoval?.let { removal ->
        VercelAccountRemovalDialog(
            removal = removal,
            accounts = state.savedAccounts,
            // A refresh never blocks removal (removal cancels it); another account change does.
            enabled = state.mutation == null,
            onConfirm = { confirmed ->
                pendingRemovalSaved = null
                closeProject()
                when (confirmed) {
                    VercelAccountRemoval.All -> vercelConnectionViewModel.removeAllAccounts()
                    is VercelAccountRemoval.One -> vercelConnectionViewModel.removeAccount(confirmed.accountId)
                }
            },
            onDismiss = { pendingRemovalSaved = null },
        )
    }

    CompositionLocalProvider(
        LocalVercelFaviconSource provides faviconSource,
        LocalVercelAvatarSource provides avatarSource,
    ) {
        when {
            isAddingAccount -> VercelAddAccountScreen(
                activeAccount = state.activeAccount,
                isBusy = state.mutation == VercelConnectionMutation.CONNECTING,
                error = state.connectError,
                onBack = vercelConnectionViewModel::cancelAddingAccount,
                onConnect = vercelConnectionViewModel::connect,
                modifier = modifier,
            )

            selectedProject != null && selectedDeployment != null -> VercelDeploymentDetailScreen(
                project = analyticsState.projectDetails ?: selectedProject,
                deployment = selectedDeployment,
                state = deploymentState,
                onBack = {
                    selectedDeploymentId = null
                    vercelConnectionViewModel.closeDeployment()
                },
                onRefresh = vercelConnectionViewModel::refreshDeploymentEvents,
                onOpenUrl = openUrl,
                modifier = modifier,
            )

            selectedProject != null -> VercelAnalyticsScreen(
                project = selectedProject,
                state = analyticsState,
                onBack = ::closeProject,
                onRefresh = vercelConnectionViewModel::refreshProjectAnalytics,
                onRangeSelected = vercelConnectionViewModel::selectAnalyticsRange,
                onEnvironmentSelected = vercelConnectionViewModel::selectAnalyticsEnvironment,
                onOpenDeployment = { deployment ->
                    selectedDeploymentId = deployment.id
                    vercelConnectionViewModel.openDeployment(deployment)
                },
                onOpenUrl = openUrl,
                gridState = analyticsGridState,
                modifier = modifier,
            )

            state.status == VercelConnectionStatus.RESTORING -> HostingLoadingScreen(modifier)
            state.status == VercelConnectionStatus.SAVED_UNAVAILABLE -> SavedVercelUnavailableWorkspace(
                account = state.savedAccount,
                accounts = state.savedAccounts,
                error = state.error ?: "The saved Vercel account could not be loaded.",
                searchNotice = unavailableSearchNotice,
                isRefreshing = state.isBusy,
                onRetry = vercelConnectionViewModel::refresh,
                onSwitchAccount = { account -> vercelConnectionViewModel.switchAccount(account.id) },
                onAddAccount = vercelConnectionViewModel::startAddingAccount,
                onRemoveAccount = {
                    closeProject()
                    vercelConnectionViewModel.removeCurrentAccount()
                },
                connectedProviderContent = connectedProviderContent,
                modifier = modifier,
            )

            state.status == VercelConnectionStatus.DISCONNECTED -> WorkspaceScreen(
                workspace = Workspace.HOSTING,
                onConnectProvider = onConnectProvider,
                onAccountAction = {},
                persistenceError = state.error,
                connectedContent = connectedProviderContent,
                connectedProviderIds = connectedProviderIds,
                searchRequestId = searchRequestId,
                modifier = modifier,
            )

            else -> ConnectedVercelWorkspace(
                dashboard = requireNotNull(state.dashboard),
                accounts = state.savedAccounts,
                accountActionsEnabled = state.mutation == null,
                isBusy = state.isBusy,
                isRefreshing = state.isRefreshing,
                isLoadingAccount = state.isLoadingAccount,
                error = state.error,
                searchFocusRequester = searchFocusRequester,
                onRefresh = {
                    if (!state.isBusy) vercelConnectionViewModel.refresh()
                },
                onSwitchAccount = { account ->
                    closeProject()
                    vercelConnectionViewModel.switchAccount(account.id)
                },
                onAddAccount = vercelConnectionViewModel::startAddingAccount,
                onRequestRemoval = { removal -> pendingRemovalSaved = removal.saved },
                onProjectSelected = { project ->
                    proAccess.requestPro { openProject(project) }
                },
                onProjectAction = { project, action ->
                    // Every long-press action is Pro, exactly like opening the project.
                    proAccess.requestPro {
                        when (action) {
                            is VercelProjectAction.OpenWebsite -> openUrl(action.url)
                            is VercelProjectAction.ViewOnVercel -> openUrl(action.url)
                            is VercelProjectAction.CopyUrl -> scope.launch {
                                runCatching {
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Project URL", action.url)))
                                }
                            }
                            VercelProjectAction.ViewAnalytics -> openProject(project)
                        }
                    }
                },
                onOpenUrl = openUrl,
                connectedProviderIds = connectedProviderIds,
                onOpenHostingProvider = onConnectProvider,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun SavedVercelUnavailableWorkspace(
    account: VercelAccountUi?,
    accounts: List<VercelAccountUi>,
    error: String,
    searchNotice: String?,
    isRefreshing: Boolean,
    onRetry: () -> Unit,
    onSwitchAccount: (VercelAccountUi) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: () -> Unit,
    connectedProviderContent: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var showDisconnectConfirmation by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    if (showDisconnectConfirmation) {
        ThemedAlertDialog(
            onDismissRequest = { showDisconnectConfirmation = false },
            title = account?.let { "Remove ${it.displayName}?" } ?: "Remove saved Vercel account?",
            message = "The encrypted token will be removed from this device only.",
            confirmText = "Remove account",
            confirmTone = ThemedActionTone.DESTRUCTIVE,
            dismissText = "Keep account",
            onConfirm = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                showDisconnectConfirmation = false
                onRemoveAccount()
            },
            enabled = !isRefreshing,
            testTag = "workspace.hosting.savedUnavailable.disconnectDialog",
        )
    }

    BoxWithConstraints(modifier) {
        val metrics = VercelLayout.page(
            availableWidthDp = maxWidth.value,
            windowWidthDp = vercelWindowWidthDp(),
            compactPaddingDp = 20f,
            maxContentWidthDp = VercelLayout.DETAIL_MAX_WIDTH_DP,
        )
        LinesPage(title = "Hosting", horizontalPadding = metrics.horizontalPadding) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("workspace.hosting.savedUnavailable"),
                contentPadding = PaddingValues(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 4.dp,
                    bottom = 28.dp,
                ),
            ) {
                item(key = "recovery") {
                    Column {
                        AccountRow(
                            title = account?.displayName ?: "Saved Vercel account",
                            summary = "Saved on this device, but not loading",
                            position = RailPosition.ONLY,
                            lineColor = Lines.colors.lineHosting,
                        ) { ProviderLogo(requireNotNull(IntegrationCatalog.provider("vercel")), Modifier.size(22.dp)) }
                        Banner(
                            title = "Couldn’t load your projects",
                            message = error,
                            tone = StatusTone.DANGER,
                            isAssertive = true,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                        searchNotice?.let { Banner(it, Modifier.padding(top = 12.dp)) }
                        Text(
                            "The encrypted account is still on this device. Adding another account does not overwrite it.",
                            modifier = Modifier.padding(top = 16.dp, bottom = 20.dp),
                            style = Lines.type.supporting,
                            color = Lines.colors.textSecondary,
                        )
                        PrimaryButton(
                            text = if (isRefreshing) "Trying again" else "Try again",
                            enabled = !isRefreshing,
                            isBusy = isRefreshing,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onRetry()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ButtonPair(Modifier.padding(top = 10.dp)) { buttonModifier ->
                            SecondaryButton(
                                text = "Add account",
                                enabled = !isRefreshing,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onAddAccount()
                                },
                                modifier = buttonModifier,
                                testTag = "workspace.hosting.savedUnavailable.addAccount",
                            )
                            SecondaryButton(
                                text = "Remove",
                                enabled = !isRefreshing,
                                isDestructive = true,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    showDisconnectConfirmation = true
                                },
                                modifier = buttonModifier,
                                testTag = "workspace.hosting.savedUnavailable.remove",
                            )
                        }
                        if (accounts.size > 1) {
                            VercelSavedAccountsList(
                                accounts = accounts,
                                activeAccountId = account?.id,
                                enabled = !isRefreshing,
                                onSwitch = onSwitchAccount,
                                modifier = Modifier.padding(top = SectionGap),
                            )
                        }
                    }
                }
                connectedProviderContent?.let { content ->
                    item(key = "connected-provider") { Box(Modifier.padding(top = SectionGap)) { content() } }
                }
            }
        }
    }
}

@Composable
private fun ConnectedVercelWorkspace(
    dashboard: VercelDashboardUi,
    accounts: List<VercelAccountUi>,
    accountActionsEnabled: Boolean,
    isBusy: Boolean,
    isRefreshing: Boolean,
    isLoadingAccount: Boolean,
    error: String?,
    searchFocusRequester: FocusRequester,
    onRefresh: () -> Unit,
    onSwitchAccount: (VercelAccountUi) -> Unit,
    onAddAccount: () -> Unit,
    onRequestRemoval: (VercelAccountRemoval) -> Unit,
    onProjectSelected: (VercelProjectUi) -> Unit,
    onProjectAction: (VercelProjectUi, VercelProjectAction) -> Unit,
    onOpenUrl: (String) -> Unit,
    connectedProviderIds: Set<String>,
    onOpenHostingProvider: (IntegrationProvider) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val visibleProjects = remember(dashboard.projects, query) { visibleVercelProjects(dashboard.projects, query) }
    val nowMillis = remember(dashboard) { System.currentTimeMillis() }

    BoxWithConstraints(modifier) {
        val metrics = VercelLayout.page(
            availableWidthDp = maxWidth.value,
            windowWidthDp = vercelWindowWidthDp(),
            compactPaddingDp = 20f,
            maxContentWidthDp = VercelLayout.DASHBOARD_MAX_WIDTH_DP,
        )
        val columns = VercelLayout.projectColumns(metrics)
        LinesPage(
            title = "Hosting",
            modifier = Modifier.testTag("workspace.hosting.connected"),
            horizontalPadding = metrics.horizontalPadding,
            actions = {
                HostingAccountMenu(
                    activeAccount = dashboard.account,
                    accounts = accounts,
                    enabled = accountActionsEnabled,
                    connectedProviderIds = connectedProviderIds,
                    onSwitchAccount = onSwitchAccount,
                    onAddAccount = onAddAccount,
                    onRequestRemoval = onRequestRemoval,
                    onOpenHostingProvider = onOpenHostingProvider,
                )
                RefreshAction(
                    isWorking = isBusy,
                    onClick = onRefresh,
                    contentDescription = "Refresh hosting projects",
                    testTag = "workspace.hosting.refresh",
                )
            },
        ) {
            Column(Modifier.fillMaxSize()) {
                ControlSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search Vercel projects",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = metrics.horizontalPadding)
                        .padding(top = 6.dp, bottom = 10.dp),
                    testTag = "workspace.hosting.searchField",
                    focusRequester = searchFocusRequester,
                )
                AppPullToRefresh(
                    isRefreshing = isRefreshing,
                    onRefresh = { if (!isBusy) onRefresh() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    testTag = "workspace.hosting.pullToRefresh",
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("workspace.hosting.projectGrid")
                            .semantics { stateDescription = vercelColumnsDescription(columns) },
                        contentPadding = PaddingValues(
                            start = metrics.horizontalPadding,
                            end = metrics.horizontalPadding,
                            bottom = 28.dp,
                        ),
                    ) {
                        projectRail(
                            dashboard = dashboard,
                            visibleProjects = visibleProjects,
                            query = query,
                            error = error,
                            isLoadingAccount = isLoadingAccount,
                            nowMillis = nowMillis,
                            columns = columns,
                            onRefresh = onRefresh,
                            onClearSearch = { query = "" },
                            onOpenUrl = onOpenUrl,
                            onProjectSelected = onProjectSelected,
                            onProjectAction = onProjectAction,
                        )
                    }
                }
            }
        }
    }
}

/** Switches between saved Vercel accounts and the other hosting platforms. */
@Composable
private fun HostingAccountMenu(
    activeAccount: VercelAccountUi,
    accounts: List<VercelAccountUi>,
    enabled: Boolean,
    connectedProviderIds: Set<String>,
    onSwitchAccount: (VercelAccountUi) -> Unit,
    onAddAccount: () -> Unit,
    onRequestRemoval: (VercelAccountRemoval) -> Unit,
    onOpenHostingProvider: (IntegrationProvider) -> Unit,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val vercel = remember { requireNotNull(IntegrationCatalog.provider("vercel")) }
    fun choose(action: () -> Unit) {
        isExpanded = false
        action()
    }
    Box {
        AccountMenuButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                isExpanded = true
            },
            contentDescription = "Switch connected hosting account",
            stateDescription = activeAccount.displayName,
            testTag = "workspace.hosting.account",
        ) {
            VercelAccountAvatar(
                account = activeAccount,
                size = 26.dp,
                modifier = Modifier.testTag("workspace.hosting.account.badge"),
                fallback = { ProviderLogo(vercel, Modifier.size(20.dp), monochrome = true) },
            )
        }
        AppMenu(isExpanded, onDismissRequest = { isExpanded = false }, testTag = "workspace.hosting.accountMenu") {
            VercelAccountMenuSection(
                accounts = accounts,
                activeAccountId = activeAccount.id,
                enabled = enabled,
                onSwitch = { account -> choose { if (account.id != activeAccount.id) onSwitchAccount(account) } },
                onAddAccount = { choose(onAddAccount) },
            )
            AppMenuDivider()
            // Connected hosting platforms first, then the ones still to connect.
            IntegrationCatalog.providers(Workspace.HOSTING)
                .filter { it.id != "vercel" }
                .sortedBy { it.id !in connectedProviderIds }
                .forEach { provider ->
                    AppMenuItem(
                        text = if (provider.id in connectedProviderIds) provider.displayName else "Connect ${provider.displayName}",
                        leading = { ProviderLogo(provider, Modifier.size(22.dp)) },
                        testTag = "workspace.hosting.connect${provider.id.replaceFirstChar(Char::uppercaseChar)}",
                        onClick = { choose { onOpenHostingProvider(provider) } },
                    )
                }
            VercelAccountRemovalMenuItems(
                accountCount = accounts.size,
                enabled = enabled,
                onRemoveCurrent = { choose { onRequestRemoval(VercelAccountRemoval.One(activeAccount.id)) } },
                onRemoveAll = { choose { onRequestRemoval(VercelAccountRemoval.All) } },
            )
        }
    }
}

/** The account's line: its stop, then every project with the newest deployment first. */
private fun LazyListScope.projectRail(
    dashboard: VercelDashboardUi,
    visibleProjects: List<VercelProjectUi>,
    query: String,
    error: String?,
    isLoadingAccount: Boolean,
    nowMillis: Long,
    columns: Int,
    onRefresh: () -> Unit,
    onClearSearch: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onProjectSelected: (VercelProjectUi) -> Unit,
    onProjectAction: (VercelProjectUi, VercelProjectAction) -> Unit,
) {
    if (!isLoadingAccount && dashboard.projects.isNotEmpty()) {
        error?.let { message ->
            item(key = "error") {
                Banner(
                    title = "Couldn’t refresh projects",
                    message = message,
                    actionText = "Try again",
                    onAction = onRefresh,
                    testTag = "workspace.hosting.refreshError",
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                )
            }
        }
        dashboard.warning?.let { warning ->
            item(key = "partial-warning") {
                Banner(
                    title = "Some project scopes did not load",
                    message = warning,
                    testTag = "workspace.hosting.partialWarning",
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                )
            }
        }
    }
    item(key = "account-summary") {
        AccountRow(
            title = dashboard.account.displayName,
            summary = when {
                isLoadingAccount -> "Loading projects"
                query.isBlank() || dashboard.projects.isEmpty() -> projectCount(dashboard.projects.size)
                else -> "${visibleProjects.size} of ${projectCount(dashboard.projects.size)}"
            },
            position = if (isLoadingAccount || visibleProjects.isNotEmpty()) RailPosition.FIRST else RailPosition.ONLY,
            lineColor = if (isLoadingAccount) Lines.colors.track else Lines.colors.lineHosting,
            modifier = Modifier.testTag("workspace.hosting.summary"),
        ) { ProviderLogo(requireNotNull(IntegrationCatalog.provider("vercel")), Modifier.size(22.dp)) }
    }
    when {
        isLoadingAccount -> item(key = "loading") {
            // A just-switched account's projects load in place.
            LoadingRail(rows = 4, startsAbove = true, modifier = Modifier.testTag("workspace.hosting.accountLoading"))
        }

        dashboard.projects.isEmpty() -> item(key = "empty") {
            val failure = error ?: dashboard.warning
            if (failure != null) {
                EmptyState(
                    title = "Couldn’t load data",
                    message = failure,
                    actionText = "Try again",
                    onAction = onRefresh,
                    testTag = "workspace.hosting.loadError",
                )
            } else {
                EmptyState(
                    title = "No projects yet",
                    message = "Create a Vercel project, then refresh this screen.",
                    actionText = "Open Vercel",
                    onAction = { onOpenUrl(VERCEL_NEW_PROJECT_URL) },
                    testTag = "workspace.hosting.noProjects",
                )
            }
        }

        visibleProjects.isEmpty() -> item(key = "no-match") {
            EmptyState(
                title = "No matches",
                message = "Nothing in your projects matches “$query”.",
                actionText = "Clear search",
                onAction = onClearSearch,
                testTag = "workspace.hosting.noMatches",
            )
        }

        else -> railItems(
            visibleProjects,
            key = { "project:${it.id}" },
            columns = columns,
            startsAbove = true,
        ) { project, position, rowModifier ->
            VercelProjectRow(
                project = project,
                position = position,
                actions = remember(project, dashboard.account) { vercelProjectActions(project, dashboard.account) },
                onOpen = { onProjectSelected(project) },
                onAction = { action -> onProjectAction(project, action) },
                nowMillis = nowMillis,
                modifier = rowModifier,
            )
        }
    }
}

private fun projectCount(count: Int): String = if (count == 1) "1 project" else "$count projects"

/** The Hosting page with blank stops while the saved account restores. */
@Composable
private fun HostingLoadingScreen(modifier: Modifier = Modifier) {
    LinesPage(
        title = "Hosting",
        modifier = modifier
            .testTag("workspace.hosting.loading")
            .semantics { contentDescription = "Loading Vercel projects" },
    ) {
        Column(Modifier.padding(horizontal = pageMargin())) {
            Box(
                Modifier
                    .padding(top = 6.dp, bottom = 10.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Lines.colors.surface, CircleShape),
            )
            LoadingRail(rows = 6)
        }
    }
}

/** Keeps identity, project, and data rows readable on narrow windows and at larger font scales. */
internal fun shouldUseStackedVercelLayout(
    availableWidthDp: Float,
    fontScale: Float,
): Boolean = availableWidthDp < 280f || fontScale >= 1.30f

internal fun shouldClearSavedProjectSelection(
    status: VercelConnectionStatus,
    projectStillExists: Boolean?,
): Boolean = when (status) {
    VercelConnectionStatus.RESTORING -> false
    VercelConnectionStatus.CONNECTED -> projectStillExists != true
    VercelConnectionStatus.DISCONNECTED,
    VercelConnectionStatus.SAVED_UNAVAILABLE,
    -> true
}

/**
 * True when an open project belongs to an account that is no longer active. A project restored
 * from saved state before its account was recorded, or while no account is known, stays open.
 */
internal fun shouldCloseProjectForAccount(
    selectedProjectId: String?,
    projectAccountId: String?,
    activeAccountId: String?,
): Boolean = selectedProjectId != null &&
    projectAccountId != null &&
    activeAccountId != null &&
    projectAccountId != activeAccountId

/** A saved removal confirmation only applies while its account (or any account) is still saved. */
internal fun isPendingRemovalStillValid(
    removal: VercelAccountRemoval,
    status: VercelConnectionStatus,
    savedAccounts: List<VercelAccountUi>,
): Boolean = when {
    status == VercelConnectionStatus.RESTORING -> true
    status == VercelConnectionStatus.DISCONNECTED -> false
    removal is VercelAccountRemoval.One -> savedAccounts.any { it.id == removal.accountId }
    else -> savedAccounts.isNotEmpty()
}

/** iOS prompts for a rating once projects first load without an error and the list is non-empty. */
internal fun shouldNotifyProjectsFirstLoaded(
    status: VercelConnectionStatus,
    projectCount: Int,
    error: String?,
): Boolean = status == VercelConnectionStatus.CONNECTED && projectCount > 0 && error == null
