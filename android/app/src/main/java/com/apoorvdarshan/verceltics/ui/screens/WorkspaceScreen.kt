package com.apoorvdarshan.verceltics.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.domain.Workspace
import com.apoorvdarshan.verceltics.ui.components.AccountMenuButton
import com.apoorvdarshan.verceltics.ui.components.AddConnectionRow
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuDivider
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.AppToolbarAction
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.ProviderMark
import com.apoorvdarshan.verceltics.ui.components.SheetHandle
import com.apoorvdarshan.verceltics.ui.components.fadeAtBottom
import com.apoorvdarshan.verceltics.ui.components.focusSearch
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Chevron
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.PageTitle
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.pageMargin
import com.apoorvdarshan.verceltics.ui.components.lines.pressableRow
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlinx.coroutines.flow.first

/**
 * Native Android counterpart to the SwiftUI workspace roots.
 *
 * Connection state stays outside this view. The app shell can supply truthful connected content
 * without coupling the catalog UI to provider storage or network code.
 *
 * When [hubSearchQuery] is non-null the connected hub shows a search field above its cards (the
 * shell filters the cards it supplies), and Search requests focus that field instead of opening
 * the "Connect an integration" catalog. [onRefresh] enables pull-to-refresh for connected hubs.
 */
@Composable
fun WorkspaceScreen(
    workspace: Workspace,
    onConnectProvider: (IntegrationProvider) -> Unit,
    onAccountAction: () -> Unit,
    modifier: Modifier = Modifier,
    /** Opens a connected provider from the account menu; the catalog calls [onConnectProvider] instead. */
    onOpenProvider: (IntegrationProvider) -> Unit = onConnectProvider,
    persistenceError: String? = null,
    connectedContent: (@Composable () -> Unit)? = null,
    searchRequestId: Int = 0,
    connectedProviderIds: Set<String> = emptySet(),
    hubSearchQuery: String? = null,
    onHubSearchQueryChange: (String) -> Unit = {},
    hubSearchMatchCount: Int = 0,
    onRefresh: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
) {
    var showsConnectionCatalog by rememberSaveable(workspace.id) { mutableStateOf(false) }
    var selectedCategoryId by rememberSaveable(workspace.id) { mutableStateOf(workspace.id) }
    var lastHandledSearchRequestId by rememberSaveable(workspace.id) { mutableIntStateOf(0) }
    var catalogFocusRequestId by rememberSaveable(workspace.id) { mutableIntStateOf(0) }
    val selectedCategory = Workspace.entries.firstOrNull { it.id == selectedCategoryId } ?: workspace
    val showsHubSearch = hubSearchQuery != null && connectedContent != null
    val activeHubQuery = hubSearchQuery?.takeIf { showsHubSearch }?.trim().orEmpty()
    val hubSearchFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(searchRequestId) {
        if (searchRequestId > 0 && searchRequestId != lastHandledSearchRequestId) {
            lastHandledSearchRequestId = searchRequestId
            if (showsHubSearch) {
                // Search the connected hub like iOS `.searchable`; the catalog is only for adding.
                listState.focusSearch(hubSearchFocusRequester, keyboard)
            } else {
                selectedCategoryId = workspace.id
                showsConnectionCatalog = true
                catalogFocusRequestId += 1
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("workspace.${workspace.id}"),
    ) {
        WorkspaceTopBar(
            workspace = workspace,
            connectedProviders = IntegrationCatalog.providers(workspace).filter { it.id in connectedProviderIds },
            onSelectProvider = onOpenProvider,
            onAccountAction = {
                selectedCategoryId = workspace.id
                showsConnectionCatalog = true
                onAccountAction()
            },
        )

        AppPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = { onRefresh?.invoke() },
            enabled = onRefresh != null && connectedContent != null,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            testTag = "workspace.${workspace.id}.refresh",
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(
                        if (connectedContent == null) {
                            "workspace.${workspace.id}.empty"
                        } else {
                            "workspace.${workspace.id}.connected"
                        },
                    ),
                contentPadding = PaddingValues(start = pageMargin(), end = pageMargin(), bottom = 32.dp),
                verticalArrangement = if (connectedContent == null) Arrangement.Center else Arrangement.Top,
                horizontalAlignment = if (connectedContent == null) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                if (persistenceError != null) {
                    item(key = "persistence-error") {
                        Banner(
                            title = persistenceErrorTitle(workspace),
                            message = persistenceError,
                            tone = StatusTone.DANGER,
                            isAssertive = true,
                            testTag = "workspace.${workspace.id}.persistenceError",
                            modifier = Modifier
                                .widthIn(max = if (connectedContent == null) WorkspaceEmptyMaxWidth else WorkspaceConnectedMaxWidth)
                                .padding(top = 8.dp, bottom = 16.dp),
                        )
                    }
                }

                if (connectedContent == null) {
                    item(key = "empty-state") {
                        val copy = workspaceEmptyCopy(workspace)
                        EmptyState(
                            title = copy.title,
                            message = copy.message,
                            actionText = copy.actionTitle,
                            onAction = {
                                selectedCategoryId = workspace.id
                                showsConnectionCatalog = true
                            },
                            actionTestTag = "workspace.${workspace.id}.connect",
                            modifier = Modifier.widthIn(max = WorkspaceEmptyMaxWidth),
                        )
                    }
                } else {
                    if (showsHubSearch) {
                        item(key = "hub-search") {
                            ControlSearchField(
                                value = hubSearchQuery.orEmpty(),
                                onValueChange = onHubSearchQueryChange,
                                placeholder = workspaceHubSearchPlaceholder(workspace),
                                focusRequester = hubSearchFocusRequester,
                                onSearch = { keyboard?.hide() },
                                modifier = Modifier
                                    .widthIn(max = WorkspaceConnectedMaxWidth)
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 10.dp),
                                testTag = "workspace.${workspace.id}.hubSearch",
                            )
                        }
                    }
                    if (activeHubQuery.isNotEmpty() && hubSearchMatchCount == 0) {
                        item(key = "hub-search-empty") {
                            Text(
                                text = workspaceHubSearchEmptyMessage(workspace, activeHubQuery),
                                modifier = Modifier
                                    .widthIn(max = WorkspaceConnectedMaxWidth)
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp)
                                    .testTag("workspace.${workspace.id}.hubSearchEmpty"),
                                color = Lines.colors.textSecondary,
                                style = Lines.type.body,
                            )
                        }
                    }
                    // One item: the last stop continues the line of the services above it.
                    item(key = "connected-content") {
                        Column(Modifier.widthIn(max = WorkspaceConnectedMaxWidth)) {
                            connectedContent()
                            val copy = workspaceAdditionalConnectionCopy(workspace)
                            AddConnectionRow(
                                workspace = workspace,
                                title = copy.title,
                                message = copy.message,
                                continuesLine = activeHubQuery.isEmpty() || hubSearchMatchCount > 0,
                                onClick = {
                                    selectedCategoryId = workspace.id
                                    showsConnectionCatalog = true
                                },
                                testTag = "workspace.${workspace.id}.connect",
                            )
                        }
                    }
                }
            }
        }
    }

    if (showsConnectionCatalog) {
        var dragOffset by remember { mutableFloatStateOf(0f) }
        var isDragging by remember { mutableStateOf(false) }
        val density = LocalDensity.current
        val dismissDistance = with(density) { 80.dp.toPx() }
        val flingDistance = with(density) { 16.dp.toPx() }
        val dismissVelocity = with(density) { 1200.dp.toPx() }
        val animatedOffset by animateFloatAsState(
            targetValue = dragOffset,
            animationSpec = if (isDragging) snap() else spring(),
            label = "connection.catalog.drag",
        )
        // Only the header owns dismissal gestures; provider-list scrolling never moves the picker.
        val dismissGesture = Modifier.draggable(
            state = rememberDraggableState { delta ->
                dragOffset = (dragOffset + delta).coerceAtLeast(0f)
            },
            orientation = Orientation.Vertical,
            onDragStarted = { isDragging = true },
            onDragStopped = { velocity ->
                isDragging = false
                if (dragOffset >= dismissDistance ||
                    (dragOffset >= flingDistance && velocity >= dismissVelocity)
                ) {
                    showsConnectionCatalog = false
                } else {
                    dragOffset = 0f
                }
            },
        )
        Dialog(
            onDismissRequest = { showsConnectionCatalog = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = animatedOffset }
                    .testTag("connection.catalog"),
                color = Lines.colors.canvas,
            ) {
                ConnectionCatalog(
                    selectedCategory = selectedCategory,
                    onCategorySelected = { selectedCategoryId = it.id },
                    focusRequestId = catalogFocusRequestId,
                    connectedProviderIds = connectedProviderIds,
                    onProviderSelected = { provider ->
                        showsConnectionCatalog = false
                        onConnectProvider(provider)
                    },
                    onDismiss = { showsConnectionCatalog = false },
                    headerModifier = dismissGesture,
                )
            }
        }
    }
}

