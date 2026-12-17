package com.muyanet.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private fun textStyle(
    fontSize: Int,
    lineHeight: Int,
    fontWeight: FontWeight,
    letterSpacing: TextUnit = 0.sp
) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = fontWeight,
    fontSize = fontSize.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing
)

val Typography = Typography(
    displayLarge = textStyle(57, 64, FontWeight.Light, (-0.25).sp),
    displayMedium = textStyle(45, 52, FontWeight.Light),
    displaySmall = textStyle(36, 44, FontWeight.SemiBold),
    headlineLarge = textStyle(32, 40, FontWeight.Bold, (-0.25).sp),
    headlineMedium = textStyle(26, 32, FontWeight.Bold, (-0.2).sp),
    headlineSmall = textStyle(22, 28, FontWeight.SemiBold, (-0.1).sp),
    titleLarge = textStyle(20, 26, FontWeight.SemiBold),
    titleMedium = textStyle(16, 22, FontWeight.SemiBold, 0.1.sp),
    titleSmall = textStyle(14, 20, FontWeight.SemiBold, 0.1.sp),
    bodyLarge = textStyle(16, 24, FontWeight.Normal, 0.15.sp),
    bodyMedium = textStyle(14, 20, FontWeight.Normal, 0.15.sp),
    bodySmall = textStyle(12, 16, FontWeight.Normal, 0.25.sp),
    labelLarge = textStyle(14, 20, FontWeight.SemiBold, 0.1.sp),
    labelMedium = textStyle(12, 16, FontWeight.SemiBold, 0.35.sp),
    labelSmall = textStyle(11, 14, FontWeight.Medium, 0.4.sp)
)
