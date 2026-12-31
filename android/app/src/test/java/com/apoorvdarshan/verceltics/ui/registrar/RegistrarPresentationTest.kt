package com.apoorvdarshan.verceltics.ui.registrar

import com.apoorvdarshan.verceltics.data.registrar.RegistrarProvider
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegistrarPresentationTest {
    @Test
    fun portfolioSummaryMatchesIosExpiryHealthRules() {
        val domains = listOf(
            domain("healthy.example", days = 200, autoRenew = true),
            domain("soon.example", days = 30, autoRenew = false),
            domain("expired.example", days = -3, autoRenew = true),
            domain("unknown.example", days = null, autoRenew = null),
        )

        val summary = RegistrarPortfolioSummary.of(domains, NOW)

        assertEquals(4, summary.domainCount)
        assertEquals(1, summary.expiredCount)
        assertEquals(1, summary.expiringCount)
        assertEquals(2, summary.autoRenewCount)
        assertEquals(1, summary.unknownExpiryCount)
        assertEquals(30, summary.nextExpiryDays)
        assertEquals("1 domain has expired, and 1 more will within 30 days.", summary.headline)
        assertEquals("4 domains, 2 on auto-renew", summary.description)

        fun headline(vararg days: Int?) =
            RegistrarPortfolioSummary.of(days.mapIndexed { index, it -> domain("$index.example", it) }, NOW).headline
        assertEquals("2 domains have expired.", headline(-3, -40, 90))
        assertEquals("1 domain expires in the next 30 days.", headline(18, 90))
        assertEquals("Nothing expires in the next 30 days.", headline(90, null))
        assertEquals("No expiry dates came back for these domains.", headline(null, null))
        assertEquals("No domains here yet.", headline())
    }

    @Test
    fun expiryLabelsSayHowLongIsLeft() {
        assertEquals("18 days", registrarExpiryLabel(18))
        assertEquals("1 day", registrarExpiryLabel(1))
        assertEquals("Today", registrarExpiryLabel(0))
        assertEquals("Expired 3 days ago", registrarExpiryLabel(-3))
        assertEquals("No expiry date", registrarExpiryLabel(null))
        val sorted = listOf(domain("later", 90), domain("unknown", null), domain("soon", 3)).bySoonestExpiry()
        assertEquals(listOf("soon", "later", "unknown"), sorted.map { it.name })
    }

    @Test
    fun statusToneFollowsIosAppStatusTone() {
        assertEquals(StatusTone.HEALTHY, registrarStatusTone("ACTIVE"))
        assertEquals(StatusTone.NEUTRAL, registrarStatusTone("registered"))
        assertEquals(StatusTone.DANGER, registrarStatusTone("Expired"))
        assertEquals(StatusTone.DANGER, registrarStatusTone("clientHold, suspended"))
        assertEquals(StatusTone.DANGER, registrarStatusTone("inactive"))
        assertEquals(StatusTone.WARNING, registrarStatusTone("pendingTransfer"))
        assertEquals(StatusTone.PROGRESS, registrarStatusTone("in progress"))
        assertEquals(StatusTone.NEUTRAL, registrarStatusTone("clientTransferProhibited"))
        assertEquals(StatusTone.NEUTRAL, registrarStatusTone(""))
    }

    @Test
    fun searchMatchesNameOrStatusCaseInsensitively() {
        val domains = listOf(
            domain("studio.example", 10).copy(status = "Active"),
            domain("legacy.example", 10).copy(status = "Expired"),
        )

        assertEquals(domains, filterRegistrarDomains(domains, "  "))
        assertEquals(listOf("studio.example"), filterRegistrarDomains(domains, "STUDIO").map { it.name })
        assertEquals(listOf("legacy.example"), filterRegistrarDomains(domains, "expired").map { it.name })
        assertTrue(filterRegistrarDomains(domains, "nothing").isEmpty())
    }

    @Test
    fun domainLinksOnlyOpenPlainHostnamesOverHttps() {
        assertEquals("https://studio.example", registrarDomainUrl("Studio.Example"))
        assertEquals("https://xn--exmple-cua.com", registrarDomainUrl("exämple.com"))
        assertNull(registrarDomainUrl("bad domain.com"))
        assertNull(registrarDomainUrl("localhost"))
        assertNull(registrarDomainUrl("evil.com/@other.com"))
        assertNull(registrarDomainUrl(""))
        assertTrue(isOpenableRegistrarUrl("https://porkbun.com/account/api"))
        assertFalse(isOpenableRegistrarUrl("http://porkbun.com"))
        assertFalse(isOpenableRegistrarUrl("javascript:alert(1)"))
        assertFalse(isOpenableRegistrarUrl("https://a.example/\nx"))
        RegistrarProvider.entries.forEach {
            assertTrue(isOpenableRegistrarUrl(it.credentialUrl))
            assertTrue(isOpenableRegistrarUrl(it.dashboardUrl))
        }
    }

    @Test
    fun connectButtonRequirementsMatchIosCanConnect() {
        RegistrarProvider.entries.forEach { provider ->
            assertFalse(provider.id, canConnectRegistrar(provider, false, true, "alice", "8.8.8.8"))
        }
        assertFalse(canConnectRegistrar(RegistrarProvider.NAME_DOT_COM, true, false, " ", ""))
        assertTrue(canConnectRegistrar(RegistrarProvider.NAME_DOT_COM, true, false, "alice", ""))
        assertFalse(canConnectRegistrar(RegistrarProvider.NAMECHEAP, true, false, "alice", "10.0.0.1"))
        assertFalse(canConnectRegistrar(RegistrarProvider.NAMECHEAP, true, false, "", "8.8.8.8"))
        assertTrue(canConnectRegistrar(RegistrarProvider.NAMECHEAP, true, false, "alice", " 8.8.8.8 "))
        listOf(RegistrarProvider.PORKBUN, RegistrarProvider.SPACESHIP, RegistrarProvider.GO_DADDY).forEach {
            assertFalse(canConnectRegistrar(it, true, false, "", ""))
            assertTrue(canConnectRegistrar(it, true, true, "", ""))
        }
        listOf(RegistrarProvider.DYNADOT, RegistrarProvider.NAME_SILO, RegistrarProvider.GANDI).forEach {
            assertTrue(canConnectRegistrar(it, true, false, "", ""))
        }
    }

    @Test
    fun connectionCopyIsPortedFromIos() {
        assertTrue(registrarConnectionNote(RegistrarProvider.NAME_DOT_COM).startsWith("Use a CORE API username"))
        assertTrue(registrarConnectionNote(RegistrarProvider.NAMECHEAP).contains("allow the public IPv4 address"))
        assertTrue(registrarConnectionNote(RegistrarProvider.GO_DADDY).contains("Discount Domain Club"))
        assertTrue(registrarConnectionNote(RegistrarProvider.GANDI).contains("scoped personal access token"))
        assertTrue(registrarConnectionNote(RegistrarProvider.PORKBUN).startsWith("Create a key with read access"))
        assertEquals("API token", registrarPrimaryCredentialLabel(RegistrarProvider.NAME_DOT_COM))
        assertEquals("Personal access token", registrarPrimaryCredentialLabel(RegistrarProvider.GANDI))
        assertEquals("API key", registrarPrimaryCredentialLabel(RegistrarProvider.DYNADOT))
        assertEquals("Namecheap username", registrarUsernameLabel(RegistrarProvider.NAMECHEAP))
        assertEquals("API username", registrarUsernameLabel(RegistrarProvider.NAME_DOT_COM))
        assertTrue(registrarPublicIpv4Explanation(RegistrarProvider.NAMECHEAP).contains("Use this address"))
        assertTrue(registrarPublicIpv4Explanation(RegistrarProvider.NAME_DOT_COM).contains("only if you turn on its IP allowlist"))
        assertEquals("On", registrarBooleanText(true))
        assertEquals("Off", registrarBooleanText(false))
        assertEquals("Unknown", registrarBooleanText(null))
        assertTrue(registrarUpdatedLabel(RegistrarCacheState.LIVE, NOW).startsWith("Updated "))
        assertTrue(registrarUpdatedLabel(RegistrarCacheState.CACHED_FRESH, NOW).startsWith("Saved copy from "))
        assertTrue(registrarUpdatedLabel(RegistrarCacheState.CACHED_STALE, NOW).startsWith("Older saved copy from "))
    }

    @Test
    fun sampleGatewayIsOfflineAndFictional() = runBlocking {
        val restored = SampleRegistrarUiGateway.restore().getOrThrow().providers
        val connected = restored.filterValues { it is RegistrarProviderRestoreUi.Available }.keys

        assertEquals(setOf("nameDotCom", "namecheap"), connected)
        assertEquals(setOf("nameDotCom", "namecheap"), SampleRegistrarUiGateway.sampleProviderIds)
        restored.values.filterIsInstance<RegistrarProviderRestoreUi.Available>().forEach { available ->
            assertTrue(available.dashboard.domains.all { it.name.endsWith(".example") })
            assertEquals(available.dashboard.domains.sortedBy { it.name.lowercase() }, available.dashboard.domains)
        }
        val nameDotCom = (restored.getValue("nameDotCom") as RegistrarProviderRestoreUi.Available).dashboard
        assertEquals("Studio", nameDotCom.account.displayName)
        val soon = nameDotCom.domains.first { it.name == "studio-design.example" }
        assertEquals(18, ((soon.expiresAtMillis!! - System.currentTimeMillis()) / 86_400_000L).toInt())
        assertEquals(
            "Exit sample data to connect GoDaddy.",
            SampleRegistrarUiGateway.connect(
                RegistrarConnectRequest("goDaddy", com.apoorvdarshan.verceltics.data.account.SecretValue.of("k")),
            ).exceptionOrNull()?.message,
        )
        assertTrue(SampleRegistrarUiGateway.detectPublicIpv4().isFailure)
        assertTrue(SampleRegistrarUiGateway.refresh("namecheap").isSuccess)
        assertTrue(SampleRegistrarUiGateway.refresh("porkbun").isFailure)
    }

    @Test
    fun phonesKeepTheSingleColumnLayout() {
        listOf(320f, 411f, 599f).forEach { width ->
            assertEquals(RegistrarScreenLayout(isRegular = false, sidePaddingDp = 20f, columns = 1), RegistrarLayout.dashboard(width))
            assertEquals(RegistrarScreenLayout(isRegular = false, sidePaddingDp = 20f, columns = 1), RegistrarLayout.detail(width))
        }
    }

    @Test
    fun regularWidthsUseIosAdaptiveColumnsAndContentWidths() {
        // 600 dp: regular padding, but two 320 dp columns do not fit yet.
        assertEquals(RegistrarScreenLayout(isRegular = true, sidePaddingDp = 24f, columns = 1), RegistrarLayout.dashboard(600f))
        assertEquals(1, RegistrarLayout.detail(600f).columns)
        // iPad mini width: two columns.
        assertEquals(2, RegistrarLayout.dashboard(744f).columns)
        assertEquals(2, RegistrarLayout.detail(744f).columns)
        // 840 dp (expanded): grid and side-by-side detail.
        assertEquals(2, RegistrarLayout.dashboard(840f).columns)
        assertEquals(2, RegistrarLayout.detail(840f).columns)
        // Wide windows cap the content (1180 dp dashboard, 920 dp detail) and center it.
        val wide = RegistrarLayout.dashboard(1400f)
        assertEquals(3, wide.columns)
        assertEquals((1400f - 1180f) / 2 + 24f, wide.sidePaddingDp)
        val wideDetail = RegistrarLayout.detail(1400f)
        assertEquals(2, wideDetail.columns)
        assertEquals((1400f - 920f) / 2 + 24f, wideDetail.sidePaddingDp)
    }

    @Test
    fun emptyNameserverHintPointsToTheFullApi() {
        assertEquals(
            "Gandi didn’t include nameservers in its list. The full API has them.",
            registrarMissingNameserversHint(RegistrarProvider.GANDI),
        )
        assertTrue(registrarAddAccountExplanation(RegistrarProvider.GANDI).startsWith("Your saved Gandi accounts stay connected."))
    }

    private fun expires(days: Int): Long = NOW + days * DAY + if (days >= 0) DAY / 2 else -DAY / 2

    private fun domain(name: String, days: Int?, autoRenew: Boolean? = true) = RegistrarDomainUi(
        id = name,
        name = name,
        status = "Active",
        createdAtMillis = null,
        expiresAtMillis = days?.let(::expires),
        autoRenew = autoRenew,
        locked = null,
        privacyEnabled = null,
        nameservers = emptyList(),
    )

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val DAY = 86_400_000L
    }
}
