package com.apoorvdarshan.verceltics.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.VercelConnectionMutation
import com.apoorvdarshan.verceltics.ui.VercelConnectionStatus
import com.apoorvdarshan.verceltics.ui.VercelConnectionViewModel
import com.apoorvdarshan.verceltics.ui.VercelProjectUi
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormHeader
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormPage
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.RefreshAction
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RailRow
import com.apoorvdarshan.verceltics.ui.components.lines.RailTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.vercel.ProtectVercelCredentialWindow
import com.apoorvdarshan.verceltics.ui.vercel.VERCEL_TOKEN_NOTE
import com.apoorvdarshan.verceltics.ui.vercel.VercelConnectErrorNotice
import com.apoorvdarshan.verceltics.ui.vercel.VercelProjectIcon
import com.apoorvdarshan.verceltics.ui.vercel.VercelSavedAccountsList
import com.apoorvdarshan.verceltics.ui.vercel.VercelTokenConnectForm
import com.apoorvdarshan.verceltics.ui.vercel.visibleVercelProjects
import java.text.DateFormat
import java.util.Date

/**
 * Vercel's connection page: the token form until an account is saved, then the account, its
 * projects and the account actions. Providers without their own page only say so here.
 */
@Composable
fun ProviderDetailScreen(
    provider: IntegrationProvider,
    vercelConnectionViewModel: VercelConnectionViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (provider.id != "vercel") {
        Column(modifier.testTag("providerDetail.${provider.id}")) {
            AppToolbar(title = null, leading = { BackAction(onBack, testTag = "providerDetail.back") })
            EmptyState(
                title = "Connection unavailable",
                message = "${provider.displayName} connections are not available in this version.",
                modifier = Modifier.padding(horizontal = Rail.PageMargin),
                testTag = "providerDetail.connectPlaceholder",
            )
        }
        return
    }

    ProtectVercelCredentialWindow()
    val state by vercelConnectionViewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var showDisconnectConfirmation by rememberSaveable { mutableStateOf(false) }
    var projectQuery by rememberSaveable { mutableStateOf("") }
    val isSaved = state.status == VercelConnectionStatus.CONNECTED ||
        state.status == VercelConnectionStatus.SAVED_UNAVAILABLE
    val isAddingAccount = state.isAddingAccount && isSaved

    if (showDisconnectConfirmation) {
        ThemedAlertDialog(
            onDismissRequest = { showDisconnectConfirmation = false },
            title = state.activeAccount?.let { "Remove ${it.displayName}?" } ?: "Disconnect Vercel?",
            message = "The saved token will be removed from this device only.",
            confirmText = "Remove account",
            confirmTone = ThemedActionTone.DESTRUCTIVE,
            dismissText = "Keep account",
            onConfirm = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                showDisconnectConfirmation = false
                projectQuery = ""
                vercelConnectionViewModel.removeCurrentAccount()
            },
            testTag = "vercel.disconnectDialog",
        )
    }

    Column(modifier.testTag("providerDetail.vercel")) {
        AppToolbar(title = null, leading = { BackAction(onBack, testTag = "providerDetail.back") }) {
            if (state.dashboard != null && !isAddingAccount) {
                RefreshAction(
                    isWorking = state.isBusy,
                    onClick = vercelConnectionViewModel::refresh,
                    contentDescription = "Refresh Vercel projects",
                    workingDescription = "Refreshing Vercel projects",
                    testTag = "vercel.refresh",
                )
            }
        }
        ConnectionFormPage(Modifier.testTag("vercel.connection")) {
            when {
                state.status == VercelConnectionStatus.RESTORING -> {
                    ConnectionFormHeader(provider, "Vercel", "Opening your saved account.")
                    LoadingRail(rows = 5, modifier = Modifier.testTag("vercel.restoring"), contentDescription = "Restoring saved Vercel account")
                }

                // Adding keeps every saved account; an already saved token is updated in place.
                isAddingAccount -> {
                    ConnectionFormHeader(
                        provider,
                        "Add Vercel account",
                        state.activeAccount?.let { "${it.displayName} stays connected." } ?: VERCEL_TOKEN_NOTE,
                    )
                    VercelTokenConnectForm(
                        isBusy = state.mutation == VercelConnectionMutation.CONNECTING,
                        error = state.connectError,
                        onConnect = vercelConnectionViewModel::connect,
                    )
                    SecondaryButton(
                        text = "Cancel",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            vercelConnectionViewModel.cancelAddingAccount()
                        },
                        enabled = state.mutation != VercelConnectionMutation.CONNECTING,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "vercel.cancelAddAccount",
                    )
                }

                isSaved -> {
                    val account = state.dashboard?.account ?: state.savedAccount
                    ConnectionFormHeader(provider, account?.displayName ?: "Saved Vercel account", account?.email ?: "Connected with a personal access token")
                    val dashboard = state.dashboard
                    if (dashboard == null) {
                        Banner(
                            title = "Saved, but not loading",
                            message = "The account is still encrypted on this device. Adding another one keeps it saved.",
                            actionText = if (state.isBusy) "Trying again" else "Try again",
                            actionEnabled = !state.isBusy,
                            onAction = vercelConnectionViewModel::refresh,
                        )
                    } else {
                        dashboard.warning?.let { Banner(it) }
                        VercelProjects(dashboard.projects, projectQuery, onQueryChange = { projectQuery = it })
                    }
                    if (state.savedAccounts.size > 1) {
                        VercelSavedAccountsList(
                            accounts = state.savedAccounts,
                            activeAccountId = account?.id,
                            enabled = !state.isBusy,
                            onSwitch = { vercelConnectionViewModel.switchAccount(it.id) },
                        )
                    }
                    state.error?.let { VercelConnectErrorNotice(it) }
                    SecondaryButton(
                        text = "Add another account",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            vercelConnectionViewModel.startAddingAccount()
                        },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "vercel.addAccount",
                    )
                    SecondaryButton(
                        text = "Remove account",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            showDisconnectConfirmation = true
                        },
                        enabled = !state.isBusy,
                        isDestructive = true,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "vercel.disconnect",
                    )
                }

                else -> {
                    ConnectionFormHeader(provider, "Connect Vercel", VERCEL_TOKEN_NOTE)
                    VercelTokenConnectForm(
                        isBusy = state.isBusy,
                        error = state.error,
                        onConnect = vercelConnectionViewModel::connect,
                    )
                }
            }
        }
    }
}

