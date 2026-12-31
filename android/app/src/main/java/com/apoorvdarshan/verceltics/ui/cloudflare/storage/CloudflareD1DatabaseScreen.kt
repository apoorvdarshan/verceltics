package com.apoorvdarshan.verceltics.ui.cloudflare.storage

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareDates
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareFormat
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareD1QueryResult
import com.apoorvdarshan.verceltics.data.cloudflare.storage.cloudflareStorageDisplayValue
import com.apoorvdarshan.verceltics.data.cloudflare.storage.isReadOnlySql
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines

@Composable
fun CloudflareD1DatabaseRoute(
    client: CloudflareRestClient,
    accountId: String,
    databaseId: String,
    databaseName: String,
    context: CloudflareOperationsContext,
    routeKey: String,
    modifier: Modifier = Modifier,
) {
    val viewModel = viewModel(key = routeKey) { CloudflareD1DatabaseViewModel(storageApi(client), accountId, databaseId, databaseName) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CloudflareStorageRefreshEffect(context.refreshSignal) { viewModel.load() }
    LaunchedEffect(state.didDelete) { if (state.didDelete) context.close() }
    CloudflareD1DatabaseScreen(viewModel, modifier)
}

/** iOS `CloudflareD1DatabaseView`: metadata, SQL console with results, and deletion. */
@Composable
fun CloudflareD1DatabaseScreen(viewModel: CloudflareD1DatabaseViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    var sql by rememberSaveable { mutableStateOf(CloudflareD1DatabaseViewModel.DEFAULT_SQL) }
    val database = state.database
    CloudflareConfirmationHost(viewModel)

    ProviderListPage(
        "cloudflare.storage.d1Screen",
        modifier,
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::load,
    ) {
        item("hero") {
            DetailHeader(
                "SQLite database",
                status = if (state.isRefreshing && !state.hasLoadedDetails) "Loading" else "Ready",
                statusColor = Lines.colors.success,
            )
        }
        item("metadata") {
            RowSection("Database") {
                ValueRow("Database ID", database.uuid, isCode = true, isCopyable = true)
                ValueRow("Tables", database.numberOfTables?.let { CloudflareFormat.grouped(it.toLong()) } ?: "Not returned")
                ValueRow("File size", database.fileSize?.let(CloudflareFormat::bytes) ?: "Not returned")
                ValueRow("Jurisdiction", database.jurisdiction?.uppercase() ?: "Automatic")
                ValueRow(
                    "Read replication",
                    database.readReplicationMode?.replaceFirstChar { it.uppercase() } ?: "Not returned",
                )
                database.version?.let { ValueRow("Version", it) }
                database.createdDate?.let { ValueRow("Created", CloudflareDates.formatDateTime(it)) }
            }
        }
        item("notice") { CloudflareWriteNotice() }
        banner?.let { item("banner") { CloudflareActionResultBanner(it, viewModel::dismissBanner) } }
        item("console") {
            RowSection("SQL console", testTag = "cloudflare.storage.d1.console") {
                GroupBlock {
                    FormField(
                        value = sql,
                        onValueChange = { sql = it },
                        label = "SQL",
                        singleLine = false,
                        minLines = 5,
                        isCode = true,
                        testTag = "cloudflare.storage.d1.sql",
                    )
                    Text("Queries run directly against this live database.", style = Lines.type.supporting, color = Lines.colors.textSecondary)
                    SecondaryButton(
                        "Run SQL",
                        onClick = { if (isReadOnlySql(sql)) viewModel.requestRun(sql) else proAccess.requestPro { viewModel.requestRun(sql) } },
                        enabled = sql.isNotBlank(),
                        isBusy = CloudflareD1DatabaseViewModel.QUERY_WORKING_ID in working,
                        testTag = "cloudflare.storage.d1.run",
                    )
                }
            }
        }
        state.queryResults.forEachIndexed { index, result ->
            item("result-$index") {
                D1ResultPanel(
                    title = if (state.queryResults.size == 1) "Query result" else "Result ${index + 1}",
                    result = result,
                )
            }
        }
        item("danger") {
            RowSection("Danger zone") {
                GroupRow(
                    "Delete database",
                    subtitle = "This permanently removes its schema and every row.",
                    trailing = {
                        SecondaryButton(
                            "Delete",
                            onClick = { proAccess.requestPro(viewModel::requestDelete) },
                            isBusy = CloudflareD1DatabaseViewModel.DELETE_WORKING_ID in working,
                            isDestructive = true,
                            testTag = "cloudflare.storage.d1.delete",
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun D1ResultPanel(title: String, result: CloudflareD1QueryResult) {
    RowSection(title, count = result.rows.size, testTag = "cloudflare.storage.d1.result") {
        if (result.rows.isEmpty()) {
            GroupNote(
                if (result.success) "Statement completed" else "Statement failed",
                result.meta?.summary ?: CloudflareD1QueryResult.NO_METADATA,
            )
        } else {
            D1ResultTable(result)
        }
        result.meta?.let { meta ->
            if (result.rows.isNotEmpty()) GroupNote(null, meta.summary)
        }
    }
}

/**
 * Pages through every row of a D1 result. The rows are already in memory (D1 returns the whole
 * statement result), so only one page is composed at a time and long cell values are trimmed for
 * display, keeping huge results responsive without hiding any row.
 */
object CloudflareD1ResultPaging {
    const val PAGE_SIZE: Int = 100

    /** Long cells are trimmed for display only; Copy/selection still shows this bounded text. */
    const val MAXIMUM_CELL_CHARACTERS: Int = 2_000

    fun pageCount(rowCount: Int, pageSize: Int = PAGE_SIZE): Int =
        if (rowCount <= 0) 1 else (rowCount + pageSize - 1) / pageSize

    fun clampPage(page: Int, rowCount: Int, pageSize: Int = PAGE_SIZE): Int =
        page.coerceIn(0, pageCount(rowCount, pageSize) - 1)

    fun <T> pageRows(rows: List<T>, page: Int, pageSize: Int = PAGE_SIZE): List<T> {
        val safePage = clampPage(page, rows.size, pageSize)
        val start = safePage * pageSize
        return if (start >= rows.size) emptyList() else rows.subList(start, minOf(rows.size, start + pageSize))
    }

    /** "Rows 101–200 of 1,234". */
    fun label(page: Int, rowCount: Int, pageSize: Int = PAGE_SIZE): String {
        if (rowCount == 0) return "No rows"
        val safePage = clampPage(page, rowCount, pageSize)
        val first = safePage * pageSize + 1
        val last = minOf(rowCount, first + pageSize - 1)
        return "Rows ${"%,d".format(first)}–${"%,d".format(last)} of ${"%,d".format(rowCount)}"
    }

    fun displayCell(value: String): String =
        if (value.length > MAXIMUM_CELL_CHARACTERS) value.take(MAXIMUM_CELL_CHARACTERS) + "…" else value
}

/** iOS `CloudflareD1ResultTable`: sorted columns, NULL for missing cells, horizontally scrollable. */
@Composable
private fun D1ResultTable(result: CloudflareD1QueryResult) {
    val columns = result.columns
    var page by rememberSaveable(result) { mutableIntStateOf(0) }
    val pageCount = CloudflareD1ResultPaging.pageCount(result.rows.size)
    val rows = CloudflareD1ResultPaging.pageRows(result.rows, page)
    if (pageCount > 1) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextAction(
                "Previous",
                onClick = { page = CloudflareD1ResultPaging.clampPage(page - 1, result.rows.size) },
                enabled = page > 0,
                testTag = "cloudflare.storage.d1.previousPage",
            )
            Text(
                CloudflareD1ResultPaging.label(page, result.rows.size),
                modifier = Modifier
                    .weight(1f)
                    .testTag("cloudflare.storage.d1.pageLabel"),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            TextAction(
                "Next",
                onClick = { page = CloudflareD1ResultPaging.clampPage(page + 1, result.rows.size) },
                enabled = page < pageCount - 1,
                testTag = "cloudflare.storage.d1.nextPage",
            )
        }
    }
    SelectionContainer {
        Column(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
        ) {
            Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                columns.forEach { column ->
                    Text(
                        column,
                        modifier = Modifier.widthIn(min = 100.dp, max = 260.dp),
                        color = Lines.colors.textSecondary,
                        style = Lines.type.code,
                    )
                }
            }
            rows.forEach { row ->
                Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    columns.forEach { column ->
                        Text(
                            CloudflareD1ResultPaging.displayCell(cloudflareStorageDisplayValue(row[column])),
                            modifier = Modifier.widthIn(min = 100.dp, max = 260.dp),
                            style = Lines.type.code,
                            color = Lines.colors.textPrimary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
