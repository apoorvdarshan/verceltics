package com.apoorvdarshan.verceltics.ui.billing

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.billing.BillingProducts
import com.apoorvdarshan.verceltics.billing.ProAccessUiState
import com.apoorvdarshan.verceltics.billing.ProPlan
import com.apoorvdarshan.verceltics.billing.ProPlanKind
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.Workspace
import com.apoorvdarshan.verceltics.ui.components.AppToolbarAction
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.PageTitle
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.horizontal
import com.apoorvdarshan.verceltics.ui.components.lines.lineColor
import com.apoorvdarshan.verceltics.ui.components.rememberReducedMotion
import com.apoorvdarshan.verceltics.ui.theme.Lines

/**
 * Verceltics Pro paywall in the order of the iOS sheet: the promise, every service on its
 * workspace's line, the plans, what Pro adds, and a pinned purchase bar with the exact renewal
 * terms of the selected plan.
 */
@Composable
fun PaywallScreen(
    state: ProAccessUiState,
    onClose: () -> Unit,
    onSelectPlan: (String) -> Unit,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    onRetryPlans: () -> Unit,
    onOpenUri: (String) -> Unit,
    onDismissAlert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val busy = state.isTransactionInFlight
    val showsPurchaseBar = state.isLoadingPlans || state.selectedPlan != null
    BackHandler(enabled = !busy, onBack = onClose)

    Column(modifier.fillMaxSize().background(Lines.colors.canvas).testTag("paywall")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End,
        ) { CloseButton(enabled = !busy, onClick = onClose) }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth >= 800.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            // The purchase bar owns the bottom inset whenever it is shown.
                            if (showsPurchaseBar) {
                                WindowInsetsSides.Horizontal
                            } else {
                                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                            },
                        ),
                    )
                    .padding(start = Rail.PageMargin, end = Rail.PageMargin, top = 4.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (wide) {
                    Row(Modifier.widthIn(max = 980.dp), horizontalArrangement = Arrangement.spacedBy(56.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(32.dp)) {
                            PaywallHero(state)
                            ProviderLines()
                            ProBenefits()
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                            PlansSection(state, onSelectPlan, onRetryPlans)
                            PurchaseFooter(state, onRestore, onOpenUri)
                        }
                    }
                } else {
                    Column(Modifier.widthIn(max = 620.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
                        PaywallHero(state)
                        ProviderLines()
                        PlansSection(state, onSelectPlan, onRetryPlans)
                        ProBenefits()
                        PurchaseFooter(state, onRestore, onOpenUri)
                    }
                }
            }
        }

        if (showsPurchaseBar) PurchaseBar(state = state, onPurchase = onPurchase)
    }

    state.alert?.let { alert ->
        ThemedAlertDialog(
            title = alert.title,
            message = alert.message,
            confirmText = "OK",
            onConfirm = onDismissAlert,
            onDismissRequest = onDismissAlert,
            testTag = "paywall.alert",
        )
    }
}

@Composable
private fun CloseButton(enabled: Boolean, onClick: () -> Unit) {
    AppToolbarAction(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp).semantics {
            contentDescription = if (enabled) {
                "Close Verceltics Pro"
            } else {
                "Close, available when the Google Play transaction finishes"
            }
        },
        testTag = "paywall.close",
    ) {
        Box(Modifier.size(36.dp).background(Lines.colors.surfaceRaised, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PaywallHero(state: ProAccessUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageTitle(if (state.comebackPlan == null) "Do more with Pro." else "Welcome back.")
        Text(paywallMessage(state), style = Lines.type.body, color = Lines.colors.textSecondary)
    }
}

internal fun paywallMessage(state: ProAccessUiState): String = state.comebackPlan?.let { yearly ->
    "Your first year of Pro is ${yearly.comebackPrice}, then ${yearly.price} a year."
} ?: "Everything you connect is free to view. Pro lets you make changes and connect as many accounts as you like."

/** Every service the app connects to, as stops on its workspace's line. */
@Composable
private fun ProviderLines() {
    val lanes = remember { Workspace.entries.map { it to IntegrationCatalog.providers(it) } }
    val counts = lanes.map { (_, providers) -> providers.size }
    val reducedMotion = rememberReducedMotion()
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(900, easing = EaseInOut)) }
    Column(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = "Works with ${counts.sum()} integrations: ${counts[0]} hosting platforms, " +
                "${counts[1]} registrars, and ${counts[2]} site services"
        },
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        lanes.forEach { (workspace, providers) ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        workspace.laneTitle,
                        modifier = Modifier.weight(1f).alignByBaseline(),
                        style = Lines.type.rowTitle,
                        color = Lines.colors.textPrimary,
                    )
                    Text(
                        workspace.laneDetail,
                        modifier = Modifier.alignByBaseline(),
                        style = Lines.type.supporting,
                        color = Lines.colors.textSecondary,
                    )
                }
                val color = lineColor(workspace)
                Row(
                    Modifier.fillMaxWidth().drawBehind {
                        horizontal(color, 0f, size.width * progress.value, size.height / 2f)
                    },
                ) {
                    providers.forEach { provider ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .background(Lines.colors.canvas, CircleShape)
                                    .padding(3.dp)
                                    .size(28.dp)
                                    .background(Lines.colors.surfaceRaised, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { ProviderLogo(provider, Modifier.size(16.dp)) }
                        }
                    }
                }
            }
        }
    }
}

