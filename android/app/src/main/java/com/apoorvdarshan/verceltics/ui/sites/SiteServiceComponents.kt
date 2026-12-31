package com.apoorvdarshan.verceltics.ui.sites

import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import java.text.DateFormat
import java.util.Date

internal fun siteCatalogProvider(providerId: String): IntegrationProvider =
    checkNotNull(IntegrationCatalog.provider(providerId)) { "Unknown site service $providerId." }

internal fun formatSiteTimestamp(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
