package com.example.stismartlib.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * SmartLib design tokens, mapped to the web's `apps/web/src/index.css` on web main (34dac1a),
 * plus shared component tokens from `ui.tsx`, `PortalLayout.tsx`, and `UserDashboardPage.tsx`.
 * Brand #0b5ea2; light bg #f7f9fc, header #132a3f, text #1e293b; dark bg #14151b, elevated #1e202b,
 * header #f7f9ff, text #e9eef8; sidebar #132a3f (dark #0f1f30); error #b42318 (dark #dc2626),
 * success #166534, warning #b45309 (dark #d97706). Yellow (#fff200) is the STI mark accent.
 */

/** Brand primary — web --sl-brand */
val StiBrandBlue = Color(0xFF0B5EA2)
val StiBrandBlueHover = Color(0xFF094E87)       // light --sl-brand-hover
val StiBrandBlueActive = Color(0xFF073E6C)      // light --sl-brand-active
val StiBrandBlueDarkHover = Color(0xFF0E6CB8)   // dark --sl-brand-hover
val StiBrandBlueDarkActive = Color(0xFF08497E)  // dark --sl-brand-active
val StiBrandBlueSoft = Color(0x0D0B5EA2)        // ~5% — muted fills
val StiBrandBlueMedium = Color(0x1A0B5EA2)      // 10% — light --sl-brand-soft
val StiBrandBlueStrong = Color(0x660B5EA2)      // 40%
val StiInfoDark = Color(0xFF3892E0)             // dark --sl-info
val StiLinkDark = Color(0xFF93C5FD)             // dark --sl-info-ink / dark:text-[#93c5fd]

/**
 * @deprecated Name kept for call-site compatibility; value is the web brand blue, not eLMS cyan.
 * Prefer [StiBrandBlue] in new code.
 */
val ElmsCyan = StiBrandBlue
val ElmsCyanSoft = StiBrandBlueSoft
val ElmsCyanMedium = StiBrandBlueMedium
val ElmsCyanStrong = StiBrandBlueStrong

/** STI brand yellow (logo tile / accent CTAs) — web --sl-accent */
val StiYellow = Color(0xFFFFF200)
val AccentYellow = StiYellow
val AccentYellow10 = Color(0x1AFFF200)
val AccentYellow35 = Color(0x59FFF200)
val AccentYellow40 = Color(0x66FFF200)

/** Ink on yellow surfaces — web --sl-accent-ink (light #132a3f, dark #0b5ea2) */
val StiAccentInkLight = Color(0xFF132A3F)
val StiAccentInkDark = StiBrandBlue
val StiMarkBlue = StiBrandBlue

/** Navigation sidebar & deep navy ink — web --sl-sidebar-bg / --sl-text-header */
val SidebarNavy = Color(0xFF132A3F)
val SidebarNavyDark = Color(0xFF0F1F30)

/** Complementary accents harmonizing with STI Blue, Yellow & White (web --sl-teal / --sl-indigo) */
val StiTeal = Color(0xFF0F766E)
val StiTealSoft = Color(0x1F0F766E)         // 12% — web program chip light
val StiTealRing = Color(0x3D0F766E)
val StiTealDark = Color(0xFF5EEAD4)         // web dark:text-[#5eead4]
val StiTealDarkSoft = Color(0x400F766E)     // 25% — web program chip dark
val StiTealDarkRing = Color(0x595EEAD4)

val StiIndigo = Color(0xFF4F46E5)
val StiIndigoSoft = Color(0x244F46E5)       // 14% — web faculty chip light
val StiIndigoRing = Color(0x3D4F46E5)
val StiIndigoDark = Color(0xFFC7D2FE)       // web dark:text-[#c7d2fe]
val StiIndigoDarkSoft = Color(0x404F46E5)   // 25% — web faculty chip dark
val StiIndigoDarkRing = Color(0x59818CF8)

/** @deprecated Prefer StiBrandBlue; kept as alias for gradual migration */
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
val WarningOrange = Color(0xFFB45309) // web light --sl-warning
val ErrorRed = Color(0xFFB42318)
val InfoBlue = StiBrandBlue

