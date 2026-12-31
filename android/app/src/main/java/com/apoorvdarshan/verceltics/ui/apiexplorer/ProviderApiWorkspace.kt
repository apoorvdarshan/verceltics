package com.apoorvdarshan.verceltics.ui.apiexplorer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.apicatalog.ProviderApiCatalogSource
import com.apoorvdarshan.verceltics.data.apicatalog.ProviderApiCatalogStore
import com.apoorvdarshan.verceltics.data.apicatalog.hasMissingRequiredParameters
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.RefreshAction
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.hosting.ProviderPage

/**
 * The full API workspace for one provider: catalog → operation → explorer (→ multipart),
 * with its own back stack. Provider routes render it in place of their dashboard while
 * [ProviderApiWorkspaceState.isOpen].
 */
@Composable
fun ProviderApiWorkspace(
    controller: ProviderApiWorkspaceController,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    catalogSource: ProviderApiCatalogSource = ProviderApiCatalogStore.shared(LocalContext.current),
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    LaunchedEffect(controller, state.isOpen) {
        if (state.isOpen) controller.loadCatalog(catalogSource)
    }
    BackHandler(enabled = state.isOpen) { controller.back() }
    if (!state.isOpen) return

    val profile = controller.profile
    val catalog = state.loadedCatalog
    val destination = state.destination
    val title = when (destination) {
        ProviderApiDestination.Catalog -> "Full API"
        is ProviderApiDestination.Operation -> catalog?.operation(destination.operationId)?.summary ?: "Operation"
        ProviderApiDestination.Explorer -> state.explorer?.title ?: "${profile.displayName} API"
        ProviderApiDestination.Multipart -> "Multipart body"
    }
    ProviderPage(
        title = title,
        modifier = modifier.testTag("providerApi.workspace"),
        navigation = { BackAction({ controller.back() }, testTag = "providerApi.back") },
        actions = {
            if (destination == ProviderApiDestination.Catalog && state.catalog !is ProviderApiCatalogState.Loading) {
                RefreshAction(
                    isWorking = state.isRefreshingCatalog,
                    onClick = { controller.loadCatalog(catalogSource, forceRefresh = true) },
                    contentDescription = "Refresh operations",
                    testTag = "providerApi.refresh",
                )
            }
        },
        titleTestTag = "providerApi.title",
    ) { metrics ->
        when (destination) {
            ProviderApiDestination.Catalog -> ProviderFullApiCatalogScreen(
                state = state,
                onQueryChange = controller::setQuery,
                onSelectTag = controller::selectTag,
                onSelectAccess = controller::setAccess,
                onOpenOperation = controller::openOperation,
                onOpenManualExplorer = controller::openManualExplorer,
                onRetry = { controller.loadCatalog(catalogSource, forceRefresh = true) },
                onOpenLink = onOpenLink,
            )
            is ProviderApiDestination.Operation -> {
                val operation = catalog?.operation(destination.operationId)
                val draft = state.operationDraft
                if (operation != null && draft != null && draft.operationId == operation.id) {
                    ProviderApiOperationScreen(
                        operation = operation,
                        draft = draft,
                        managedHeaders = profile.managedHeaders,
                        hasMissingRequired = operation.hasMissingRequiredParameters(draft.values, profile.managedHeaders),
                        onParameterChange = controller::updateParameter,
                        onBodyChange = controller::updateOperationBody,
                        onContentTypeChange = controller::updateOperationContentType,
                        onReview = controller::reviewOperation,
                    )
                } else {
                    ProviderFullApiCatalogScreen(
                        state = state,
                        onQueryChange = controller::setQuery,
                        onSelectTag = controller::selectTag,
                        onSelectAccess = controller::setAccess,
                        onOpenOperation = controller::openOperation,
                        onOpenManualExplorer = controller::openManualExplorer,
                        onRetry = { controller.loadCatalog(catalogSource, forceRefresh = true) },
                        onOpenLink = onOpenLink,
                    )
                }
            }
            ProviderApiDestination.Explorer -> {
                val explorer = state.explorer
                if (explorer != null) {
                    ProviderApiExplorerScreen(
                        profile = profile,
                        explorer = explorer,
                        isSending = state.isSending,
                        showWriteConfirmation = state.showWriteConfirmation,
                        response = state.response,
                        requestError = state.requestError,
                        callbacks = ProviderApiExplorerCallbacks(
                            onMethodChange = controller::setMethod,
                            onPathChange = controller::setPath,
                            onBodyChange = controller::setBody,
                            onHeadersChange = controller::setHeadersText,
                            onContentTypeChange = controller::setContentType,
                            onShowOptionalBody = controller::setShowOptionalBody,
                            onSend = {
                                if (controller.explorerRequiresConfirmation()) {
                                    proAccess.requestPro(controller::requestSend)
                                } else {
                                    controller.requestSend()
                                }
                            },
                            onConfirmSend = controller::confirmSend,
                            onDismissConfirmation = controller::dismissWriteConfirmation,
                            onBuildMultipart = controller::openMultipartComposer,
                            onFilePicked = controller::attachBinaryFile,
                            onFileError = controller::reportRequestError,
                            onRemoveAttachment = controller::removeAttachment,
                        ),
                    )
                } else {
                    EmptyState("Request unavailable", "Go back and choose an operation again.", Modifier.padding(horizontal = metrics.horizontalPadding))
                }
            }
            ProviderApiDestination.Multipart -> {
                val draft = state.multipart
                if (draft != null) {
                    ProviderApiMultipartScreen(
                        draft = draft,
                        onNameChange = controller::updateMultipartName,
                        onValueChange = controller::updateMultipartValue,
                        onFilePicked = controller::attachMultipartFile,
                        onFileError = controller::reportMultipartError,
                        onRemove = controller::removeMultipartPart,
                        onAddField = controller::addMultipartField,
                        onCompose = controller::composeMultipart,
                    )
                } else {
                    EmptyState("Form unavailable", "Go back and build the multipart upload again.", Modifier.padding(horizontal = metrics.horizontalPadding))
                }
            }
        }
    }
}
