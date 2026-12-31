package com.apoorvdarshan.verceltics.ui.cloudflare.operations.worker

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareFormat
import com.apoorvdarshan.verceltics.data.cloudflare.operations.worker.CloudflareWorkerVersionDetailInfo
import com.apoorvdarshan.verceltics.data.cloudflare.operations.worker.titleCased
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.components.ThemedActionButton
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.lines.CodeBlock
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.groupItems
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.vercel.lines
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Port of iOS `CloudflareWorkerVersionDetailView`. */
@Composable
fun CloudflareWorkerVersionScreen(
    viewModel: CloudflareWorkerVersionViewModel,
    refreshSignal: Int,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CloudflareWorkerRefreshEffect(refreshSignal) { viewModel.load(forceRefresh = true) }
    val detail = state.detail
    ProviderListPage(
        "cloudflare.workerVersion",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = { viewModel.load(forceRefresh = true) },
    ) {
        when {
            detail != null -> {
                item("header") {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        DetailHeader(versionDetailSubtitle(detail))
                        RowGroup {
                            detail.number?.let { ValueRow("Version", it.toString()) }
                            ValueRow("Version ID", detail.id, isCode = true, isCopyable = true)
                        }
                    }
                }
                item("bindings") {
                    RowSection("Bindings", count = detail.bindings.size, testTag = "cloudflare.workerVersion.bindings") {
                        if (detail.bindings.isEmpty()) {
                            GroupNote("No bindings returned", "This version has no external resource bindings.")
                        } else {
                            detail.bindings.forEach { binding ->
                                GroupRow(binding.name, subtitle = binding.type)
                            }
                        }
                    }
                }
            }
            state.error != null -> item("error") {
                LoadFailure(state.error.orEmpty()) { viewModel.load(forceRefresh = true) }
            }
            else -> item("loading") { LoadingRail(rows = 3, contentDescription = "Loading version") }
        }
    }
}

/** iOS `versionDetailSubtitle`. */
internal fun versionDetailSubtitle(detail: CloudflareWorkerVersionDetailInfo): String = buildList {
    detail.metadata?.source?.let { add(it.titleCased()) }
    detail.metadata?.authorEmail?.let(::add)
    detail.startupTimeMilliseconds?.let { add("Startup ${CloudflareFormat.decimal(java.math.BigDecimal.valueOf(it))} ms") }
}.joinToString(", ").ifEmpty { "Version metadata" }

/** Port of iOS `CloudflareWorkerContentView`. Source stays in memory only. */
@Composable
fun CloudflareWorkerContentScreen(
    viewModel: CloudflareWorkerContentViewModel,
    refreshSignal: Int,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CloudflareWorkerRefreshEffect(refreshSignal) { viewModel.load() }
    val content = state.content
    val chunks = remember(content) { content?.text?.lines()?.chunked(CONTENT_LINES_PER_BLOCK).orEmpty() }
    ProviderListPage(
        "cloudflare.workerContent",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = viewModel::load,
    ) {
        when {
            content != null -> {
                item("summary") {
                    Text(
                        buildList {
                            add("${CloudflareFormat.bytes(content.byteCount.toLong())} returned")
                            content.contentType?.let { add(it.substringBefore(';')) }
                            if (content.truncatedForDisplay) add("showing the first 512 KB")
                        }.joinToString(", "),
                        style = Lines.type.supporting,
                        color = Lines.colors.textSecondary,
                    )
                }
                items(chunks.size, key = { "chunk-$it" }) { index ->
                    CodeBlock(chunks[index].joinToString("\n"), testTag = "cloudflare.workerContent.block.$index")
                }
            }
            state.error != null -> item("error") { LoadFailure(state.error.orEmpty(), viewModel::load) }
            else -> item("loading") { LoadingRail(rows = 3, contentDescription = "Downloading Worker source") }
        }
    }
}

private const val CONTENT_LINES_PER_BLOCK = 300

/** Port of iOS `CloudflareWorkerLiveTailView`. */
@Composable
fun CloudflareWorkerLiveTailScreen(
    viewModel: CloudflareWorkerLiveTailViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    CloudflareConfirmationHost(viewModel)
    val activity = LocalContext.current.findActivity()
    DisposableEffect(viewModel) {
        onDispose {
            // iOS stops on disappear; keep streaming across rotation only.
            if (activity?.isChangingConfigurations != true) viewModel.stop()
        }
    }
    val listState = rememberLazyListState()
    val following by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            last == null || last.index >= info.totalItemsCount - 2
        }
    }
    LaunchedEffect(state.lines.size) {
        if (following && state.lines.isNotEmpty()) listState.animateScrollToItem(listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
    }
    val timeFormatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()) }

    ProviderListPage("cloudflare.workerTail", modifier, state = listState) {
        item("status") {
            Row(
                Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("cloudflare.workerTail.status"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusText(state.status, if (state.isConnected) Lines.colors.success else Lines.colors.textTertiary, Modifier.weight(1f))
                Text("${state.lines.size} events", style = Lines.type.small, color = Lines.colors.textSecondary)
            }
        }
        item("controls") {
            if (state.isConnected || state.isStarting) {
                ThemedActionButton(
                    "Stop live tail",
                    onClick = viewModel::stop,
                    tone = ThemedActionTone.NEUTRAL,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cloudflare.workerTail.stop",
                )
            } else {
                SecondaryButton(
                    "Start live tail",
                    onClick = viewModel::requestStart,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cloudflare.workerTail.start",
                )
            }
        }
        banner?.let { current ->
            item("banner") { CloudflareActionResultBanner(current, onDismiss = viewModel::dismissBanner) }
        }
        when {
            state.error != null && state.lines.isEmpty() -> item("error") {
                RowGroup {
                    GroupNote("Live tail unavailable", state.error.orEmpty())
                }
            }
            state.lines.isEmpty() -> item("empty") {
                RowGroup {
                    if (state.isConnected) {
                        GroupNote("Waiting for requests", "Events will appear here as the Worker receives traffic.")
                    } else {
                        GroupNote(
                            "Live tail stopped",
                            "Start a live tail to stream this Worker's request logs, console output and exceptions.",
                        )
                    }
                }
            }
            else -> groupItems(state.lines, key = { it.id }) { line ->
                Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(timeFormatter.format(line.timestamp), style = Lines.type.small, color = Lines.colors.textTertiary)
                    SelectionContainer { Text(line.text, style = Lines.type.code, color = Lines.colors.textPrimary) }
                }
            }
        }
    }
}

@Composable
private fun LoadFailure(message: String, onRetry: () -> Unit) {
    EmptyState("Couldn’t load", message, actionText = "Try again", onAction = onRetry)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
