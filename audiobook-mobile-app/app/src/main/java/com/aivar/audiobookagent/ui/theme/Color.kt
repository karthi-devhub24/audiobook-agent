package com.aivar.audiobookagent.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

data class AppColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val border: Color,
    val amberContainer: Color,
    val amberLight: Color,
)

val DarkAppColors = AppColors(
    background = Color(0xFF111827),      // gray-900
    surface = Color(0xFF1F2937),         // gray-800
    surfaceVariant = Color(0xFF374151),  // gray-700
    onBackground = Color(0xFFF9FAFB),   // gray-50
    onSurface = Color(0xFFE5E7EB),      // gray-200
    onSurfaceVariant = Color(0xFF9CA3AF), // gray-400
    border = Color(0xFF374151),          // gray-700
    amberContainer = Color(0xFF78350F), // amber-900
    amberLight = Color(0xFFFDE68A),     // amber-200
)

val LightAppColors = AppColors(
    background = Color(0xFFF9FAFB),     // gray-50
    surface = Color(0xFFFFFFFF),        // white
    surfaceVariant = Color(0xFFE5E7EB), // gray-200
    onBackground = Color(0xFF111827),   // gray-900
    onSurface = Color(0xFF1F2937),      // gray-800
    onSurfaceVariant = Color(0xFF6B7280), // gray-500
    border = Color(0xFFD1D5DB),         // gray-300
    amberContainer = Color(0xFFFEF3C7), // amber-100
    amberLight = Color(0xFF92400E),     // amber-800
)

val LocalAppColors = compositionLocalOf { DarkAppColors }

// Theme-reactive color accessors — only valid inside @Composable scope
val Background: Color @Composable get() = LocalAppColors.current.background
val Surface: Color @Composable get() = LocalAppColors.current.surface
val SurfaceVariant: Color @Composable get() = LocalAppColors.current.surfaceVariant
val OnBackground: Color @Composable get() = LocalAppColors.current.onBackground
val OnSurface: Color @Composable get() = LocalAppColors.current.onSurface
val OnSurfaceVariant: Color @Composable get() = LocalAppColors.current.onSurfaceVariant
val Border: Color @Composable get() = LocalAppColors.current.border
val AmberContainer: Color @Composable get() = LocalAppColors.current.amberContainer
val AmberLight: Color @Composable get() = LocalAppColors.current.amberLight

// Theme-invariant accent colors
val Amber = Color(0xFFF59E0B)           // amber-500
val Error = Color(0xFFEF4444)           // red-500
val Success = Color(0xFF10B981)         // emerald-500

// Cover colors (same as COVER_COLORS ints in Book.kt)
val CoverIndigo = Color(0xFF6366F1)
val CoverViolet = Color(0xFF8B5CF6)
val CoverRose = Color(0xFFF43F5E)
val CoverAmber = Color(0xFFF59E0B)
val CoverEmerald = Color(0xFF10B981)
val CoverSky = Color(0xFF0EA5E9)
val CoverOrange = Color(0xFFF97316)
val CoverPink = Color(0xFFEC4899)
