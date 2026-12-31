package com.apoorvdarshan.verceltics.ui.cloudflare

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareCredential
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesApi
import com.apoorvdarshan.verceltics.data.cloudflare.operations.worker.CloudflareWorkerOperationsApi
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareStorageApi
import com.apoorvdarshan.verceltics.ui.billing.FreeAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages.CloudflarePagesDeploymentDetailScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages.CloudflarePagesDeploymentDetailViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages.CloudflarePagesOperationsScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages.CloudflarePagesOperationsViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages.CloudflarePagesProjectDetailScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages.CloudflarePagesProjectDetailViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.worker.CloudflareWorkerDetailScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.worker.CloudflareWorkerDetailViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.worker.CloudflareWorkerMemoryCache
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.worker.CloudflareWorkerOperationsScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.worker.CloudflareWorkerOperationsViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.zone.CloudflareZoneDestination
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.zone.CloudflareZoneDetailDestination
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.zone.CloudflareZoneRoutes
import com.apoorvdarshan.verceltics.ui.cloudflare.storage.CloudflareD1DatabaseScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.storage.CloudflareD1DatabaseViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.storage.CloudflareKVNamespaceScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.storage.CloudflareKVNamespaceViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.storage.CloudflareR2BucketScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.storage.CloudflareR2BucketViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.storage.CloudflareStorageDashboardScreen
import com.apoorvdarshan.verceltics.ui.cloudflare.storage.CloudflareStorageDashboardViewModel
import com.apoorvdarshan.verceltics.ui.theme.VercelticsTheme
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Every Cloudflare button that changes something asks for Pro before its form or confirmation, and continues after a purchase. */
class CloudflareChangesNeedProTest {
    @get:Rule
    val compose = createComposeRule()

    private val free = FreeAccess()
    private val transport = ScriptedCloudflareTransport()
    private val client = CloudflareRestClient(
        credentialProvider = { CloudflareCredential.apiToken("token") },
        executor = Executor { it.run() },
        transport = transport,
    )

    @Test
    fun zone() = assertChangesNeedPro(
        "cloudflare.zoneDetail",
        Change("cloudflare.zone.purge", opens = "cloudflare.zone.purgeSheet"),
        Change("cloudflare.zone.dns.add", opens = "cloudflare.zone.dnsEditor"),
        Change("cloudflare.zone.dns.a.edit", opens = "cloudflare.zone.dnsEditor", menu = "cloudflare.zone.dns.a.menu"),
        Change("cloudflare.zone.dns.a.delete", opens = CONFIRMATION, menu = "cloudflare.zone.dns.a.menu"),
    ) {
        CloudflareZoneDetailDestination(CloudflareZoneUi("z", "example.com", "active", "full", false, "Studio", "Pro"), context())
    }

    @Test
    fun zoneOperations() = assertChangesNeedPro(
        "cloudflare.zoneOperations",
        Change("cloudflare.zoneOps.activation", opens = CONFIRMATION),
        Change("cloudflare.zoneOps.dnssecToggle", opens = CONFIRMATION),
        Change("cloudflare.zoneOps.dnsSettings.edit", opens = "cloudflare.zoneOps.dnsSettingsEditor"),
        Change("cloudflare.zoneOps.setting.ssl", opens = "cloudflare.zoneOps.settingEditor"),
    ) { CloudflareZoneDestination(CloudflareZoneRoutes.operations("z", "example.com"), context()) }

    @Test
    fun zoneSecurity() = assertChangesNeedPro(
        "cloudflare.securityCenter",
        Change("cloudflare.security.level.change", opens = "cloudflare.security.level.high"),
        Change("cloudflare.security.access.add", opens = "cloudflare.security.accessEditor"),
        Change("cloudflare.security.access.r1.delete", opens = CONFIRMATION),
    ) { CloudflareZoneDestination(CloudflareZoneRoutes.security("z", "example.com"), context()) }

