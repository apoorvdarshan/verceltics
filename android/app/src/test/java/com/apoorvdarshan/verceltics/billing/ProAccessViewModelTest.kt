package com.apoorvdarshan.verceltics.billing

import android.app.Activity
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProAccessViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setMainDispatcher() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun proIsLockedUntilFirstEntitlementCheck() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway(ProMembership.ACTIVE))

        assertFalse(viewModel.uiState.value.hasPro)
        assertFalse(viewModel.uiState.value.hasCheckedEntitlements)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasPro)
        assertTrue(viewModel.uiState.value.hasCheckedEntitlements)
    }

    @Test
    fun failedFirstCheckMeansFreeButLaterFailureKeepsPro() = runTest(dispatcher) {
        val gateway = FakeBillingGateway(ProMembership.ACTIVE).apply { statusError = IOException("offline") }
        val viewModel = ProAccessViewModel(gateway)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasPro)
        assertTrue(viewModel.uiState.value.hasCheckedEntitlements)

        gateway.statusError = null
        viewModel.onForeground()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasPro)

        gateway.statusError = IOException("offline")
        viewModel.onForeground()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasPro)
    }

    @Test
    fun storeUpdatesRevokeAccessImmediately() = runTest(dispatcher) {
        val gateway = FakeBillingGateway(ProMembership.ACTIVE)
        val viewModel = ProAccessViewModel(gateway)
        advanceUntilIdle()

        gateway.updates.emit(ProMembership.LAPSED)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasPro)
    }

    @Test
    fun loadingPlansPreselectsYearly() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway(plans = PLANS))

        viewModel.loadPlans()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(PLANS, state.plans)
        assertEquals("yearly", state.selectedPlanId)
        assertFalse(state.isLoadingPlans)
        assertNull(state.plansError)
    }

    @Test
    fun emptyAndFailedPlanLoadsExplainWhy() = runTest(dispatcher) {
        val gateway = FakeBillingGateway(plans = emptyList())
        val viewModel = ProAccessViewModel(gateway)

        viewModel.loadPlans()
        advanceUntilIdle()
        assertEquals("No purchase options are available right now.", viewModel.uiState.value.plansError)

        gateway.plansError = IOException("offline")
        viewModel.loadPlans()
        advanceUntilIdle()
        assertEquals("Failed to load purchase options.", viewModel.uiState.value.plansError)

        gateway.plansError = null
        gateway.plans = PLANS
        viewModel.loadPlans()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.plansError)
        assertEquals("yearly", viewModel.uiState.value.selectedPlanId)
    }

    @Test
    fun buildWithoutKeyStaysLockedAndSaysPurchasesAreNotSetUp() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(UnavailableBillingGateway)
        advanceUntilIdle()

        viewModel.loadPlans()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isBillingAvailable)
        assertFalse(state.hasPro)
        assertTrue(state.hasCheckedEntitlements)
        assertEquals("In-app purchases aren't set up in this build yet.", state.plansError)
    }

    @Test
    fun selectingAPlanIgnoresUnknownIdsAndInFlightTransactions() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway(plans = PLANS))
        viewModel.loadPlans()
        advanceUntilIdle()

        viewModel.selectPlan("missing")
        assertEquals("yearly", viewModel.uiState.value.selectedPlanId)

        viewModel.selectPlan("monthly")
        assertEquals("monthly", viewModel.uiState.value.selectedPlanId)
    }

    @Test
    fun completedPurchaseUnlocksPro() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway())
        advanceUntilIdle()

        viewModel.runPurchase { PurchaseOutcome.Completed(ProMembership.ACTIVE) }

        assertTrue(viewModel.uiState.value.hasPro)
        assertFalse(viewModel.uiState.value.isPurchasing)
        assertNull(viewModel.uiState.value.alert)
    }

    @Test
    fun cancelledPurchaseShowsNoAlert() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway())
        advanceUntilIdle()

        viewModel.runPurchase { PurchaseOutcome.Cancelled }

        assertFalse(viewModel.uiState.value.hasPro)
        assertNull(viewModel.uiState.value.alert)
    }

    @Test
    fun failedPurchaseShowsStoreMessage() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway())
        advanceUntilIdle()

        viewModel.runPurchase { PurchaseOutcome.Failed("Your payment is pending.") }

        assertEquals(
            PaywallAlert("Purchase couldn’t be completed", "Your payment is pending."),
            viewModel.uiState.value.alert,
        )
        assertFalse(viewModel.uiState.value.isPurchasing)
    }

    @Test
    fun restoreWithoutPurchaseExplainsNothingWasFound() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway(restoreResult = ProMembership.NONE))
        advanceUntilIdle()

        viewModel.restorePurchases()
        advanceUntilIdle()

        assertEquals("No purchase found", viewModel.uiState.value.alert?.title)
        assertFalse(viewModel.uiState.value.isRestoring)
    }

    @Test
    fun successfulRestoreUnlocksPro() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway(restoreResult = ProMembership.LIFETIME))
        advanceUntilIdle()

        viewModel.restorePurchases()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasPro)
        assertNull(viewModel.uiState.value.alert)
    }

    @Test
    fun waitingForProAnswersOnlyAfterTheFirstCheck() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway(ProMembership.ACTIVE))

        val answer = async { viewModel.awaitHasPro() }
        assertFalse(answer.isCompleted)
        advanceUntilIdle()

        assertTrue(answer.await())
    }

    @Test
    fun someoneWhoseProEndedGetsTheComebackOfferPreselected() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway(ProMembership.LAPSED, plans = PLANS_WITH_COMEBACK))
        viewModel.loadPlans()
        advanceUntilIdle()

        assertEquals("yearly", viewModel.uiState.value.selectedPlanId)
        assertEquals("$7.99", viewModel.uiState.value.comebackPlan?.comebackPrice)
        assertTrue(viewModel.uiState.value.isComebackSelected)

        viewModel.selectPlan("monthly")
        assertFalse(viewModel.uiState.value.isComebackSelected)
    }

    @Test
    fun nobodyElseGetsTheComebackOffer() = runTest(dispatcher) {
        for (membership in ProMembership.entries - ProMembership.LAPSED) {
            val viewModel = ProAccessViewModel(FakeBillingGateway(membership, plans = PLANS_WITH_COMEBACK))
            viewModel.loadPlans()
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.comebackPlan)
            assertFalse(viewModel.uiState.value.isComebackSelected)
        }
    }

    @Test
    fun withoutTheOfferSomeoneWhoseProEndedSeesTheNormalPlans() = runTest(dispatcher) {
        val viewModel = ProAccessViewModel(FakeBillingGateway(ProMembership.LAPSED, plans = PLANS))
        viewModel.loadPlans()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.comebackPlan)
        assertEquals("yearly", viewModel.uiState.value.selectedPlanId)
        assertFalse(viewModel.uiState.value.isComebackSelected)
    }

    private companion object {
        val PLANS = listOf(
            ProPlan("yearly", ProPlanKind.YEARLY, "$29.99"),
            ProPlan("monthly", ProPlanKind.MONTHLY, "$4.99"),
            ProPlan("lifetime", ProPlanKind.LIFETIME, "$49.99"),
        )
        val PLANS_WITH_COMEBACK = PLANS.map {
            if (it.kind == ProPlanKind.YEARLY) it.copy(comebackPrice = "$7.99") else it
        }
    }
}

