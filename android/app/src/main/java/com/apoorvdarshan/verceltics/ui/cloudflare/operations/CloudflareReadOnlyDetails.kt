package com.apoorvdarshan.verceltics.ui.cloudflare.operations

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareToolsFormat
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflarePagesProjectUi
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareWorkerUi
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareZoneUi
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Inventory-only zone summary, used when live operations are unavailable (sample data). */
@Composable
fun CloudflareReadOnlyZoneDetail(zone: CloudflareZoneUi, context: CloudflareOperationsContext, modifier: Modifier = Modifier) {
    ProviderListPage("cloudflare.zoneDetail.readOnly", modifier) {
        item("hero") {
            DetailHeader(
                zone.planName ?: zone.type ?: "Cloudflare zone",
                status = if (zone.paused == true) "Paused" else zone.status?.sentenceCase() ?: "Unknown",
                statusColor = if (zone.isActive) Lines.colors.success else Lines.colors.warning,
            )
        }
        item("fields") {
            RowSection("Zone") {
                ValueRow("Zone ID", zone.id, isCode = true, isCopyable = true)
                ValueRow("Account", zone.accountName ?: context.accountName ?: "Unknown")
                ValueRow("Plan", zone.planName ?: "Not reported")
                ValueRow("Type", zone.type ?: "Not reported")
            }
        }
        if (context.client == null) item("unavailable") { CloudflareOperationsUnavailable() }
    }
}

/** Inventory-only Pages summary, used when live operations are unavailable (sample data). */
@Composable
fun CloudflareReadOnlyPagesDetail(
    project: CloudflarePagesProjectUi,
    context: CloudflareOperationsContext,
    modifier: Modifier = Modifier,
) {
    ProviderListPage("cloudflare.pagesDetail.readOnly", modifier) {
        item("hero") {
            DetailHeader(
                project.domains.firstOrNull() ?: project.subdomain ?: "Cloudflare Pages",
                status = project.latestDeploymentStatus?.sentenceCase(),
                statusColor = Lines.colors.lineHosting,
            )
        }
        item("fields") {
            RowSection("Project") {
                ValueRow("Production branch", project.productionBranch ?: "Not reported")
                ValueRow("Subdomain", project.subdomain ?: "Not reported")
                ValueRow("Domains", project.domains.joinToString(", ").ifBlank { "No domains returned" })
                ValueRow("Project ID", project.id, isCode = true, isCopyable = true)
            }
        }
        if (context.client == null) item("unavailable") { CloudflareOperationsUnavailable() }
    }
}

/** Inventory-only Worker summary, used when live operations are unavailable (sample data). */
@Composable
fun CloudflareReadOnlyWorkerDetail(worker: CloudflareWorkerUi, context: CloudflareOperationsContext, modifier: Modifier = Modifier) {
    ProviderListPage("cloudflare.workerDetail.readOnly", modifier) {
        item("hero") {
            DetailHeader(
                "Cloudflare Worker",
                status = if (worker.hasModules == true) "Modules" else "Script",
                statusColor = Lines.colors.lineHosting,
            )
        }
        item("fields") {
            RowSection("Worker") {
                ValueRow("Modified", CloudflareToolsFormat.dateTime(worker.modifiedOn) ?: "Not reported")
                ValueRow("Compatibility date", worker.compatibilityDate ?: "Not reported")
                ValueRow("Handlers", worker.handlers.joinToString(", ").ifBlank { "None reported" })
            }
        }
        if (context.client == null) item("unavailable") { CloudflareOperationsUnavailable() }
    }
}

/** Shown for a restored route whose screen no longer exists. */
@Composable
fun CloudflareUnknownOperationsScreen(modifier: Modifier = Modifier) {
    ProviderListPage("cloudflare.unknownOperation", modifier) {
        item {
            RowGroup {
                GroupNote("Screen unavailable", "This Cloudflare screen could not be restored. Go back to continue.")
            }
        }
    }
}
