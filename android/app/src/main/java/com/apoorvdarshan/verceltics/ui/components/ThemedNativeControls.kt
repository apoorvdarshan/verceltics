package com.apoorvdarshan.verceltics.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.theme.Lines

enum class ThemedActionTone {
    PRIMARY,
    NEUTRAL,
    DESTRUCTIVE,
}

@Composable
fun ThemedActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isBusy: Boolean = false,
    tone: ThemedActionTone = ThemedActionTone.PRIMARY,
    testTag: String? = null,
) {
    if (tone == ThemedActionTone.PRIMARY) {
        PrimaryButton(text, onClick, modifier, enabled, isBusy, testTag = testTag)
    } else {
        SecondaryButton(text, onClick, modifier, enabled, isBusy, tone == ThemedActionTone.DESTRUCTIVE, testTag = testTag)
    }
}

/** A field inside a filled group or on the canvas: raised fill, no outline. */
@Composable
fun themedTextFieldColors(container: Color = Lines.colors.surfaceRaised): TextFieldColors = TextFieldDefaults.colors(
    focusedTextColor = Lines.colors.textPrimary,
    unfocusedTextColor = Lines.colors.textPrimary,
    focusedContainerColor = container,
    unfocusedContainerColor = container,
    disabledContainerColor = container,
    errorContainerColor = container,
    cursorColor = Lines.colors.lineHosting,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
    focusedLabelColor = Lines.colors.textSecondary,
    unfocusedLabelColor = Lines.colors.textSecondary,
    errorLabelColor = Lines.colors.danger,
    focusedPlaceholderColor = Lines.colors.textTertiary,
    unfocusedPlaceholderColor = Lines.colors.textTertiary,
)

@Composable
fun ThemedAuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        singleLine = true,
        textStyle = Lines.type.body,
        label = { Text(label) },
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        trailingIcon = trailingIcon,
        shape = Lines.shapes.control,
        colors = themedTextFieldColors(),
    )
}

/** Shows or hides a secret inside its field. */
@Composable
fun RevealAction(isRevealed: Boolean, onChange: (Boolean) -> Unit, what: String, enabled: Boolean = true, testTag: String? = null) {
    val haptic = LocalHapticFeedback.current
    AppToolbarAction(
        onClick = {
            haptic.performHapticFeedback(if (isRevealed) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
            onChange(!isRevealed)
        },
        enabled = enabled,
        testTag = testTag,
    ) {
        Icon(
            if (isRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = if (isRevealed) "Hide $what" else "Show $what",
            modifier = Modifier.size(22.dp),
            tint = Lines.colors.textSecondary,
        )
    }
}

@Composable
fun ThemedAlertDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = null,
    confirmTone: ThemedActionTone = ThemedActionTone.PRIMARY,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier.then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        shape = RoundedCornerShape(28.dp),
        containerColor = Lines.colors.surface,
        titleContentColor = Lines.colors.textPrimary,
        textContentColor = Lines.colors.textSecondary,
        tonalElevation = 0.dp,
        title = { Text(title, style = Lines.type.section) },
        text = { Text(message, style = Lines.type.body) },
        // Full-width and stacked, so every dialog looks the same however long its labels are.
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemedActionButton(
                    text = confirmText,
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                    tone = confirmTone,
                    testTag = testTag?.let { "$it.confirm" },
                )
                dismissText?.let { label ->
                    ThemedActionButton(
                        text = label,
                        onClick = onDismissRequest,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = enabled,
                        tone = ThemedActionTone.NEUTRAL,
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemedModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Lines.colors.canvas,
        contentColor = Lines.colors.textPrimary,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.5f),
        dragHandle = { SheetHandle(Modifier.padding(top = 10.dp, bottom = 6.dp)) },
        content = content,
    )
}

/**
 * A sheet with a title, a close button, scrolling [content] and an optional [footer] that stays in
 * reach. Tall content fills the screen; short content keeps the sheet small.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetPage(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    testTag: String? = null,
    closeTestTag: String? = testTag?.let { "$it.close" },
    spacing: Dp = 14.dp,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    SheetFrame(title, onDismiss, modifier, supporting, testTag, closeTestTag, footer) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(start = Rail.PageMargin, end = Rail.PageMargin, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

/** [SheetPage] for content that scrolls itself, such as a long lazy list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetFrame(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    testTag: String? = null,
    closeTestTag: String? = testTag?.let { "$it.close" },
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier.then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Lines.colors.canvas,
        contentColor = Lines.colors.textPrimary,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.5f),
        dragHandle = { SheetHandle(Modifier.padding(top = 10.dp, bottom = 6.dp)) },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = Rail.PageMargin, end = 8.dp, top = 6.dp, bottom = 14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f).padding(top = 8.dp)) {
                Text(title, Modifier.semantics { heading() }, style = Lines.type.title, color = Lines.colors.textPrimary)
                supporting?.let { Text(it, Modifier.padding(top = 4.dp), style = Lines.type.supporting, color = Lines.colors.textSecondary) }
            }
            AppToolbarAction(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onDismiss()
                },
                testTag = closeTestTag,
            ) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
        }
        content()
        footer?.let {
            Column(
                Modifier.fillMaxWidth().padding(start = Rail.PageMargin, end = Rail.PageMargin, top = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = it,
            )
        }
    }
}

/** The grab line at the top of a sheet. */
@Composable
fun SheetHandle(modifier: Modifier = Modifier) {
    Box(modifier.width(40.dp).height(5.dp).background(Lines.colors.track, CircleShape))
}