@Composable
private fun WorkspaceTopBar(
    workspace: Workspace,
    onAccountAction: () -> Unit,
    connectedProviders: List<IntegrationProvider>,
    onSelectProvider: (IntegrationProvider) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable(workspace.id) { mutableStateOf(false) }
    AppToolbar(title = workspace.displayName) {
        if (connectedProviders.isEmpty()) {
            AccountMenuButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onAccountAction()
                },
                contentDescription = "Manage ${workspace.displayName.lowercase()} accounts",
                testTag = "workspace.${workspace.id}.account",
            ) { Icon(Icons.Rounded.AccountCircle, contentDescription = null, Modifier.size(22.dp)) }
            return@AppToolbar
        }
        Box {
            AccountMenuButton(
                connectedProviders.first(),
                onClick = { expanded = true },
                contentDescription = "Switch connected ${workspace.displayName.lowercase()} account",
                testTag = "workspace.${workspace.id}.account",
            )
            AppMenu(expanded, onDismissRequest = { expanded = false }) {
                connectedProviders.forEach { provider ->
                    AppMenuItem(
                        text = provider.displayName,
                        leading = { ProviderLogo(provider, Modifier.size(20.dp)) },
                        onClick = {
                            expanded = false
                            onSelectProvider(provider)
                        },
                    )
                }
                AppMenuDivider()
                AppMenuItem(
                    text = "Add account",
                    icon = Icons.Rounded.Add,
                    onClick = {
                        expanded = false
                        onAccountAction()
                    },
                )
            }
        }
    }
}

