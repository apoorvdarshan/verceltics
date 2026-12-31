package com.apoorvdarshan.verceltics.ui.hosting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.apiexplorer.DashboardAndCompleteApiActions
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.focusSearch
import com.apoorvdarshan.verceltics.ui.components.lines.AccountRow
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.DeploymentRailRow
import com.apoorvdarshan.verceltics.ui.components.lines.DeploymentStop
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RailRow
import com.apoorvdarshan.verceltics.ui.components.lines.RailTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.pressableRow
import com.apoorvdarshan.verceltics.ui.components.lines.railItems
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.vercel.VercelProjectIcon
import com.apoorvdarshan.verceltics.ui.vercel.vercelShortRelativeTime

/** One site, service or app of a host. */
@Immutable
internal data class HostedItem(
    val id: String,
    val name: String,
    val caption: String?,
    val status: String?,
    val testTag: String,
)

/**
 * A host's first page, shared by Netlify and the generic hosts: the account, everything it runs on
 * the line below, and the ways on. [notices] holds the banners between the search field and the line.
 */
@Composable
internal fun HostDashboard(
    provider: IntegrationProvider,
    tag: String,
    accountName: String,
    avatarUrl: String?,
    itemsTitle: String,
    items: List<HostedItem>,
    filter: (query: String) -> List<HostedItem>,
    isStale: Boolean,
    metrics: ProviderContentMetrics,
    isRefreshing: Boolean,
    isBusy: Boolean,
    removeLabel: String,
    searchPlaceholder: String,
    searchFocusRequestId: Int,
    onRefresh: () -> Unit,
    onOpen: (id: String) -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenCompleteApi: () -> Unit,
    onDisconnect: () -> Unit,
    notices: LazyListScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var query by rememberSaveable { mutableStateOf("") }
    var lastHandledSearchFocusRequestId by rememberSaveable { mutableIntStateOf(0) }
    val visible = remember(items, query) { filter(query) }
    val isSearching = query.isNotBlank()

    LaunchedEffect(searchFocusRequestId) {
        if (searchFocusRequestId > 0 && searchFocusRequestId != lastHandledSearchFocusRequestId) {
            lastHandledSearchFocusRequestId = searchFocusRequestId
            listState.focusSearch(searchFocusRequester, keyboard)
        }
    }
    AppPullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
        enabled = !isBusy || isRefreshing,
        testTag = "$tag.dashboardRefresh",
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("$tag.dashboard"),
            contentPadding = metrics.contentPadding(top = 4.dp, bottom = 40.dp),
        ) {
            item("search") {
                ControlSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = searchPlaceholder,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    testTag = "$tag.search",
                    focusRequester = searchFocusRequester,
                    onSearch = { keyboard?.hide() },
                )
            }
            notices()
            item("summary") {
                AccountRow(
                    title = accountName,
                    summary = hostSummary(visible.size, items.size, itemsTitle, isStale),
                    position = RailPosition.of(hasLineAbove = false, hasLineBelow = visible.isNotEmpty()),
                    lineColor = Lines.colors.lineHosting,
                    modifier = Modifier.testTag("$tag.summary"),
                ) { ProviderAccountAvatar(provider, avatarUrl, size = 22.dp) }
            }
            if (visible.isEmpty()) {
                item("empty") {
                    EmptyState(
                        title = if (isSearching) "No matches" else "No ${itemsTitle.lowercase()} yet",
                        message = if (isSearching) {
                            "Nothing matches “${query.trim()}”."
                        } else {
                            "${provider.displayName} didn’t return any ${itemsTitle.lowercase()} for this account."
                        },
                        actionText = if (isSearching) "Clear search" else null,
                        onAction = { query = "" },
                        testTag = "$tag.empty",
                    )
                }
            }
            railItems(visible, key = { "item-${it.id}" }, columns = if (metrics.isRegular) 2 else 1, startsAbove = true) { item, position, modifier ->
                HostedItemRow(item, position, modifier) {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onOpen(item.id)
                }
            }
            item("actions") {
                DashboardAndCompleteApiActions(
                    onOpenDashboard = onOpenDashboard,
                    onOpenCompleteApi = onOpenCompleteApi,
                    dashboardTestTag = "$tag.openDashboard",
                    completeApiTestTag = "$tag.completeApi",
                    modifier = Modifier.padding(top = 22.dp),
                )
            }
            item("disconnect") {
                TextAction(
                    removeLabel,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDisconnect()
                    },
                    color = Lines.colors.danger,
                    enabled = !isBusy,
                    modifier = Modifier.padding(top = 14.dp),
                    testTag = "$tag.disconnect",
                )
            }
        }
    }
}

/** "5 sites", "2 of 5 sites" while searching, and a note when the list is an old copy. */
internal fun hostSummary(visibleCount: Int, count: Int, itemsTitle: String, isStale: Boolean): String {
    val total = countLabel(count, itemsTitle)
    return listOfNotNull(
        if (visibleCount == count) total else "$visibleCount of $total",
        "saved earlier".takeIf { isStale },
    ).joinToString(", ")
}

