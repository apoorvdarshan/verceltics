package com.apoorvdarshan.verceltics.ui.hosting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.hosting.HostingCredentials
import com.apoorvdarshan.verceltics.data.hosting.HostingProvider
import com.apoorvdarshan.verceltics.data.hosting.RailwayTokenType
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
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

/**
 * iOS `HostingProviderCredentialView`. Secret fields are native password `EditText`s whose text
 * never enters Compose state, saved instance state or semantics; they are read once on submit.
 */
@Composable
internal fun HostingConnectionForm(
    provider: HostingProvider,
    catalogProvider: IntegrationProvider,
    state: HostingProviderUiState,
    onConnect: (HostingCredentials) -> Unit,
    onCancel: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Shown while adding another account: returns to the active account's dashboard. */
    onCancelAddAccount: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val addingAccount = state.isConnected && state.isAddingAccount
    val tokenController = remember(provider) { SecretFieldController() }
    val awsSecretController = remember(provider) { SecretFieldController() }
    val sessionTokenController = remember(provider) { SecretFieldController() }
    var hasToken by remember(provider) { mutableStateOf(false) }
    var hasAwsSecret by remember(provider) { mutableStateOf(false) }
    var railwayTokenType by rememberSaveable(provider) { mutableStateOf(RailwayTokenType.ACCOUNT) }
    var organization by rememberSaveable(provider) { mutableStateOf("personal") }
    var projectId by rememberSaveable(provider) { mutableStateOf("") }
    var region by rememberSaveable(provider) { mutableStateOf("us-east-1") }
    // An access key ID is not a secret, but it is kept out of saved instance state anyway.
    var accessKeyId by remember(provider) { mutableStateOf("") }
    var localError by remember(provider) { mutableStateOf<String?>(null) }
    val connecting = state.operation == HostingOperation.CONNECTING
    val isFirebase = provider == HostingProvider.FIREBASE

    DisposableEffect(provider) {
        onDispose {
            tokenController.clear()
            awsSecretController.clear()
            sessionTokenController.clear()
        }
    }
    LaunchedEffect(state.status) {
        if (state.status == HostingConnectionStatus.CONNECTED) {
            tokenController.clear()
            awsSecretController.clear()
            sessionTokenController.clear()
            hasToken = false
            hasAwsSecret = false
        }
    }

    val canConnect = when (provider) {
        HostingProvider.FIREBASE -> projectId.isNotBlank()
        HostingProvider.AWS_AMPLIFY -> hasAwsSecret && accessKeyId.isNotBlank() && region.isNotBlank()
        HostingProvider.FLY -> hasToken && organization.isNotBlank()
        else -> hasToken
    }

    fun submit() {
        localError = null
        val credentials: HostingCredentials? = try {
            when (provider) {
                HostingProvider.FIREBASE -> HostingCredentials.Firebase(projectId)
                HostingProvider.AWS_AMPLIFY -> {
                    HostingCredentials.awsIdentifierProblem(accessKeyId, region)?.let { problem ->
                        localError = problem
                        null
                    } ?: run {
                        val secret = awsSecretController.consume()
                        val session = sessionTokenController.consume()
                        hasAwsSecret = false
                        if (secret == null) {
                            localError = "Enter the AWS secret access key."
                            null
                        } else {
                            HostingCredentials.AwsAmplify(accessKeyId, secret, region, session)
                        }
                    }
                }
                else -> {
                    val token = tokenController.consume()
                    hasToken = false
                    if (token == null) {
                        localError = "Enter the ${credentialLabel(provider).lowercase()}."
                        null
                    } else {
                        when (provider) {
                            HostingProvider.RAILWAY -> HostingCredentials.Railway(token, railwayTokenType)
                            HostingProvider.RENDER -> HostingCredentials.Render(token)
                            HostingProvider.DIGITAL_OCEAN -> HostingCredentials.DigitalOcean(token)
                            HostingProvider.HEROKU -> HostingCredentials.Heroku(token)
                            HostingProvider.FLY -> HostingCredentials.Fly(token, organization)
                        }
                    }
                }
            }
        } catch (error: IllegalArgumentException) {
            localError = error.message ?: "Check the connection details."
            null
        }
        if (credentials != null) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onConnect(credentials)
        }
    }

    fun submitWhenReady() {
        if (canConnect && !connecting) submit()
    }
    val tag = "hosting.${provider.id}"
    ConnectionFormPage(modifier.testTag("$tag.connectionForm")) {
        ConnectionFormHeader(
            provider = catalogProvider,
            title = if (addingAccount) "Add ${provider.displayName} account" else "Connect ${provider.displayName}",
            subtitle = catalogProvider.description,
        )
        (localError ?: state.error)?.let { Banner(it, title = "Couldn’t connect", tone = StatusTone.DANGER, isAssertive = true) }
        state.notice?.let { Banner(it, tone = StatusTone.NEUTRAL) }
        ConnectionSteps(
            "How to connect",
            listOf(
                instructionOne(provider),
                instructionTwo(provider, railwayTokenType),
                if (isFirebase) "Enter the project ID, then continue with Google" else "Paste the details below and connect",
            ),
            color = Lines.colors.lineHosting,
        )
        CredentialPageButton(
            if (isFirebase) "Open Firebase console" else "Open ${provider.displayName} credentials",
            onClick = { onOpenLink(provider.credentialPageUrl) },
            testTag = "$tag.credentialLink",
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (provider) {
                HostingProvider.FIREBASE -> PlainField(
                    label = "Firebase or Google Cloud project ID",
                    value = projectId,
                    onValueChange = {
                        projectId = it
                        localError = null
                    },
                    testTag = "hosting.firebase.projectId",
                    imeAction = ImeAction.Done,
                )
                HostingProvider.AWS_AMPLIFY -> {
                    PlainField(
                        label = "AWS access key ID",
                        value = accessKeyId,
                        onValueChange = {
                            accessKeyId = it
                            localError = null
                        },
                        testTag = "hosting.awsAmplify.accessKeyId",
                        keyboardCapitalization = KeyboardCapitalization.Characters,
                    )
                    SecretField(
                        controller = awsSecretController,
                        label = "AWS secret access key",
                        testTag = "hosting.awsAmplify.secretAccessKey",
                        onPresenceChange = {
                            hasAwsSecret = it
                            localError = null
                        },
                        onDone = {},
                        enabled = !connecting,
                    )
                    PlainField(
                        label = "AWS region",
                        value = region,
                        onValueChange = {
                            region = it
                            localError = null
                        },
                        testTag = "hosting.awsAmplify.region",
                    )
                    SecretField(
                        controller = sessionTokenController,
                        label = "Session token (optional)",
                        testTag = "hosting.awsAmplify.sessionToken",
                        onPresenceChange = {},
                        onDone = ::submitWhenReady,
                        enabled = !connecting,
                    )
                }
                else -> {
                    if (provider == HostingProvider.RAILWAY) {
                        SegmentedChoice(
                            choices = RailwayTokenType.entries.map {
                                Choice(
                                    it,
                                    if (it == RailwayTokenType.ACCOUNT) "Account or workspace" else "Project",
                                    testTag = "hosting.railway.tokenType.${it.toString().lowercase()}",
                                )
                            },
                            selected = railwayTokenType,
                            onSelected = { railwayTokenType = it },
                            enabled = !connecting,
                            role = Role.RadioButton,
                        )
                    }
                    SecretField(
                        controller = tokenController,
                        label = credentialLabel(provider),
                        testTag = "$tag.token",
                        onPresenceChange = {
                            hasToken = it
                            localError = null
                        },
                        onDone = ::submitWhenReady,
                        enabled = !connecting,
                    )
                    if (provider == HostingProvider.FLY) {
                        PlainField(
                            label = "Organization slug",
                            value = organization,
                            onValueChange = {
                                organization = it
                                localError = null
                            },
                            testTag = "hosting.fly.organization",
                        )
                    }
                }
            }
        }
        if (connecting) {
            ConnectingRow("Checking the details with ${provider.displayName}", onCancel = onCancel, testTag = "$tag.cancel")
        } else {
            PrimaryButton(
                if (isFirebase) "Continue with Google" else if (addingAccount) "Add account" else "Connect ${provider.displayName}",
                onClick = ::submit,
                enabled = canConnect && state.operation == null,
                modifier = Modifier.fillMaxWidth(),
                testTag = "$tag.connect",
            )
            if (addingAccount && onCancelAddAccount != null) {
                SecondaryButton(
                    "Back to saved account",
                    onClick = onCancelAddAccount,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "$tag.cancelAddAccount",
                )
            }
        }
        ConnectionPrivacyNote(credentialStorageMessage(provider))
    }
}

