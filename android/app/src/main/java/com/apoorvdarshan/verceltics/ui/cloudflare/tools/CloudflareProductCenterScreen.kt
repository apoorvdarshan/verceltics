package com.apoorvdarshan.verceltics.ui.cloudflare.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareAuthMode
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareApiPreset
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareProductCatalog
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareProductDefinition
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareToolsFormat
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.MenuField
import com.apoorvdarshan.verceltics.ui.components.lines.MethodRow
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.hosting.ProviderGridRow
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.hosting.adaptiveRows
import com.apoorvdarshan.verceltics.ui.theme.Lines

/**
 * Port of iOS `CloudflareProductCenterView`. Presets marked as API-token only are locked for Global
 * API Key connections, exactly like iOS (`operation.requiresAPIToken && authenticationMode != .apiToken`).
 */
@Composable
internal fun CloudflareProductCenterScreen(
    context: CloudflareToolsContext,
    selectedZoneId: String?,
    onSelectZone: (String) -> Unit,
    onOpenOperation: (CloudflareApiPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val products = remember(query) { CloudflareProductCatalog.filtered(query) }
    val selectedZone = context.zones.firstOrNull { it.id == selectedZoneId }
    ProviderListPage(
        "cloudflare.productCenter",
        modifier,
    ) { page ->
        item("header") {
            DetailHeader(
                context.accountName,
                status = if (context.authMode == CloudflareAuthMode.API_TOKEN) "Scoped token" else "Global API key",
                statusColor = if (context.authMode == CloudflareAuthMode.API_TOKEN) Lines.colors.success else Lines.colors.warning,
                metrics = listOf(
                    Metric("Products", CloudflareToolsFormat.count(CloudflareProductCatalog.products.size)),
                    Metric("Operations", CloudflareToolsFormat.count(CloudflareProductCatalog.operationCount)),
                    Metric("Zones", CloudflareToolsFormat.count(context.zoneCount)),
                ),
            )
        }
        item("context") {
            Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Used in requests")
                RowGroup { ValueRow("Account ID", context.accountId, isCode = true) }
                if (context.zones.isEmpty()) {
                    Text(
                        "No zone is available. Account-scoped operations still work, and zone paths keep a ZONE_ID placeholder.",
                        style = Lines.type.supporting,
                        color = Lines.colors.warning,
                    )
                } else {
                    MenuField(
                        label = "Zone",
                        options = context.zones.sortedBy { it.name.lowercase() },
                        selected = selectedZone,
                        optionLabel = CloudflareToolsZone::name,
                        onSelect = { onSelectZone(it.id) },
                        placeholder = "Choose a zone",
                        testTag = "cloudflare.productCenter.zone",
                    )
                }
                Text(
                    "Anything that changes data opens for editing first and asks you to confirm before it’s sent.",
                    style = Lines.type.supporting,
                    color = Lines.colors.textSecondary,
                )
            }
        }
        item("search") {
            ControlSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search products and operations",
                modifier = Modifier.fillMaxWidth(),
                testTag = "cloudflare.productCenter.search",
            )
        }
        if (products.isEmpty()) {
            item("empty") {
                EmptyState("No matches", "Try a product name such as DNS, Workers, Images or Tunnel.")
            }
        }
        // iOS `productColumns`: adaptiveColumns(regularMinimum: 400, regularMaximum: 520, spacing: 16).
        val columns = page.columns(minimumCellWidth = 400.dp, spacing = 16.dp, maximumColumns = 3)
        items(products.adaptiveRows(columns), key = { row -> "product-${row.joinToString("+") { it.id }}" }) { row ->
            ProviderGridRow(row, columns, spacing = 16.dp) { product ->
                ProductPanel(product, context.authMode) { preset ->
                    onOpenOperation(preset.resolved(context.accountId, selectedZoneId))
                }
            }
        }
    }
}

/** iOS `operationRow` lock: API-token-only presets cannot run with a Global API Key. */
internal fun isProductOperationLocked(operation: CloudflareApiPreset, authMode: CloudflareAuthMode): Boolean =
    operation.requiresApiToken && authMode != CloudflareAuthMode.API_TOKEN

@Composable
private fun ProductPanel(
    product: CloudflareProductDefinition,
    authMode: CloudflareAuthMode,
    onOpen: (CloudflareApiPreset) -> Unit,
) {
    RowSection(product.title, supporting = product.summary, testTag = "cloudflare.productCenter.product.${product.id}") {
        product.operations.forEach { operation ->
            val isLocked = isProductOperationLocked(operation, authMode)
            MethodRow(
                operation.method.name,
                operation.title,
                if (isLocked) "Scoped API token required" else operation.summary,
                onClick = { onOpen(operation) },
                isPath = false,
                isLocked = isLocked,
                testTag = "cloudflare.productCenter.operation.${operation.id}",
            )
        }
    }
}
