package com.example.stismartlib.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * SmartLib design tokens — aligned with STI-College-Library-System (JohnBazty/StiOrmocLibrary apps/web).
 * Brand navy for interactive states and light-mode ink; yellow STI mark; white/navy surfaces.
 *
 * Source of truth (web `index.css`):
 *   --sl-brand / --sl-text (light): #003399
 *   --sl-accent: #FFF200
 *   dark --sl-bg: #000d2b, --sl-bg-elevated: #001a4d, --sl-text: #f7f9ff
 *   errors #b42318 (dark #ffb4ab), success #166534
 */

/** Brand primary — STI navy */
val StiBrandBlue = Color(0xFF003399)
val StiBrandBlueSoft = Color(0x0D003399)   // ~5% — muted fills
val StiBrandBlueMedium = Color(0x1A003399) // ~10%
val StiBrandBlueStrong = Color(0x66003399) // ~40%

/**
 * @deprecated Name kept for call-site compatibility; value is STI navy, not eLMS cyan.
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

/** Ink on yellow surfaces — same as brand (web rule: yellow fill → navy text) */
val StiMarkBlue = StiBrandBlue

/** @deprecated Prefer StiBrandBlue / ElmsCyan; kept as alias for gradual migration */
val PrimaryBlue = StiBrandBlue
val PrimaryBlue5 = StiBrandBlueSoft
val PrimaryBlue10 = StiBrandBlueMedium
val PrimaryBlue15 = Color(0x26003399)
val PrimaryBlue20 = Color(0x33003399)
val PrimaryBlue45 = Color(0x73003399)
val PrimaryBlue50 = Color(0x80003399)
val PrimaryBlue60 = Color(0x99003399)
val PrimaryBlue65 = Color(0xA6003399)
val PrimaryBlue70 = Color(0xB3003399)
val PrimaryBlue90 = Color(0xE6003399)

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
val LightBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0x0D003399) // brand @ 5%
val LightOnSurface = Color(0xFF003399)
val LightOnSurfaceVariant = Color(0xA6003399) // brand @ ~65%
val LightOutline = Color(0x26003399) // brand @ ~15%
val LightOutlineStrong = Color(0x40003399)
val LightPlaceholder = Color(0x66003399)
val LightInput = Color(0xFFFFFFFF)
val CardShadow = Color(0x14000000)

/* —— Dark surfaces (web html.dark) —— */
val DarkBackground = Color(0xFF000D2B)
val DarkSurface = Color(0xFF001A4D)
val DarkSurfaceVariant = Color(0xFF142C5B) // web --sl-bg-muted (white 8%) over #001a4d
val DarkOnSurface = Color(0xFFF7F9FF)
val DarkOnSurfaceMuted = Color(0xE0F7F9FF) // ~88%
val DarkOnSurfaceSubtle = Color(0xB8F7F9FF) // ~72%
val DarkBorder = Color(0x2EFFFFFF) // ~18%
val DarkInput = Color(0xFF001433)
val DarkFocusFill = Color(0xFF002266)

/* Legacy brand aliases → SmartLib light semantics */
val BrandMutedBg = StiBrandBlueSoft
val BrandBorder = LightOutline
val BrandBorderSoft = LightOutline
val BrandBorderStrong = LightOutlineStrong
val BrandTextMuted = LightOnSurfaceVariant
val BrandTextSubtle = Color(0x66003399)
val BrandPlaceholder = LightPlaceholder
