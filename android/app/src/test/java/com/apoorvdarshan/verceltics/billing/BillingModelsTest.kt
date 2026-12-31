package com.apoorvdarshan.verceltics.billing

import com.apoorvdarshan.verceltics.ui.billing.paywallMessage
import com.apoorvdarshan.verceltics.ui.billing.purchaseDisclosure
import com.apoorvdarshan.verceltics.ui.billing.subscribeButtonLabel
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.models.InstallmentsInfo
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.PricingPhase
import com.revenuecat.purchases.models.PurchasingData
import com.revenuecat.purchases.models.RecurrenceMode
import com.revenuecat.purchases.models.SubscriptionOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class BillingModelsTest {
    @Test
    fun plansFollowYearlyMonthlyLifetimeOrder() {
        val plans = selectProPlans(
            listOf(
                candidate("\$rc_lifetime", BillingProducts.LIFETIME_ID, PlanPackageType.LIFETIME, "$49.99"),
                candidate("\$rc_monthly", "${BillingProducts.MONTHLY_ID}:monthly", PlanPackageType.MONTHLY, "$4.99"),
                candidate("\$rc_annual", "${BillingProducts.YEARLY_ID}:yearly", PlanPackageType.ANNUAL, "$29.99"),
            ),
        )

        assertEquals(listOf(ProPlanKind.YEARLY, ProPlanKind.MONTHLY, ProPlanKind.LIFETIME), plans.map(ProPlan::kind))
        assertEquals(listOf("$29.99", "$4.99", "$49.99"), plans.map(ProPlan::price))
    }

    @Test
    fun exactProductIdWinsOverPackageType() {
        val plans = selectProPlans(
            listOf(
                candidate("custom_annual", "com.example.other:annual", PlanPackageType.ANNUAL, "$1.00"),
                candidate("custom_yearly", "${BillingProducts.YEARLY_ID}:p1y", PlanPackageType.OTHER, "$29.99"),
            ),
        )

        assertEquals("custom_yearly", plans.single { it.kind == ProPlanKind.YEARLY }.packageId)
    }

    @Test
    fun packageTypeIsFallbackWhenProductIdsDiffer() {
        val plans = selectProPlans(
            listOf(candidate("\$rc_monthly", "pro_monthly:base", PlanPackageType.MONTHLY, "$3.99")),
        )

        assertEquals(ProPlanKind.MONTHLY, plans.single().kind)
    }

    @Test
    fun freeTrialIsOnlyShownOnYearlyPlan() {
        val trial = FreeTrialOffer(7, TrialPeriodUnit.DAY)
        val plans = selectProPlans(
            listOf(
                candidate("\$rc_annual", BillingProducts.YEARLY_ID, PlanPackageType.ANNUAL, "$29.99", trial),
                candidate("\$rc_monthly", BillingProducts.MONTHLY_ID, PlanPackageType.MONTHLY, "$4.99", trial),
            ),
        )

        assertEquals(trial, plans.first { it.kind == ProPlanKind.YEARLY }.freeTrial)
        assertNull(plans.first { it.kind == ProPlanKind.MONTHLY }.freeTrial)
    }

    @Test
    fun samePackageIsNeverListedTwice() {
        val plans = selectProPlans(
            listOf(candidate("\$rc_annual", BillingProducts.MONTHLY_ID, PlanPackageType.ANNUAL, "$4.99")),
        )

        assertEquals(1, plans.size)
    }

    @Test
    fun trialBadgeMatchesIos() {
        assertEquals("7-day free trial", FreeTrialOffer(7, TrialPeriodUnit.DAY).badgeText)
        assertEquals("7-day free trial", FreeTrialOffer(1, TrialPeriodUnit.WEEK).badgeText)
        assertEquals("2-week free trial", FreeTrialOffer(2, TrialPeriodUnit.WEEK).badgeText)
        assertEquals("1-month free trial", FreeTrialOffer(1, TrialPeriodUnit.MONTH).badgeText)
    }

    @Test
    fun defaultPlanPrefersYearlyThenMonthlyThenLifetime() {
        val monthly = ProPlan("m", ProPlanKind.MONTHLY, "$4.99")
        val lifetime = ProPlan("l", ProPlanKind.LIFETIME, "$49.99")
        val yearly = ProPlan("y", ProPlanKind.YEARLY, "$29.99")

        assertEquals(yearly, defaultPlan(listOf(lifetime, monthly, yearly)))
        assertEquals(monthly, defaultPlan(listOf(lifetime, monthly)))
        assertEquals(lifetime, defaultPlan(listOf(lifetime)))
        assertNull(defaultPlan(emptyList()))
    }

    @Test
    fun purchaseCopyStatesRenewalTerms() {
        val yearly = ProPlan("y", ProPlanKind.YEARLY, "$29.99", FreeTrialOffer(7, TrialPeriodUnit.DAY))
        val monthly = ProPlan("m", ProPlanKind.MONTHLY, "$4.99")
        val lifetime = ProPlan("l", ProPlanKind.LIFETIME, "$49.99")
        val state = ProAccessUiState(isBillingAvailable = true, plans = listOf(yearly, monthly, lifetime))

        assertEquals("Start 7-day free trial", subscribeButtonLabel(state.copy(selectedPlanId = "y")))
        assertEquals(
            "7-day free trial, then $29.99 per year. Renews annually until canceled.",
            purchaseDisclosure(state.copy(selectedPlanId = "y")),
        )
        assertEquals("Subscribe monthly", subscribeButtonLabel(state.copy(selectedPlanId = "m")))
        assertEquals("$4.99 per month. Renews monthly until canceled.", purchaseDisclosure(state.copy(selectedPlanId = "m")))
        assertEquals("Buy lifetime access", subscribeButtonLabel(state.copy(selectedPlanId = "l")))
        assertEquals("$49.99 one-time purchase. No renewal.", purchaseDisclosure(state.copy(selectedPlanId = "l")))
        assertEquals("Loading plans", subscribeButtonLabel(state.copy(isLoadingPlans = true)))
        assertEquals("Choose a plan", subscribeButtonLabel(state))
        assertEquals("Choose a plan to make changes and add more accounts.", purchaseDisclosure(state))
        assertEquals(
            "Everything you connect is free to view. Pro lets you make changes and connect as many accounts as you like.",
            paywallMessage(state),
        )
    }

    @Test
    fun comebackCopyStatesBothPrices() {
        val state = ProAccessUiState(
            isBillingAvailable = true,
            membership = ProMembership.LAPSED,
            plans = listOf(
                ProPlan("y", ProPlanKind.YEARLY, "$14.99", comebackPrice = "$7.99"),
                ProPlan("m", ProPlanKind.MONTHLY, "$2.99"),
            ),
            selectedPlanId = "y",
        )

        assertEquals("Your first year of Pro is $7.99, then $14.99 a year.", paywallMessage(state))
        assertEquals("Get a year for $7.99", subscribeButtonLabel(state))
        assertEquals(
            "$7.99 for the first year, then $14.99 per year. Renews annually until canceled.",
            purchaseDisclosure(state),
        )
        assertEquals("Subscribe monthly", subscribeButtonLabel(state.copy(selectedPlanId = "m")))
        assertEquals("$2.99 per month. Renews monthly until canceled.", purchaseDisclosure(state.copy(selectedPlanId = "m")))
    }

    @Test
    fun onlyAnEndedSubscriptionCanComeBack() {
        fun membership(isActive: Boolean, isLifetime: Boolean = false, isGranted: Boolean = false) =
            proMembership(isActive, isLifetime, isGranted)

        assertEquals(ProMembership.ACTIVE, membership(isActive = true))
        assertEquals(ProMembership.ACTIVE, membership(isActive = true, isGranted = true))
        assertEquals(ProMembership.LIFETIME, membership(isActive = true, isLifetime = true))
        assertEquals(ProMembership.LAPSED, membership(isActive = false))
        assertEquals("A refunded lifetime unlock isn't a subscription.", ProMembership.NONE, membership(isActive = false, isLifetime = true))
        assertEquals("Granted Pro was never bought.", ProMembership.NONE, membership(isActive = false, isGranted = true))
        assertEquals(listOf(ProMembership.ACTIVE, ProMembership.LIFETIME), ProMembership.entries.filter(ProMembership::hasPro))
    }

    @Test
    fun theComebackPriceBelongsToTheYearlyPlanOnly() {
        val plans = selectProPlans(
            listOf(
                candidate("\$rc_annual", BillingProducts.YEARLY_ID, PlanPackageType.ANNUAL, "$14.99", comebackPrice = "$7.99"),
                candidate("\$rc_monthly", BillingProducts.MONTHLY_ID, PlanPackageType.MONTHLY, "$2.99", comebackPrice = "$0.99"),
            ),
        )

        assertEquals(listOf("$7.99", null), plans.map(ProPlan::comebackPrice))
    }

    @Test
    fun theComebackOptionIsTheTaggedOneWithAReducedFirstYear() {
        val yearly = Period(1, Period.Unit.YEAR, "P1Y")
        val reducedYear = phase(price = "$7.99", period = yearly, cycles = 1)
        val base = option("yearly", phase("$14.99", yearly, cycles = null))
        val trial = option("yearly:trial", phase("Free", Period(7, Period.Unit.DAY, "P7D"), cycles = 1, micros = 0), phase("$14.99", yearly, cycles = null))
        val comeback = option("yearly:comeback-yearly", reducedYear, phase("$14.99", yearly, cycles = null), tags = listOf("rc-ignore-offer", "comeback"))

        assertSame(comeback, comebackOption(listOf(base, trial, comeback)))
        assertEquals("$7.99", comeback.introPhase?.price?.formatted)
        assertEquals("$14.99", comeback.fullPricePhase?.price?.formatted)

        assertNull("Not returned by Google Play.", comebackOption(listOf(base, trial)))
        assertNull("Untagged.", comebackOption(listOf(option("other", reducedYear, phase("$14.99", yearly, cycles = null)))))
        val threeMonths = phase("$1.99", Period(1, Period.Unit.MONTH, "P1M"), cycles = 3)
        assertNull("Not a whole year.", comebackOption(listOf(option("short", threeMonths, phase("$14.99", yearly, cycles = null), tags = listOf("comeback")))))
    }

    @Test
    fun yearlyWithoutTrialSaysSubscribe() {
        val state = ProAccessUiState(
            isBillingAvailable = true,
            plans = listOf(ProPlan("y", ProPlanKind.YEARLY, "$29.99")),
            selectedPlanId = "y",
        )

        assertEquals("Subscribe yearly", subscribeButtonLabel(state))
        assertEquals("$29.99 per year. Renews annually until canceled.", purchaseDisclosure(state))
    }

    private fun candidate(
        packageId: String,
        productId: String,
        type: PlanPackageType,
        price: String,
        trial: FreeTrialOffer? = null,
        comebackPrice: String? = null,
    ) = PlanCandidate(packageId, productId, type, price, trial, comebackPrice)

    private fun phase(price: String, period: Period, cycles: Int?, micros: Long = 1_000_000L) = PricingPhase(
        billingPeriod = period,
        recurrenceMode = if (cycles == null) RecurrenceMode.INFINITE_RECURRING else RecurrenceMode.FINITE_RECURRING,
        billingCycleCount = cycles,
        price = Price(price, micros, "USD"),
    )

    private fun option(id: String, vararg phases: PricingPhase, tags: List<String> = emptyList()) = object : SubscriptionOption {
        override val id = id
        override val pricingPhases = phases.toList()
        override val tags = tags
        override val presentedOfferingContext: PresentedOfferingContext? = null
        override val purchasingData: PurchasingData get() = error("Nothing is bought here")
        override val installmentsInfo: InstallmentsInfo? = null
        @Deprecated("Replaced by presentedOfferingContext")
        override val presentedOfferingIdentifier: String? = null
    }
}
