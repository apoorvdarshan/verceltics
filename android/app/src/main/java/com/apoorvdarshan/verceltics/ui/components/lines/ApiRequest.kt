package com.apoorvdarshan.verceltics.ui.components.lines

import android.content.ClipData
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One operation of an API: what it does to data, its name, and its path or a note. */
@Composable
fun MethodRow(
    method: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPath: Boolean = true,
    methodTint: Color = methodColor(method),
    isDeprecated: Boolean = false,
    isLocked: Boolean = false,
    testTag: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    val methodWidth = with(LocalDensity.current) { 54.sp.toDp() }
    Row(
        modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .clickable(enabled = !isLocked, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            }
            .alpha(if (isLocked) 0.5f else 1f)
            .heightIn(min = 60.dp)
            .padding(horizontal = GroupInset, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MethodText(method, Modifier.widthIn(min = methodWidth), methodTint)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = Lines.type.body,
                color = if (isDeprecated) Lines.colors.textSecondary else Lines.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = if (isPath) Lines.type.code else Lines.type.supporting,
                color = Lines.colors.textSecondary,
                maxLines = if (isPath) 1 else 2,
                overflow = if (isPath) TextOverflow.MiddleEllipsis else TextOverflow.Ellipsis,
            )
        }
        if (isDeprecated) Text("Deprecated", style = Lines.type.small, color = Lines.colors.warning)
        if (isLocked) {
            Icon(Icons.Rounded.Lock, contentDescription = null, Modifier.size(18.dp), tint = Lines.colors.textTertiary)
        } else {
            Chevron()
        }
    }
}

/** What an operation is: its method and path, then the provider's own words about it. */
@Composable
fun OperationSummary(
    method: String,
    path: String,
    category: String,
    description: String,
    modifier: Modifier = Modifier,
    isDeprecated: Boolean = false,
    methodTint: Color = methodColor(method),
    pathTestTag: String? = null,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MethodText(method, color = methodTint)
            Text(category, Modifier.weight(1f), style = Lines.type.supporting, color = Lines.colors.textSecondary)
            if (isDeprecated) StatusText("Deprecated", Lines.colors.warning)
        }
        CodeBlock(path, testTag = pathTestTag)
        if (description.isNotBlank()) Text(description.withoutMarkdown(), style = Lines.type.supporting, color = Lines.colors.textSecondary)
    }
}

/** One value a request takes. [fixedValue] says who fills it in when the app does. */
@Composable
fun ParameterField(
    name: String,
    location: String,
    type: String,
    description: String,
    isRequired: Boolean,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fixedValue: String? = null,
    testTag: String? = null,
) {
    GroupBlock(modifier, spacing = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(name, Modifier.weight(1f), style = Lines.type.code, color = Lines.colors.textPrimary)
            if (isRequired && fixedValue == null) Text("Required", style = Lines.type.small, color = Lines.colors.warning)
        }
        val label = "${location.sentenceCase()}, $type"
        when {
            fixedValue != null -> Text(fixedValue, style = Lines.type.supporting, color = Lines.colors.textSecondary)
            options.isNotEmpty() -> MenuField(
                label = label,
                options = if (isRequired) options else listOf("") + options,
                selected = value,
                optionLabel = { it.ifEmpty { "None" } },
                onSelect = onValueChange,
                testTag = testTag,
            )
            else -> FormField(value, onValueChange, label = label, isCode = true, testTag = testTag)
        }
        if (description.isNotBlank()) Text(description.withoutMarkdown(), style = Lines.type.small, color = Lines.colors.textSecondary)
    }
}

/** One field of a form upload: its name, then its text or its file. */
@Composable
fun FormPartFields(
    name: String,
    onNameChange: (String) -> Unit,
    isRequired: Boolean,
    onRemove: () -> Unit,
    tag: (String) -> String,
    modifier: Modifier = Modifier,
    isFile: Boolean = false,
    file: String? = null,
    onChooseFile: () -> Unit = {},
    value: String = "",
    onValueChange: (String) -> Unit = {},
) {
    GroupBlock(modifier.testTag(tag("part")), spacing = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FormField(
                name,
                onNameChange,
                label = if (isRequired) "Field name, required" else "Field name",
                modifier = Modifier.weight(1f),
                isCode = true,
                testTag = tag("name"),
            )
            if (!isRequired) RowIconAction(Icons.Rounded.Delete, "Remove field", onRemove, color = Lines.colors.danger, testTag = tag("remove"))
        }
        if (isFile) {
            SecondaryButton(file ?: "Choose file", onChooseFile, Modifier.fillMaxWidth(), testTag = tag("file"))
        } else {
            FormField(value, onValueChange, label = "Field value", singleLine = false, maxLines = 6, isCode = true, testTag = tag("value"))
        }
    }
}

private enum class ResponsePart(val title: String) { BODY("Body"), HEADERS("Headers") }

/** What came back: the status, then the body or the headers, to read, select or copy. */
@Composable
fun ResponseSection(
    statusCode: Int,
    isSuccess: Boolean,
    body: String,
    headers: String,
    tag: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    bodyNote: String? = null,
    statusTestTag: String = "$tag.responseStatus",
    copyBody: () -> String = { body },
) {
    val clipboard = LocalClipboard.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var part by rememberSaveable(statusCode, body.length) { mutableStateOf(ResponsePart.BODY) }
    var isCopied by remember(body, part) { mutableStateOf(false) }
    val shown = if (part == ResponsePart.BODY) body else headers
    RowSection("Response", modifier, testTag = "$tag.response") {
        GroupBlock(spacing = 10.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusText(
                    "HTTP $statusCode",
                    if (isSuccess) Lines.colors.success else Lines.colors.danger,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag(statusTestTag),
                )
                Text(detail.orEmpty(), Modifier.weight(1f), style = Lines.type.small, color = Lines.colors.textTertiary)
                TextAction(
                    if (isCopied) "Copied" else "Copy",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        val text = if (part == ResponsePart.BODY) copyBody() else headers
                        scope.launch {
                            if (runCatching { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Response", text))) }.isSuccess) {
                                isCopied = true
                                delay(1_600)
                                isCopied = false
                            }
                        }
                    },
                    color = if (isCopied) Lines.colors.success else Lines.colors.lineHosting,
                    testTag = "$tag.copy",
                )
            }
            if (headers.isNotEmpty()) {
                SegmentedChoice(
                    choices = ResponsePart.entries.map { Choice(it, it.title, testTag = "$tag.responseSection.${it.title}") },
                    selected = part,
                    onSelected = { part = it },
                    trackColor = Lines.colors.surfaceRaised,
                )
            }
            if (shown.isEmpty()) {
                Text("The response was empty.", style = Lines.type.supporting, color = Lines.colors.textSecondary)
            } else {
                CodeBlock(shown, maxHeight = 440.dp, testTag = "$tag.responseBody")
            }
            if (part == ResponsePart.BODY && bodyNote != null) Text(bodyNote, style = Lines.type.small, color = Lines.colors.textSecondary)
        }
    }
}

private val MarkdownLink = Regex("""\[([^\]]+)]\([^)\s]+\)""")

/** Providers write their API descriptions in Markdown: links keep their text, code and bold their words. */
internal fun String.withoutMarkdown(): String = replace(MarkdownLink, "$1").replace("**", "").replace("`", "")
