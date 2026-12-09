package com.example.fishtank.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WindowWidthClass {
    /** Phones in portrait and narrow split-screen windows (< 600dp). */
    COMPACT,

    /** Portrait tablets, unfolded foldables, and compact landscape windows (600dp..839dp). */
    MEDIUM,

    /** Landscape tablets, large foldables, and desktop/DeX windows (>= 840dp). */
    EXPANDED
}

@Immutable
data class AdaptiveLayoutSpec(
    val widthClass: WindowWidthClass,
    val useSideRail: Boolean,
    val useTwoPaneLayout: Boolean,
    val isCompactHeight: Boolean
) {
    val contentStartPadding: Dp
        get() = if (useSideRail) 32.dp else UnifiedPageHorizontalPadding

    val contentEndPadding: Dp
        get() = if (useSideRail) 104.dp else UnifiedPageHorizontalPadding

    val contentBottomPadding: Dp
        get() = if (useSideRail) 28.dp else 112.dp

    val contentTopPadding: Dp
        get() = when {
            isCompactHeight -> 14.dp
            useSideRail -> 28.dp
            else -> 24.dp
        }

    companion object {
        const val MEDIUM_WIDTH_BREAKPOINT_DP = 600
        const val EXPANDED_WIDTH_BREAKPOINT_DP = 840
        const val COMPACT_HEIGHT_BREAKPOINT_DP = 520

        fun fromDimensions(widthDp: Int, heightDp: Int): AdaptiveLayoutSpec {
            val widthClass = when {
                widthDp >= EXPANDED_WIDTH_BREAKPOINT_DP -> WindowWidthClass.EXPANDED
                widthDp >= MEDIUM_WIDTH_BREAKPOINT_DP -> WindowWidthClass.MEDIUM
                else -> WindowWidthClass.COMPACT
            }
            val isCompactHeight = heightDp < COMPACT_HEIGHT_BREAKPOINT_DP
            val useSideRail = widthClass != WindowWidthClass.COMPACT
            // Use two-pane layout on wide tablets (>= 840dp) or landscape windows with limited height
            val useTwoPaneLayout = widthClass == WindowWidthClass.EXPANDED ||
                (widthClass == WindowWidthClass.MEDIUM && isCompactHeight)
            return AdaptiveLayoutSpec(
                widthClass = widthClass,
                useSideRail = useSideRail,
                useTwoPaneLayout = useTwoPaneLayout,
                isCompactHeight = isCompactHeight
            )
        }
    }
}
