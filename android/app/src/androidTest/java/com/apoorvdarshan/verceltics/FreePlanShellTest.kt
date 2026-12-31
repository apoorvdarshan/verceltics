package com.apoorvdarshan.verceltics

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.apoorvdarshan.verceltics.billing.ProAccessViewModel
import com.apoorvdarshan.verceltics.data.account.AccountLimit
import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareCredential
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.domain.Workspace
import com.apoorvdarshan.verceltics.ui.DebugVercelGatewayController
import com.apoorvdarshan.verceltics.ui.DebugVercelScenario
import com.apoorvdarshan.verceltics.ui.DebugVercelUiGateway
import com.apoorvdarshan.verceltics.ui.VercelConnectionViewModel
import com.apoorvdarshan.verceltics.ui.VercelDashboardUi
import com.apoorvdarshan.verceltics.ui.VercelUiGateway
import com.apoorvdarshan.verceltics.ui.VercelticsApp
import com.apoorvdarshan.verceltics.ui.billing.FakeBillingGateway
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareUiGateway
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.DebugCloudflareGatewayController
import com.apoorvdarshan.verceltics.ui.cloudflare.DebugCloudflareScenario
import com.apoorvdarshan.verceltics.ui.cloudflare.DebugCloudflareUiGateway
import com.apoorvdarshan.verceltics.ui.cloudflare.ScriptedCloudflareTransport
import com.apoorvdarshan.verceltics.ui.netlify.DebugNetlifyGatewayController
import com.apoorvdarshan.verceltics.ui.netlify.DebugNetlifyScenario
import com.apoorvdarshan.verceltics.ui.netlify.DebugNetlifyUiGateway
import com.apoorvdarshan.verceltics.ui.netlify.NetlifyViewModel
import com.apoorvdarshan.verceltics.ui.pagespeed.DebugPageSpeedGatewayController
import com.apoorvdarshan.verceltics.ui.pagespeed.DebugPageSpeedScenario
import com.apoorvdarshan.verceltics.ui.pagespeed.DebugPageSpeedUiGateway
import com.apoorvdarshan.verceltics.ui.pagespeed.PageSpeedViewModel
import com.apoorvdarshan.verceltics.ui.sample.SampleCloudflareGateway
import com.apoorvdarshan.verceltics.ui.searchconsole.DebugSearchConsoleGatewayController
import com.apoorvdarshan.verceltics.ui.searchconsole.DebugSearchConsoleScenario
import com.apoorvdarshan.verceltics.ui.searchconsole.DebugSearchConsoleUiGateway
import com.apoorvdarshan.verceltics.ui.searchconsole.SearchConsoleViewModel
import com.apoorvdarshan.verceltics.ui.theme.VercelticsTheme
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The free plan in the whole app: which connections ask for Pro, and that the paywall covers what asked for it. */
class FreePlanShellTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val billing = FakeBillingGateway()

    @Before
    fun onlyVercelIsConnected() {
        DebugVercelGatewayController.configure(DebugVercelScenario.CONNECTED)
        DebugNetlifyGatewayController.configure(DebugNetlifyScenario.DISCONNECTED)
        DebugCloudflareGatewayController.configure(DebugCloudflareScenario.DISCONNECTED)
        DebugPageSpeedGatewayController.configure(DebugPageSpeedScenario.DISCONNECTED)
        DebugSearchConsoleGatewayController.configure(DebugSearchConsoleScenario.DISCONNECTED)
    }

    @Test
    fun aSecondHostingProviderAsksForProAndOpensItsFormAfterThePurchase() {
        show()

        chooseHostingProvider("netlify")
        waitFor("paywall")
        compose.onNodeWithTag("netlify.connectionForm").assertDoesNotExist()
        compose.onNodeWithTag("paywall.close").performClick()
        waitUntilGone("paywall")
        compose.onNodeWithTag("netlify.connectionForm").assertDoesNotExist()

        chooseHostingProvider("netlify")
        buyPro()
        waitFor("netlify.connectionForm")
        assertEquals(listOf("yearly" to false), billing.purchases)
    }

    @Test
    fun theFirstAccountOfAnotherWorkspaceIsFree() {
        show()

        compose.onNodeWithTag("mainNavigation.sites").performClick()
        waitFor("workspace.sites.connect")
        compose.onNodeWithTag("workspace.sites.connect").performClick()
        chooseProvider("pageSpeed", "sites")
        waitFor("pagespeed.connectionForm")
        compose.onNodeWithTag("paywall").assertDoesNotExist()
    }

    @Test
    fun aConnectedProviderOpensItsFormAndLeavingItReturnsToTheProjects() {
        show()

        chooseHostingProvider("vercel")
        waitFor("vercel.token")
        compose.onNodeWithTag("paywall").assertDoesNotExist()

        compose.onNodeWithTag("mainNavigation.hosting").performClick()
        waitFor("workspace.hosting.connected")
        compose.onNodeWithTag("vercel.token").assertDoesNotExist()
    }

    @Test
    fun aNewAccountOfTheSameProviderIsHeldUntilProAndKeepsWhatWasTyped() {
        val limit = AccountLimit(hasPro = { billing.fetchMembership().hasPro }, countAccounts = { 1 })
        val gateway = object : VercelUiGateway by DebugVercelUiGateway() {
            override suspend fun connect(personalToken: String): Result<VercelDashboardUi> = runCatching {
                limit.requireRoom(Workspace.HOSTING)
                DebugVercelUiGateway().connect(personalToken).getOrThrow()
            }
        }
        show(vercel = gateway, limit = limit)

        chooseHostingProvider("vercel")
        waitFor("vercel.token")
        compose.onNodeWithTag("vercel.token").performTextInput("another-token")
        compose.onNodeWithTag("vercel.connect").performScrollTo().performClick()
        waitFor("paywall")
        compose.onNodeWithTag("paywall.close").performClick()

        waitFor("vercel.connectError")
        compose.onNodeWithText("Free includes one hosting account. Get Pro to add another, or remove the one you have.")
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals("Nothing was saved.", 0, DebugVercelGatewayController.connectCalls)
        compose.onNodeWithTag("vercel.connect").performScrollTo().assertIsEnabled().performClick()
        buyPro()
        compose.waitUntil(TIMEOUT) { DebugVercelGatewayController.connectCalls == 1 }
        waitUntilGone("vercel.token")
    }

    @Test
    fun thePaywallCoversTheSheetThatAskedForPro() {
        DebugVercelGatewayController.configure(DebugVercelScenario.DISCONNECTED)
        val transport = ScriptedCloudflareTransport()
        val gateway = object : CloudflareUiGateway by SampleCloudflareGateway {
            override fun operationsClient() =
                CloudflareRestClient({ CloudflareCredential.apiToken("token") }, Executor { it.run() }, transport)
        }
        show(cloudflare = gateway)

        waitFor("workspace.hosting.cloudflareConnection")
        compose.onNodeWithTag("workspace.hosting.cloudflareConnection").performClick()
        open("cloudflare.dashboard", "cloudflare.advanced.storage")
        open("cloudflare.storage.dashboard", "cloudflare.storage.kv.ns")
        open("cloudflare.storage.kvScreen", "cloudflare.storage.kv.key.theme")
        waitFor("cloudflare.storage.kv.editor.save")
        compose.onNodeWithTag("cloudflare.storage.kv.editor.save").performScrollTo().performClick()
        waitFor("paywall.purchase")

        // A real touch goes to the window on top, so this only closes the paywall if nothing covers it.
        touch("paywall.close")
        waitUntilGone("paywall")
        compose.onNodeWithTag("cloudflare.storage.kv.editor.value").assertIsDisplayed()
        assertEquals(emptyList<String>(), transport.writes())
    }

    private fun show(
        vercel: VercelUiGateway = DebugVercelUiGateway(),
        cloudflare: CloudflareUiGateway = DebugCloudflareUiGateway(),
        limit: AccountLimit? = null,
    ) {
        val vercelViewModel = VercelConnectionViewModel(vercel)
        val pageSpeedViewModel = PageSpeedViewModel(DebugPageSpeedUiGateway())
        val netlifyViewModel = NetlifyViewModel(DebugNetlifyUiGateway(), SavedStateHandle())
        val cloudflareViewModel = CloudflareViewModel(cloudflare, SavedStateHandle())
        val searchConsoleViewModel = SearchConsoleViewModel(DebugSearchConsoleUiGateway(), SavedStateHandle())
        val proAccessViewModel = ProAccessViewModel(billing)
        compose.setContent {
            VercelticsTheme {
                VercelticsApp(
                    vercelConnectionViewModel = vercelViewModel,
                    pageSpeedViewModel = pageSpeedViewModel,
                    netlifyViewModel = netlifyViewModel,
                    cloudflareViewModel = cloudflareViewModel,
                    searchConsoleViewModel = searchConsoleViewModel,
                    proAccessViewModel = proAccessViewModel,
                    accountLimit = limit,
                )
            }
        }
        // The app starts on the tab that was open last.
        waitFor("mainNavigation.hosting")
        compose.onNodeWithTag("mainNavigation.hosting").performClick()
    }

    /** The connect catalog of another tab lists every workspace. */
    private fun chooseHostingProvider(id: String) {
        compose.onNodeWithTag("mainNavigation.registrars").performClick()
        waitFor("workspace.registrars.connect")
        compose.onNodeWithTag("workspace.registrars.connect").performClick()
        waitFor("connection.category.hosting")
        compose.onNodeWithTag("connection.category.hosting").performClick()
        chooseProvider(id, "hosting")
    }

    private fun chooseProvider(id: String, workspace: String) {
        waitFor("connection.catalog.$workspace")
        compose.onNodeWithTag("connection.catalog.$workspace").performScrollToNode(hasTestTag("provider.$id"))
        compose.onNodeWithTag("provider.$id").performClick()
    }

    private fun buyPro() {
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag("paywall.purchase").fetchSemanticsNodes().any {
                it.config.getOrNull(SemanticsProperties.Disabled) == null
            }
        }
        compose.onNodeWithTag("paywall.purchase").performClick()
        waitUntilGone("paywall")
    }

    private fun open(list: String, row: String) {
        compose.waitUntil(TIMEOUT) { runCatching { compose.onNodeWithTag(list).performScrollToNode(hasTestTag(row)) }.isSuccess }
        compose.onNodeWithTag(row).performClick()
    }

    private fun touch(tag: String) {
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        val x = node.positionOnScreen.x + node.size.width / 2f
        val y = node.positionOnScreen.y + node.size.height / 2f
        val start = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN to start, MotionEvent.ACTION_UP to start + 60).forEach { (action, time) ->
            val event = MotionEvent.obtain(start, time, action, x, y, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }
            InstrumentationRegistry.getInstrumentation().uiAutomation.injectInputEvent(event, true)
            event.recycle()
        }
    }

    private fun waitFor(tag: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitUntilGone(tag: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
