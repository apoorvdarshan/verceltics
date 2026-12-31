package com.apoorvdarshan.verceltics.ui.cloudflare.operations

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.apoorvdarshan.verceltics.ui.billing.FreeAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareAccountUi
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareCacheState
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareDashboardUi
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareInventoryUi
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareProfileUi
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareResourceKind
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareResourceSelection
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareZoneUi
import com.apoorvdarshan.verceltics.ui.cloudflare.storage.CloudflareStorageRoutes
import com.apoorvdarshan.verceltics.ui.theme.VercelticsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CloudflareOperationsHostTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun sampleDataRendersPushedScreensReadOnly() {
        val navigator = CloudflareOperationsNavigator()
        navigator.push(CloudflareStorageRoutes.dashboard("account", "Production"))
        compose.setContent {
            VercelticsTheme {
                CloudflareOperationsHost(navigator, client = null, dashboard = dashboard(), selectedResource = null, onCloseResource = {}, onInventoryChanged = {})
            }
        }
        compose.onNodeWithTag("cloudflare.resourceDetail").assertIsDisplayed()
        compose.onNodeWithTag("cloudflare.operationsUnavailable").assertIsDisplayed()
    }

    @Test
    fun selectedZoneWithoutLiveClientShowsInventoryDetail() {
        compose.setContent {
            VercelticsTheme {
                CloudflareOperationsHost(
                    CloudflareOperationsNavigator(),
                    client = null,
                    dashboard = dashboard(),
                    selectedResource = CloudflareResourceSelection(CloudflareResourceKind.ZONE, "zone"),
                    onCloseResource = {},
                    onInventoryChanged = {},
                )
            }
        }
        compose.onNodeWithTag("cloudflare.resourceDetail").assertIsDisplayed()
        compose.onNodeWithText("Zone ID").assertIsDisplayed()
    }

    @Test
    fun restoredOperationsScreensStayOpenForFree() {
        val free = FreeAccess()
        val navigator = CloudflareOperationsNavigator()
        navigator.push(CloudflareStorageRoutes.dashboard("account", "Production"))
        compose.setContent {
            VercelticsTheme {
                free.Provide {
                    CloudflareOperationsHost(navigator, client = null, dashboard = dashboard(), selectedResource = null, onCloseResource = {}, onInventoryChanged = {})
                }
            }
        }
        compose.onNodeWithTag("cloudflare.resourceDetail").assertIsDisplayed()
        assertEquals(1, navigator.stack.value.size)
        assertEquals(0, free.paywalls)
    }

    @Test
    fun confirmationDialogUsesExactCopy() {
        var confirmed = false
        compose.setContent {
            VercelticsTheme {
                CloudflareConfirmationDialog(
                    prompt = CloudflareConfirmationPrompt(
                        title = "Delete this DNS record?",
                        message = "www.example.com → 192.0.2.1 will be permanently removed.",
                        confirmLabel = "Delete A record",
                        resourceId = "record",
                        destructive = true,
                    ),
                    onConfirm = { confirmed = true },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("www.example.com → 192.0.2.1 will be permanently removed.").assertIsDisplayed()
        compose.onNodeWithText("Delete A record").performClick()
        compose.runOnIdle { assertTrue(confirmed) }
    }

    private fun dashboard() = CloudflareDashboardUi(
        profile = CloudflareProfileUi("profile", "Apoorv", "active"),
        accounts = listOf(CloudflareAccountUi("account", "Production", "standard")),
        loadedAccountCount = 1,
        accountsComplete = true,
        accountsTruncatedForDisplay = false,
        selectedAccountId = "account",
        inventory = CloudflareInventoryUi(
            accountId = "account",
            zones = listOf(CloudflareZoneUi("zone", "example.com", "active", "full", false, "Production", "Free")),
            pagesProjects = emptyList(),
            workers = emptyList(),
            loadedZoneCount = 1,
            loadedPagesProjectCount = 0,
            loadedWorkerCount = 0,
            zonesComplete = true,
            pagesComplete = true,
            workersComplete = true,
            zonesTruncatedForDisplay = false,
            pagesTruncatedForDisplay = false,
            workersTruncatedForDisplay = false,
            warnings = emptyList(),
        ),
        warnings = emptyList(),
        fetchedAtMillis = 1_700_000_000_000,
        cacheState = CloudflareCacheState.LIVE,
    )
}