/** The first projects of the connected account; Hosting has the complete list. */
@Composable
private fun VercelProjects(projects: List<VercelProjectUi>, query: String, onQueryChange: (String) -> Unit) {
    val visible = remember(projects, query) { visibleVercelProjects(projects, query) }
    val preview = remember(visible) { providerDetailProjectPreview(visible) }
    Column {
        SectionTitle("Projects")
        if (projects.size > 1) {
            ControlSearchField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = "Search Vercel projects",
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                testTag = "vercel.projects.search",
            )
        }
        when {
            projects.isEmpty() -> SupportingText("This account has no projects yet.", maxLines = 2)
            visible.isEmpty() -> SupportingText("No project matches “$query”.", Modifier.padding(top = 12.dp), maxLines = 2)
            else -> preview.forEachIndexed { index, project ->
                RailRow(
                    position = RailPosition.of(index, preview.size),
                    lineColor = Lines.colors.lineHosting,
                    stop = { VercelProjectIcon(domain = project.primaryDomain, name = project.name) },
                    modifier = Modifier.semantics(mergeDescendants = true) { },
                ) {
                    RailTitle(project.name)
                    (project.framework ?: project.updatedAtMillis?.let { "Updated ${formattedDate(it)}" })?.let { SupportingText(it) }
                }
            }
        }
        if (visible.size > preview.size) {
            SupportingText(
                "Showing ${preview.size} of ${visible.size}. Open Hosting to see them all.",
                Modifier.padding(top = 8.dp),
                maxLines = 2,
            )
        }
    }
}

internal fun providerDetailProjectPreview(
    projects: List<VercelProjectUi>,
): List<VercelProjectUi> = projects.take(PROVIDER_DETAIL_PROJECT_PREVIEW_LIMIT)

private const val PROVIDER_DETAIL_PROJECT_PREVIEW_LIMIT = 12

private fun formattedDate(timestamp: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(timestamp))
