package com.apoorvdarshan.verceltics.ui.hosting

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.components.AccountMenuButton
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuDivider
import com.apoorvdarshan.verceltics.ui.components.AppMenuHeading
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog

/**
 * One saved provider account in an account menu (iOS `ProviderAccountMenu`). Display-only: the
 * credential never leaves the data layer, and [id] is an opaque storage id.
 */
@Immutable
data class ProviderAccountUi(
    val id: String,
    val displayName: String,
    /** Email or credential label shown under the name. */
    val detail: String? = null,
    /** HTTPS avatar returned by the provider (Netlify, Render, …); null shows the provider mark. */
    val avatarUrl: String? = null,
    val isActive: Boolean = false,
    /** False when the saved record could not be opened; it can still be removed. */
    val isReadable: Boolean = true,
)

/** Account-menu actions; each removal opens a destructive confirmation owned by the screen. */
class ProviderAccountMenuActions(
    val onSwitchAccount: (accountId: String) -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onRemoveCurrent: () -> Unit = {},
    val onRemoveAll: () -> Unit = {},
)

/**
 * Toolbar account switcher shared by the hosting, Netlify and Cloudflare dashboards: lists every
 * saved account (active one checked), "Add account" (opens the connect form without disconnecting),
 * "Remove current account" and, with more than one account, "Remove all accounts".
 */
@Composable
fun ProviderAccountMenu(
    provider: IntegrationProvider,
    accounts: List<ProviderAccountUi>,
    actions: ProviderAccountMenuActions,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val active = accounts.firstOrNull { it.isActive }
    Box(modifier) {
        AccountMenuButton(
            onClick = {
                if (enabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    expanded = true
                }
            },
            contentDescription = "Switch ${provider.displayName} account",
            stateDescription = active?.displayName ?: "No active account",
            testTag = "$testTagPrefix.accountMenuButton",
        ) { ProviderAccountAvatar(provider, active?.avatarUrl, size = 24.dp) }
        AppMenu(expanded && enabled, onDismissRequest = { expanded = false }, testTag = "$testTagPrefix.accountMenu") {
            AppMenuHeading("${provider.displayName} accounts")
            accounts.forEach { account ->
                AppMenuItem(
                    text = account.displayName,
                    supporting = account.detail,
                    leading = { ProviderAccountAvatar(provider, account.avatarUrl, size = 22.dp) },
                    isSelected = account.isActive,
                    enabled = account.isActive || account.isReadable,
                    modifier = Modifier.semantics {
                        selected = account.isActive
                        if (account.isActive) stateDescription = "Active account"
                    },
                    testTag = "$testTagPrefix.account.${account.id}",
                    onClick = {
                        expanded = false
                        if (!account.isActive) actions.onSwitchAccount(account.id)
                    },
                )
            }
            AppMenuItem(
                text = "Add account",
                icon = Icons.Rounded.Add,
                testTag = "$testTagPrefix.addAccount",
                onClick = {
                    expanded = false
                    actions.onAddAccount()
                },
            )
            AppMenuDivider()
            // The menu only appears for a saved account, so there is always a current one to remove.
            AppMenuItem(
                text = "Remove current account",
                icon = Icons.AutoMirrored.Rounded.Logout,
                isDestructive = true,
                testTag = "$testTagPrefix.removeCurrentAccount",
                onClick = {
                    expanded = false
                    actions.onRemoveCurrent()
                },
            )
            if (accounts.size > 1) {
                AppMenuItem(
                    text = "Remove all accounts",
                    icon = Icons.Rounded.DeleteForever,
                    isDestructive = true,
                    testTag = "$testTagPrefix.removeAllAccounts",
                    onClick = {
                        expanded = false
                        actions.onRemoveAll()
                    },
                )
            }
        }
    }
}

/**
 * iOS confirmation dialogs for "Remove <account>?" and "Remove all <provider> accounts?". Removal
 * only deletes credentials stored on this device.
 */
@Composable
fun ProviderAccountRemovalDialogs(
    providerName: String,
    currentAccountName: String?,
    showRemoveCurrent: Boolean,
    showRemoveAll: Boolean,
    accountCount: Int,
    enabled: Boolean,
    onConfirmRemoveCurrent: () -> Unit,
    onDismissRemoveCurrent: () -> Unit,
    onConfirmRemoveAll: () -> Unit,
    onDismissRemoveAll: () -> Unit,
    testTagPrefix: String,
    removeCurrentMessage: String = "The encrypted credentials and saved $providerName inventory for this account are removed from this device only.",
) {
    val haptic = LocalHapticFeedback.current
    if (showRemoveCurrent) {
        ThemedAlertDialog(
            title = "Remove ${currentAccountName ?: "this $providerName account"}?",
            message = removeCurrentMessage + if (accountCount > 1) " Your other $providerName accounts stay connected." else "",
            confirmText = "Remove account",
            confirmTone = ThemedActionTone.DESTRUCTIVE,
            dismissText = "Keep account",
            enabled = enabled,
            onConfirm = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onConfirmRemoveCurrent()
            },
            onDismissRequest = onDismissRemoveCurrent,
            testTag = "$testTagPrefix.disconnectDialog",
        )
    }
    if (showRemoveAll) {
        ThemedAlertDialog(
            title = "Remove all $providerName accounts?",
            message = "All $accountCount saved $providerName accounts and their offline inventories are removed from this device only.",
            confirmText = "Remove all accounts",
            confirmTone = ThemedActionTone.DESTRUCTIVE,
            dismissText = "Cancel",
            enabled = enabled,
            onConfirm = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onConfirmRemoveAll()
            },
            onDismissRequest = onDismissRemoveAll,
            testTag = "$testTagPrefix.removeAllDialog",
        )
    }
}
