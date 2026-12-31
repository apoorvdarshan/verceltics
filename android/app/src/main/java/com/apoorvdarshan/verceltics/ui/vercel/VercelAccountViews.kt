package com.apoorvdarshan.verceltics.ui.vercel

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.ui.VercelAccountUi
import com.apoorvdarshan.verceltics.ui.components.AppMenuDivider
import com.apoorvdarshan.verceltics.ui.components.AppMenuHeading
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormHeader
import com.apoorvdarshan.verceltics.ui.components.ConnectionFormPage
import com.apoorvdarshan.verceltics.ui.components.ConnectionPrivacyNote
import com.apoorvdarshan.verceltics.ui.components.ConnectionSteps
import com.apoorvdarshan.verceltics.ui.components.CredentialPageButton
import com.apoorvdarshan.verceltics.ui.components.RevealAction
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.ThemedAuthTextField
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.GroupItems
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Loads Vercel profile avatars. Absent (tests, previews) means initials only. */
fun interface VercelAvatarSource {
    suspend fun load(url: String): ImageBitmap?

    /** An already-loaded avatar, read synchronously so menus never flash a placeholder. */
    fun cached(url: String): ImageBitmap? = null
}

val LocalVercelAvatarSource = staticCompositionLocalOf<VercelAvatarSource?> { null }

/**
 * A round Vercel profile avatar (iOS `ProviderAccountMenu.providerBadge`). Until the image loads,
 * or when there is none, [fallback] is shown, or else the account initial on a raised disc.
 */
@Composable
internal fun VercelAccountAvatar(
    account: VercelAccountUi,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    fallback: (@Composable () -> Unit)? = null,
) {
    val source = LocalVercelAvatarSource.current
    val url = account.avatarUrl
    var image by remember(url, source) { mutableStateOf(url?.let { source?.cached(it) }) }
    LaunchedEffect(url, source) {
        if (url == null || source == null || image != null) return@LaunchedEffect
        image = source.load(url)
    }
    val density = LocalDensity.current
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = image
        when {
            loaded != null -> Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .testTag("vercel.accountAvatar.image"),
            )

            fallback != null -> fallback()

            else -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Lines.colors.surfaceRaised)
                    .testTag("vercel.accountAvatar.initial"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    vercelProjectInitial(account.displayName),
                    modifier = Modifier.clearAndSetSemantics { },
                    color = Lines.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = with(density) { (size * 0.44f).toSp() },
                )
            }
        }
    }
}

/**
 * The Vercel section of the hosting account menu (iOS `ProviderAccountMenu`): every saved account
 * with its avatar, the active one checked, then "Add Vercel account".
 */
@Composable
internal fun VercelAccountMenuSection(
    accounts: List<VercelAccountUi>,
    activeAccountId: String?,
    enabled: Boolean,
    onSwitch: (VercelAccountUi) -> Unit,
    onAddAccount: () -> Unit,
) {
    AppMenuHeading("Vercel", Modifier.testTag("workspace.hosting.accountMenu.vercelSection"))
    accounts.forEach { account ->
        val isActive = account.id == activeAccountId
        AppMenuItem(
            text = account.displayName,
            supporting = account.email,
            leading = { VercelAccountAvatar(account, size = 28.dp) },
            isSelected = isActive,
            enabled = enabled || isActive,
            modifier = Modifier.semantics {
                selected = isActive
                stateDescription = if (isActive) "Active account" else "Switch to this account"
            },
            testTag = "workspace.hosting.accountMenu.account.${account.id}",
            onClick = { onSwitch(account) },
        )
    }
    AppMenuItem(
        text = "Add Vercel account",
        icon = Icons.Rounded.Add,
        enabled = enabled,
        testTag = "workspace.hosting.accountMenu.addVercel",
        onClick = onAddAccount,
    )
}

