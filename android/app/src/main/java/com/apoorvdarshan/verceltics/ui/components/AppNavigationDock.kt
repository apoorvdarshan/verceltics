package com.apoorvdarshan.verceltics.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.theme.Lines

/**
 * The four persistent workspaces in the app's primary navigation.
 *
 * Search deliberately is not a destination: it acts on the current workspace and is exposed as
 * a separate action by [AppNavigationDock], matching the native iOS navigation hierarchy.
 */
enum class AppNavigationDestination(
    val id: String,
    val label: String,
    val compactLabel: String,
    val icon: ImageVector,
) {
    HOSTING("hosting", "Hosting", "Hosting", Icons.Rounded.Storage),
    REGISTRARS("registrars", "Registrars", "Registrars", Icons.Rounded.Language),
    SITES("sites", "Sites", "Sites", Icons.Rounded.QueryStats),
    ABOUT("about", "About", "About", Icons.Rounded.Info),
}

/** The colour a destination takes when selected: its workspace's line, or ink for About. */
private val AppNavigationDestination.accent: Color
    @Composable get() = when (this) {
        AppNavigationDestination.HOSTING -> Lines.colors.lineHosting
        AppNavigationDestination.SITES -> Lines.colors.lineSites
        AppNavigationDestination.REGISTRARS, AppNavigationDestination.ABOUT -> Lines.colors.textPrimary
    }

/**
 * A floating capsule with the four workspaces and a separate round Search action. Haptic feedback
 * belongs to [onDestinationSelected] and [onSearch], so the app shell can coordinate it with the
 * navigation state change.
 */
@Composable
fun AppNavigationDock(
    selectedDestination: AppNavigationDestination,
    onDestinationSelected: (AppNavigationDestination) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    showsAboutBadge: Boolean = false,
) {
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            // This pointer target owns the complete dock rectangle, including safe-area padding.
            // It only consumes events that none of the controls claimed, preventing click-through.
            .consumeUnclaimedPointerInput()
            .navigationBarsPadding()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
            .testTag("mainNavigation.dock")
            .semantics { isTraversalGroup = true },
    ) {
        val labelLayout = navigationLabelLayout(availableWidthDp = maxWidth.value, fontScale = fontScale)
        val dockHeight = accessibleLabeledDockHeight(if (labelLayout == NavigationLabelLayout.ICON_ONLY) 1f else fontScale)
        val primary: @Composable (NavigationLabelLayout, Modifier) -> Unit = { layout, dockModifier ->
            PrimaryNavigationDock(selectedDestination, onDestinationSelected, showsAboutBadge, layout, dockModifier)
        }

        if (navigationDockArrangement(maxWidth.value) == NavigationDockArrangement.STACKED_SEARCH) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                primary(NavigationLabelLayout.ICON_ONLY, Modifier.fillMaxWidth().height(DockHeight))
                SearchDockButton(onSearch, Modifier.fillMaxWidth().height(DockHeight))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                primary(labelLayout, Modifier.weight(1f).height(dockHeight))
                SearchDockButton(onSearch, Modifier.width(DockHeight).height(dockHeight))
            }
        }
    }
}

internal enum class NavigationLabelLayout {
    FULL,
    COMPACT,
    ICON_ONLY,
}

internal enum class NavigationDockArrangement {
    INLINE,
    STACKED_SEARCH,
}

/** Pure layout policy so narrow-screen and accessibility behavior can be regression tested. */
internal fun navigationLabelLayout(
    availableWidthDp: Float,
    fontScale: Float,
): NavigationLabelLayout = when {
    availableWidthDp < 304f || fontScale >= 1.3f -> NavigationLabelLayout.ICON_ONLY
    // maxWidth is measured after the dock's 12dp side insets. A standard 390dp phone therefore
    // reports about 366dp here and must retain the user-facing labels rather than abbreviations.
    availableWidthDp < 360f || fontScale >= 1.15f -> NavigationLabelLayout.COMPACT
    else -> NavigationLabelLayout.FULL
}

/**
 * Inline navigation needs 286dp after the dock's outer padding to keep all four primary targets
 * at least 48dp wide alongside Search. Below that, Search moves to its own row.
 */
internal fun navigationDockArrangement(availableWidthDp: Float): NavigationDockArrangement =
    if (availableWidthDp < 286f) {
        NavigationDockArrangement.STACKED_SEARCH
    } else {
        NavigationDockArrangement.INLINE
    }

