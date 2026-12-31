package com.apoorvdarshan.verceltics.ui.cloudflare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareAuthMode
import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareCredential
import com.apoorvdarshan.verceltics.ui.components.ConnectingRow
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormHeader
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormPage
import com.apoorvdarshan.verceltics.ui.components.ConnectionPrivacyNote
import com.apoorvdarshan.verceltics.ui.components.ConnectionSteps
import com.apoorvdarshan.verceltics.ui.components.CredentialPageButton
import com.apoorvdarshan.verceltics.ui.components.SecretField
import com.apoorvdarshan.verceltics.ui.components.SecretFieldController
import com.apoorvdarshan.verceltics.ui.components.ThemedAuthTextField
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** iOS Cloudflare credential help, shared by the connection form and its tests. */
internal object CloudflareConnectCopy {
    const val API_TOKENS_URL: String = "https://dash.cloudflare.com/profile/api-tokens"

    fun title(mode: CloudflareAuthMode): String = when (mode) {
        CloudflareAuthMode.GLOBAL_API_KEY -> "Use your Global API Key"
        CloudflareAuthMode.API_TOKEN -> "Use a scoped API token"
    }

    fun steps(mode: CloudflareAuthMode): List<String> = when (mode) {
        CloudflareAuthMode.GLOBAL_API_KEY -> listOf(
            "In Cloudflare, open My Profile, then API Tokens",
            "Tap View beside Global API Key and confirm it’s you",
            "Paste your login email and the key below",
        )
        CloudflareAuthMode.API_TOKEN -> listOf(
            "In Cloudflare, open My Profile, then API Tokens",
            "Create a custom token with the permissions you need, including Account Read",
            "Paste the token below",
        )
    }

    fun storageNote(mode: CloudflareAuthMode): String = when (mode) {
        CloudflareAuthMode.GLOBAL_API_KEY ->
            "Encrypted and stored only on this device. The Global API Key has the same access as your Cloudflare user, including write access."
        CloudflareAuthMode.API_TOKEN ->
            "Encrypted and stored only on this device. The app can use only the permissions and resources in this token."
    }

    fun missingSecret(mode: CloudflareAuthMode): String = when (mode) {
        CloudflareAuthMode.GLOBAL_API_KEY -> "Enter your Cloudflare Global API Key."
        CloudflareAuthMode.API_TOKEN -> "Enter a Cloudflare API token."
    }
}

@Composable
internal fun CloudflareConnectionForm(
    state: CloudflareUiState,
    onConnect: (CloudflareCredential) -> Unit,
    onCancel: () -> Unit,
    /** Shown while adding another login: returns to the active login's dashboard. */
    onCancelAddAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAddingAccount = state.isConnected && state.isAddingAccount
    val isConnecting = state.operation == CloudflareOperation.CONNECTING
    val controller = remember { SecretFieldController() }
    // iOS opens the Cloudflare form on the Global API Key mode.
    var mode by rememberSaveable { mutableStateOf(CloudflareAuthMode.GLOBAL_API_KEY) }
    // The login email is not a secret; the key or token only lives in the native field.
    var email by rememberSaveable { mutableStateOf("") }
    var hasSecret by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    DisposableEffect(Unit) { onDispose(controller::clear) }
    LaunchedEffect(state.status) {
        if (state.status == CloudflareConnectionStatus.CONNECTED) {
            controller.clear()
            hasSecret = false
        }
    }
    val usesGlobalKey = mode == CloudflareAuthMode.GLOBAL_API_KEY
    val canConnect = hasSecret && (!usesGlobalKey || CloudflareCredential.validateEmail(email) == null)
    fun submit() {
        if (usesGlobalKey) {
            CloudflareCredential.validateEmail(email)?.let {
                localError = it
                return
            }
        }
        val secret = controller.consume() ?: run {
            localError = CloudflareConnectCopy.missingSecret(mode)
            return
        }
        hasSecret = false
        onConnect(if (usesGlobalKey) CloudflareCredential.GlobalApiKey(email, secret) else CloudflareCredential.ApiToken(secret))
    }
    ConnectionFormPage(modifier.testTag("cloudflare.connectionForm")) {
        ConnectionFormHeader(
            provider = cloudflareProvider(),
            title = if (isAddingAccount) "Add Cloudflare account" else "Connect Cloudflare",
            subtitle = cloudflareProvider().description,
        )
        (localError ?: state.error)?.let { Banner(it, title = "Couldn’t connect", tone = StatusTone.DANGER, isAssertive = true) }
        state.notice?.let { Banner(it, tone = StatusTone.NEUTRAL) }
        SegmentedChoice(
            choices = CloudflareAuthMode.entries.map {
                Choice(
                    it,
                    it.displayName,
                    testTag = if (it == CloudflareAuthMode.GLOBAL_API_KEY) "cloudflare.authMode.globalKey" else "cloudflare.authMode.apiToken",
                )
            },
            selected = mode,
            enabled = !isConnecting,
            onSelected = {
                controller.clear()
                hasSecret = false
                localError = null
                mode = it
            },
        )
        ConnectionSteps(
            CloudflareConnectCopy.title(mode),
            CloudflareConnectCopy.steps(mode),
            color = Lines.colors.lineHosting,
            modifier = Modifier.testTag("cloudflare.connect.title"),
        )
        CredentialPageButton(
            "Open Cloudflare API tokens",
            onClick = { runCatching { uriHandler.openUri(CloudflareConnectCopy.API_TOKENS_URL) } },
            testTag = "cloudflare.openApiTokens",
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (usesGlobalKey) {
                ThemedAuthTextField(
                    value = email,
                    onValueChange = {
                        email = it.take(320)
                        localError = null
                    },
                    label = "Cloudflare login email",
                    enabled = !isConnecting,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        autoCorrectEnabled = false,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("cloudflare.email"),
                )
            }
            key(mode) {
                SecretField(
                    controller = controller,
                    label = if (usesGlobalKey) "Global API Key" else "Scoped API token",
                    accessibilityLabel = if (usesGlobalKey) "Cloudflare Global API Key" else "Cloudflare scoped API token",
                    testTag = if (usesGlobalKey) "cloudflare.globalKey" else "cloudflare.token",
                    onPresenceChange = {
                        hasSecret = it
                        localError = null
                    },
                    onDone = ::submit,
                    enabled = !isConnecting,
                )
            }
        }
        if (isConnecting) {
            ConnectingRow("Checking the credential with Cloudflare", onCancel = onCancel, testTag = "cloudflare.cancel")
        } else {
            PrimaryButton(
                if (isAddingAccount) "Add account" else "Connect Cloudflare",
                enabled = canConnect,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    submit()
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "cloudflare.connect",
            )
            if (isAddingAccount) {
                SecondaryButton(
                    "Back to saved account",
                    onClick = onCancelAddAccount,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cloudflare.cancelAddAccount",
                )
            }
        }
        ConnectionPrivacyNote(CloudflareConnectCopy.storageNote(mode))
    }
}

internal fun cloudflareRemoveLabel(state: CloudflareUiState): String =
    if (state.savedLogins.size > 1) "Remove this account" else "Disconnect Cloudflare"
