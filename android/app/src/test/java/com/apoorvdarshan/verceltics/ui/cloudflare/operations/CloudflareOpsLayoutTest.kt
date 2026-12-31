package com.apoorvdarshan.verceltics.ui.cloudflare.operations

import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.hosting.ProviderContentMetrics
import com.apoorvdarshan.verceltics.ui.hosting.ProviderLayout
import org.junit.Assert.assertEquals
import org.junit.Test

class CloudflareOpsLayoutTest {
    @Test
    fun wideWindowsPadMoreAndThenCenterTheCappedWidth() {
        assertEquals(18.dp, ProviderContentMetrics.of(411.dp, ProviderLayout.CatalogMaxWidth, compactPadding = 18.dp).horizontalPadding)
        assertEquals(24.dp, ProviderContentMetrics.of(1000.dp, ProviderLayout.CatalogMaxWidth, compactPadding = 18.dp).horizontalPadding)
        // A very wide window centers the 1080 dp catalog width (iOS `appContentWidth`).
        assertEquals(160.dp, ProviderContentMetrics.of(1400.dp, ProviderLayout.CatalogMaxWidth, compactPadding = 18.dp).horizontalPadding)
    }

    @Test
    fun storageTwoPaneMatchesIosMinimumPaneWidths() {
        val portraitTablet = ProviderContentMetrics.of(700.dp, ProviderLayout.DashboardMaxWidth, compactPadding = 18.dp)
        assertEquals(false, portraitTablet.fitsTwoPanes(380.dp, 380.dp))
        val landscapeTablet = ProviderContentMetrics.of(1024.dp, ProviderLayout.DashboardMaxWidth, compactPadding = 18.dp)
        assertEquals(true, landscapeTablet.fitsTwoPanes(380.dp, 380.dp))
    }
}