private val Workspace.laneTitle: String
    get() = when (this) {
        Workspace.HOSTING -> "Hosting"
        Workspace.REGISTRARS -> "Registrars"
        Workspace.SITES -> "Site services"
    }

private val Workspace.laneDetail: String
    get() = when (this) {
        Workspace.HOSTING -> "Projects, deploys, logs"
        Workspace.REGISTRARS -> "Domains, DNS, renewals"
        Workspace.SITES -> "Search, speed, uptime"
    }

@Composable
private fun ProBenefits() {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Benefit(
            "Make changes from your phone",
            "Redeploy, roll back, edit DNS, clear caches and send API requests that write.",
        )
        Benefit(
            "Unlimited accounts",
            "Free includes one hosting, one registrar and one site account. Pro has no limit.",
        )
        Benefit(
            "Your credentials stay with you",
            "They are encrypted on this device with Android Keystore and go straight to each provider’s API.",
        )
    }
}

@Composable
private fun Benefit(title: String, message: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = Lines.type.rowTitle, color = Lines.colors.textPrimary)
        Text(message, style = Lines.type.supporting, color = Lines.colors.textSecondary)
    }
}

@Composable
private fun PlansSection(
    state: ProAccessUiState,
    onSelectPlan: (String) -> Unit,
    onRetryPlans: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Choose a plan", supporting = "They all open the same features.")
        when {
            state.isLoadingPlans -> FilledGroup {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LineProgress(color = Lines.colors.lineHosting)
                    Text("Loading plans from Google Play", style = Lines.type.supporting, color = Lines.colors.textSecondary)
                }
            }

            state.plans.isEmpty() -> Banner(
                title = "Plans unavailable",
                message = state.plansError
                    ?: "Google Play did not return any plans. Check your connection and try again.",
                testTag = "paywall.plansUnavailable",
            ) {
                TextAction("Try again", onClick = onRetryPlans, testTag = "paywall.retryPlans")
            }

            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.plan(ProPlanKind.YEARLY)?.let { yearly ->
                    val comebackPrice = state.comebackPlan?.comebackPrice
                    PlanCard(
                        plan = if (comebackPrice == null) yearly else yearly.copy(price = comebackPrice, freeTrial = null),
                        label = "Yearly",
                        detail = if (comebackPrice == null) "per year" else "first year, then ${yearly.price} per year",
                        badge = if (comebackPrice == null) yearly.freeTrial?.badgeText ?: "Best value" else "Welcome back offer",
                        isSelected = state.selectedPlanId == yearly.packageId,
                        enabled = !state.isTransactionInFlight,
                        onSelect = onSelectPlan,
                    )
                }
                state.plan(ProPlanKind.MONTHLY)?.let { monthly ->
                    PlanCard(
                        plan = monthly,
                        label = "Monthly",
                        detail = "per month",
                        badge = null,
                        isSelected = state.selectedPlanId == monthly.packageId,
                        enabled = !state.isTransactionInFlight,
                        onSelect = onSelectPlan,
                    )
                }
                state.plan(ProPlanKind.LIFETIME)?.let { lifetime ->
                    PlanCard(
                        plan = lifetime,
                        label = "Lifetime",
                        detail = "one-time, no renewal",
                        badge = "One-time",
                        isSelected = state.selectedPlanId == lifetime.packageId,
                        enabled = !state.isTransactionInFlight,
                        onSelect = onSelectPlan,
                    )
                }
            }
        }
    }
}

