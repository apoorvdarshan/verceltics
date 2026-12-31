package com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.UriHandler
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareDates
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesCustomDomain
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesDeployment
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesEnvironment
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsDomain
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsRoute
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.time.Instant
import java.util.Locale

/** Route factories for pushed Pages screens. */
object CloudflarePagesRoutes {
    const val OPERATIONS = "operations"
    const val DEPLOYMENT = "deployment"

    /** iOS `CloudflarePagesOperationsView`; args: accountId, projectName. */
    fun operations(accountId: String, projectName: String) = CloudflareOperationsRoute(
        domain = CloudflareOperationsDomain.PAGES,
        screen = OPERATIONS,
        title = "Pages operations",
        args = listOf(accountId, projectName),
    )

    /** iOS `CloudflarePagesDeploymentDetailView`; args: accountId, projectName, deploymentId. */
    fun deployment(accountId: String, projectName: String, deployment: CloudflarePagesDeployment) = CloudflareOperationsRoute(
        domain = CloudflareOperationsDomain.PAGES,
        screen = DEPLOYMENT,
        title = deployment.shortId ?: "Deployment",
        args = listOf(accountId, projectName, deployment.id),
    )
}

/** Opens [raw] as an https URL (iOS prefixes bare hosts with `https://`). */
internal fun UriHandler.openPagesUrl(raw: String?) {
    val value = raw?.trim()?.takeIf(String::isNotEmpty) ?: return
    runCatching { openUri(if (value.startsWith("http")) value else "https://$value") }
}

internal object CloudflarePagesText {
    fun valueOrNotSet(value: String?): String = value?.trim()?.takeIf(String::isNotEmpty) ?: "Not set"

    fun enabled(value: Boolean?): String = when (value) {
        true -> "Enabled"
        false -> "Disabled"
        null -> "Not set"
    }

    fun date(instant: Instant?, fallback: String = "Not available"): String = instant?.let(CloudflareDates::formatDateTime) ?: fallback

    fun deploymentLabel(deployment: CloudflarePagesDeployment?): String {
        deployment ?: return "Not available"
        return "${deployment.displayId}, ${capitalized(deployment.displayStatus)}"
    }

    fun ruleText(includes: List<String>, excludes: List<String>): String = listOfNotNull(
        includes.takeIf(List<String>::isNotEmpty)?.let { "Include: ${it.joinToString(", ")}" },
        excludes.takeIf(List<String>::isNotEmpty)?.let { "Exclude: ${it.joinToString(", ")}" },
    ).joinToString(", ").ifEmpty { "No filters" }

    /** Swift `String.capitalized`: first letter of every word upper-cased, the rest lower-cased. */
    fun capitalized(value: String): String = value.split(' ').joinToString(" ") { word ->
        word.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }

    fun certificateAuthority(domain: CloudflarePagesCustomDomain, fallback: String): String =
        domain.certificateAuthority?.replace('_', ' ')?.let(::capitalized) ?: fallback

    fun environmentLabel(environment: CloudflarePagesEnvironment?): String = environment?.label ?: "Unknown"
}

internal object CloudflarePagesColors {
    @Composable
    fun deployment(deployment: CloudflarePagesDeployment): Color = when {
        deployment.isSkipped == true -> Lines.colors.textSecondary
        deployment.environment == CloudflarePagesEnvironment.PRODUCTION -> Lines.colors.success
        deployment.environment == CloudflarePagesEnvironment.PREVIEW -> Lines.colors.warning
        else -> Lines.colors.lineHosting
    }

    @Composable
    fun deploymentStatus(status: String?): Color = when (status?.lowercase()) {
        "success", "active" -> Lines.colors.success
        "failure", "failed", "error" -> Lines.colors.danger
        else -> Lines.colors.warning
    }

    @Composable
    fun stage(status: String?): Color = when (status?.lowercase()) {
        "success" -> Lines.colors.success
        "active", "queued", "idle" -> Lines.colors.warning
        "failure", "canceled" -> Lines.colors.danger
        else -> Lines.colors.lineHosting
    }

    @Composable
    fun domain(domain: CloudflarePagesCustomDomain): Color = when (domain.status?.lowercase()) {
        "active" -> Lines.colors.success
        "error", "blocked", "deactivated" -> Lines.colors.danger
        else -> Lines.colors.warning
    }
}
