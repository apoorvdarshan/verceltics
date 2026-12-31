package com.apoorvdarshan.verceltics.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ToolbarActionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun disabledActionDoesNotInvokeClick() {
        var clickCount = 0
        compose.setContent {
            MaterialTheme {
                BackAction(onClick = { clickCount += 1 }, testTag = "disabledAction", enabled = false)
            }
        }

        compose.onNodeWithTag("disabledAction")
            .assertIsNotEnabled()
            .performClick()

        compose.runOnIdle { assertEquals(0, clickCount) }
    }
}