/** Estimated primary hit-target width in the stacked fallback, kept pure for unit coverage. */
internal fun stackedPrimaryTargetWidthDp(availableWidthDp: Float): Float =
    (availableWidthDp - 3f - (2f * 5f) - (3f * 4f)) / AppNavigationDestination.entries.size

private fun accessibleLabeledDockHeight(fontScale: Float): Dp =
    (DockHeight.value + (fontScale - 1f).coerceAtLeast(0f) * 28f).dp

@Composable
private fun PrimaryNavigationDock(
    selectedDestination: AppNavigationDestination,
    onDestinationSelected: (AppNavigationDestination) -> Unit,
    showsAboutBadge: Boolean,
    labelLayout: NavigationLabelLayout,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag("mainNavigation.primary"),
        color = Lines.colors.surface,
        shape = CircleShape,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppNavigationDestination.entries.forEach { destination ->
                NavigationDestinationButton(
                    destination = destination,
                    isSelected = selectedDestination == destination,
                    showsBadge = showsAboutBadge && destination == AppNavigationDestination.ABOUT,
                    labelLayout = labelLayout,
                    onClick = { onDestinationSelected(destination) },
                    modifier = Modifier.weight(1f).defaultMinSize(minWidth = MinimumTouchTarget),
                )
            }
        }
    }
}

@Composable
private fun NavigationDestinationButton(
    destination: AppNavigationDestination,
    isSelected: Boolean,
    showsBadge: Boolean,
    labelLayout: NavigationLabelLayout,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) destination.accent else Lines.colors.textTertiary,
        label = "${destination.id} dock content",
    )
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxHeight()
            .testTag("mainNavigation.${destination.id}")
            .semantics {
                contentDescription = destinationContentDescription(destination, showsBadge)
                role = Role.Tab
                selected = isSelected
            },
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = contentColor,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Box {
                Icon(destination.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                if (showsBadge) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 4.dp, y = (-2).dp)
                            .size(9.dp)
                            .background(Lines.colors.danger, CircleShape)
                            .testTag("mainNavigation.${destination.id}.badge"),
                    )
                }
            }
            if (labelLayout != NavigationLabelLayout.ICON_ONLY) {
                Text(
                    text = if (labelLayout == NavigationLabelLayout.COMPACT) destination.compactLabel else destination.label,
                    style = Lines.type.smallest,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SearchDockButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .testTag("mainNavigation.search")
            .semantics {
                contentDescription = "Search current workspace"
                role = Role.Button
            },
        shape = CircleShape,
        color = Lines.colors.surface,
        contentColor = Lines.colors.textPrimary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(24.dp))
        }
    }
}

/** Consume only pointer gestures that no child control claimed. */
private fun Modifier.consumeUnclaimedPointerInput(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(
            requireUnconsumed = true,
            pass = PointerEventPass.Final,
        )
        down.consume()

        do {
            val event = awaitPointerEvent(PointerEventPass.Final)
            event.changes.forEach { change ->
                if (!change.isConsumed) change.consume()
            }
        } while (event.changes.any { it.pressed })
    }
}

private val DockHeight: Dp = 64.dp
private val MinimumTouchTarget: Dp = 48.dp

private fun destinationContentDescription(
    destination: AppNavigationDestination,
    showsBadge: Boolean,
): String = if (showsBadge) "${destination.label}, update available" else destination.label

/** Material window-size breakpoint: medium and expanded windows get a navigation rail. */
internal const val NavigationRailMinWidthDp: Float = 600f

/** Pure layout policy: a rail replaces the bottom dock once the window is at least 600dp wide. */
internal fun usesNavigationRail(windowWidthDp: Float): Boolean = windowWidthDp >= NavigationRailMinWidthDp

/**
 * App shell layout that keeps the four persistent destinations and the contextual Search action in
 * a bottom [AppNavigationDock] on compact windows and an [AppNavigationRail] on windows at least
 * 600dp wide, matching the adaptive iOS sidebar/tab bar.
 *
 * [content] is placed in a box that already avoids the system bars, the optional [topBar], and the
 * navigation chrome, so callers never double-apply window insets. With [showsNavigation] false
 * (for example while the first connection is being made) no navigation chrome is shown at all.
 */
