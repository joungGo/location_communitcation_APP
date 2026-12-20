// LoComm — generated from tokens.json. Do not edit by hand.
package com.locomm.app.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.locomm.app.R

/** res/font/pretendard_regular.otf … pretendard_bold.otf (assets/Android in the design system). */
val Pretendard = FontFamily(
    Font(R.font.pretendard_regular, FontWeight.Normal),
    Font(R.font.pretendard_medium, FontWeight.Medium),
    Font(R.font.pretendard_semibold, FontWeight.SemiBold),
    Font(R.font.pretendard_bold, FontWeight.Bold),
)

private val Trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun style(size: Int, lineHeight: Int, letterSpacingEm: Float, weight: FontWeight) = TextStyle(
    fontFamily = Pretendard, fontSize = size.sp, lineHeight = lineHeight.sp,
    letterSpacing = letterSpacingEm.em, fontWeight = weight, lineHeightStyle = Trim,
)

/** Default weight per style; use .copy(fontWeight = …) for Regular / Medium / Bold variants.
  * "Bold" = SemiBold for heading-1 and smaller, Bold for title-3 and larger. */
@Immutable
data class LoCommTypography(
    val display1: TextStyle = style(56, 72, -0.0319f, FontWeight.Bold),
    val display2: TextStyle = style(40, 52, -0.0282f, FontWeight.Bold),
    val display3: TextStyle = style(36, 48, -0.027f, FontWeight.Bold),
    val title1: TextStyle = style(32, 44, -0.0253f, FontWeight.Bold),
    val title2: TextStyle = style(28, 38, -0.0236f, FontWeight.Bold),
    val title3: TextStyle = style(24, 32, -0.023f, FontWeight.Bold),
    val heading1: TextStyle = style(22, 30, -0.0194f, FontWeight.SemiBold),
    val heading2: TextStyle = style(20, 28, -0.012f, FontWeight.SemiBold),
    val headline1: TextStyle = style(18, 26, -0.002f, FontWeight.SemiBold),
    val headline2: TextStyle = style(17, 24, 0f, FontWeight.SemiBold),
    val body1Normal: TextStyle = style(16, 24, 0.0057f, FontWeight.Normal),
    val body1Reading: TextStyle = style(16, 26, 0.0057f, FontWeight.Normal),
    val body2Normal: TextStyle = style(15, 22, 0.0096f, FontWeight.Normal),
    val body2Reading: TextStyle = style(15, 24, 0.0096f, FontWeight.Normal),
    val label1Normal: TextStyle = style(14, 20, 0.0145f, FontWeight.Medium),
    val label1Reading: TextStyle = style(14, 22, 0.0145f, FontWeight.Medium),
    val label2: TextStyle = style(13, 18, 0.0194f, FontWeight.Medium),
    val caption1: TextStyle = style(12, 16, 0.0252f, FontWeight.Normal),
    val caption2: TextStyle = style(11, 14, 0.0311f, FontWeight.Normal),
)

val LocalLoCommTypography = staticCompositionLocalOf { LoCommTypography() }