/** Web StatCard warning accent & dark --sl-warning. */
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
val LightBackground = Color(0xFFF7F9FC)       // --sl-bg
val LightSurface = Color(0xFFFFFFFF)          // --sl-bg-elevated
val LightSurfaceVariant = Color(0xFFF1F5F9)   // --sl-bg-subtle
val LightBgMuted = Color(0x0C132A3F)          // --sl-bg-muted, 4.5%
val LightHeaderText = Color(0xFF132A3F)       // --sl-text-header
val LightOnSurface = Color(0xFF1E293B)        // --sl-text
val LightOnSurfaceVariant = Color(0xFF475569) // --sl-text-secondary
val LightOutline = Color(0x1F132A3F)          // --sl-border, 12%
val LightOutlineStrong = Color(0x3D132A3F)    // --sl-border-strong, 24%
val LightPlaceholder = Color(0xFF64748B)      // --sl-text-muted
val LightInput = Color(0xFFFFFFFF)
val CardShadow = Color(0x14132A3F)            // --sl-shadow-s navy tint

/* —— Dark surfaces (web html.dark) —— */
val DarkBackground = Color(0xFF14151B)        // --sl-bg
val DarkSurface = Color(0xFF1E202B)           // --sl-bg-elevated
val DarkSurfaceVariant = Color(0xFF2C2D38)    // --sl-bg-subtle, white 6% over #1e202b
val DarkBgMuted = Color(0x14FFFFFF)           // --sl-bg-muted, 8%
val DarkSecondaryButtonBg = Color(0xFF232634) // web ui.tsx dark:bg-[#232634]
val DarkHeaderText = Color(0xFFF7F9FF)        // --sl-text-header
val DarkOnSurface = Color(0xFFE9EEF8)         // --sl-text
val DarkOnSurfaceMuted = Color(0xC7F7F9FF)    // --sl-text-secondary, 78%
val DarkOnSurfaceSubtle = Color(0x99F7F9FF)   // --sl-text-muted, 60%
val DarkBorder = Color(0x24FFFFFF)            // --sl-border, 14%
val DarkBorderStrong = Color(0x42FFFFFF)      // --sl-border-strong, 26%
val DarkInput = Color(0xFF1E202B)             // .sl-input --sl-bg-elevated
val DarkFocusFill = Color(0x333892E0)         // dark --sl-brand-soft

/** Dashboard command-header gradient stops (web UserDashboardPage.tsx). */
val LightHeaderGradient = listOf(Color(0xFFF0F7FF), Color(0xFFFFFFFF), Color(0xFFFFFDF0))
val DarkHeaderGradient = listOf(Color(0xFF16253B), Color(0xFF1A2232), Color(0xFF24251C))

/** Extended web tokens that Material 3 ColorScheme has no dedicated slot for. */
data class WebPalette(
    val headerText: Color,
    val mutedText: Color,
    val borderStrong: Color,
    val bgMuted: Color,
    val sidebarBg: Color,
    val accentInk: Color,
    val linkInk: Color,
    val focusBorder: Color,
    val secondaryButtonBg: Color,
    val teal: ToneColors,
    val indigo: ToneColors,
    val headerGradient: List<Color>,
)

val LightWebPalette = WebPalette(
    headerText = LightHeaderText,
    mutedText = LightPlaceholder,
    borderStrong = LightOutlineStrong,
    bgMuted = LightBgMuted,
    sidebarBg = SidebarNavy,
    accentInk = StiAccentInkLight,
    linkInk = StiBrandBlue,
    focusBorder = StiBrandBlue,
    secondaryButtonBg = LightSurface,
    teal = ToneColors(StiTealSoft, StiTeal, StiTealRing, StiTeal),
    indigo = ToneColors(StiIndigoSoft, StiIndigo, StiIndigoRing, StiIndigo),
    headerGradient = LightHeaderGradient,
)

val DarkWebPalette = WebPalette(
    headerText = DarkHeaderText,
    mutedText = DarkOnSurfaceSubtle,
    borderStrong = DarkBorderStrong,
    bgMuted = DarkBgMuted,
    sidebarBg = SidebarNavyDark,
    accentInk = StiAccentInkDark,
    linkInk = StiLinkDark,
    focusBorder = StiYellow,
    secondaryButtonBg = DarkSecondaryButtonBg,
    teal = ToneColors(StiTealDarkSoft, StiTealDark, StiTealDarkRing, StiTealDark),
    indigo = ToneColors(StiIndigoDarkSoft, StiIndigoDark, StiIndigoDarkRing, StiIndigoDark),
    headerGradient = DarkHeaderGradient,
)

/* Legacy brand aliases → SmartLib light semantics */
val BrandMutedBg = StiBrandBlueSoft
val BrandBorder = LightOutline
val BrandBorderSoft = LightOutline
val BrandBorderStrong = LightOutlineStrong
val BrandTextMuted = LightOnSurfaceVariant
val BrandTextSubtle = Color(0x660B5EA2)
val BrandPlaceholder = LightPlaceholder
