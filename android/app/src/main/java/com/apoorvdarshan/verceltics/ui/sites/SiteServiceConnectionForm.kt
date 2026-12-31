package com.apoorvdarshan.verceltics.ui.sites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.sites.SiteProvider
import com.apoorvdarshan.verceltics.data.sites.UmamiSiteAdapter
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
import com.apoorvdarshan.verceltics.ui.components.lines.PointRail
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.hosting.instructionOne
import com.apoorvdarshan.verceltics.ui.hosting.instructionTwo
import com.apoorvdarshan.verceltics.ui.theme.Lines

@Composable
internal fun SiteServiceConnectionForm(
    service: SiteServiceState,
    googleReadiness: SiteGoogleOAuthReadinessUi,
    providerId: String,
    actions: SiteServiceScreenActions,
    modifier: Modifier = Modifier,
) {
    val usesGoogle = SiteProvider.fromId(providerId)?.usesGoogleOAuth == true
    ConnectionFormPage(modifier.testTag(if (usesGoogle) "siteService.googleConnection" else "siteService.connectionForm")) {
        val provider = siteCatalogProvider(providerId)
        ConnectionFormHeader(
            provider = provider,
            title = if (service.isAddingAccount) "Add a ${provider.displayName} account" else "Connect ${provider.displayName}",
            subtitle = if (service.isAddingAccount) {
                "Your current account stays connected. Connecting a saved account again replaces its credential."
            } else {
                SiteServiceCopy.subtitle(providerId)
            },
        )
        service.error?.let {
            Banner(it, title = "Couldn’t connect", tone = StatusTone.DANGER, isAssertive = true, testTag = "siteService.connectError")
        }
        service.notice?.let { Banner(it, tone = StatusTone.NEUTRAL) }
        if (usesGoogle) {
            GoogleConnection(service, googleReadiness, providerId, actions)
        } else {
            CredentialConnection(service, providerId, actions)
        }
        if (service.isAddingAccount && !service.isBusy) {
            SecondaryButton(
                "Back to ${service.accounts.active?.title ?: service.savedAccountName ?: "the saved account"}",
                onClick = actions.onCancelAddAccount,
                modifier = Modifier.fillMaxWidth(),
                testTag = "siteService.cancelAddAccount",
            )
        }
        ConnectionPrivacyNote(if (usesGoogle) SiteServiceCopy.GOOGLE_SECURITY_NOTE else SiteServiceCopy.CREDENTIAL_SECURITY_NOTE)
    }
}

@Composable
private fun GoogleConnection(
    service: SiteServiceState,
    readiness: SiteGoogleOAuthReadinessUi,
    providerId: String,
    actions: SiteServiceScreenActions,
) {
    val haptic = LocalHapticFeedback.current
    val isAuthorizing = service.operation == SiteServiceOperation.AUTHORIZING
    PointRail(SiteServiceCopy.oauthCapabilities(providerId), color = Lines.colors.lineSites)
    when (readiness) {
        SiteGoogleOAuthReadinessUi.Ready -> PrimaryButton(
            if (isAuthorizing) "Waiting for Google" else "Continue with Google",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                actions.onConnectGoogle()
            },
            enabled = !service.isBusy,
            isBusy = isAuthorizing,
            modifier = Modifier.fillMaxWidth(),
            testTag = "siteService.connectGoogle",
        )
        is SiteGoogleOAuthReadinessUi.ConfigurationNeeded -> Banner(
            title = "Google sign-in is unavailable",
            message = readiness.message,
            testTag = "siteService.configurationNeeded",
        )
    }
    CredentialPageButton(
        "Open Google Cloud credentials",
        onClick = { actions.onOpenCredentialPage(SiteServiceCopy.GOOGLE_CREDENTIALS_URL) },
        testTag = "siteService.credentialPage",
    )
}

@Composable
private fun CredentialConnection(service: SiteServiceState, providerId: String, actions: SiteServiceScreenActions) {
    val haptic = LocalHapticFeedback.current
    val name = siteCatalogProvider(providerId).displayName
    val controller = remember(providerId) { SecretFieldController() }
    var hasCredential by remember(providerId) { mutableStateOf(false) }
    var umamiMode by rememberSaveable(providerId) { mutableStateOf(UmamiSiteAdapter.CLOUD) }
    val fieldValues = remember(providerId) { mutableStateMapOf<String, String>() }
    val isConnecting = service.operation == SiteServiceOperation.CONNECTING
    val values = fieldValues.toMap() + if (providerId == "umami") mapOf(SiteServiceFieldKeys.AUTH_MODE to umamiMode) else emptyMap()
    val canConnect = SiteServiceCopy.canConnect(providerId, hasCredential, values, umamiMode)
    DisposableEffect(controller) { onDispose(controller::clear) }

    fun submit() {
        if (!canConnect || service.isBusy) return
        val credential = controller.consume() ?: return
        hasCredential = false
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        actions.onConnect(SiteServiceConnectionInputUi(credential, values))
    }

    ConnectionSteps(
        "How to connect",
        listOf(SiteServiceCopy.instructionOne(providerId), SiteServiceCopy.instructionTwo(providerId), SiteServiceCopy.INSTRUCTION_THREE),
        color = Lines.colors.lineSites,
    )
    CredentialPageButton(
        "Open $name credentials",
        onClick = { actions.onOpenCredentialPage(SiteServiceCopy.credentialPageUrl(providerId)) },
        testTag = "siteService.credentialPage",
    )
    if (providerId == "umami") {
        SegmentedChoice(
            choices = listOf(UmamiSiteAdapter.CLOUD to "Umami Cloud", UmamiSiteAdapter.SELF_HOSTED to "Self-hosted").map { (mode, label) ->
                Choice(mode, label, testTag = "siteService.umamiMode.$mode")
            },
            selected = umamiMode,
            onSelected = { mode ->
                umamiMode = mode
                if (mode == UmamiSiteAdapter.CLOUD) fieldValues.remove(SiteServiceFieldKeys.BASE_URL)
            },
            enabled = !isConnecting,
            role = Role.RadioButton,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SiteServiceCopy.fields(providerId, umamiMode).forEach { field ->
            // Keyed so switching Umami modes never recreates the native secret field.
            key(field.key) {
                if (field.isSecret) {
                    SecretField(
                        controller = controller,
                        label = field.label,
                        testTag = "siteService.credential",
                        onPresenceChange = { hasCredential = it },
                        onDone = ::submit,
                        enabled = !isConnecting,
                    )
                } else {
                    ThemedAuthTextField(
                        value = fieldValues[field.key].orEmpty(),
                        onValueChange = { fieldValues[field.key] = it.take(2_048) },
                        label = field.label,
                        enabled = !isConnecting,
                        keyboardOptions = KeyboardOptions(keyboardType = if (field.isUrl) KeyboardType.Uri else KeyboardType.Text),
                        modifier = Modifier.fillMaxWidth().testTag("siteService.field.${field.key}"),
                    )
                }
            }
        }
    }
    if (isConnecting) {
        ConnectingRow("Connecting to $name", onCancel = actions.onCancel, testTag = "siteService.cancel")
    } else {
        PrimaryButton(
            if (service.isAddingAccount) "Add $name account" else "Connect $name",
            onClick = ::submit,
            enabled = canConnect && !service.isBusy,
            modifier = Modifier.fillMaxWidth(),
            testTag = "siteService.connect",
        )
    }
}
