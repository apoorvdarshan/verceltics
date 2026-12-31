package com.apoorvdarshan.verceltics.ui.registrar

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.registrar.PublicIpv4Lookup
import com.apoorvdarshan.verceltics.data.registrar.RegistrarProvider
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.components.AppToolbarAction
import com.apoorvdarshan.verceltics.ui.components.ConnectingRow
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormHeader
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormPage
import com.apoorvdarshan.verceltics.ui.components.ConnectionPrivacyNote
import com.apoorvdarshan.verceltics.ui.components.CredentialPageButton
import com.apoorvdarshan.verceltics.ui.components.SecretField
import com.apoorvdarshan.verceltics.ui.components.SecretFieldController
import com.apoorvdarshan.verceltics.ui.components.ThemedAuthTextField
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.ButtonPair
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** iOS `RegistrarConnectionView.connectionNote`. */
internal fun registrarConnectionNote(provider: RegistrarProvider): String = when (provider) {
    RegistrarProvider.NAME_DOT_COM ->
        "Use a CORE API username and production token. If two-step verification is enabled, also turn on Name.com API Access under Security Settings, which lets API calls through without a code."
    RegistrarProvider.NAMECHEAP ->
        "Turn on API access and allow the public IPv4 address you enter here. Namecheap checks it on every API call."
    RegistrarProvider.GO_DADDY ->
        "GoDaddy may require portfolio size or a paid Discount Domain Club plan before production Domains API access is enabled."
    RegistrarProvider.GANDI ->
        "Create a scoped personal access token for the organization and domains you want available in the app."
    else ->
        "Create a key with read access for domain lists and add write permissions only for operations you want to run."
}

/** iOS `publicIPv4Explanation`. */
internal fun registrarPublicIpv4Explanation(provider: RegistrarProvider): String = when (provider) {
    RegistrarProvider.NAMECHEAP ->
        "Allow this address in Namecheap’s API access settings, then choose Use this address to fill it in below."
    RegistrarProvider.NAME_DOT_COM ->
        "Copy it to Name.com only if you turn on its IP allowlist. The app doesn’t save or send it."
    else -> ""
}

/** iOS field labels per registrar. */
internal fun registrarPrimaryCredentialLabel(provider: RegistrarProvider): String = when (provider) {
    RegistrarProvider.NAME_DOT_COM -> "API token"
    RegistrarProvider.GANDI -> "Personal access token"
    else -> "API key"
}

internal fun registrarUsernameLabel(provider: RegistrarProvider): String =
    if (provider == RegistrarProvider.NAMECHEAP) "Namecheap username" else "API username"

/** iOS `canConnect`, with secret presence reported by the native password fields. */
internal fun canConnectRegistrar(
    provider: RegistrarProvider,
    hasApiKey: Boolean,
    hasApiSecret: Boolean,
    username: String,
    clientIp: String,
): Boolean {
    if (!hasApiKey) return false
    return when {
        provider == RegistrarProvider.NAME_DOT_COM -> username.isNotBlank()
        provider == RegistrarProvider.NAMECHEAP ->
            username.isNotBlank() && PublicIpv4Lookup.normalizedPublicIpv4(clientIp) != null
        provider.requiresSecret -> hasApiSecret
        else -> true
    }
}

