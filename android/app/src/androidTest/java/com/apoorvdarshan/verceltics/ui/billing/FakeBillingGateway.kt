package com.apoorvdarshan.verceltics.ui.billing

import android.app.Activity
import com.apoorvdarshan.verceltics.billing.BillingGateway
import com.apoorvdarshan.verceltics.billing.ProMembership
import com.apoorvdarshan.verceltics.billing.ProPlan
import com.apoorvdarshan.verceltics.billing.ProPlanKind
import com.apoorvdarshan.verceltics.billing.PurchaseOutcome
import com.apoorvdarshan.verceltics.billing.TipProduct
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** A store where every purchase works. The prices are made up. */
internal class FakeBillingGateway(private var membership: ProMembership = ProMembership.NONE) : BillingGateway {
    /** The plans bought, and whether each used the comeback offer. */
    val purchases = mutableListOf<Pair<String, Boolean>>()

    override val isAvailable: Boolean = true
    override val membershipUpdates: Flow<ProMembership> = emptyFlow()

    override suspend fun fetchMembership(): ProMembership = membership

    override suspend fun fetchPlans(): List<ProPlan> = listOf(
        ProPlan("yearly", ProPlanKind.YEARLY, "$20.00", comebackPrice = "$8.00"),
        ProPlan("monthly", ProPlanKind.MONTHLY, "$3.00"),
        ProPlan("lifetime", ProPlanKind.LIFETIME, "$40.00"),
    )

    override suspend fun purchasePlan(activity: Activity, packageId: String, isComeback: Boolean): PurchaseOutcome {
        purchases += packageId to isComeback
        membership = ProMembership.ACTIVE
        return PurchaseOutcome.Completed(membership)
    }

    override suspend fun restorePurchases(): ProMembership = membership

    override suspend fun fetchTips(productIds: List<String>): List<TipProduct> = emptyList()

    override suspend fun purchaseTip(activity: Activity, productId: String): PurchaseOutcome = PurchaseOutcome.Cancelled
}