/** iOS "Remove Current Account" and, with more than one account, "Remove All Accounts". */
@Composable
internal fun VercelAccountRemovalMenuItems(
    accountCount: Int,
    enabled: Boolean,
    onRemoveCurrent: () -> Unit,
    onRemoveAll: () -> Unit,
) {
    AppMenuDivider()
    AppMenuItem(
        text = "Remove current account",
        icon = Icons.AutoMirrored.Rounded.Logout,
        isDestructive = true,
        enabled = enabled,
        testTag = "workspace.hosting.accountMenu.removeCurrent",
        onClick = onRemoveCurrent,
    )
    if (accountCount > 1) {
        AppMenuItem(
            text = "Remove all Vercel accounts",
            icon = Icons.Rounded.DeleteForever,
            isDestructive = true,
            enabled = enabled,
            testTag = "workspace.hosting.accountMenu.removeAll",
            onClick = onRemoveAll,
        )
    }
}

/**
 * A pending destructive account removal, saved as a string so it survives recreation: `all`, or
 * `account:{id}` for one captured account (iOS removes exactly the account it asked about).
 */
internal sealed interface VercelAccountRemoval {
    data class One(val accountId: String) : VercelAccountRemoval

    data object All : VercelAccountRemoval

    val saved: String
        get() = when (this) {
            All -> SAVED_ALL
            is One -> "$SAVED_ACCOUNT_PREFIX$accountId"
        }

    companion object {
        private const val SAVED_ALL = "all"
        private const val SAVED_ACCOUNT_PREFIX = "account:"

        fun fromSaved(value: String?): VercelAccountRemoval? = when {
            value == SAVED_ALL -> All
            value != null && value.startsWith(SAVED_ACCOUNT_PREFIX) && value.length > SAVED_ACCOUNT_PREFIX.length ->
                One(value.removePrefix(SAVED_ACCOUNT_PREFIX))
            else -> null
        }
    }
}

/** The destructive confirmation for [removal]; removal only happens on confirm. */
@Composable
internal fun VercelAccountRemovalDialog(
    removal: VercelAccountRemoval,
    accounts: List<VercelAccountUi>,
    enabled: Boolean,
    onConfirm: (VercelAccountRemoval) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val title = when (removal) {
        VercelAccountRemoval.All -> "Remove all Vercel accounts?"
        is VercelAccountRemoval.One -> {
            val name = accounts.firstOrNull { it.id == removal.accountId }?.displayName
            if (name == null) "Remove account?" else "Remove $name?"
        }
    }
    ThemedAlertDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = when (removal) {
            VercelAccountRemoval.All -> "Every saved Vercel token is removed from this device only."
            is VercelAccountRemoval.One -> "Credentials are removed from this device only."
        },
        confirmText = if (removal == VercelAccountRemoval.All) "Remove all accounts" else "Remove account",
        confirmTone = ThemedActionTone.DESTRUCTIVE,
        dismissText = "Cancel",
        onConfirm = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onConfirm(removal)
        },
        enabled = enabled,
        testTag = if (removal == VercelAccountRemoval.All) {
            "workspace.hosting.removeAllAccountsDialog"
        } else {
            "workspace.hosting.removeAccountDialog"
        },
    )
}

/**
 * Saved accounts with a switch action for the inactive ones, used where the toolbar menu is not
 * available (offline recovery and the Vercel connection screen).
 */
@Composable
internal fun VercelSavedAccountsList(
    accounts: List<VercelAccountUi>,
    activeAccountId: String?,
    enabled: Boolean,
    onSwitch: (VercelAccountUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.testTag("vercel.savedAccounts")) {
        SectionTitle("Saved accounts")
        FilledGroup {
            GroupItems(accounts, hasIcon = true) { account ->
                val isActive = account.id == activeAccountId
                GroupRow(
                    title = account.displayName,
                    subtitle = account.email,
                    leading = { VercelAccountAvatar(account, size = 28.dp, modifier = Modifier.requiredSize(28.dp)) },
                    enabled = enabled && !isActive,
                    testTag = "vercel.savedAccount.${account.id}",
                    modifier = Modifier.semantics {
                        selected = isActive
                        stateDescription = if (isActive) "Active account" else "Switch to this account"
                    },
                    trailing = {
                        Text(
                            if (isActive) "Active" else "Switch",
                            style = Lines.type.supporting,
                            color = if (isActive) Lines.colors.textSecondary else Lines.colors.lineHosting,
                        )
                    },
                    onClick = { onSwitch(account) },
                )
            }
        }
    }
}

