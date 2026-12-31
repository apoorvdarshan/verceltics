package com.apoorvdarshan.verceltics.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Focuses the search field near the top of this list. A field that has scrolled away can't take the focus. */
suspend fun LazyListState.focusSearch(focusRequester: FocusRequester, keyboard: SoftwareKeyboardController?) {
    scrollToItem(0)
    withFrameNanos { }
    if (runCatching { focusRequester.requestFocus() }.isSuccess) keyboard?.show()
}

@Composable
fun ControlSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "catalog.search",
    focusRequester: FocusRequester? = null,
    onSearch: () -> Unit = {},
) {
    val colors = Lines.colors
    val haptic = LocalHapticFeedback.current
    val textInteractionSource = remember { MutableInteractionSource() }
    LaunchedEffect(textInteractionSource) {
        textInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press) {
                haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
            }
        }
    }
    Box(
        modifier = modifier
            .testTag("$testTag.container")
            .clip(CircleShape)
            .background(colors.surface),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag(testTag)
                .then(if (focusRequester == null) Modifier else Modifier.focusRequester(focusRequester))
                .semantics { contentDescription = placeholder },
            interactionSource = textInteractionSource,
            singleLine = true,
            textStyle = Lines.type.body.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.lineHosting),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onSearch()
            }),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, Modifier.size(20.dp), tint = colors.textSecondary)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = colors.textSecondary,
                                style = Lines.type.body,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                    if (value.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onValueChange("")
                            },
                            modifier = Modifier.size(44.dp).testTag("$testTag.clear"),
                        ) {
                            Icon(Icons.Rounded.Close, "Clear search", Modifier.size(18.dp), tint = colors.textSecondary)
                        }
                    }
                }
            },
        )
    }
}

/** The provider's own logo in a raised circle, the only place its brand colour appears. */
@Composable
fun ProviderMark(provider: IntegrationProvider, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        modifier = modifier.size(size).background(Lines.colors.surfaceRaised, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        ProviderLogo(provider = provider, modifier = Modifier.size(size * 0.55f))
    }
}

/** A raised capsule for compact controls whose content is not a plain label. */
@Composable
fun CapsuleControl(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        shape = CircleShape,
        color = Lines.colors.surfaceRaised,
        contentColor = Lines.colors.textPrimary.copy(alpha = if (enabled) 1f else 0.4f),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
    }
}