@Composable
internal fun RegistrarConnectionForm(
    provider: RegistrarProvider,
    catalogProvider: IntegrationProvider,
    providerState: RegistrarProviderUiState,
    restoreError: String?,
    publicIpv4: RegistrarPublicIpv4Ui,
    onConnect: (RegistrarConnectRequest) -> Unit,
    onCancel: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDetectPublicIpv4: () -> Unit,
    modifier: Modifier = Modifier,
    /** Adds another account while the registrar's saved accounts stay connected. */
    isAddingAccount: Boolean = false,
    onCancelAddAccount: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val keyController = remember(provider) { SecretFieldController() }
    val secretController = remember(provider) { SecretFieldController() }
    var hasApiKey by remember(provider) { mutableStateOf(false) }
    var hasApiSecret by remember(provider) { mutableStateOf(false) }
    var username by rememberSaveable(provider.id) { mutableStateOf("") }
    var clientIp by rememberSaveable(provider.id) { mutableStateOf("") }
    var organization by rememberSaveable(provider.id) { mutableStateOf("") }
    var localError by remember(provider) { mutableStateOf<String?>(null) }
    val isConnecting = providerState.operation == RegistrarOperation.CONNECTING
    val canConnect = canConnectRegistrar(provider, hasApiKey, hasApiSecret, username, clientIp) &&
        !providerState.isBusy

    DisposableEffect(keyController, secretController) {
        onDispose {
            keyController.clear()
            secretController.clear()
        }
    }

    fun submit() {
        if (!canConnect) {
            keyboard?.hide()
            return
        }
        val apiKey = keyController.read()
        val apiSecret = if (provider.requiresSecret) secretController.read() else null
        if (apiKey == null || (provider.requiresSecret && apiSecret == null)) {
            localError = if (apiKey == null) "Enter the API key." else "Enter the API secret."
            return
        }
        localError = null
        keyboard?.hide()
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        onConnect(
            RegistrarConnectRequest(
                providerId = provider.id,
                apiKey = apiKey,
                apiSecret = apiSecret,
                username = username.trim(),
                clientIp = PublicIpv4Lookup.normalizedPublicIpv4(clientIp) ?: clientIp.trim(),
                organization = organization.trim(),
            ),
        )
    }

    ConnectionFormPage(modifier.testTag("registrar.connectionForm")) {
        ConnectionFormHeader(
            provider = catalogProvider,
            title = if (isAddingAccount) "Add ${provider.displayName} account" else "Connect ${provider.displayName}",
            subtitle = if (isAddingAccount) registrarAddAccountExplanation(provider) else provider.apiDescription,
            subtitleModifier = if (isAddingAccount) Modifier.testTag("registrar.addAccount.explanation") else Modifier,
        )
        restoreError?.let {
            Banner(it, title = "Couldn’t open saved registrar accounts", tone = StatusTone.DANGER, isAssertive = true, testTag = "registrar.restoreError")
        }
        (localError ?: providerState.error)?.let {
            Banner(it, title = "Couldn’t connect", tone = StatusTone.DANGER, isAssertive = true, testTag = "registrar.connectError")
        }
        providerState.notice?.let { Banner(it, tone = StatusTone.NEUTRAL) }
        Text(registrarConnectionNote(provider), style = Lines.type.body, color = Lines.colors.textPrimary)
        CredentialPageButton(
            "Open ${provider.displayName} API settings",
            onClick = { onOpenUrl(provider.credentialUrl) },
            testTag = "registrar.credentialLink",
        )
        if (provider.showsPublicIpv4Helper) {
            RegistrarPublicIpv4Helper(
                provider = provider,
                publicIpv4 = publicIpv4.takeIf { it.providerId == provider.id } ?: RegistrarPublicIpv4Ui(),
                clientIp = clientIp,
                onUseAddress = { address ->
                    clientIp = address
                    keyboard?.hide()
                },
                onDetect = onDetectPublicIpv4,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (provider.requiresUsername) {
                ThemedAuthTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        localError = null
                    },
                    label = registrarUsernameLabel(provider),
                    enabled = !isConnecting,
                    keyboardOptions = PLAIN_KEYBOARD,
                    modifier = Modifier.fillMaxWidth().testTag("registrar.field.username"),
                )
            }
            SecretField(
                controller = keyController,
                label = registrarPrimaryCredentialLabel(provider),
                accessibilityLabel = "${provider.displayName} ${registrarPrimaryCredentialLabel(provider)}",
                testTag = "registrar.field.apiKey",
                onPresenceChange = {
                    hasApiKey = it
                    localError = null
                },
                onDone = ::submit,
                enabled = !isConnecting,
            )
            if (provider.requiresSecret) {
                SecretField(
                    controller = secretController,
                    label = "API secret",
                    accessibilityLabel = "${provider.displayName} API secret",
                    testTag = "registrar.field.apiSecret",
                    onPresenceChange = {
                        hasApiSecret = it
                        localError = null
                    },
                    onDone = ::submit,
                    enabled = !isConnecting,
                )
            }
            if (provider.requiresClientIp) {
                ThemedAuthTextField(
                    value = clientIp,
                    onValueChange = {
                        clientIp = it
                        localError = null
                    },
                    label = "Allowed public IPv4 address",
                    enabled = !isConnecting,
                    keyboardOptions = PLAIN_KEYBOARD.copy(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().testTag("registrar.field.clientIp"),
                )
                if (clientIp.isNotBlank() && PublicIpv4Lookup.normalizedPublicIpv4(clientIp) == null) {
                    StatusText("Enter a public IPv4 address that Namecheap also allows", StatusTone.WARNING)
                }
            }
            if (provider.acceptsOrganizationLabel) {
                ThemedAuthTextField(
                    value = organization,
                    onValueChange = { organization = it },
                    label = "Organization label (optional)",
                    enabled = !isConnecting,
                    keyboardOptions = PLAIN_KEYBOARD,
                    modifier = Modifier.fillMaxWidth().testTag("registrar.field.organization"),
                )
            }
        }
        if (isConnecting) {
            ConnectingRow("Connecting to ${provider.displayName}", onCancel, testTag = "registrar.cancel")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    if (isAddingAccount) "Add account" else "Connect ${provider.displayName}",
                    enabled = canConnect,
                    isBusy = providerState.operation == RegistrarOperation.RESTORING,
                    onClick = ::submit,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "registrar.connect",
                )
                if (isAddingAccount) {
                    SecondaryButton(
                        "Back to domains",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            keyboard?.hide()
                            onCancelAddAccount()
                        },
                        enabled = !providerState.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "registrar.addAccount.cancel",
                    )
                }
            }
        }
        ConnectionPrivacyNote(
            "Credentials are encrypted with this device’s Android Keystore and sent only to ${provider.displayName}’s official API.",
            Modifier.testTag("registrar.security"),
        )
    }
}