/**
 * Hosting / Registrars / Sites provider picker shared by the "connect" sheet and the full-screen
 * first-connection flow (iOS `LoginView`). [onDismiss] adds a close button, [showsDragHandle] the
 * sheet handle, and [footer] optional content pinned below the list.
 */
@Composable
internal fun ConnectionCatalog(
    selectedCategory: Workspace,
    onCategorySelected: (Workspace) -> Unit,
    focusRequestId: Int,
    connectedProviderIds: Set<String>,
    onProviderSelected: (IntegrationProvider) -> Unit,
    modifier: Modifier = Modifier,
    title: String = connectionSectionTitle(selectedCategory),
    subtitle: String? = null,
    onDismiss: (() -> Unit)? = null,
    headerModifier: Modifier = Modifier,
    showsDragHandle: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
) {
    val providers = IntegrationCatalog.providers(selectedCategory)
    var query by rememberSaveable(selectedCategory.id) { mutableStateOf("") }
    var lastHandledFocusRequestId by rememberSaveable(selectedCategory.id) {
        mutableIntStateOf(0)
    }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val windowInfo = LocalWindowInfo.current
    val visibleProviders = remember(providers, query) {
        val normalized = query.trim()
        if (normalized.isEmpty()) {
            providers
        } else {
            providers.filter { provider ->
                provider.displayName.contains(normalized, ignoreCase = true) ||
                    provider.description.contains(normalized, ignoreCase = true) ||
                    provider.authenticationModes.any { mode ->
                        mode.displayName.contains(normalized, ignoreCase = true)
                    }
            }
        }
    }

    LaunchedEffect(focusRequestId) {
        if (focusRequestId > 0 && focusRequestId != lastHandledFocusRequestId) {
            // The full-screen dialog must own window focus before it can open the keyboard.
            snapshotFlow { windowInfo.isWindowFocused }.first { it }
            lastHandledFocusRequestId = focusRequestId
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            // Centered and capped on tablets and wide windows.
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = WorkspaceCatalogMaxWidth)
            .fillMaxWidth(),
    ) {
        Column(headerModifier.fillMaxWidth().testTag("connection.catalog.dragHandle")) {
            if (showsDragHandle) SheetHandle(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Rail.PageMargin, end = 8.dp, top = if (showsDragHandle) 8.dp else 20.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f).padding(top = 6.dp)) {
                    PageTitle(title)
                    subtitle?.let {
                        Text(it, Modifier.padding(top = 6.dp), style = Lines.type.body, color = Lines.colors.textSecondary)
                    }
                }
                if (onDismiss != null) {
                    AppToolbarAction(onClick = onDismiss, testTag = "connection.catalog.close") {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", Modifier.size(24.dp))
                    }
                }
            }
        }
        SegmentedChoice(
            choices = Workspace.entries.map {
                Choice(it, it.displayName, testTag = "connection.category.${it.id}", contentDescription = it.displayName)
            },
            selected = selectedCategory,
            onSelected = onCategorySelected,
            stacked = usesStackedConnectionCategoryLayout(LocalDensity.current.fontScale),
            modifier = Modifier
                .padding(start = Rail.PageMargin, end = Rail.PageMargin, top = 20.dp)
                .testTag("connection.categoryPicker"),
        )
        ControlSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search ${selectedCategory.displayName.lowercase()}",
            focusRequester = focusRequester,
            onSearch = { keyboard?.hide() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Rail.PageMargin, top = 12.dp, end = Rail.PageMargin),
            testTag = "connection.catalog.search",
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                .fadeAtBottom(Lines.colors.canvas)
                .testTag("connection.catalog.${selectedCategory.id}"),
            contentPadding = PaddingValues(start = Rail.PageMargin, top = 10.dp, end = Rail.PageMargin, bottom = 32.dp),
        ) {
            itemsIndexed(visibleProviders, key = { _, provider -> provider.id }) { index, provider ->
                val isSupported = provider.id in SupportedProviderIds
                if (index > 0) HorizontalDivider(Modifier.padding(start = CatalogTextStart), color = Lines.colors.divider)
                ConnectionProviderRow(
                    provider = provider,
                    isSupported = isSupported,
                    isConnected = isSupported && provider.id in connectedProviderIds,
                    onClick = { onProviderSelected(provider) },
                )
            }
            if (visibleProviders.isEmpty()) {
                item(key = "no-results") {
                    Text(
                        text = "No ${selectedCategory.displayName.lowercase()} services match “$query”.",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        color = Lines.colors.textSecondary,
                        style = Lines.type.body,
                    )
                }
            }
        }
        footer?.invoke()
    }
}