    @Test
    fun worker() = assertChangesNeedPro(
        "cloudflare.workerDetail",
        Change("cloudflare.worker.deployment.dep-1.delete", opens = CONFIRMATION),
        Change("cloudflare.worker.delete", opens = CONFIRMATION),
    ) {
        CloudflareWorkerDetailScreen(
            remember { CloudflareWorkerDetailViewModel(CloudflareWorkerOperationsApi(client), "acc", "edge-api", null, CloudflareWorkerMemoryCache()) },
            CloudflareWorkerUi("edge-api", null, "2026-01-01", listOf("fetch"), false, true),
            0,
            onOpenOperations = {},
            onWorkerDeleted = {},
        )
    }

    @Test
    fun workerOperations() = assertChangesNeedPro(
        "cloudflare.workerOperations",
        Change("cloudflare.worker.observability.configure", opens = "cloudflare.worker.observabilityEditor"),
        Change("cloudflare.worker.subdomain.configure", opens = "cloudflare.worker.subdomainEditor"),
        Change("cloudflare.worker.version.v1.deploy", opens = CONFIRMATION),
        Change("cloudflare.worker.secrets.add", opens = "cloudflare.worker.secretEditor"),
        Change("cloudflare.worker.secret.TOKEN.delete", opens = CONFIRMATION),
        Change("cloudflare.worker.schedules.add", opens = "cloudflare.worker.scheduleEditor"),
        Change("cloudflare.worker.schedule.0.delete", opens = CONFIRMATION),
        Change("cloudflare.worker.domains.attach", opens = "cloudflare.worker.domainEditor"),
        Change("cloudflare.worker.domain.d1.delete", opens = CONFIRMATION),
    ) {
        CloudflareWorkerOperationsScreen(
            remember { CloudflareWorkerOperationsViewModel(CloudflareWorkerOperationsApi(client), "acc", "edge-api", CloudflareWorkerMemoryCache()) },
            0,
            onOpenSource = {},
            onOpenLiveLogs = {},
            onOpenVersion = {},
        )
    }

    @Test
    fun pagesProject() = assertChangesNeedPro(
        "cloudflare.pages.detail",
        *listOf("retry", "rollback", "delete").map {
            Change("cloudflare.pages.deployment.dep-1.$it", opens = CONFIRMATION, menu = "cloudflare.pages.deployment.dep-1.menu")
        }.toTypedArray(),
    ) {
        CloudflarePagesProjectDetailScreen(
            remember { CloudflarePagesProjectDetailViewModel(CloudflarePagesApi(client), "acc", "site") },
            CloudflarePagesProjectUi("p1", "site", "site.pages.dev", emptyList(), "main", "success"),
            onOpenOperations = {},
            onOpenDeployment = {},
        )
    }

    @Test
    fun pagesDeployment() = assertChangesNeedPro(
        "cloudflare.pages.deploymentDetail",
        Change("cloudflare.pages.deploymentDetail.retry", opens = CONFIRMATION),
        Change("cloudflare.pages.deploymentDetail.rollback", opens = CONFIRMATION),
        Change("cloudflare.pages.deploymentDetail.delete", opens = CONFIRMATION),
    ) {
        CloudflarePagesDeploymentDetailScreen(
            remember { CloudflarePagesDeploymentDetailViewModel(CloudflarePagesApi(client), "acc", "site", "dep-1") },
        )
    }

