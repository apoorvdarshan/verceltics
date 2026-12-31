package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTouchInput
import com.apoorvdarshan.verceltics.ui.theme.VercelticsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LineChartTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun touchingTheChartSelectsAndDescribesTheNearestPoint() {
        var selected by mutableStateOf<Int?>(null)
        val points = evenLinePoints(listOf("Aug 1" to 12.0, "Aug 2" to 87.0, "Aug 3" to 143.0))
        composeRule.setContent {
            VercelticsTheme(darkTheme = false) {
                LineChart(
                    points = points,
                    color = Color(0xFF4FBD7A),
                    formatValue = { it.toInt().toString() },
                    contentDescription = "Visitors chart",
                    modifier = Modifier.fillMaxWidth(),
                    selectedDescription = selected?.let { "${points[it].label}, ${points[it].value.toInt()}" },
                    selectedIndex = selected,
                    onSelect = { if (it != null) selected = it },
                )
            }
        }

        composeRule.onNode(hasContentDescription("Visitors chart")).performTouchInput { click(centerRight) }
        composeRule.runOnIdle { assertEquals(2, selected) }
        composeRule.onNode(hasContentDescription("Visitors chart"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Aug 3, 143"))
    }
}
