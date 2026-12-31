package com.apoorvdarshan.verceltics.ui.apiexplorer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import com.apoorvdarshan.verceltics.data.apicatalog.ProviderApiOperation
import com.apoorvdarshan.verceltics.ui.components.lines.ActionFlow
import com.apoorvdarshan.verceltics.ui.components.lines.ExternalLinkIcon
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.methodColor
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Opens the full API from a resource or a domain. */
@Composable
fun CompleteApiEntryCard(
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    title: String = "Full API",
    subtitle: String = "Search every operation or send your own",
) {
    RowGroup(modifier) { GroupRow(title, subtitle = subtitle, showsChevron = true, testTag = testTag, onClick = onClick) }
}

/** The two ways on from a provider's own page: its website and its full API. */
@Composable
fun DashboardAndCompleteApiActions(
    onOpenDashboard: (() -> Unit)?,
    onOpenCompleteApi: () -> Unit,
    dashboardTestTag: String,
    completeApiTestTag: String,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    ActionFlow(modifier) {
        onOpenDashboard?.let { open ->
            SecondaryButton(
                "Dashboard",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    open()
                },
                testTag = dashboardTestTag,
                trailing = { ExternalLinkIcon() },
            )
        }
        SecondaryButton(
            "Full API",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onOpenCompleteApi()
            },
            testTag = completeApiTestTag,
        )
    }
}

/** Methods that read are green; a GET that changes something, as some registrars have, is not. */
@Composable
internal fun operationTint(operation: ProviderApiOperation): Color =
    if (operation.isMutation && operation.method == "GET") Lines.colors.warning else methodColor(operation.method)
