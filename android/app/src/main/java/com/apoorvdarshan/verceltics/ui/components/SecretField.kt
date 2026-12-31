package com.apoorvdarshan.verceltics.ui.components

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doOnTextChanged
import com.apoorvdarshan.verceltics.R
import com.apoorvdarshan.verceltics.data.account.SecretValue
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.lang.ref.WeakReference

/**
 * Holds a weak reference to the native password field. The secret is read once by [consume], which
 * clears the field; it never enters Compose state, saved state or semantics.
 */
internal class SecretFieldController {
    private var field = WeakReference<EditText>(null)

    fun attach(editText: EditText) {
        field = WeakReference(editText)
    }

    fun detach(editText: EditText) {
        if (field.get() === editText) field.clear()
    }

    /** Reads the trimmed value once and clears the native field. */
    fun consume(): SecretValue? {
        val editable = field.get()?.text ?: return null
        val value = editable.toString().trim()
        editable.clear()
        return runCatching { SecretValue.of(value) }.getOrNull()
    }

    fun clear() {
        field.get()?.text?.clear()
    }

    fun requestFocus(): Boolean {
        val editText = field.get() ?: return false
        val focused = editText.requestFocus()
        if (focused) {
            editText.post {
                editText.context.getSystemService(InputMethodManager::class.java)?.showSoftInput(editText, 0)
            }
        }
        return focused
    }

    fun replace(value: String): Boolean {
        val editText = field.get() ?: return false
        editText.setText(value)
        editText.setSelection(editText.text?.length ?: 0)
        return true
    }

    fun insert(value: String): Boolean {
        val editText = field.get() ?: return false
        val editable = editText.text ?: return false
        val selection = editText.selectionStart.coerceIn(0, editable.length)
        editable.insert(selection, value)
        editText.setSelection((selection + value.length).coerceAtMost(editable.length))
        return true
    }

    override fun toString(): String = "SecretFieldController(value=<redacted>)"
}

/**
 * A native password field that looks like [ThemedAuthTextField]. Its value stays out of Compose
 * state, saved instance state, autofill and semantics; [controller] reads it once on submit.
 */
@Composable
internal fun SecretField(
    controller: SecretFieldController,
    label: String,
    testTag: String,
    onPresenceChange: (Boolean) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    accessibilityLabel: String = label,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    // The native field is created once; always call the latest callbacks (and form values).
    val currentOnPresenceChange by rememberUpdatedState(onPresenceChange)
    val currentOnDone by rememberUpdatedState(onDone)
    var isFocused by remember { mutableStateOf(false) }
    var hasText by remember { mutableStateOf(false) }
    val lifted by animateFloatAsState(if (isFocused || hasText) 1f else 0f, label = "secretLabel")
    val textColor = Lines.colors.textPrimary.copy(alpha = if (enabled) 1f else 0.4f).toArgb()
    // Room for the lifted label, matching the text field beside it.
    val topPadding = with(LocalDensity.current) { Lines.type.smallest.lineHeight.roundToPx() + 10.dp.roundToPx() }
    val bottomPadding = with(LocalDensity.current) { 9.dp.roundToPx() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Lines.colors.surfaceRaised, Lines.shapes.control)
            .padding(horizontal = 16.dp),
    ) {
        AndroidView(
            factory = { context ->
                EditText(context).apply {
                    background = null
                    setSingleLine(true)
                    isSaveEnabled = false
                    importantForAutofill = EditText.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    imeOptions = EditorInfo.IME_ACTION_DONE
                    textSize = 16f
                    typeface = context.resources.getFont(R.font.onest_regular)
                    includeFontPadding = false
                    contentDescription = accessibilityLabel
                    setOnFocusChangeListener { _, focused -> isFocused = focused }
                    doOnTextChanged { text, _, _, _ ->
                        hasText = !text.isNullOrEmpty()
                        currentOnPresenceChange(!text.isNullOrBlank())
                    }
                    setOnEditorActionListener { _, actionId, _ ->
                        (actionId == EditorInfo.IME_ACTION_DONE).also { isDone ->
                            if (isDone) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                currentOnDone()
                            }
                        }
                    }
                    controller.attach(this)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .testTag(testTag)
                .semantics {
                    contentDescription = accessibilityLabel
                    password()
                    // AndroidView publishes no Compose edit actions. Delegate them to the native
                    // field while exposing an intentionally empty EditableText, so the secret
                    // never enters the semantics tree.
                    this[SemanticsProperties.EditableText] = AnnotatedString("")
                    this[SemanticsActions.RequestFocus] =
                        AccessibilityAction("Focus $accessibilityLabel", controller::requestFocus)
                    this[SemanticsActions.SetText] =
                        AccessibilityAction("Enter $accessibilityLabel") { value -> controller.replace(value.text) }
                    this[SemanticsActions.InsertTextAtCursor] =
                        AccessibilityAction("Type $accessibilityLabel") { value -> controller.insert(value.text) }
                },
            update = { field ->
                field.isEnabled = enabled
                field.setTextColor(textColor)
                field.setPadding(0, topPadding, 0, bottomPadding)
            },
            onRelease = { field ->
                controller.detach(field)
                field.text?.clear()
            },
        )
        Text(
            label,
            modifier = Modifier
                .align(BiasAlignment(-1f, -lifted))
                .padding(vertical = 8.dp)
                .clearAndSetSemantics { },
            style = lerp(Lines.type.body, Lines.type.smallest, lifted),
            color = Lines.colors.textSecondary.copy(alpha = if (enabled) 1f else 0.4f),
            maxLines = 1,
        )
    }
}
