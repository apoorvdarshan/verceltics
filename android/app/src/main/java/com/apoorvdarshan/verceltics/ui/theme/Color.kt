package com.apoorvdarshan.verceltics.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Colour tokens of the "Lines" design system (docs/design-system.md). The Material colour scheme
 * is derived from these, so prefer `Lines.colors` only for roles Material has no name for.
 */
@Immutable
data class LinesColors(
    val canvas: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    /** The unfilled part of a line. */
    val track: Color,
    val lineHosting: Color,
    val lineRegistrars: Color,
    val lineSites: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    /** Text on a filled [lineHosting] button. */
    val onLineHosting: Color,
)

private val LightInk = Color(0xFF0B0C0F)

internal val LightLinesColors = LinesColors(
    canvas = Color.White,
    surface = Color(0xFFF4F5F8),
    surfaceRaised = Color(0xFFE9EBF0),
    textPrimary = LightInk,
    textSecondary = Color(0xFF5A5D68),
    textTertiary = Color(0xFF70737F),
    divider = LightInk.copy(alpha = 0.09f),
    track = LightInk.copy(alpha = 0.09f),
    lineHosting = Color(0xFF0866F0),
    lineRegistrars = LightInk,
    lineSites = Color(0xFF8B3DF0),
    success = Color(0xFF0B8548),
    warning = Color(0xFFA65C00),
    danger = Color(0xFFCF261D),
    onLineHosting = Color.White,
)

internal val DarkLinesColors = LinesColors(
    canvas = Color.Black,
    surface = Color(0xFF131315),
    surfaceRaised = Color(0xFF212124),
    textPrimary = Color.White,
    textSecondary = Color(0xFFA1A1AA),
    textTertiary = Color(0xFF7C7C86),
    divider = Color.White.copy(alpha = 0.11f),
    track = Color.White.copy(alpha = 0.13f),
    lineHosting = Color(0xFF2B8CFF),
    lineRegistrars = Color.White,
    lineSites = Color(0xFFB072FF),
    success = Color(0xFF35D07F),
    warning = Color(0xFFFFB224),
    danger = Color(0xFFFF5F57),
    onLineHosting = Color.Black,
)