@Composable
private fun PlainField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    imeAction: ImeAction = ImeAction.Next,
    keyboardCapitalization: KeyboardCapitalization = KeyboardCapitalization.None,
) {
    ThemedAuthTextField(
        value = value,
        onValueChange = { onValueChange(it.take(MAX_PLAIN_FIELD_CHARACTERS)) },
        label = label,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        keyboardOptions = KeyboardOptions(
            capitalization = keyboardCapitalization,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = imeAction,
        ),
    )
}

// region iOS copy (HostingProviderCredentialView)

internal fun credentialLabel(provider: HostingProvider): String = when (provider) {
    HostingProvider.FLY -> "Fly.io access token"
    HostingProvider.AWS_AMPLIFY -> "AWS secret access key"
    else -> "${provider.displayName} API token"
}

internal fun instructionOne(provider: HostingProvider): String = when (provider) {
    HostingProvider.AWS_AMPLIFY -> "Create an IAM access key with Amplify permissions"
    HostingProvider.FIREBASE -> "Enable the Firebase Hosting API for your Google Cloud project"
    else -> "Open ${provider.displayName}’s token or API key page"
}

internal fun instructionTwo(provider: HostingProvider, railwayTokenType: RailwayTokenType): String = when (provider) {
    HostingProvider.RAILWAY -> if (railwayTokenType == RailwayTokenType.PROJECT) {
        "Copy a project token from Project Settings, or choose Account or workspace for a broader API token"
    } else {
        "Create an account or workspace token with the access you want Verceltics to use"
    }
    HostingProvider.FLY -> "Copy the token and your organization slug"
    HostingProvider.FIREBASE -> "Use a Google account with access to that Firebase project"
    HostingProvider.AWS_AMPLIFY -> "Copy the access key ID, secret and AWS region"
    else -> "Create a token with the access you want Verceltics to use"
}

internal fun credentialStorageMessage(provider: HostingProvider): String = if (provider == HostingProvider.FIREBASE) {
    "Google authorization is handled by your Google sign-in. Tokens go only to Google’s official OAuth and " +
        "Firebase Hosting endpoints."
} else {
    "Credentials are encrypted and stay on this device. Verceltics sends them only to ${provider.displayName}’s official API."
}

// endregion

private const val MAX_PLAIN_FIELD_CHARACTERS = 128