private val CatalogTextStart = 58.dp

@Composable
private fun ConnectionProviderRow(
    provider: IntegrationProvider,
    isSupported: Boolean,
    isConnected: Boolean,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider.${provider.id}")
            .semantics {
                contentDescription = when {
                    !isSupported -> "${provider.displayName}. Planned integration"
                    isConnected -> "${provider.displayName}. Connected. Add an account or update this one"
                    else -> "Connect ${provider.displayName}. ${provider.description}"
                }
                if (isConnected) stateDescription = "Connected"
            }
            .pressableRow(enabled = isSupported) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            }
            .heightIn(min = 72.dp)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ProviderMark(provider, size = 44.dp)
        Column(Modifier.weight(1f)) {
            Text(provider.displayName, style = Lines.type.rowTitle, color = Lines.colors.textPrimary)
            SupportingText(provider.description, maxLines = 3)
        }
        when {
            isConnected -> StatusText("Connected", StatusTone.HEALTHY, Modifier.testTag("provider.${provider.id}.connected"))
            isSupported -> Chevron()
            else -> Text("Planned", style = Lines.type.small, color = Lines.colors.textTertiary)
        }
    }
}

internal fun usesStackedConnectionCategoryLayout(fontScale: Float): Boolean = fontScale >= 1.3f

