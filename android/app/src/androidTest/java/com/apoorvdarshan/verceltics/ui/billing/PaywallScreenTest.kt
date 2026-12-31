package com.apoorvdarshan.verceltics.ui.billing

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.billing.ProAccessViewModel
import com.apoorvdarshan.verceltics.billing.ProMembership
import com.apoorvdarshan.verceltics.ui.theme.VercelticsTheme
import org.junit.Rule
import org.junit.Test

class PaywallScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aNewCustomerSeesWhatProAddsAndTheNormalPrices() {
        show(ProMembership.NONE)

        listOf(
            "Do more with Pro.",
            "Everything you connect is free to view. Pro lets you make changes and connect as many accounts as you like.",
            "Make changes from your phone",
            "Redeploy, roll back, edit DNS, clear caches and send API requests that write.",
            "Unlimited accounts",
            "Free includes one hosting, one registrar and one site account. Pro has no limit.",
            "Your credentials stay with you",
        ).forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }

        yearlyCardShows("Best value", "$20.00", "per year")
        compose.onNodeWithText("Welcome back offer", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("paywall.plan.yearly").assertIsSelected()
        compose.onNodeWithTag("paywall.purchase").assertTextContains("Subscribe yearly")
        compose.onNodeWithTag("paywall.disclosure").assertTextContains("$20.00 per year. Renews annually until canceled.")
    }

    @Test
    fun someoneWhoseProHasEndedSeesTheComebackOfferAlreadySelected() {
        show(ProMembership.LAPSED)

        compose.onNodeWithText("Welcome back.").assertIsDisplayed()
        compose.onNodeWithText("Your first year of Pro is $8.00, then $20.00 a year.").assertIsDisplayed()
        yearlyCardShows("Welcome back offer", "$8.00", "first year, then $20.00 per year")
        compose.onNodeWithTag("paywall.plan.yearly").assertIsSelected()
        compose.onNodeWithTag("paywall.purchase").assertTextContains("Get a year for $8.00")
        compose.onNodeWithTag("paywall.disclosure")
            .assertTextContains("$8.00 for the first year, then $20.00 per year. Renews annually until canceled.")

        compose.onNodeWithTag("paywall.plan.monthly").performScrollTo().performClick()
        compose.onNodeWithTag("paywall.plan.yearly").assertIsNotSelected()
        compose.onNodeWithTag("paywall.purchase").assertTextContains("Subscribe monthly")
        compose.onNodeWithTag("paywall.disclosure").assertTextContains("$3.00 per month. Renews monthly until canceled.")
    }

    private fun yearlyCardShows(vararg texts: String) = texts.forEach { text ->
        compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag("paywall.plan.yearly")), useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    private fun show(membership: ProMembership) {
        val viewModel = ProAccessViewModel(FakeBillingGateway(membership))
        compose.setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            VercelticsTheme {
                PaywallScreen(
                    state = state,
                    onClose = {},
                    onSelectPlan = viewModel::selectPlan,
                    onPurchase = {},
                    onRestore = {},
                    onRetryPlans = {},
                    onOpenUri = {},
                    onDismissAlert = {},
                )
            }
        }
        compose.runOnIdle { viewModel.loadPlans() }
        compose.waitUntil(5_000) { viewModel.uiState.value.selectedPlan != null }
    }
}