internal class FakeBillingGateway(
    var membership: ProMembership = ProMembership.NONE,
    var plans: List<ProPlan> = emptyList(),
    var restoreResult: ProMembership = ProMembership.NONE,
    var tips: List<TipProduct> = emptyList(),
) : BillingGateway {
    var statusError: Exception? = null
    var plansError: Exception? = null
    var tipsError: Exception? = null
    val updates = MutableSharedFlow<ProMembership>()

    override val isAvailable: Boolean = true
    override val membershipUpdates: Flow<ProMembership> = updates

    override suspend fun fetchMembership(): ProMembership {
        statusError?.let { throw it }
        return membership
    }

    override suspend fun fetchPlans(): List<ProPlan> {
        plansError?.let { throw it }
        return plans
    }

    override suspend fun purchasePlan(activity: Activity, packageId: String, isComeback: Boolean): PurchaseOutcome =
        error("Tests drive purchases through runPurchase")

    override suspend fun restorePurchases(): ProMembership = restoreResult

    override suspend fun fetchTips(productIds: List<String>): List<TipProduct> {
        tipsError?.let { throw it }
        return tips
    }

    override suspend fun purchaseTip(activity: Activity, productId: String): PurchaseOutcome =
        error("Tests drive purchases through runPurchase")
}
