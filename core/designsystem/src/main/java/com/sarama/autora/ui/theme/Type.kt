package com.sarama.autora.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sarama.autora.core.designsystem.R

val DmSansFamily: FontFamily = FontFamily(
    Font(R.font.dm_sans_medium, FontWeight.Normal),
    Font(R.font.dm_sans_medium, FontWeight.Medium),
    Font(R.font.dm_sans_semibold, FontWeight.SemiBold),
    Font(R.font.dm_sans_bold, FontWeight.Bold),
    Font(R.font.dm_sans_bold, FontWeight.ExtraBold)
)

val InterFamily: FontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_bold, FontWeight.ExtraBold)
)

// Backward-compatible aliases used across cockpit rings, pills, badges, and UI surfaces
val ChakraPetchFamily: FontFamily = DmSansFamily
val PlusJakartaSansFamily: FontFamily = InterFamily

val JetBrainsMonoFamily: FontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

/**
 * Clean Modern Typography Pairing (Static DM Sans + Static Inter + JetBrains Mono):
 * - Cockpit Headlines, Rings, Pills & Badges: `DM Sans` (Medium/SemiBold/Bold).
 * - UI Body, Utility Cards, Settings & Labels: `Inter` (Regular/Medium/SemiBold/Bold).
 * - Numeric Telemetry (`AKI 12.6V`, timers): `JetBrains Mono`.
 */
fun buildCockpitTypography(
    isCarMode: Boolean,
    highVisBoost: Boolean = false
): Typography {
    val displayFamily = DmSansFamily
    val bodyFamily = InterFamily
    val boost = if (highVisBoost) 1.08f else 1.0f
    return Typography(
        displaySmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (30f * boost).sp,
            lineHeight = (36f * boost).sp,
            letterSpacing = (-0.4).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (24f * boost).sp,
            lineHeight = (30f * boost).sp,
            letterSpacing = (-0.25).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20f * boost).sp,
            lineHeight = (26f * boost).sp,
            letterSpacing = (-0.15).sp
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (18f * boost).sp,
            lineHeight = (24f * boost).sp,
            letterSpacing = (-0.1).sp
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15f * boost).sp,
            lineHeight = (22f * boost).sp
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13f * boost).sp,
            lineHeight = (18f * boost).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * boost).sp,
            lineHeight = (22f * boost).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13f * boost).sp,
            lineHeight = (19f * boost).sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13f * boost).sp,
            lineHeight = (18f * boost).sp,
            letterSpacing = 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.2.sp
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.15.sp
        )
    )
}

val WifiMotorTypography: Typography = buildCockpitTypography(isCarMode = false, highVisBoost = false)
