package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Kufam: a geometric face drawn from early Kufic, with Latin and Arabic made together.
 * Its figures are tabular by default, so columns of amounts line up.
 */
val Kufam = FontFamily(
    Font(R.font.kufam_regular, FontWeight.Normal),
    Font(R.font.kufam_medium, FontWeight.Medium),
    Font(R.font.kufam_semibold, FontWeight.SemiBold),
    Font(R.font.kufam_bold, FontWeight.Bold)
)

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = Kufam, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = tracking.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

val VaultTypography = Typography(
    displayLarge = style(60, 66, FontWeight.SemiBold, -1.2),
    displayMedium = style(44, 50, FontWeight.SemiBold, -0.8),
    displaySmall = style(34, 40, FontWeight.SemiBold, -0.4),
    headlineLarge = style(28, 36, FontWeight.SemiBold, -0.2),
    headlineMedium = style(24, 32, FontWeight.SemiBold),
    headlineSmall = style(20, 28, FontWeight.SemiBold),
    titleLarge = style(20, 28, FontWeight.SemiBold),
    titleMedium = style(16, 24, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 21, FontWeight.Normal),
    bodySmall = style(13, 19, FontWeight.Normal),
    labelLarge = style(15, 20, FontWeight.SemiBold),
    labelMedium = style(13, 18, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Medium)
)