/** A plan as a radio button. The ring marks the selection, as on iOS. */
@Composable
private fun PlanCard(
    plan: ProPlan,
    label: String,
    detail: String,
    badge: String?,
    isSelected: Boolean,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val hasTrial = plan.freeTrial != null
    val ring by animateColorAsState(if (isSelected) Lines.colors.lineHosting else Color.Transparent, tween(180), label = "planRing")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(Lines.shapes.group)
            .background(Lines.colors.surface)
            .border(2.dp, ring, Lines.shapes.group)
            .selectable(
                selected = isSelected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(plan.packageId)
                },
            )
            .semantics {
                contentDescription = "$label, ${if (hasTrial) "free trial, then " else ""}${plan.price}, $detail"
                stateDescription = if (isSelected) "Selected" else "Not selected"
            }
            .testTag("paywall.plan.${plan.kind.name.lowercase()}")
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, modifier = Modifier.alignByBaseline(), style = Lines.type.rowTitle, color = Lines.colors.textPrimary)
                badge?.let {
                    Text(it, modifier = Modifier.alignByBaseline(), style = Lines.type.small, color = Lines.colors.success)
                }
            }
            Price(plan.price, if (hasTrial) "$detail after trial" else detail)
        }
        Icon(
            if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint = if (isSelected) Lines.colors.lineHosting else Lines.colors.textTertiary,
        )
    }
}

@Composable
private fun Price(amount: String, period: String, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(amount, modifier = Modifier.alignByBaseline(), style = Lines.type.section, color = Lines.colors.textPrimary)
        Text(period, modifier = Modifier.alignByBaseline(), style = Lines.type.supporting, color = Lines.colors.textSecondary)
    }
}

@Composable
private fun PurchaseFooter(
    state: ProAccessUiState,
    onRestore: () -> Unit,
    onOpenUri: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextAction(
                "Restore purchases",
                onClick = onRestore,
                enabled = !state.isTransactionInFlight,
                testTag = "paywall.restore",
            )
            if (state.isRestoring) LineProgress(color = Lines.colors.textSecondary)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            FooterLink("Privacy policy") { onOpenUri(BillingProducts.PRIVACY_POLICY_URI) }
            FooterLink("Terms of use") { onOpenUri(BillingProducts.TERMS_OF_USE_URI) }
        }
        Text(
            "Purchases are handled by Google Play. Subscriptions can be managed in your Google Play account settings.",
            modifier = Modifier.padding(top = 8.dp),
            style = Lines.type.supporting,
            color = Lines.colors.textTertiary,
        )
    }
}

@Composable
private fun FooterLink(text: String, onClick: () -> Unit) =
    TextAction(text, onClick = onClick, color = Lines.colors.textSecondary, style = Lines.type.supporting)

@Composable
private fun PurchaseBar(state: ProAccessUiState, onPurchase: () -> Unit) {
    val plan = state.selectedPlan
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lines.colors.divider))
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(start = Rail.PageMargin, end = Rail.PageMargin, top = 12.dp, bottom = 8.dp)
                .widthIn(max = 620.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrimaryButton(
                text = subscribeButtonLabel(state),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onPurchase()
                },
                enabled = !state.isLoadingPlans && plan != null && !state.isTransactionInFlight,
                isBusy = state.isPurchasing || state.isLoadingPlans,
                modifier = Modifier.fillMaxWidth().semantics {
                    if (state.isPurchasing) stateDescription = "Completing purchase"
                },
                testTag = "paywall.purchase",
            )
            Text(
                purchaseDisclosure(state),
                modifier = Modifier.testTag("paywall.disclosure"),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

internal fun subscribeButtonLabel(state: ProAccessUiState): String {
    if (state.isLoadingPlans) return "Loading plans"
    val plan = state.selectedPlan ?: return "Choose a plan"
    if (plan == state.comebackPlan) return "Get a year for ${plan.comebackPrice}"
    return when (plan.kind) {
        ProPlanKind.LIFETIME -> "Buy lifetime access"
        ProPlanKind.YEARLY -> plan.freeTrial?.let { "Start ${it.badgeText}" } ?: "Subscribe yearly"
        ProPlanKind.MONTHLY -> "Subscribe monthly"
    }
}

internal fun purchaseDisclosure(state: ProAccessUiState): String {
    if (state.isLoadingPlans) return "Loading current prices and eligibility from Google Play."
    val plan = state.selectedPlan ?: return "Choose a plan to make changes and add more accounts."
    if (plan == state.comebackPlan) {
        return "${plan.comebackPrice} for the first year, then ${plan.price} per year. Renews annually until canceled."
    }
    return when (plan.kind) {
        ProPlanKind.LIFETIME -> "${plan.price} one-time purchase. No renewal."
        ProPlanKind.YEARLY -> plan.freeTrial?.let { trial ->
            "${trial.badgeText.replaceFirstChar(Char::uppercaseChar)}, then ${plan.price} per year. Renews annually until canceled."
        } ?: "${plan.price} per year. Renews annually until canceled."
        ProPlanKind.MONTHLY -> "${plan.price} per month. Renews monthly until canceled."
    }
}
