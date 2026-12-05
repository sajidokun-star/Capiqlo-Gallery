package com.capiqlo.gallery.ui.theme

import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.capiqlo.gallery.R

/**
 * The app's typeface: Inter (open-licensed, OFL), an SF-like neo-grotesk that reads like iOS's
 * system font. Bundled statics are subset to Latin/Cyrillic plus common punctuation/symbols;
 * anything else falls back to Android's system fonts automatically.
 */
val AppFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/**
 * Genuine iOS toggle colours: green track with a white thumb when on, quiet grey with a white
 * thumb when off. Used by every Material Switch in the app (the glass switch
 * already matches these tones).
 */
@Composable
fun iosSwitchColors(): SwitchColors {
    val unchecked = if (LocalDarkTheme.current) Color(0xFF39393D) else Color(0xFFE9E9EA)
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = Color(0xFF34C759),
        checkedBorderColor = Color.Transparent,
        checkedIconColor = Color(0xFF34C759),
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = unchecked,
        uncheckedBorderColor = Color.Transparent,
        uncheckedIconColor = unchecked,
        disabledCheckedThumbColor = Color.White,
        disabledCheckedTrackColor = Color(0xFF34C759).copy(alpha = 0.5f),
        disabledCheckedBorderColor = Color.Transparent,
        disabledUncheckedThumbColor = Color.White,
        disabledUncheckedTrackColor = unchecked.copy(alpha = 0.5f),
        disabledUncheckedBorderColor = Color.Transparent,
        disabledUncheckedIconColor = unchecked,
    )
}

/** Material type built on [AppFontFamily], with Apple's tight tracking on titles. */
val AppTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = AppFontFamily, letterSpacing = (-0.4).sp),
        displayMedium = base.displayMedium.copy(fontFamily = AppFontFamily, letterSpacing = (-0.35).sp),
        displaySmall = base.displaySmall.copy(fontFamily = AppFontFamily, letterSpacing = (-0.3).sp),
        headlineLarge = base.headlineLarge.copy(fontFamily = AppFontFamily, letterSpacing = (-0.35).sp),
        headlineMedium = base.headlineMedium.copy(fontFamily = AppFontFamily, letterSpacing = (-0.3).sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = AppFontFamily, letterSpacing = (-0.25).sp),
        titleLarge = base.titleLarge.copy(fontFamily = AppFontFamily, letterSpacing = (-0.25).sp),
        titleMedium = base.titleMedium.copy(fontFamily = AppFontFamily, letterSpacing = (-0.2).sp),
        titleSmall = base.titleSmall.copy(fontFamily = AppFontFamily, letterSpacing = (-0.2).sp),
        bodyLarge = base.bodyLarge.copy(fontFamily = AppFontFamily, letterSpacing = 0.sp),
        bodyMedium = base.bodyMedium.copy(fontFamily = AppFontFamily, letterSpacing = 0.sp),
        bodySmall = base.bodySmall.copy(fontFamily = AppFontFamily, letterSpacing = 0.sp),
        labelLarge = base.labelLarge.copy(fontFamily = AppFontFamily, letterSpacing = 0.sp),
        labelMedium = base.labelMedium.copy(fontFamily = AppFontFamily, letterSpacing = 0.sp),
        labelSmall = base.labelSmall.copy(fontFamily = AppFontFamily, letterSpacing = 0.sp),
    )
}
