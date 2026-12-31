package com.apoorvdarshan.verceltics.ui.vercel

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.components.lines.DeploymentStop
import com.apoorvdarshan.verceltics.ui.components.lines.PlaceholderBar
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.breathing
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase

internal val VercelStatusTone.lines: StatusTone
    get() = when (this) {
        VercelStatusTone.SUCCESS -> StatusTone.HEALTHY
        VercelStatusTone.WARNING -> StatusTone.WARNING
        VercelStatusTone.DANGER -> StatusTone.DANGER
        VercelStatusTone.PROGRESS -> StatusTone.PROGRESS
        VercelStatusTone.NEUTRAL -> StatusTone.NEUTRAL
    }

/** How a deployment state is drawn on the deployment rail. */
internal fun vercelDeploymentStop(state: String): DeploymentStop = when {
    state.contains("cancel", ignoreCase = true) -> DeploymentStop.CANCELED
    else -> when (vercelStatusTone(state)) {
        VercelStatusTone.DANGER -> DeploymentStop.FAILED
        VercelStatusTone.PROGRESS, VercelStatusTone.WARNING -> DeploymentStop.BUILDING
        VercelStatusTone.SUCCESS, VercelStatusTone.NEUTRAL -> DeploymentStop.DONE
    }
}

/** "Failed" rather than the API's "ERROR"; other states only change their case. */
internal fun vercelStateText(state: String): String =
    if (state.equals("ERROR", ignoreCase = true)) "Failed" else state.sentenceCase()

/** "5 minutes ago", "Yesterday"… localized by the platform; "Just now" under a minute. */
internal fun vercelRelativeTime(timeMillis: Long, nowMillis: Long = System.currentTimeMillis()): String =
    relativeTime(timeMillis, nowMillis, flags = 0)

/** "5 min. ago": the same, short enough to sit beside a row title. */
internal fun vercelShortRelativeTime(timeMillis: Long, nowMillis: Long = System.currentTimeMillis()): String =
    relativeTime(timeMillis, nowMillis, flags = DateUtils.FORMAT_ABBREV_RELATIVE)

private fun relativeTime(timeMillis: Long, nowMillis: Long, flags: Int): String =
    if (kotlin.math.abs(nowMillis - timeMillis) < DateUtils.MINUTE_IN_MILLIS) {
        "Just now"
    } else {
        DateUtils.getRelativeTimeSpanString(timeMillis, nowMillis, DateUtils.MINUTE_IN_MILLIS, flags).toString()
    }

/** Metric, chart and list placeholders shown before the first analytics result. */
@Composable
internal fun VercelAnalyticsSkeleton(chartHeight: Dp, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("workspace.hosting.analytics.loading")
            .breathing(),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(3) {
                Column(Modifier.weight(1f)) {
                    PlaceholderBar(width = 24.dp, height = 5.dp)
                    PlaceholderBar(width = 60.dp, modifier = Modifier.padding(top = 16.dp), height = 10.dp)
                    PlaceholderBar(width = 76.dp, modifier = Modifier.padding(top = 10.dp), height = 20.dp)
                }
            }
        }
        Column(
            modifier = Modifier.padding(top = 40.dp).fillMaxWidth().height(chartHeight),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            repeat(3) { PlaceholderBar(width = null, height = 1.dp) }
        }
        Spacer(Modifier.height(SectionGap))
        PlaceholderBar(width = 140.dp, height = 18.dp)
        repeat(4) {
            PlaceholderBar(width = (90 + it * 23).dp, modifier = Modifier.padding(top = 20.dp))
            PlaceholderBar(width = null, modifier = Modifier.padding(top = 10.dp), height = 5.dp)
        }
    }
}
