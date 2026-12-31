package com.apoorvdarshan.verceltics

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.billing.FreeTrialOffer
import com.apoorvdarshan.verceltics.billing.ProAccessUiState
import com.apoorvdarshan.verceltics.billing.ProMembership
import com.apoorvdarshan.verceltics.billing.ProPlan
import com.apoorvdarshan.verceltics.billing.ProPlanKind
import com.apoorvdarshan.verceltics.billing.TrialPeriodUnit
import com.apoorvdarshan.verceltics.domain.Workspace
import com.apoorvdarshan.verceltics.ui.VercelConnectionViewModel
import com.apoorvdarshan.verceltics.ui.VercelticsApp
import com.apoorvdarshan.verceltics.ui.billing.PaywallScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareResourceKind
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareRoute
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.ScreenshotCloudflareGateway
import com.apoorvdarshan.verceltics.ui.components.AdaptiveNavigationScaffold
import com.apoorvdarshan.verceltics.ui.components.AppNavigationDestination
import com.apoorvdarshan.verceltics.ui.hosting.HostingProvidersViewModel
import com.apoorvdarshan.verceltics.ui.hosting.SampleHostingProviderUiGateway
import com.apoorvdarshan.verceltics.ui.netlify.NetlifyViewModel
import com.apoorvdarshan.verceltics.ui.onboarding.FirstConnectionWelcomeScreen
import com.apoorvdarshan.verceltics.ui.pagespeed.PageSpeedRoute
import com.apoorvdarshan.verceltics.ui.pagespeed.PageSpeedViewModel
import com.apoorvdarshan.verceltics.ui.registrar.RegistrarRoute
import com.apoorvdarshan.verceltics.ui.registrar.RegistrarViewModel
import com.apoorvdarshan.verceltics.ui.registrar.SampleRegistrarUiGateway
import com.apoorvdarshan.verceltics.ui.sample.SampleNetlifyGateway
import com.apoorvdarshan.verceltics.ui.sample.SamplePageSpeedGateway
import com.apoorvdarshan.verceltics.ui.sample.SampleSearchConsoleGateway
import com.apoorvdarshan.verceltics.ui.sample.SampleVercelGateway
import com.apoorvdarshan.verceltics.ui.screens.ConnectionCatalog
import com.apoorvdarshan.verceltics.ui.screens.VercelAnalyticsScreen
import com.apoorvdarshan.verceltics.ui.screens.about.AboutAppearance
import com.apoorvdarshan.verceltics.ui.searchconsole.SearchConsoleRoute
import com.apoorvdarshan.verceltics.ui.searchconsole.SearchConsoleViewModel
import com.apoorvdarshan.verceltics.ui.sites.SampleSiteServicesUiGateway
import com.apoorvdarshan.verceltics.ui.sites.SiteServicesViewModel
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.theme.VercelticsTheme
import com.apoorvdarshan.verceltics.ui.vercel.VercelDeploymentDetailScreen

/**
 * Opens one screen with the app's sample data and without the sample-data bar, for store pictures
 * and design review. Debug builds only, and nothing in the app leads here:
 *
 * ```
 * adb shell am start -S -n com.apoorvdarshan.verceltics.debug/com.apoorvdarshan.verceltics.ScreenshotActivity \
 *     --es screen project --es appearance dark
 * ```
 *
 * [EXTRA_SCREEN] is the id of a [Screen] (the hosting list by default), [EXTRA_APPEARANCE] is
 * `light` or `dark` (the system setting by default).
 */
class ScreenshotActivity : ComponentActivity() {
    private enum class Screen(val id: String) {
        // The whole app, starting on a list.
        HOSTING("hosting"),
        REGISTRARS("registrars"),
        SITES("sites"),

        // One page.
        WELCOME("welcome"),
        PROJECT("project"),
        DEPLOYMENT("deployment"),
        ZONE("zone"),
        DOMAIN("domain"),
        SEARCH_CONSOLE("searchConsole"),
        PAGE_SPEED("pageSpeed"),
        CATALOG("catalog"),
        PAYWALL("paywall"),
        COMEBACK("comeback"),
    }

    private val vercel by viewModels<VercelConnectionViewModel> { VercelConnectionViewModel.Factory(SampleVercelGateway) }
    private val netlify by viewModels<NetlifyViewModel> { NetlifyViewModel.Factory(SampleNetlifyGateway) }
    private val cloudflare by viewModels<CloudflareViewModel> { CloudflareViewModel.Factory(ScreenshotCloudflareGateway) }
    private val hosting by viewModels<HostingProvidersViewModel> { HostingProvidersViewModel.Factory(SampleHostingProviderUiGateway) }
    private val registrars by viewModels<RegistrarViewModel> { RegistrarViewModel.Factory(SampleRegistrarUiGateway) }
    private val pageSpeed by viewModels<PageSpeedViewModel> { PageSpeedViewModel.Factory(SamplePageSpeedGateway) }
    private val searchConsole by viewModels<SearchConsoleViewModel> { SearchConsoleViewModel.Factory(SampleSearchConsoleGateway) }
    private val siteServices by viewModels<SiteServicesViewModel> { SiteServicesViewModel.Factory(SampleSiteServicesUiGateway) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val screen = Screen.entries.firstOrNull { it.id == intent.getStringExtra(EXTRA_SCREEN) } ?: Screen.HOSTING
        setContent {
            VercelticsTheme(AboutAppearance.fromStoredValue(intent.getStringExtra(EXTRA_APPEARANCE))) {
                when (screen) {
                    Screen.HOSTING -> App(Workspace.HOSTING)
                    Screen.REGISTRARS -> App(Workspace.REGISTRARS)
                    Screen.SITES -> App(Workspace.SITES)
                    Screen.WELCOME -> FirstConnectionWelcomeScreen(onContinue = {})
                    Screen.PROJECT -> Page(AppNavigationDestination.HOSTING) { Project() }
                    Screen.DEPLOYMENT -> Page(AppNavigationDestination.HOSTING) { Deployment() }
                    Screen.ZONE -> Page(AppNavigationDestination.HOSTING) { Zone() }
                    Screen.DOMAIN -> Page(AppNavigationDestination.REGISTRARS) { Domain() }
                    Screen.SEARCH_CONSOLE -> Page(AppNavigationDestination.SITES) { SearchConsole() }
                    Screen.PAGE_SPEED -> Page(AppNavigationDestination.SITES) { PageSpeedRoute(pageSpeed, onBack = {}) }
                    Screen.CATALOG -> Catalog()
                    Screen.PAYWALL -> Paywall(ProMembership.NONE)
                    Screen.COMEBACK -> Paywall(ProMembership.LAPSED)
                }
            }
        }
    }

