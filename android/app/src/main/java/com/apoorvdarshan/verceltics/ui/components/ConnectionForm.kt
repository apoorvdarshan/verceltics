package com.apoorvdarshan.verceltics.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.components.lines.ExternalLinkIcon
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.PageTitle
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.StepRail
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Vertical gap between the parts of a connection form. */
private val FormSpacing = 20.dp

/** Forms stay readable on wide windows. */
private val FormMaxWidth = 560.dp

/**
 * The scrolling page of a connection form. Not lazy: native secret fields must stay attached while
 * the page scrolls, otherwise disposing them would silently clear what was typed.
 */
@Composable
internal fun ConnectionFormPage(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier.fillMaxSize().fadeAtBottom(Lines.colors.canvas).verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .padding(start = Rail.PageMargin, end = Rail.PageMargin, bottom = 32.dp)
                .widthIn(max = FormMaxWidth)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(FormSpacing),
            content = content,
        )
    }
}

/** Opens every connection form: whose account this is, in the page's largest type. */
@Composable
internal fun ConnectionFormHeader(
    provider: IntegrationProvider,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    subtitleModifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp)) {
        ProviderMark(provider, size = 60.dp)
        PageTitle(title, Modifier.padding(top = 18.dp))
        Text(
            subtitle,
            modifier = subtitleModifier.padding(top = 8.dp),
            style = Lines.type.body,
            color = Lines.colors.textSecondary,
        )
    }
}

/** Where to find the credential, as numbered stops on the workspace's line. */
@Composable
internal fun ConnectionSteps(title: String, steps: List<String>, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            title,
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
            style = Lines.type.section,
            color = Lines.colors.textPrimary,
        )
        StepRail(steps, color = color)
    }
}

/** Opens the provider's own credentials page. */
@Composable
internal fun CredentialPageButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, testTag: String? = null) {
    val haptic = LocalHapticFeedback.current
    SecondaryButton(
        text = text,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        modifier = modifier.fillMaxWidth(),
        testTag = testTag,
        trailing = { ExternalLinkIcon() },
    )
}

/** Where the credential goes, in the quietest text on the page. */
@Composable
internal fun ConnectionPrivacyNote(text: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(
            Icons.Rounded.Lock,
            contentDescription = null,
            modifier = Modifier.padding(top = 1.dp).size(17.dp),
            tint = Lines.colors.textSecondary,
        )
        Text(text, style = Lines.type.supporting, color = Lines.colors.textSecondary)
    }
}

/** A connection attempt in progress, with the way out beside it. */
@Composable
internal fun ConnectingRow(text: String, onCancel: () -> Unit, modifier: Modifier = Modifier, testTag: String? = null) {
    val haptic = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            LineProgress(color = Lines.colors.textPrimary, modifier = Modifier.padding(top = 7.dp))
            Text(text, style = Lines.type.body, color = Lines.colors.textPrimary)
        }
        TextAction(
            "Cancel request",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onCancel()
            },
            testTag = testTag,
        )
    }
}
