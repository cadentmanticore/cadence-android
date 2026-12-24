// FILE: app/src/main/kotlin/com/cadentelite/cadence/core/designsystem/CadenceTokens.kt
// PURPOSE: Centralized design tokens for consistent spacing, component sizing, radii, and elevation across Cadence.

package com.cadentelite.cadence.core.designsystem

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Cadence uses a four-point spacing grid.
 */
object CadenceSpacing {
    val None: Dp = 0.dp
    val Xxs: Dp = 2.dp
    val Xs: Dp = 4.dp
    val Sm: Dp = 8.dp
    val Md: Dp = 12.dp
    val Lg: Dp = 16.dp
    val Xl: Dp = 20.dp
    val Xxl: Dp = 24.dp
    val Xxxl: Dp = 32.dp
    val Section: Dp = 40.dp
    val Screen: Dp = 20.dp
}

object CadenceRadii {
    val None: Dp = 0.dp
    val Xs: Dp = 6.dp
    val Sm: Dp = 10.dp
    val Md: Dp = 14.dp
    val Lg: Dp = 18.dp
    val Xl: Dp = 24.dp
    val Xxl: Dp = 30.dp
    val Pill: Dp = 999.dp
}

object CadenceSize {
    val IconXs: Dp = 16.dp
    val IconSm: Dp = 20.dp
    val IconMd: Dp = 24.dp
    val IconLg: Dp = 28.dp
    val IconXl: Dp = 32.dp

    val ControlSm: Dp = 36.dp
    val ControlMd: Dp = 44.dp
    val ControlLg: Dp = 52.dp

    val ArtworkSm: Dp = 48.dp
    val ArtworkMd: Dp = 64.dp
    val ArtworkLg: Dp = 96.dp
    val ArtworkHero: Dp = 220.dp

    val NavigationHeight: Dp = 64.dp
    val MiniPlayerHeight: Dp = 68.dp
}

object CadenceElevation {
    val Flat: Dp = 0.dp
    val Raised: Dp = 2.dp
    val Floating: Dp = 6.dp
    val Overlay: Dp = 12.dp
    val Dialog: Dp = 20.dp
}

/** Shared dimensions for the expanded liquid-glass interface. */
object CadenceGlassTokens {
    val Hairline: Dp = 0.75.dp
    val Rim: Dp = 1.dp
    val FloatingInset: Dp = 6.dp
    val ChromeHeight: Dp = 72.dp
    val CompactChromeHeight: Dp = 60.dp
    val ArtworkRadius: Dp = 22.dp
    val HeroRadius: Dp = 28.dp
}