    /** Keeps the shell's remembered workspace apart from the one the debug app itself remembers. */
    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        super.getSharedPreferences("screenshots.$name", mode)

    @Composable
    private fun App(start: Workspace) {
        getSharedPreferences("verceltics.ui", MODE_PRIVATE).edit { putString("lastPrimaryWorkspace", start.id) }
        VercelticsApp(
            vercelConnectionViewModel = vercel,
            pageSpeedViewModel = pageSpeed,
            netlifyViewModel = netlify,
            cloudflareViewModel = cloudflare,
            searchConsoleViewModel = searchConsole,
            hostingViewModel = hosting,
            registrarViewModel = registrars,
            siteServicesViewModel = siteServices,
        )
    }

    @Composable
    private fun Page(destination: AppNavigationDestination, content: @Composable () -> Unit) {
        AdaptiveNavigationScaffold(destination, onDestinationSelected = {}, onSearch = {}) { content() }
    }

    @Composable
    private fun Project() {
        val connection by vercel.uiState.collectAsStateWithLifecycle()
        val analytics by vercel.analyticsState.collectAsStateWithLifecycle()
        val project = connection.dashboard?.projects?.firstOrNull() ?: return
        LaunchedEffect(project.id) { vercel.openProjectAnalytics(project) }
        VercelAnalyticsScreen(
            project = project,
            state = analytics,
            onBack = {},
            onRefresh = {},
            onRangeSelected = vercel::selectAnalyticsRange,
            onEnvironmentSelected = vercel::selectAnalyticsEnvironment,
        )
    }

    @Composable
    private fun Deployment() {
        val connection by vercel.uiState.collectAsStateWithLifecycle()
        val analytics by vercel.analyticsState.collectAsStateWithLifecycle()
        val events by vercel.deploymentState.collectAsStateWithLifecycle()
        val project = connection.dashboard?.projects?.firstOrNull() ?: return
        LaunchedEffect(project.id) { vercel.openProjectAnalytics(project) }
        val deployment = analytics.recentDeployments.firstOrNull() ?: return
        LaunchedEffect(deployment.id) { vercel.openDeployment(deployment) }
        VercelDeploymentDetailScreen(project, deployment, events, onBack = {}, onRefresh = {}, onOpenUrl = {})
    }

    @Composable
    private fun Zone() {
        val state by cloudflare.uiState.collectAsStateWithLifecycle()
        val zone = state.dashboard?.inventory?.zones?.firstOrNull() ?: return
        LaunchedEffect(zone.id) { cloudflare.openResource(CloudflareResourceKind.ZONE, zone.id) }
        CloudflareRoute(cloudflare, onBack = {})
    }

    @Composable
    private fun Domain() {
        val state by registrars.uiState.collectAsStateWithLifecycle()
        val dashboard = state.providers.values.firstNotNullOfOrNull { it.dashboard } ?: return
        val providerId = dashboard.account.providerId
        LaunchedEffect(providerId) { registrars.openDomain(providerId, dashboard.domains.last().id) }
        RegistrarRoute(registrars, providerId, onBack = {})
    }

    @Composable
    private fun SearchConsole() {
        val state by searchConsole.uiState.collectAsStateWithLifecycle()
        val property = state.dashboard?.properties?.firstOrNull() ?: return
        LaunchedEffect(property.siteUrl) { searchConsole.openProperty(property.siteUrl) }
        SearchConsoleRoute(searchConsole, onBack = {})
    }

    @Composable
    private fun Catalog() = ConnectionCatalog(
        selectedCategory = Workspace.HOSTING,
        onCategorySelected = {},
        focusRequestId = 0,
        connectedProviderIds = emptySet(),
        onProviderSelected = {},
        onDismiss = {},
        modifier = Modifier.fillMaxSize().background(Lines.colors.canvas),
    )

    @Composable
    private fun Paywall(membership: ProMembership) = PaywallScreen(
        state = ProAccessUiState(
            isBillingAvailable = true,
            membership = membership,
            hasCheckedEntitlements = true,
            plans = listOf(
                ProPlan("yearly", ProPlanKind.YEARLY, "$14.99", FreeTrialOffer(7, TrialPeriodUnit.DAY), comebackPrice = "$7.99"),
                ProPlan("monthly", ProPlanKind.MONTHLY, "$2.99"),
                ProPlan("lifetime", ProPlanKind.LIFETIME, "$29.99"),
            ),
            selectedPlanId = "yearly",
        ),
        onClose = {},
        onSelectPlan = {},
        onPurchase = {},
        onRestore = {},
        onRetryPlans = {},
        onOpenUri = {},
        onDismissAlert = {},
    )

    companion object {
        const val EXTRA_SCREEN = "screen"
        const val EXTRA_APPEARANCE = "appearance"
    }
}
