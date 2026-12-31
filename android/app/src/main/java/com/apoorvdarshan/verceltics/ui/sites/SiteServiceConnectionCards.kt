package com.apoorvdarshan.verceltics.ui.sites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.components.ConnectionRow
import com.apoorvdarshan.verceltics.ui.components.ConnectionRows
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.quietTitle
import com.apoorvdarshan.verceltics.ui.theme.Lines

/**
 * Connected site services as stops on the Sites line: the account, how many resources it holds and
 * up to two headline metrics (iOS `SitesView.serviceOverview`). Opening a service is free; its
 * detail workspace is Pro-gated inside [SiteServiceRoute].
 */
@Composable
fun SiteServiceConnectionCards(
    state: SiteServicesUiState,
    onOpenProvider: (providerId: String) -> Unit,
    modifier: Modifier = Modifier,
    position: RailPosition = RailPosition.ONLY,
) {
    ConnectionRows(state.connectedProviderIds, position, modifier) { providerId, rowPosition ->
        SiteServiceConnectionCard(state.service(providerId), onClick = { onOpenProvider(providerId) }, position = rowPosition)
    }
}

@Composable
internal fun SiteServiceConnectionCard(
    service: SiteServiceState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    position: RailPosition = RailPosition.ONLY,
) {
    val providerId = service.providerId
    val provider = remember(providerId) { siteCatalogProvider(providerId) }
    val status = SiteServiceFormat.serviceStatus(service)
    val dashboard = service.dashboard
    val needsAttention = status.tone == SiteStatusTone.WARNING || status.tone == SiteStatusTone.DANGER
    ConnectionRow(
        provider = provider,
        summary = dashboard?.let {
            listOfNotNull(SiteServiceCopy.accountName(it, provider), SiteServiceCopy.resourceCount(providerId, it.loadedResourceCount))
                .joinToString(", ")
        } ?: service.savedAccountName ?: service.error ?: "Open to recover this connection",
        problem = status.text.takeIf { needsAttention },
        state = status.text,
        onClick = onClick,
        testTag = "workspace.sites.${providerId}Connection",
        modifier = modifier,
        position = position,
    ) {
        val metrics = SiteServiceFormat.headlineMetrics(dashboard).take(2)
        if (metrics.isNotEmpty()) {
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                metrics.forEach { metric ->
                    Column {
                        Text(SiteServiceFormat.metric(metric), style = Lines.type.section, color = Lines.colors.textPrimary)
                        Text(metric.label.quietTitle(), style = Lines.type.small, color = Lines.colors.textSecondary)
                    }
                }
            }
        }
    }
}