    @Test
    fun pagesOperations() = assertChangesNeedPro(
        "cloudflare.pages.operations",
        Change("cloudflare.pages.addDomain", opens = "cloudflare.pages.addDomainSheet"),
        Change("cloudflare.pages.domain.www.example.com.retry", opens = CONFIRMATION, menu = "cloudflare.pages.domain.www.example.com.menu"),
        Change("cloudflare.pages.domain.www.example.com.delete", opens = CONFIRMATION, menu = "cloudflare.pages.domain.www.example.com.menu"),
        Change("cloudflare.pages.uploadBuild", opens = "cloudflare.pages.uploadSheet"),
        Change("cloudflare.pages.redeploy", opens = CONFIRMATION),
        Change("cloudflare.pages.editSettings", opens = "cloudflare.pages.editor"),
        Change("cloudflare.pages.purgeCache", opens = CONFIRMATION),
        Change("cloudflare.pages.deleteProject", opens = CONFIRMATION),
    ) {
        CloudflarePagesOperationsScreen(
            remember { CloudflarePagesOperationsViewModel(CloudflarePagesApi(client), "acc", "site") },
            onChooseFolder = {},
        )
    }

    @Test
    fun storage() = assertChangesNeedPro(
        "cloudflare.storage.dashboard",
        Change("cloudflare.storage.create.d1", opens = "cloudflare.storage.createSheet"),
        Change("cloudflare.storage.create.kv", opens = "cloudflare.storage.createSheet"),
        Change("cloudflare.storage.create.r2", opens = "cloudflare.storage.createSheet"),
    ) {
        CloudflareStorageDashboardScreen(
            remember { CloudflareStorageDashboardViewModel(CloudflareStorageApi(client), "acc") },
            "Production",
            onOpenD1 = {},
            onOpenKV = {},
            onOpenR2 = {},
        )
    }

    @Test
    fun kvNamespace() = assertChangesNeedPro(
        "cloudflare.storage.kvScreen",
        Change("cloudflare.storage.kv.rename", opens = "cloudflare.storage.kv.renameSheet"),
        Change("cloudflare.storage.kv.write", opens = "cloudflare.storage.kv.editor"),
        Change("cloudflare.storage.kv.deleteKey.theme", opens = CONFIRMATION),
        Change("cloudflare.storage.kv.deleteNamespace", opens = CONFIRMATION),
    ) {
        CloudflareKVNamespaceScreen(remember { CloudflareKVNamespaceViewModel(CloudflareStorageApi(client), "acc", "ns", "CACHE") })
    }

    @Test
    fun aKvValueCanBeReadAndOnlySavingItNeedsPro() {
        show { CloudflareKVNamespaceScreen(remember { CloudflareKVNamespaceViewModel(CloudflareStorageApi(client), "acc", "ns", "CACHE") }) }

        scrollTo("cloudflare.storage.kvScreen", "cloudflare.storage.kv.key.theme")
        compose.onNodeWithTag("cloudflare.storage.kv.key.theme").performClick()
        waitFor("cloudflare.storage.kv.editor.value")
        assertEquals(0, free.paywalls)

        compose.onNodeWithTag("cloudflare.storage.kv.editor.save").performScrollTo().performClick()
        compose.onNodeWithTag(CONFIRMATION).assertDoesNotExist()
        assertEquals(1, free.paywalls)
        compose.runOnUiThread(free::buyPro)
        waitFor(CONFIRMATION)
    }

    @Test
    fun r2Bucket() = assertChangesNeedPro(
        "cloudflare.storage.r2Screen",
        Change("cloudflare.storage.r2.deleteObject.logo.png", opens = CONFIRMATION, menu = "cloudflare.storage.r2.object.logo.png.menu"),
        Change("cloudflare.storage.r2.config.CORS.edit", opens = "cloudflare.storage.r2.rulesSheet"),
        Change("cloudflare.storage.r2.config.LIFECYCLE.edit", opens = "cloudflare.storage.r2.rulesSheet"),
        Change("cloudflare.storage.r2.deleteBucket", opens = CONFIRMATION),
        // Its file picker belongs to Android, so this one ends at the paywall.
        Change("cloudflare.storage.r2.upload", opens = null),
    ) {
        CloudflareR2BucketScreen(remember { CloudflareR2BucketViewModel(CloudflareStorageApi(client), null, "acc", "media", null) })
    }

