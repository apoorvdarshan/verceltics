package com.apoorvdarshan.verceltics.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.R
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.domain.Workspace
import com.apoorvdarshan.verceltics.ui.components.lines.LogoLines
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.breathing
import com.apoorvdarshan.verceltics.ui.screens.ConnectionCatalog
import com.apoorvdarshan.verceltics.ui.theme.Lines

/**
 * First-connection root shown instead of the tab shell while nothing is connected, like iOS
 * `FirstConnectionFlow`: the one-time welcome, then the full-screen Hosting / Registrars / Sites
 * connect flow. Choosing a provider hands off to the shell's provider route.
 */
@Composable
fun FirstConnectionFlow(
    presentation: FirstLaunchPresentation,
    onContinue: () -> Unit,
    onConnectProvider: (IntegrationProvider) -> Unit,
    modifier: Modifier = Modifier,
    onPreviewSampleData: (() -> Unit)? = null,
) {
    AnimatedContent(
        targetState = presentation,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            if (initialState == FirstLaunchPresentation.WELCOME &&
                targetState == FirstLaunchPresentation.CONNECT
            ) {
                (fadeIn(tween(350)) + slideInHorizontally(tween(350)) { it / 3 }) togetherWith
                    (fadeOut(tween(250)) + slideOutHorizontally(tween(350)) { -it / 3 })
            } else {
                fadeIn(tween(220)) togetherWith fadeOut(tween(180))
            }
        },
        label = "firstLaunch.presentation",
    ) { target ->
        when (target) {
            FirstLaunchPresentation.LOADING -> FirstLaunchLoadingScreen()
            FirstLaunchPresentation.WELCOME -> FirstConnectionWelcomeScreen(onContinue = onContinue)
            FirstLaunchPresentation.CONNECT, FirstLaunchPresentation.SHELL -> FirstConnectionCatalogScreen(
                onConnectProvider = onConnectProvider,
                onPreviewSampleData = onPreviewSampleData,
            )
        }
    }
}

/** Full-screen connect flow, the Android counterpart of the iOS `LoginView` provider catalog. */
@Composable
fun FirstConnectionCatalogScreen(
    onConnectProvider: (IntegrationProvider) -> Unit,
    modifier: Modifier = Modifier,
    onPreviewSampleData: (() -> Unit)? = null,
) {
    var categoryId by rememberSaveable { mutableStateOf(Workspace.HOSTING.id) }
    val category = Workspace.entries.firstOrNull { it.id == categoryId } ?: Workspace.HOSTING
    ConnectionCatalog(
        selectedCategory = category,
        onCategorySelected = { categoryId = it.id },
        focusRequestId = 0,
        connectedProviderIds = emptySet(),
        onProviderSelected = onConnectProvider,
        modifier = modifier
            .background(Lines.colors.canvas)
            .testTag("firstLaunch.connect"),
        title = stringResource(R.string.onboarding_connect_title),
        subtitle = stringResource(R.string.onboarding_connect_subtitle),
        showsDragHandle = false,
        footer = onPreviewSampleData?.let { preview ->
            {
                val haptic = LocalHapticFeedback.current
                SecondaryButton(
                    text = stringResource(R.string.onboarding_sample_data),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        preview()
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Rail.PageMargin, vertical = 12.dp),
                    testTag = "firstLaunch.sampleData",
                )
            }
        },
    )
}

/** Shown only while saved connections are read, so connected users never see the welcome. */
@Composable
fun FirstLaunchLoadingScreen(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.onboarding_loading)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Lines.colors.canvas)
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .clearAndSetSemantics {
                contentDescription = label
                testTag = "firstLaunch.loading"
            },
        contentAlignment = Alignment.Center,
    ) {
        LogoLines(Modifier.width(112.dp).breathing())
    }
}
