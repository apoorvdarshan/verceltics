package com.apoorvdarshan.verceltics.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.R
import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.Workspace
import com.apoorvdarshan.verceltics.ui.components.ProviderLogo
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.drawPathProgress
import com.apoorvdarshan.verceltics.ui.components.lines.lineColor
import com.apoorvdarshan.verceltics.ui.components.rememberReducedMotion
import com.apoorvdarshan.verceltics.ui.theme.Lines

/**
 * One-time welcome shown before the first connection, like iOS `FirstConnectionWelcomeView`: the
 * logo's lines collecting their services, the promise, where credentials go, and a pinned button.
 */
@Composable
fun FirstConnectionWelcomeScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAccessibilitySize = isAccessibilityFontScale(LocalDensity.current.fontScale)
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Lines.colors.canvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("firstLaunch.welcome"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val isWide = usesRegularWelcomeLayout(maxWidth.value, isAccessibilitySize)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .testTag("firstLaunch.welcome.content"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (isWide) Arrangement.Center else Arrangement.Top,
            ) {
                if (isWide) {
                    Row(
                        modifier = Modifier.widthIn(max = 1080.dp),
                        horizontalArrangement = Arrangement.spacedBy(56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RouteMap(Modifier.weight(1f))
                        Introduction(Modifier.weight(1f))
                    }
                } else {
                    Column(Modifier.widthIn(max = 560.dp)) {
                        RouteMap()
                        Introduction(Modifier.padding(top = 30.dp))
                    }
                }
            }
        }
        PrimaryButton(
            text = stringResource(
                if (isAccessibilitySize) R.string.onboarding_continue_compact else R.string.onboarding_continue,
            ),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onContinue()
            },
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            testTag = "firstLaunch.continue",
        )
    }
}

/** iOS switches to the side-by-side layout once the regular layout fits its 860pt minimum. */
internal fun usesRegularWelcomeLayout(availableWidthDp: Float, isAccessibilitySize: Boolean): Boolean =
    !isAccessibilitySize && availableWidthDp >= 860f + 44f

/** Android counterpart of `DynamicTypeSize.isAccessibilitySize`, used across the app at 1.3x. */
internal fun isAccessibilityFontScale(fontScale: Float): Boolean = fontScale >= 1.3f

/** How many services the app can connect to. */
internal val WelcomeIntegrationCount: Int
    get() = Workspace.entries.sumOf { IntegrationCatalog.providers(it).size }

@Composable
private fun Introduction(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            stringResource(R.string.onboarding_headline),
            modifier = Modifier.semantics { heading() },
            style = Lines.type.pageTitle,
            color = Lines.colors.textPrimary,
        )
        Text(
            stringResource(R.string.onboarding_body, WelcomeIntegrationCount),
            modifier = Modifier.testTag("firstLaunch.integrationCount"),
            style = Lines.type.body,
            color = Lines.colors.textSecondary,
        )
        Text(
            stringResource(R.string.onboarding_privacy),
            modifier = Modifier.testTag("firstLaunch.privacy"),
            style = Lines.type.supporting,
            color = Lines.colors.textTertiary,
        )
    }
}

/** A service on the map. [arrival] is how far along its line it sits, from 0 to 1. */
private class MapStop(val providerId: String, val x: Float, val y: Float, val arrival: Float)

/** The logo as a route map, in a 350 x 250 space that scales to the width given. */
private object WelcomeMap {
    const val WIDTH = 350f
    const val HEIGHT = 250f
    const val LINE = 9f
    const val STOP = 42f
    const val STOP_GAP = 5f

    val stops = listOf(
        MapStop("vercel", 24f, 46f, 0f),
        MapStop("cloudflare", 92f, 46f, 0.2f),
        MapStop("netlify", 260f, 125f, 0.74f),
        MapStop("railway", 326f, 125f, 0.96f),
        MapStop("namecheap", 24f, 125f, 0f),
        MapStop("goDaddy", 92f, 125f, 0.7f),
        MapStop("googleSearchConsole", 24f, 206f, 0f),
        MapStop("googleAnalytics", 92f, 206f, 0.42f),
        MapStop("pageSpeed", 178f, 172f, 0.96f),
    )

    /** Hosting is drawn last, on top of the lines that join it. */
    val lines: List<Pair<Workspace, Path>> = listOf(
        Workspace.REGISTRARS to Path().apply {
            moveTo(24f, 125f)
            lineTo(134f, 125f)
        },
        Workspace.SITES to Path().apply {
            moveTo(24f, 206f)
            lineTo(104f, 206f)
            cubicTo(140f, 206f, 158f, 192f, 178f, 172f)
        },
        Workspace.HOSTING to Path().apply {
            moveTo(24f, 46f)
            lineTo(104f, 46f)
            cubicTo(172f, 46f, 172f, 125f, 236f, 125f)
            lineTo(326f, 125f)
        },
    )
}

@Composable
private fun RouteMap(modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    var hasPlayed by rememberSaveable { mutableStateOf(reducedMotion) }
    val progress = remember { Animatable(if (hasPlayed) 1f else 0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1_500, easing = EaseInOut))
        hasPlayed = true
    }
    val lines = WelcomeMap.lines.map { (workspace, path) -> Triple(path, PathMeasure().apply { setPath(path, false) }, lineColor(workspace)) }
    val description = stringResource(R.string.onboarding_map_description)
    // The logo reads left to right in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier
                .fillMaxWidth()
                .aspectRatio(WelcomeMap.WIDTH / WelcomeMap.HEIGHT)
                .clearAndSetSemantics {
                    contentDescription = description
                    testTag = "firstLaunch.routeMap"
                },
        ) {
            val unit = maxWidth / WelcomeMap.WIDTH
            Canvas(Modifier.fillMaxSize()) {
                scale(size.width / WelcomeMap.WIDTH, pivot = Offset.Zero) {
                    lines.forEach { (path, measure, color) -> drawPathProgress(path, measure, color, WelcomeMap.LINE, progress.value) }
                }
            }
            WelcomeMap.stops.forEach { stop ->
                val provider = remember(stop) { checkNotNull(IntegrationCatalog.provider(stop.providerId)) }
                val radius = WelcomeMap.STOP / 2 + WelcomeMap.STOP_GAP
                Box(
                    modifier = Modifier
                        .offset(unit * (stop.x - radius), unit * (stop.y - radius))
                        .graphicsLayer {
                            // Each stop appears as its line reaches it.
                            val start = stop.arrival.coerceAtMost(1f - STOP_REVEAL)
                            val shown = ((progress.value - start) / STOP_REVEAL).coerceIn(0f, 1f)
                            alpha = shown
                            scaleX = 0.4f + 0.6f * shown
                            scaleY = scaleX
                        }
                        .background(Lines.colors.canvas, CircleShape)
                        .padding(unit * WelcomeMap.STOP_GAP)
                        .size(unit * WelcomeMap.STOP)
                        .background(Lines.colors.surfaceRaised, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { ProviderLogo(provider, Modifier.size(unit * WelcomeMap.STOP / 2)) }
            }
        }
    }
}

/** Share of the drawing over which a stop fades in. */
private const val STOP_REVEAL = 0.12f