    @Test
    fun d1Database() {
        show { CloudflareD1DatabaseScreen(remember { CloudflareD1DatabaseViewModel(CloudflareStorageApi(client), "acc", "db", "main") }) }

        enterSql("SELECT 'a; b' FROM users; -- all of them")
        waitFor(CONFIRMATION)
        assertEquals("Reading is free.", 0, free.paywalls)
        compose.onNodeWithTag("$CONFIRMATION.confirm").performClick()
        compose.waitUntil(TIMEOUT) { transport.writes().isNotEmpty() }

        enterSql("SELECT 1; DROP TABLE users")
        compose.onNodeWithTag(CONFIRMATION).assertDoesNotExist()
        assertEquals(1, free.paywalls)
        compose.runOnUiThread(free::buyPro)
        waitFor(CONFIRMATION)
        compose.onNodeWithTag("$CONFIRMATION.confirm").performClick()
        compose.waitUntil(TIMEOUT) { transport.writes().size == 2 }

        scrollTo("cloudflare.storage.d1Screen", "cloudflare.storage.d1.delete")
        compose.onNodeWithTag("cloudflare.storage.d1.delete").performClick()
        compose.onNodeWithTag(CONFIRMATION).assertDoesNotExist()
        assertEquals(2, free.paywalls)
        compose.runOnUiThread(free::buyPro)
        waitFor(CONFIRMATION)
    }

    private fun enterSql(sql: String) {
        scrollTo("cloudflare.storage.d1Screen", "cloudflare.storage.d1.sql")
        compose.onNodeWithTag("cloudflare.storage.d1.sql").performTextClearance()
        compose.onNodeWithTag("cloudflare.storage.d1.sql").performTextInput(sql)
        scrollTo("cloudflare.storage.d1Screen", "cloudflare.storage.d1.run")
        compose.onNodeWithTag("cloudflare.storage.d1.run").performClick()
    }

    /** [opens] is the form, menu or confirmation behind [button]; [menu] is the row menu that holds the button. */
    private class Change(val button: String, val opens: String?, val menu: String? = null)

    private class FreshViewModels : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    /** Every change starts from a fresh screen, so nothing that an earlier one opened is in the way. */
    private fun assertChangesNeedPro(list: String, vararg changes: Change, screen: @Composable () -> Unit) {
        var round by mutableIntStateOf(0)
        show {
            key(round) {
                val owner = remember { FreshViewModels() }
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = screen)
            }
        }
        changes.forEachIndexed { index, change ->
            compose.runOnIdle { round = index }
            scrollTo(list, change.menu ?: change.button)
            change.menu?.let { compose.onNodeWithTag(it).performClick() }
            compose.onNodeWithTag(change.button).performClick()

            compose.waitForIdle()
            assertEquals("${change.button} asks for Pro", index + 1, free.paywalls)
            if (change.opens != null) {
                compose.onNodeWithTag(change.opens).assertDoesNotExist()
                compose.runOnUiThread(free::buyPro)
                waitFor(change.opens)
            }
        }
        assertEquals("Nothing is sent without a confirmation.", emptyList<String>(), transport.writes())
    }

    private fun show(screen: @Composable () -> Unit) = compose.setContent {
        VercelticsTheme { free.Provide(screen) }
    }

    private fun scrollTo(list: String, tag: String) = compose.waitUntil(TIMEOUT) {
        runCatching { compose.onNodeWithTag(list).performScrollToNode(hasTestTag(tag)) }.isSuccess
    }

    private fun waitFor(tag: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun context() = CloudflareOperationsContext(
        client = client,
        accountId = "acc",
        accountName = "Studio",
        refreshSignal = 0,
        navigateAction = {},
        closeAction = {},
        closeResourceAction = {},
        inventoryChangedAction = {},
    )

    private companion object {
        const val CONFIRMATION = "cloudflare.confirmation"
        const val TIMEOUT = 30_000L
    }
}