/** Add-account mode subtitle: connecting never disconnects, and a saved identity is updated. */
internal fun registrarAddAccountExplanation(provider: RegistrarProvider): String =
    "Your saved ${provider.displayName} accounts stay connected. Reconnecting an account that is already " +
        "saved updates its credentials instead of adding a duplicate."

/** This network's public address, for registrars that only accept calls from allowed addresses. */
@Composable
private fun RegistrarPublicIpv4Helper(
    provider: RegistrarProvider,
    publicIpv4: RegistrarPublicIpv4Ui,
    clientIp: String,
    onUseAddress: (String) -> Unit,
    onDetect: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(publicIpv4.address) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_400)
            copied = false
        }
    }
    fun copy(address: String) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        scope.launch {
            runCatching { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Public IPv4", address))) }
        }
        copied = true
    }
    val address = publicIpv4.address
    val fillsField = provider == RegistrarProvider.NAMECHEAP
    val isUsed = address != null && PublicIpv4Lookup.normalizedPublicIpv4(clientIp) == address
    FilledGroup(testTag = "registrar.publicIpv4") {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column {
                Text(
                    if (fillsField) "Namecheap needs this address" else "Address for Name.com’s allowlist (optional)",
                    style = Lines.type.supporting,
                    color = Lines.colors.textSecondary,
                )
                Row(
                    Modifier.heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (address != null) {
                        SelectionContainer(Modifier.weight(1f)) {
                            Text(
                                address,
                                modifier = Modifier.testTag("registrar.publicIpv4.address"),
                                style = Lines.type.section,
                                color = Lines.colors.textPrimary,
                            )
                        }
                    } else {
                        Text(
                            if (publicIpv4.isDetecting) "Finding this network’s address" else "Not found yet",
                            modifier = Modifier.weight(1f),
                            style = Lines.type.body,
                            color = Lines.colors.textPrimary,
                        )
                    }
                    if (publicIpv4.isDetecting) {
                        LineProgress(color = Lines.colors.textSecondary)
                    } else if (address != null) {
                        AppToolbarAction(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onDetect()
                            },
                            testTag = "registrar.publicIpv4.redetect",
                        ) { Icon(Icons.Rounded.Refresh, contentDescription = "Find public IPv4 again", Modifier.size(22.dp)) }
                    }
                }
            }
            if (address != null) {
                ButtonPair { buttonModifier ->
                    if (fillsField) {
                        SecondaryButton(
                            if (isUsed) "Filled in below" else "Use this address",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onUseAddress(address)
                            },
                            modifier = buttonModifier,
                            icon = if (isUsed) Icons.Rounded.Check else null,
                            isCompact = true,
                            testTag = "registrar.publicIpv4.use",
                        )
                    }
                    SecondaryButton(
                        if (copied) "Copied" else "Copy",
                        onClick = { copy(address) },
                        modifier = buttonModifier,
                        isCompact = true,
                        testTag = if (fillsField) "registrar.publicIpv4.copy" else "registrar.publicIpv4.use",
                    )
                }
            } else if (!publicIpv4.isDetecting) {
                SecondaryButton(
                    if (publicIpv4.error == null) "Find my address" else "Try again",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDetect()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "registrar.publicIpv4.detect",
                )
            }
            publicIpv4.error?.let { StatusText(it, StatusTone.WARNING) }
            Text(
                registrarPublicIpv4Explanation(provider) + " It can change when you switch Wi-Fi, mobile data or VPN.",
                style = Lines.type.small,
                color = Lines.colors.textSecondary,
            )
        }
    }
}

private val PLAIN_KEYBOARD = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Ascii,
)
