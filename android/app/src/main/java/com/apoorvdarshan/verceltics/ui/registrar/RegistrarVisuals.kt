package com.apoorvdarshan.verceltics.ui.registrar

import com.apoorvdarshan.verceltics.data.registrar.registrarDaysUntil
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

/** Port of iOS `AppStatusTone.status(_:)`. */
internal fun registrarStatusTone(value: String): StatusTone {
    val status = value.lowercase(Locale.ROOT)
    fun has(vararg tokens: String) = tokens.any { status.contains(it) }
    return when {
        has(
            "inactive", "deactiv", "expired", "disabled", "deleted", "blocked", "fail", "error",
            "cancel", "suspend", "fatal", "stopped", "offline",
        ) -> StatusTone.DANGER
        has("build", "progress", "initial") -> StatusTone.PROGRESS
        has("pending", "queued", "starting", "warning", "paused", "not ready", "incomplete") ->
            StatusTone.WARNING
        has("active", "ready", "success", "live", "running", "published", "succeed", "complete") ->
            StatusTone.HEALTHY
        else -> StatusTone.NEUTRAL
    }
}

internal const val ATTENTION_DAYS = 30

/** What a portfolio needs from its owner, for the page's opening line and the Registrars line. */
internal data class RegistrarPortfolioSummary(
    val domainCount: Int,
    val expiredCount: Int,
    val expiringCount: Int,
    val autoRenewCount: Int,
    val unknownExpiryCount: Int,
    /** Days until the next expiry that has not happened yet. */
    val nextExpiryDays: Int?,
) {
    /** The answer to "do I need to do anything?", before any list. */
    val headline: String
        get() = when {
            domainCount == 0 -> "No domains here yet."
            expiredCount > 0 -> phrase(expiredCount, "has expired", "have expired") +
                if (expiringCount > 0) ", and $expiringCount more will within $ATTENTION_DAYS days." else "."
            expiringCount > 0 -> phrase(expiringCount, "expires", "expire") + " in the next $ATTENTION_DAYS days."
            unknownExpiryCount == domainCount -> "No expiry dates came back for these domains."
            else -> "Nothing expires in the next $ATTENTION_DAYS days."
        }

    /** "4 domains, 3 on auto-renew" */
    val description: String
        get() = "${formatCount(domainCount.toLong())} ${if (domainCount == 1) "domain" else "domains"}, " +
            "${formatCount(autoRenewCount.toLong())} on auto-renew"

    private fun phrase(count: Int, one: String, many: String): String =
        if (count == 1) "1 domain $one" else "$count domains $many"

    companion object {
        fun of(domains: List<RegistrarDomainUi>, nowMillis: Long): RegistrarPortfolioSummary {
            val days = domains.map { it.daysLeft(nowMillis) }
            return RegistrarPortfolioSummary(
                domainCount = domains.size,
                expiredCount = days.count { it != null && it < 0 },
                expiringCount = days.count { it != null && it in 0..ATTENTION_DAYS },
                autoRenewCount = domains.count { it.autoRenew == true },
                unknownExpiryCount = days.count { it == null },
                nextExpiryDays = days.filterNotNull().filter { it >= 0 }.minOrNull(),
            )
        }
    }
}

internal fun RegistrarDomainUi.daysLeft(nowMillis: Long): Int? = expiresAtMillis?.let { registrarDaysUntil(it, nowMillis) }

/** The next to expire first; domains without a date last. */
internal fun List<RegistrarDomainUi>.bySoonestExpiry(): List<RegistrarDomainUi> =
    sortedBy { it.expiresAtMillis ?: Long.MAX_VALUE }

/** Only what differs from a healthy domain; a value the registrar left out is not a problem. */
internal val RegistrarDomainUi.exceptions: List<String>
    get() = listOfNotNull(
        "Auto-renew off".takeIf { autoRenew == false },
        "Unlocked".takeIf { locked == false },
    )

/** iOS search: domain name or status contains the query (case-insensitive). */
internal fun filterRegistrarDomains(domains: List<RegistrarDomainUi>, query: String): List<RegistrarDomainUi> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return domains
    return domains.filter {
        it.name.contains(normalized, ignoreCase = true) ||
            it.status?.contains(normalized, ignoreCase = true) == true
    }
}

/** "347 days", "Today", "Expired 3 days ago" or "No expiry date". */
internal fun registrarExpiryLabel(daysLeft: Int?): String = when {
    daysLeft == null -> "No expiry date"
    daysLeft < 0 -> "Expired ${days(-daysLeft)} ago"
    daysLeft == 0 -> "Today"
    else -> days(daysLeft)
}

private fun days(count: Int): String = if (count == 1) "1 day" else "${formatCount(count.toLong())} days"

internal fun formatCount(value: Long): String = NumberFormat.getIntegerInstance().format(value)

internal fun formatRegistrarDate(millis: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

internal fun formatRegistrarDateTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

/** When this portfolio was read, and whether it is a saved copy. */
internal fun registrarUpdatedLabel(cacheState: RegistrarCacheState, fetchedAtMillis: Long): String {
    val time = formatRegistrarDateTime(fetchedAtMillis)
    return when (cacheState) {
        RegistrarCacheState.LIVE -> "Updated $time"
        RegistrarCacheState.CACHED_FRESH -> "Saved copy from $time"
        RegistrarCacheState.CACHED_STALE -> "Older saved copy from $time"
    }
}

internal fun registrarBooleanText(value: Boolean?): String = when (value) {
    true -> "On"
    false -> "Off"
    null -> "Unknown"
}

/** `https://<domain>` when the registrar name is a plain hostname, else null (button hidden). */
internal fun registrarDomainUrl(name: String): String? {
    val ascii = runCatching { java.net.IDN.toASCII(name.trim().trimEnd('.')) }.getOrNull() ?: return null
    if (ascii.isEmpty() || ascii.length > 253 || !HOSTNAME.matches(ascii)) return null
    return "https://${ascii.lowercase(Locale.ROOT)}"
}

private val HOSTNAME = Regex("(?i)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)(\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+")

/** Only the fixed HTTPS registrar/domain links are opened externally. */
internal fun isOpenableRegistrarUrl(url: String): Boolean =
    url.startsWith("https://") && url.none { it.isWhitespace() || it.isISOControl() }

internal fun catalogProvider(providerId: String): IntegrationProvider? = IntegrationCatalog.provider(providerId)