private data class WorkspaceCopy(val title: String, val message: String, val actionTitle: String = "")

private fun workspaceAdditionalConnectionCopy(workspace: Workspace): WorkspaceCopy = when (workspace) {
    Workspace.HOSTING -> WorkspaceCopy("Connect another host", "Vercel, Cloudflare, Netlify and seven more")
    Workspace.REGISTRARS -> WorkspaceCopy("Connect another registrar", "Your saved accounts stay connected")
    Workspace.SITES -> WorkspaceCopy("Connect another service", "Search, analytics, speed and uptime")
}

private fun workspaceEmptyCopy(workspace: Workspace): WorkspaceCopy = when (workspace) {
    Workspace.HOSTING -> WorkspaceCopy(
        title = "No hosting connected",
        message = "Connect a host to see your projects, deployments, logs and analytics.",
        actionTitle = "Connect hosting",
    )
    Workspace.REGISTRARS -> WorkspaceCopy(
        title = "No registrar connected",
        message = "Connect a registrar to see when your domains expire and how they are set up.",
        actionTitle = "Connect registrar",
    )
    Workspace.SITES -> WorkspaceCopy(
        title = "No site service connected",
        message = "Connect search, analytics, speed or uptime for your sites.",
        actionTitle = "Connect a service",
    )
}

/** Empty states and single-column prompts stay narrow, like the iOS 560pt empty state frame. */
internal val WorkspaceEmptyMaxWidth: Dp = 560.dp

/** Connected hub rows stay readable on tablets and wide windows instead of stretching. */
internal val WorkspaceConnectedMaxWidth: Dp = 720.dp

/** Provider picker width cap on tablets and wide windows. */
internal val WorkspaceCatalogMaxWidth: Dp = 720.dp

internal fun workspaceHubSearchPlaceholder(workspace: Workspace): String = when (workspace) {
    Workspace.HOSTING -> "Search hosting accounts"
    Workspace.REGISTRARS -> "Search registrars and domains"
    Workspace.SITES -> "Search site services"
}

internal fun workspaceHubSearchEmptyMessage(workspace: Workspace, query: String): String = when (workspace) {
    Workspace.HOSTING -> "No connected hosts match “$query”."
    Workspace.REGISTRARS -> "No connected registrars or domains match “$query”."
    Workspace.SITES -> "No connected site services match “$query”."
}

private fun persistenceErrorTitle(workspace: Workspace): String = when (workspace) {
    Workspace.HOSTING -> "Couldn’t open saved hosting accounts"
    Workspace.REGISTRARS -> "Couldn’t open saved registrar accounts"
    Workspace.SITES -> "Couldn’t open saved site services"
}

private fun connectionSectionTitle(workspace: Workspace): String = when (workspace) {
    Workspace.HOSTING -> "Connect a hosting platform"
    Workspace.REGISTRARS -> "Connect a registrar"
    Workspace.SITES -> "Connect a site service"
}

private val SupportedProviderIds = setOf(
    "vercel",
    "cloudflare",
    "netlify",
    "railway",
    "render",
    "digitalOcean",
    "heroku",
    "fly",
    "firebase",
    "awsAmplify",
    "nameDotCom",
    "namecheap",
    "porkbun",
    "spaceship",
    "dynadot",
    "nameSilo",
    "gandi",
    "goDaddy",
    "pageSpeed",
    "googleSearchConsole",
    "googleAnalytics",
    "bingWebmaster",
    "clarity",
    "plausible",
    "umami",
    "uptimeRobot",
    "betterStack",
)
