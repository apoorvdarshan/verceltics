package com.apoorvdarshan.verceltics.ui.cloudflare.operations

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** iOS `CloudflareWriteNotice`. */
@Composable
fun CloudflareWriteNotice(modifier: Modifier = Modifier) {
    Text(
        "Changes here are live. Anything destructive asks you to confirm first.",
        modifier = modifier.fillMaxWidth().testTag("cloudflare.writeNotice"),
        style = Lines.type.supporting,
        color = Lines.colors.textSecondary,
    )
}

/** iOS `CloudflareActionResultBanner`. */
@Composable
fun CloudflareActionResultBanner(banner: CloudflareActionBanner, onDismiss: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Banner(
        banner.message,
        modifier = modifier,
        title = if (banner.isError) "That didn’t work" else "Done",
        tone = if (banner.isError) StatusTone.DANGER else StatusTone.HEALTHY,
        actionText = if (onDismiss == null) null else "Dismiss",
        onAction = onDismiss,
        testTag = "cloudflare.actionBanner",
        isAssertive = banner.isError,
    )
}

/** The one confirmation for every Cloudflare change. It states exactly what will change. */
@Composable
fun CloudflareConfirmationDialog(
    prompt: CloudflareConfirmationPrompt?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    prompt ?: return
    val haptic = LocalHapticFeedback.current
    ThemedAlertDialog(
        title = prompt.title,
        message = prompt.message,
        confirmText = prompt.confirmLabel,
        confirmTone = if (prompt.destructive) ThemedActionTone.DESTRUCTIVE else ThemedActionTone.PRIMARY,
        dismissText = "Cancel",
        onConfirm = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onConfirm()
        },
        onDismissRequest = onDismiss,
        testTag = "cloudflare.confirmation",
    )
}

/** Renders a [CloudflareOperationsViewModel]'s pending confirmation. */
@Composable
fun CloudflareConfirmationHost(viewModel: CloudflareOperationsViewModel) {
    val prompt by viewModel.confirmation.collectAsStateWithLifecycle()
    CloudflareConfirmationDialog(
        prompt = prompt,
        onConfirm = { viewModel.confirmPendingMutation() },
        onDismiss = viewModel::dismissPendingMutation,
    )
}

/** Shown when the connection cannot run live operations (sample data, previews, tests). */
@Composable
fun CloudflareOperationsUnavailable(modifier: Modifier = Modifier) {
    Banner(
        "Connect Cloudflare with a Global API Key or a scoped API token to load live details and make changes.",
        modifier = modifier,
        title = "Sample data is read-only",
        tone = StatusTone.NEUTRAL,
        testTag = "cloudflare.operationsUnavailable",
    )
}
