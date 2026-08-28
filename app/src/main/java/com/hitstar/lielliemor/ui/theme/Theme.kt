package com.hitstar.lielliemor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Material 3 dark colour scheme mapping brand colours to M3 semantic roles.
 *
 * Role mapping rationale:
 * - primary / onPrimary → Warm gold CTA buttons and their foreground text.
 * - secondary / onSecondary → Deep violet chips, badges, and accent elements.
 * - background / onBackground → Full-screen canvas colour.
 * - surface / onSurface → Card and bottom-sheet backgrounds.
 * - error / onError → Error snackbars and disconnect indicators.
 */
private val HitstarDarkColorScheme = darkColorScheme(
    primary          = WarmGold,
    onPrimary        = Color(0xFF1A1200),       // Near-black — readable on gold
    primaryContainer = GoldMuted,
    onPrimaryContainer = GoldLight,

    secondary        = DeepViolet,
    onSecondary      = TextPrimary,
    secondaryContainer = LightViolet,
    onSecondaryContainer = TextPrimary,

    tertiary         = LiellieRose,
    onTertiary       = Color(0xFF3A0020),

    background       = DeepSlate,
    onBackground     = TextPrimary,

    surface          = SurfaceDeep,
    onSurface        = TextPrimary,
    surfaceVariant   = CardSurface,
    onSurfaceVariant = TextSecondary,

    outline          = CardBorder,
    outlineVariant   = Color(0xFF1E1E3A),

    error            = ErrorRed,
    onError          = Color(0xFF1A0010),
    errorContainer   = ErrorSurface,
    onErrorContainer = ErrorRed,

    inverseSurface   = TextPrimary,
    inverseOnSurface = DeepSlate,
    inversePrimary   = GoldMuted,
)

/**
 * Root composable theme for the entire Hitstar Liellie & Mor application.
 *
 * Wraps [MaterialTheme] with the custom [HitstarDarkColorScheme] and
 * [HitstarTypography]. All screens and components in the app must be
 * descendants of this composable to receive correct Material 3 theming.
 *
 * Usage in [MainActivity]:
 * ```kotlin
 * setContent {
 *     HitstarTheme {
 *         AppNavigation(...)
 *     }
 * }
 * ```
 */
@Composable
fun HitstarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HitstarDarkColorScheme,
        typography  = HitstarTypography,
        content     = content,
    )
}