@Composable
fun AdaptiveNavigationScaffold(
    selectedDestination: AppNavigationDestination,
    onDestinationSelected: (AppNavigationDestination) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    showsNavigation: Boolean = true,
    showsAboutBadge: Boolean = false,
    topBar: @Composable () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Lines.colors.canvas),
    ) {
        val showsRail = showsNavigation && usesNavigationRail(maxWidth.value)
        val showsDock = showsNavigation && !showsRail
        // Screens own keyboard insets themselves, so the shell only avoids system bars and cutouts.
        // The dock already pads for the navigation bar; without it the content must.
        val contentInsets = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            .let { insets ->
                if (showsDock) insets else insets.union(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            }
        Row(Modifier.fillMaxSize()) {
            if (showsRail) {
                AppNavigationRail(
                    selectedDestination = selectedDestination,
                    onDestinationSelected = onDestinationSelected,
                    onSearch = onSearch,
                    showsAboutBadge = showsAboutBadge,
                )
            }
            Scaffold(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    // The rail already pads for start-side system bars and display cutouts.
                    .then(
                        if (showsRail) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier,
                    ),
                containerColor = Lines.colors.canvas,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = topBar,
                bottomBar = {
                    if (showsDock) {
                        AppNavigationDock(
                            selectedDestination = selectedDestination,
                            onDestinationSelected = onDestinationSelected,
                            onSearch = onSearch,
                            showsAboutBadge = showsAboutBadge,
                        )
                    }
                },
            ) { contentPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .consumeWindowInsets(contentPadding)
                        .windowInsetsPadding(contentInsets)
                        .then(if (showsNavigation) Modifier.fadeAtBottom(Lines.colors.canvas) else Modifier)
                        .testTag(if (showsRail) "mainNavigation.content.rail" else "mainNavigation.content"),
                    content = content,
                )
            }
        }
    }
}

/** Lets scrolling content slide out of sight above a dock, a button or the gesture bar, without a hard edge. */
internal fun Modifier.fadeAtBottom(canvas: Color): Modifier = drawWithContent {
    drawContent()
    val height = 28.dp.toPx()
    drawRect(
        brush = Brush.verticalGradient(listOf(canvas.copy(alpha = 0f), canvas), startY = size.height - height, endY = size.height),
        topLeft = Offset(0f, size.height - height),
        size = Size(size.width, height),
    )
}

/** Navigation rail for medium and expanded windows; destinations stay tabs and Search a button. */
@Composable
fun AppNavigationRail(
    selectedDestination: AppNavigationDestination,
    onDestinationSelected: (AppNavigationDestination) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    showsAboutBadge: Boolean = false,
) {
    NavigationRail(
        modifier = modifier
            .fillMaxHeight()
            .testTag("mainNavigation.rail")
            .semantics { isTraversalGroup = true },
        containerColor = Lines.colors.canvas,
        contentColor = Lines.colors.textPrimary,
        header = {
            RailSearchButton(
                onClick = onSearch,
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
            )
        },
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
    ) {
        AppNavigationDestination.entries.forEach { destination ->
            val showsBadge = showsAboutBadge && destination == AppNavigationDestination.ABOUT
            NavigationRailItem(
                selected = selectedDestination == destination,
                onClick = { onDestinationSelected(destination) },
                icon = {
                    if (showsBadge) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    modifier = Modifier.testTag("mainNavigation.${destination.id}.badge"),
                                    containerColor = Lines.colors.danger,
                                )
                            },
                        ) {
                            Icon(destination.icon, contentDescription = null)
                        }
                    } else {
                        Icon(destination.icon, contentDescription = null)
                    }
                },
                label = {
                    Text(
                        text = destination.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier
                    .padding(vertical = 2.dp)
                    .testTag("mainNavigation.${destination.id}")
                    .semantics {
                        contentDescription = destinationContentDescription(destination, showsBadge)
                    },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = destination.accent,
                    selectedTextColor = destination.accent,
                    indicatorColor = Lines.colors.surface,
                    unselectedIconColor = Lines.colors.textSecondary,
                    unselectedTextColor = Lines.colors.textSecondary,
                ),
            )
        }
    }
}

@Composable
private fun RailSearchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = SearchDockButton(onClick, modifier.size(56.dp))
