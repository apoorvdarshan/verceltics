package com.apoorvdarshan.verceltics.ui.registrar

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
import com.apoorvdarshan.verceltics.data.registrar.RegistrarProvider
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.components.AccountMenuButton
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuDivider
import com.apoorvdarshan.verceltics.ui.components.AppMenuHeading
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo

/**
 * Port of iOS `RegistrarAccountMenu` for one registrar: switch between its saved accounts, add
 * another account without disconnecting, and remove the current account or (with several) all of
 * them. Removal only requests a destructive confirmation; nothing is deleted from the menu itself.
 */
@Composable
internal fun RegistrarAccountMenu(
    provider: RegistrarProvider,
    catalogProvider: IntegrationProvider,
    providerState: RegistrarProviderUiState,
    onSwitchAccount: (accountId: String) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveCurrent: () -> Unit,
    onRemoveAll: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable(provider.id) { mutableStateOf(false) }
    val accounts = providerState.savedAccounts
    val activeAccount = providerState.activeAccount
    val enabled = !providerState.isBusy
    fun select(action: () -> Unit) {
        expanded = false
        action()
    }

    Box {
        AccountMenuButton(
            provider = catalogProvider,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                expanded = true
            },
            contentDescription = "Switch ${provider.displayName} account. Current: ${activeAccount?.displayName ?: "none"}",
            testTag = "registrar.accountMenu.button",
        )
        AppMenu(expanded, onDismissRequest = { expanded = false }, testTag = "registrar.accountMenu") {
            AppMenuHeading("${provider.displayName} accounts")
            accounts.forEach { account ->
                val isActive = account.id == activeAccount?.id
                AppMenuItem(
                    text = account.displayName,
                    leading = { ProviderLogo(catalogProvider, Modifier.size(20.dp)) },
                    isSelected = isActive,
                    enabled = isActive || enabled,
                    modifier = Modifier.semantics {
                        selected = isActive
                        if (isActive) stateDescription = "Current account"
                    },
                    testTag = "registrar.accountMenu.account.${account.id}",
                    onClick = { select { if (!isActive) onSwitchAccount(account.id) } },
                )
            }
            AppMenuItem(
                text = "Add ${provider.displayName} account",
                icon = Icons.Rounded.Add,
                enabled = enabled,
                testTag = "registrar.accountMenu.add",
                onClick = { select(onAddAccount) },
            )
            if (activeAccount != null) {
                AppMenuDivider()
                AppMenuItem(
                    text = "Remove current account",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    isDestructive = true,
                    enabled = enabled,
                    testTag = "registrar.accountMenu.removeCurrent",
                    onClick = { select(onRemoveCurrent) },
                )
                if (accounts.size > 1) {
                    AppMenuItem(
                        text = "Remove all ${provider.displayName} accounts",
                        icon = Icons.Rounded.DeleteForever,
                        isDestructive = true,
                        enabled = enabled,
                        testTag = "registrar.accountMenu.removeAll",
                        onClick = { select(onRemoveAll) },
                    )
                }
            }
        }
    }
}