/** Steps from iOS `LoginView` for creating a Vercel personal access token. */
internal val VERCEL_TOKEN_STEPS: List<String> = listOf(
    "Go to vercel.com/account/tokens",
    "Tap Create Token",
    "Give it any name, for example Verceltics",
    "Set its scope to your account",
    "Copy it and paste it below",
)

internal const val VERCEL_TOKENS_URL = "https://vercel.com/account/tokens"

internal const val VERCEL_TOKEN_NOTE = "Use a personal access token. The app never shows it again after saving."

/**
 * The Vercel personal-token form: how to create a token, a masked field, and the connect action.
 * The token lives only in composition (never in saved state) and is cleared once submitted.
 */
@Composable
internal fun VercelTokenConnectForm(
    isBusy: Boolean,
    error: String?,
    onConnect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Credentials must never be serialized into Android saved instance state.
    var token by remember { mutableStateOf("") }
    var tokenVisible by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        ConnectionSteps(
            "How to get your token",
            VERCEL_TOKEN_STEPS,
            color = Lines.colors.lineHosting,
            modifier = Modifier.testTag("vercel.tokenSteps"),
        )
        CredentialPageButton(
            "Open Vercel tokens page",
            onClick = { runCatching { uriHandler.openUri(VERCEL_TOKENS_URL) } },
            testTag = "vercel.openTokensPage",
        )
        ThemedAuthTextField(
            value = token,
            onValueChange = { token = it },
            modifier = Modifier.fillMaxWidth().testTag("vercel.token"),
            enabled = !isBusy,
            label = "Personal access token",
            visualTransformation = if (tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            trailingIcon = {
                RevealAction(isRevealed = tokenVisible, onChange = { tokenVisible = it }, enabled = !isBusy, what = "token")
            },
        )
        error?.let { VercelConnectErrorNotice(it) }
        PrimaryButton(
            text = if (isBusy) "Checking token" else "Connect Vercel",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                val pendingToken = token.trim()
                if (pendingToken.isNotEmpty()) token = ""
                onConnect(pendingToken)
            },
            enabled = !isBusy,
            isBusy = isBusy,
            modifier = Modifier.fillMaxWidth(),
            testTag = "vercel.connect",
        )
        ConnectionPrivacyNote("Your token is encrypted on this device with Android Keystore and only sent to Vercel.")
    }
}

@Composable
internal fun VercelConnectErrorNotice(message: String, modifier: Modifier = Modifier) =
    Banner(message, modifier, tone = StatusTone.DANGER, isAssertive = true, testTag = "vercel.connectError")

/**
 * Adds another Vercel account from the Hosting workspace (iOS "Add Account" sheet) while the
 * active account stays connected. The window is secured while the token can be typed.
 */
@Composable
internal fun VercelAddAccountScreen(
    activeAccount: VercelAccountUi?,
    isBusy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onConnect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ProtectVercelCredentialWindow()
    // Always consumed: while a token is being checked, Back must not leave the app either.
    BackHandler { if (!isBusy) onBack() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("workspace.hosting.addAccount"),
    ) {
        AppToolbar(
            title = null,
            leading = {
                BackAction(
                    onClick = onBack,
                    enabled = !isBusy,
                    testTag = "workspace.hosting.addAccount.back",
                    contentDescription = "Back to Vercel projects",
                )
            },
        )
        ConnectionFormPage {
            ConnectionFormHeader(
                provider = remember { checkNotNull(IntegrationCatalog.provider("vercel")) },
                title = "Add Vercel account",
                subtitle = activeAccount?.let {
                    "${it.displayName} stays connected. Switch accounts from the Hosting menu."
                } ?: VERCEL_TOKEN_NOTE,
            )
            VercelTokenConnectForm(isBusy = isBusy, error = error, onConnect = onConnect)
        }
    }
}

/** Keeps credential entry out of screenshots, screen recording and the recents thumbnail. */
@Composable
internal fun ProtectVercelCredentialWindow() {
    val context = LocalView.current.context
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