@Composable
private fun HostedItemRow(item: HostedItem, position: RailPosition, modifier: Modifier, onClick: () -> Unit) {
    val tone = item.status?.let { hostingStatusTone(it).lines }
    RailRow(
        position = position,
        lineColor = Lines.colors.lineHosting,
        stop = { VercelProjectIcon(domain = null, name = item.name) },
        modifier = modifier
            .testTag(item.testTag)
            .pressableRow(onClickLabel = "Open ${item.name} details", onClick = onClick),
    ) {
        RailTitle(item.name, overflow = TextOverflow.MiddleEllipsis)
        item.caption?.let { SupportingText(it) }
        // Quiet when healthy: only a state worth a look is spelled out.
        if (tone == StatusTone.WARNING || tone == StatusTone.DANGER || tone == StatusTone.PROGRESS) {
            StatusText(item.status.sentenceCase(), tone, Modifier.padding(top = 5.dp).testTag("${item.testTag}.status"))
        }
    }
}

/** One deployment, release, build job or machine, newest first. */
@Composable
internal fun HostHistoryRow(
    title: String,
    status: String,
    position: RailPosition,
    testTag: String,
    modifier: Modifier = Modifier,
    commitMessage: String? = null,
    branch: String? = null,
    note: String? = null,
    createdAtMillis: Long? = null,
) {
    val stop = hostingStop(status)
    val message = commitMessage?.takeIf { it.isNotBlank() && it != title }
    DeploymentRailRow(
        position = position,
        isPreview = false,
        stop = stop,
        modifier = modifier.testTag(testTag).semantics(mergeDescendants = true) { },
    ) {
        RailTitle(message ?: title, maxLines = 2)
        Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Quiet when healthy: a finished run ends in its age, any other one in its state.
            val time = createdAtMillis?.let { vercelShortRelativeTime(it) }
            val state = if (stop == DeploymentStop.DONE) time else status.sentenceCase()
            val context = branch?.takeIf(String::isNotBlank)?.let { "From $it" }
                ?: if (message != null) title else time.takeIf { it != state } ?: status.sentenceCase().takeIf { it != state }
            val stateColor = when (stop) {
                DeploymentStop.FAILED -> Lines.colors.danger
                DeploymentStop.BUILDING -> Lines.colors.lineHosting
                else -> Lines.colors.textSecondary
            }
            context?.let { SupportingText(it, modifier = Modifier.weight(1f)) }
            state?.let { SupportingText(it, color = stateColor) }
        }
        note?.takeIf(String::isNotBlank)?.let { SupportingText(it, maxLines = 4) }
    }
}

/** Stopped, replaced and canceled runs ended on purpose, so they are grey rather than red. */
internal fun hostingStop(status: String): DeploymentStop = when {
    listOf("cancel", "stopped", "inactive", "deactiv").any { status.contains(it, ignoreCase = true) } -> DeploymentStop.CANCELED
    else -> when (hostingStatusTone(status)) {
        HostingStatusTone.DANGER -> DeploymentStop.FAILED
        HostingStatusTone.PROGRESS, HostingStatusTone.WARNING -> DeploymentStop.BUILDING
        HostingStatusTone.SUCCESS, HostingStatusTone.NEUTRAL -> DeploymentStop.DONE
    }
}

internal val HostingStatusTone.lines: StatusTone
    get() = when (this) {
        HostingStatusTone.SUCCESS -> StatusTone.HEALTHY
        HostingStatusTone.WARNING -> StatusTone.WARNING
        HostingStatusTone.DANGER -> StatusTone.DANGER
        HostingStatusTone.PROGRESS -> StatusTone.PROGRESS
        HostingStatusTone.NEUTRAL -> StatusTone.NEUTRAL
    }

/** A saved account that could not be loaded: what happened, then try again or remove it. */
@Composable
internal fun SavedAccountRecovery(
    provider: IntegrationProvider,
    accountName: String?,
    error: String?,
    notice: String?,
    sidePadding: Dp,
    isBusy: Boolean,
    isRefreshing: Boolean,
    removeLabel: String,
    tag: String,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
    onContinueWithGoogle: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("$tag.savedUnavailable")
            .padding(start = sidePadding, end = sidePadding, bottom = 32.dp)
            .widthIn(max = 560.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AccountRow(
            title = accountName ?: "Saved ${provider.displayName} account",
            summary = "Saved on this device, but not loading",
            position = RailPosition.ONLY,
            lineColor = Lines.colors.lineHosting,
        ) { ProviderLogo(provider, Modifier.size(22.dp)) }
        error?.let { Banner(it, title = "Couldn’t load the account", tone = StatusTone.DANGER, isAssertive = true) }
        notice?.let { Banner(it, tone = StatusTone.NEUTRAL) }
        onContinueWithGoogle?.let {
            PrimaryButton(
                "Continue with Google",
                onClick = it,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                testTag = "$tag.continueWithGoogle",
            )
        }
        val refresh = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onRefresh()
        }
        val refreshText = if (isRefreshing) "Trying again" else "Try again"
        if (onContinueWithGoogle == null) {
            PrimaryButton(
                refreshText,
                onClick = refresh,
                enabled = !isBusy,
                isBusy = isRefreshing,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                testTag = "$tag.recovery.refresh",
            )
        } else {
            SecondaryButton(
                refreshText,
                onClick = refresh,
                enabled = !isBusy,
                isBusy = isRefreshing,
                modifier = Modifier.fillMaxWidth(),
                testTag = "$tag.recovery.refresh",
            )
        }
        SecondaryButton(
            removeLabel,
            onClick = onDisconnect,
            enabled = !isBusy,
            isDestructive = true,
            modifier = Modifier.fillMaxWidth(),
            testTag = "$tag.disconnect",
        )
    }
}
