package com.apoorvdarshan.verceltics.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.apoorvdarshan.verceltics.R

private val Onest = FontFamily(
    Font(R.font.onest_regular, FontWeight.Normal),
    Font(R.font.onest_medium, FontWeight.Medium),
    Font(R.font.onest_semibold, FontWeight.SemiBold),
    Font(R.font.onest_bold, FontWeight.Bold),
)

/** Text roles of the "Lines" design system. */
@Immutable
data class LinesType(
    val pageTitle: TextStyle,
    val hero: TextStyle,
    val title: TextStyle,
    val section: TextStyle,
    val rowTitle: TextStyle,
    val body: TextStyle,
    val button: TextStyle,
    val supporting: TextStyle,
    val small: TextStyle,
    val smallest: TextStyle,
    /** Code, hashes, log lines and API bodies. */
    val code: TextStyle,
)

private fun onest(
    size: Int,
    line: Int,
    weight: FontWeight,
    tracking: TextUnit = TextUnit.Unspecified,
    lineBreak: LineBreak = LineBreak.Unspecified,
) = TextStyle(
    fontFamily = Onest,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking,
    lineBreak = lineBreak,
    // Keeps a line's text centred in its line height, so stops and dots align with the first line.
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** For digits that line up in a column, such as share rows. */
val TextStyle.tabular: TextStyle get() = copy(fontFeatureSettings = "tnum")

internal val VercelticsType = LinesType(
    pageTitle = onest(34, 40, FontWeight.Bold, (-0.5).sp, LineBreak.Heading),
    hero = onest(44, 48, FontWeight.SemiBold, (-1).sp),
    title = onest(24, 30, FontWeight.Bold, lineBreak = LineBreak.Heading),
    section = onest(20, 26, FontWeight.Bold, lineBreak = LineBreak.Heading),
    rowTitle = onest(17, 22, FontWeight.SemiBold),
    body = onest(16, 23, FontWeight.Normal),
    button = onest(16, 22, FontWeight.SemiBold),
    supporting = onest(14, 19, FontWeight.Normal),
    small = onest(13, 17, FontWeight.Medium),
    smallest = onest(12, 16, FontWeight.Medium),
    code = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp),
)

internal val VercelticsTypography = with(VercelticsType) {
    Typography(
        displayLarge = pageTitle,
        displayMedium = hero,
        displaySmall = title,
        headlineLarge = title,
        headlineMedium = title,
        headlineSmall = section,
        titleLarge = section,
        titleMedium = rowTitle,
        titleSmall = rowTitle,
        bodyLarge = body,
        bodyMedium = supporting,
        bodySmall = supporting,
        labelLarge = button,
        labelMedium = small,
        labelSmall = smallest,
    )
}
