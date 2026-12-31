package com.apoorvdarshan.verceltics.ui

import com.apoorvdarshan.verceltics.data.hosting.HostingProvider
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareUiGateway
import com.apoorvdarshan.verceltics.ui.hosting.HostingProviderUiGateway
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAccountUi
import com.apoorvdarshan.verceltics.ui.netlify.NetlifyUiGateway
import com.apoorvdarshan.verceltics.ui.pagespeed.PageSpeedUiGateway
import com.apoorvdarshan.verceltics.ui.registrar.RegistrarProviderRestoreUi
import com.apoorvdarshan.verceltics.ui.registrar.RegistrarUiGateway
import com.apoorvdarshan.verceltics.ui.searchconsole.SearchConsoleUiGateway
import com.apoorvdarshan.verceltics.ui.sites.SiteAccountsUi
import com.apoorvdarshan.verceltics.ui.sites.SiteServiceProviderIds
import com.apoorvdarshan.verceltics.ui.sites.SiteServicesUiGateway

// Saved accounts per workspace, for the free account limit. Hosting and registrar records that can't
// be opened don't count, because connecting such an account again is the only way to use it again.

internal suspend fun connectedHostingAccounts(
    vercel: VercelUiGateway,
    netlify: NetlifyUiGateway,
    cloudflare: CloudflareUiGateway,
    hosting: HostingProviderUiGateway,
): Int = vercel.loadAccounts().getOrNull()?.accounts.orEmpty().size +
    netlify.accounts().readableCount() +
    cloudflare.savedLogins().readableCount() +
    HostingProvider.entries.sumOf { hosting.accounts(it.id).readableCount() }

internal suspend fun connectedRegistrarAccounts(registrars: RegistrarUiGateway): Int =
    registrars.restore().getOrNull()?.providers.orEmpty().values.sumOf { saved ->
        when (saved) {
            is RegistrarProviderRestoreUi.Available -> saved.dashboard.accounts.size
            is RegistrarProviderRestoreUi.SavedWithoutInventory -> saved.accounts.size
            is RegistrarProviderRestoreUi.SavedUnavailable, RegistrarProviderRestoreUi.NotConnected -> 0
        }
    }

internal suspend fun connectedSiteAccounts(
    pageSpeed: PageSpeedUiGateway,
    searchConsole: SearchConsoleUiGateway,
    siteServices: SiteServicesUiGateway,
): Int = pageSpeed.accounts().count() +
    searchConsole.accounts().count() +
    SiteServiceProviderIds.sumOf { siteServices.accounts(it).count() }

private fun Result<List<ProviderAccountUi>>.readableCount(): Int = getOrDefault(emptyList()).count(ProviderAccountUi::isReadable)

private fun Result<SiteAccountsUi>.count(): Int = getOrNull()?.accounts.orEmpty().size
