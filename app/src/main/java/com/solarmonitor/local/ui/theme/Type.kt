package com.solarmonitor.local.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val baseline = Typography()

val AppTypography = Typography(
    displayMedium = baseline.displayMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.75).sp,
        lineHeight = 52.sp,
    ),
    displaySmall = baseline.displaySmall.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        lineHeight = 44.sp,
    ),
    headlineMedium = baseline.headlineMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
        lineHeight = 36.sp,
    ),
    headlineSmall = baseline.headlineSmall.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
    ),
    titleLarge = baseline.titleLarge.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = baseline.titleMedium.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = baseline.titleSmall.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = baseline.labelMedium.copy(
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.25.sp,
    ),
    bodyMedium = baseline.bodyMedium.copy(
        lineHeight = 20.sp,
    ),
    bodySmall = baseline.bodySmall.copy(
        lineHeight = 16.sp,
    ),
)

fun numericStyle(base: TextStyle): TextStyle = base.copy(
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.25).sp,
    fontFeatureSettings = "tnum",
)
