package com.example.stismartlib.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * SmartLib design tokens, mapped to the web's `apps/web/src/index.css` on web main (34dac1a).
 * Brand #0b5ea2; light bg #f7f9fc, text #1e293b; dark bg #14151b, elevated #1e202b, text #e9eef8;
 * error #b42318 (dark #dc2626), success #166534. Yellow is the STI mark accent.
 */

/** Brand primary — web --sl-brand */
val StiBrandBlue = Color(0xFF0B5EA2)
val StiBrandBlueSoft = Color(0x0D0B5EA2)   // ~5% — muted fills
val StiBrandBlueMedium = Color(0x1A0B5EA2) // ~10%
val StiBrandBlueStrong = Color(0x660B5EA2) // ~40%

/**
 * @deprecated Name kept for call-site compatibility; value is the web brand blue, not eLMS cyan.
 * Prefer [StiBrandBlue] in new code.
 */
val ElmsCyan = StiBrandBlue
val ElmsCyanSoft = StiBrandBlueSoft
val ElmsCyanMedium = StiBrandBlueMedium
val ElmsCyanStrong = StiBrandBlueStrong

/** STI brand yellow (logo tile / accent CTAs) */
val StiYellow = Color(0xFFFFF200)
val AccentYellow = StiYellow
val AccentYellow10 = Color(0x1AFFF200)
val AccentYellow35 = Color(0x59FFF200)
val AccentYellow40 = Color(0x66FFF200)

/** Ink on yellow surfaces — same as brand (web rule: yellow fill → brand text) */
val StiMarkBlue = StiBrandBlue

/** @deprecated Prefer StiBrandBlue / ElmsCyan; kept as alias for gradual migration */
val PrimaryBlue = StiBrandBlue
val PrimaryBlue5 = StiBrandBlueSoft
val PrimaryBlue10 = StiBrandBlueMedium
val PrimaryBlue15 = Color(0x260B5EA2)
val PrimaryBlue20 = Color(0x330B5EA2)
val PrimaryBlue45 = Color(0x730B5EA2)
val PrimaryBlue50 = Color(0x800B5EA2)
val PrimaryBlue60 = Color(0x990B5EA2)
val PrimaryBlue65 = Color(0xA60B5EA2)
val PrimaryBlue70 = Color(0xB30B5EA2)
val PrimaryBlue90 = Color(0xE60B5EA2)

val SuccessGreen = Color(0xFF166534)
val WarningYellow = AccentYellow
val WarningOrange = Color(0xFFF76707)
val ErrorRed = Color(0xFFB42318)
val InfoBlue = StiBrandBlue

/** Web StatCard warning accent. */
val WarningAccent = Color(0xFFD97706)

/** Web dark-mode --sl-error. */
val DarkErrorRed = Color(0xFFDC2626)

/** One status tone: chip fill, text, border and icon colours (web badgeToneStyles / statToneClasses). */
data class ToneColors(val soft: Color, val ink: Color, val ring: Color, val icon: Color)

data class SemanticColors(
    val error: ToneColors,
    val warning: ToneColors,
    val success: ToneColors,
    val info: ToneColors,
    val neutral: ToneColors,
)

val LightSemanticColors = SemanticColors(
    error = ToneColors(Color(0xFFFEF2F2), Color(0xFF991B1B), Color(0xFFFECACA), Color(0xFFB42318)),
    warning = ToneColors(Color(0xFFFFFBEB), Color(0xFF92400E), Color(0xFFFDE68A), Color(0xFFB45309)),
    success = ToneColors(Color(0xFFF0FDF4), Color(0xFF166534), Color(0xFFBBF7D0), Color(0xFF166534)),
    info = ToneColors(Color(0x1A0B5EA2), Color(0xFF0B5EA2), Color(0x380B5EA2), Color(0xFF0B5EA2)),
    neutral = ToneColors(Color(0xFFF1F5F9), Color(0xFF475569), Color(0xFFCBD5E1), Color(0xFF475569)),
)

val DarkSemanticColors = SemanticColors(
    error = ToneColors(Color(0x42B42318), Color(0xFFFCA5A5), Color(0x59F87171), Color(0xFFFCA5A5)),
    warning = ToneColors(Color(0x47B45309), Color(0xFFFCD34D), Color(0x59FBBF24), Color(0xFFFCD34D)),
    success = ToneColors(Color(0x47166534), Color(0xFF86EFAC), Color(0x594ADE80), Color(0xFF86EFAC)),
    info = ToneColors(Color(0x383892E0), Color(0xFF93C5FD), Color(0x5960A5FA), Color(0xFF93C5FD)),
    neutral = ToneColors(Color(0x1AFFFFFF), Color(0xFFCBD5E1), Color(0x26FFFFFF), Color(0xFFCBD5E1)),
)

/* —— Light surfaces (web :root) —— */
val LightBackground = Color(0xFFF7F9FC) // --sl-bg
val LightSurface = Color(0xFFFFFFFF) // --sl-bg-elevated
val LightSurfaceVariant = Color(0xFFF1F5F9) // --sl-bg-subtle
val LightOnSurface = Color(0xFF1E293B) // --sl-text
val LightOnSurfaceVariant = Color(0xFF475569) // --sl-text-secondary
val LightOutline = Color(0x1F132A3F) // --sl-border, 12%
val LightOutlineStrong = Color(0x3D132A3F) // 24%
val LightPlaceholder = Color(0xFF64748B) // --sl-text-muted
val LightInput = Color(0xFFFFFFFF)
val CardShadow = Color(0x14000000)

/* —— Dark surfaces (web html.dark) —— */
val DarkBackground = Color(0xFF14151B)
val DarkSurface = Color(0xFF1E202B)
val DarkSurfaceVariant = Color(0xFF2C2D38) // --sl-bg-subtle, white 6% over #1e202b
val DarkOnSurface = Color(0xFFE9EEF8)
val DarkOnSurfaceMuted = Color(0xC7F7F9FF) // --sl-text-secondary, 78%
val DarkOnSurfaceSubtle = Color(0x99F7F9FF) // --sl-text-muted, 60%
val DarkBorder = Color(0x24FFFFFF) // 14%
val DarkInput = Color(0xFF14151B)
val DarkFocusFill = Color(0x333892E0) // dark --sl-brand-soft

/* Legacy brand aliases → SmartLib light semantics */
val BrandMutedBg = StiBrandBlueSoft
val BrandBorder = LightOutline
val BrandBorderSoft = LightOutline
val BrandBorderStrong = LightOutlineStrong
val BrandTextMuted = LightOnSurfaceVariant
val BrandTextSubtle = Color(0x660B5EA2)
val BrandPlaceholder = LightPlaceholder
