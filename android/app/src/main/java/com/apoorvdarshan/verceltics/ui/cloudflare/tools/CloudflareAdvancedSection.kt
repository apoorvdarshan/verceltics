package com.apoorvdarshan.verceltics.ui.cloudflare.tools

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection

/**
 * Callbacks for the dashboard's iOS-style "Advanced" section and account-header tap. Every
 * callback is expected to already be wrapped in `proAccess.requestPro { ... }` by the route.
 * Account-scoped entries are null when no Cloudflare account is selected.
 */
data class CloudflareAdvancedToolsUi(
    val onOpenAccount: (() -> Unit)?,
    val onOpenCompleteApi: (() -> Unit)?,
    val onOpenGraphQL: (() -> Unit)?,
    val onOpenProductCenter: (() -> Unit)?,
    val onOpenExplorer: () -> Unit,
    /**
     * Placeholder hook for "Storage and databases" (D1, Workers KV, R2), which is owned by the
     * Cloudflare storage port. The row stays hidden while this is null.
     */
    val onOpenStorage: (() -> Unit)? = null,
    /** iOS: Global API Key connections see that R2 needs a scoped token. */
    val storageSubtitle: String = "D1, Workers KV and R2",
)

/** iOS `CloudflareDashboardView.advancedTools`. */
@Composable
fun CloudflareAdvancedSection(tools: CloudflareAdvancedToolsUi, modifier: Modifier = Modifier) {
    Column(modifier) {
        RowSection("Tools", testTag = "cloudflare.advanced") {
            tools.onOpenStorage?.let { ToolRow("Storage and databases", tools.storageSubtitle, "cloudflare.advanced.storage", it) }
            tools.onOpenProductCenter?.let {
                ToolRow("Product operations", "Shortcuts for common Cloudflare tasks", "cloudflare.advanced.productCenter", it)
            }
            tools.onOpenCompleteApi?.let {
                ToolRow("Full Cloudflare API", "Every official operation, with its parameters", "cloudflare.advanced.completeApi", it)
            }
            tools.onOpenGraphQL?.let {
                ToolRow("GraphQL datasets", "Fields, retention and query limits on your plan", "cloudflare.advanced.graphql", it)
            }
            ToolRow("API explorer", "Send any v4 request yourself", "cloudflare.advanced.explorer", tools.onOpenExplorer)
        }
        CloudflareWriteNotice(Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun ToolRow(title: String, subtitle: String, testTag: String, onClick: () -> Unit) {
    GroupRow(title, subtitle = subtitle, showsChevron = true, testTag = testTag, onClick = onClick)
}
