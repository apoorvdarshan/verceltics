package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.themedTextFieldColors
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** A form field: raised fill, the label inside. [isCode] is for paths, JSON, SQL and identifiers. */
@Composable
fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 12,
    isCode: Boolean = false,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    prefix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    testTag: String? = null,
) {
    val style = if (isCode) Lines.type.code else Lines.type.body
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        prefix = prefix?.let { { Text(it, style = style, color = Lines.colors.textTertiary) } },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        enabled = enabled,
        isError = isError,
        supportingText = supportingText?.let { { Text(it, style = Lines.type.small) } },
        textStyle = style,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(
            capitalization = if (isCode) KeyboardCapitalization.None else KeyboardCapitalization.Unspecified,
            keyboardType = keyboardType,
            autoCorrectEnabled = false,
        ),
        shape = Lines.shapes.control,
        colors = themedTextFieldColors(),
    )
}

/** A form field that is filled from a menu. */
@Composable
fun <T> MenuField(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String = "Choose",
    testTag: String? = null,
) {
    var isOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
                .clip(Lines.shapes.control)
                .background(Lines.colors.surfaceRaised)
                .clickable(enabled = enabled, role = Role.DropdownList) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    isOpen = true
                }
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = Lines.type.small, color = Lines.colors.textSecondary)
                Text(
                    selected?.let(optionLabel) ?: placeholder,
                    style = Lines.type.body,
                    color = Lines.colors.textPrimary.copy(alpha = if (enabled) 1f else 0.4f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, Modifier.size(20.dp), tint = Lines.colors.textTertiary)
        }
        AppMenu(isOpen, onDismissRequest = { isOpen = false }) {
            options.forEach { option ->
                AppMenuItem(
                    optionLabel(option),
                    onClick = {
                        isOpen = false
                        onSelect(option)
                    },
                    isSelected = option == selected,
                    testTag = testTag?.let { "$it.${optionLabel(option)}" },
                )
            }
        }
    }
}

/** A setting that is on or off; the whole row switches it. */
@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .toggleable(checked, enabled = enabled, role = Role.Switch) {
                haptic.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onCheckedChange(it)
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = GroupInset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Lines.type.body, color = Lines.colors.textPrimary.copy(alpha = if (enabled) 1f else 0.4f))
            subtitle?.let { Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary) }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Lines.colors.canvas,
                checkedTrackColor = Lines.colors.lineHosting,
                uncheckedThumbColor = Lines.colors.textSecondary,
                uncheckedTrackColor = Lines.colors.track,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

/** JSON, logs, query results or source code: selectable, and scrolled sideways instead of wrapped. */
@Composable
fun CodeBlock(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    maxHeight: Dp = Dp.Unspecified,
    testTag: String? = null,
) {
    SelectionContainer(
        modifier
            .fillMaxWidth()
            .clip(Lines.shapes.control)
            .background(Lines.colors.surfaceRaised)
            .then(if (maxHeight == Dp.Unspecified) Modifier else Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()))
            .horizontalScroll(rememberScrollState()),
    ) {
        Text(
            text,
            modifier = Modifier.then(if (testTag == null) Modifier else Modifier.testTag(testTag)).padding(14.dp),
            style = Lines.type.code,
            color = Lines.colors.textPrimary,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** An HTTP method, in the colour of what it does: reading, writing, changing or deleting. */
@Composable
fun MethodText(method: String, modifier: Modifier = Modifier, color: Color = methodColor(method)) {
    Text(
        method,
        modifier = modifier.semantics { contentDescription = "$method request" },
        style = Lines.type.code.copy(fontWeight = FontWeight.SemiBold),
        color = color,
        maxLines = 1,
    )
}

@Composable
fun methodColor(method: String): Color = when (method) {
    "GET", "HEAD", "OPTIONS" -> Lines.colors.success
    "POST" -> Lines.colors.lineHosting
    "DELETE" -> Lines.colors.danger
    else -> Lines.colors.warning
}

/** One choice of a list; the selected one carries a check mark. */
@Composable
fun SelectableRow(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTag: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .selectable(isSelected, role = Role.RadioButton) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = GroupInset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Lines.type.body, color = Lines.colors.textPrimary)
            subtitle?.let { Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary) }
        }
        if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, Modifier.size(20.dp), tint = Lines.colors.lineHosting)
    }
}
