package com.apoorvdarshan.verceltics.ui.sites

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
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
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog

/** One saved account in a site-service account menu. Never carries a credential. */
data class SiteAccountOptionUi(
    val id: String,
    val title: String,
    val detail: String? = null,
)

/** Saved accounts for one service plus the active one (iOS `SiteStore.accounts`). */
data class SiteAccountsUi(
    val accounts: List<SiteAccountOptionUi>,
    val activeAccountId: String?,
) {
    val active: SiteAccountOptionUi? get() = accounts.firstOrNull { it.id == activeAccountId }

    val hasMultiple: Boolean get() = accounts.size > 1

    companion object {
        val EMPTY: SiteAccountsUi = SiteAccountsUi(emptyList(), null)
    }
}

/** Which destructive account action is awaiting confirmation. */
enum class SiteAccountRemoval {
    CURRENT,
    ALL,
}

/**
 * Toolbar account switcher shared by the site services, Search Console and PageSpeed (iOS
 * `SiteAccountMenu`): switch accounts, add another without disconnecting, Remove Current, and Remove
 * All. Removals only request confirmation; [SiteAccountRemovalDialog] performs them.
 */
@Composable
fun SiteAccountMenu(
    provider: IntegrationProvider,
    accounts: SiteAccountsUi,
    addLabel: String,
    onSwitch: (String) -> Unit,
    onAdd: () -> Unit,
    onRemoveCurrent: () -> Unit,
    onRemoveAll: () -> Unit,
    testTagPrefix: String,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val active = accounts.active
    Box {
        AccountMenuButton(
            provider = provider,
            onClick = {
                if (enabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    expanded = true
                }
            },
            contentDescription = "Switch ${provider.displayName} account" +
                (active?.let { ", current: ${it.title}" } ?: ""),
            testTag = "$testTagPrefix.accountMenu",
        )
        AppMenu(expanded && enabled, onDismissRequest = { expanded = false }, testTag = "$testTagPrefix.accountMenu.list") {
            AppMenuHeading("${provider.displayName} accounts")
            accounts.accounts.forEach { account ->
                val isActive = account.id == accounts.activeAccountId
                AppMenuItem(
                    text = account.title,
                    supporting = account.detail,
                    leading = { ProviderLogo(provider, Modifier.size(20.dp)) },
                    isSelected = isActive,
                    modifier = Modifier.semantics {
                        selected = isActive
                        if (isActive) stateDescription = "Current account"
                    },
                    testTag = "$testTagPrefix.account.${account.id}",
                    onClick = {
                        expanded = false
                        if (!isActive) onSwitch(account.id)
                    },
                )
            }
            AppMenuItem(
                text = addLabel,
                icon = Icons.Rounded.Add,
                testTag = "$testTagPrefix.addAccount",
                onClick = {
                    expanded = false
                    onAdd()
                },
            )
            if (active != null) {
                AppMenuDivider()
                AppMenuItem(
                    text = "Remove current account",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    isDestructive = true,
                    testTag = "$testTagPrefix.removeCurrentAccount",
                    onClick = {
                        expanded = false
                        onRemoveCurrent()
                    },
                )
                if (accounts.hasMultiple) {
                    AppMenuItem(
                        text = "Remove all accounts",
                        icon = Icons.Rounded.DeleteForever,
                        isDestructive = true,
                        testTag = "$testTagPrefix.removeAllAccounts",
                        onClick = {
                            expanded = false
                            onRemoveAll()
                        },
                    )
                }
            }
        }
    }
}

/** Destructive confirmation for Remove Current / Remove All (iOS confirmation dialog copy). */
@Composable
fun SiteAccountRemovalDialog(
    removal: SiteAccountRemoval,
    serviceName: String,
    accountTitle: String?,
    credentialNoun: String,
    enabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    testTag: String,
) {
    val haptic = LocalHapticFeedback.current
    ThemedAlertDialog(
        title = when (removal) {
            SiteAccountRemoval.CURRENT -> "Remove ${accountTitle ?: "this $serviceName account"}?"
            SiteAccountRemoval.ALL -> "Remove all $serviceName accounts?"
        },
        message = when (removal) {
            SiteAccountRemoval.CURRENT ->
                "The encrypted $credentialNoun and saved data for this account are removed from this device only."
            SiteAccountRemoval.ALL ->
                "Every saved $serviceName account, its encrypted $credentialNoun, and its saved data are removed from this device only."
        },
        confirmText = when (removal) {
            SiteAccountRemoval.CURRENT -> "Remove account"
            SiteAccountRemoval.ALL -> "Remove all"
        },
        confirmTone = ThemedActionTone.DESTRUCTIVE,
        dismissText = "Keep",
        enabled = enabled,
        onConfirm = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onConfirm()
        },
        onDismissRequest = onDismiss,
        testTag = testTag,
    )
}
