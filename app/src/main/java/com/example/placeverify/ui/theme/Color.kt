package com.example.placeverify.ui.theme

import androidx.compose.ui.graphics.Color

// ==============================================================================
// PlaceVerify Production Design System Palette (Yellow, Black & White)
// ==============================================================================

// Brand Yellow Accents (High-impact CTAs, Screen Canvas Background, Active Indicators, Badge Focus)
val PrimaryAmberYellow = Color(0xFFFACC15) // Premium Vibrant Amber Gold (#FACC15)
val ActivePillYellow = Color(0xFFEAB308)    // Active Bottom Bar / Navigation Pill (#EAB308)
val ActiveDrawerYellow = Color(0xFFFACC15)  // Selected Drawer Highlight (#FACC15)
val SoftYellowSurface = Color(0xFFFEF9C3)   // Soft Tonal Yellow Background Accent (#FEF9C3)

// Dark Neutrals (Jet Black & Charcoal Dark for Headers, Dark Buttons & Titles)
val DarkCharcoal = Color(0xFF0F172A)       // Primary Dark Container / Jet Black (#0F172A)
val TextCharcoal = Color(0xFF0F172A)       // Primary High-Contrast Text (#0F172A)
val MutedSlateGray = Color(0xFF475569)     // Secondary Body Text (#475569)
val MutedTrashGray = Color(0xFF94A3B8)     // Caption & Muted Icons (#94A3B8)
val DarkSlateButton = Color(0xFF1E293B)    // Dark Slate Secondary Action Container (#1E293B)

// Screen Canvas Background & Crisp Card Surfaces
val OffWhiteSurface = PrimaryAmberYellow    // Screen Canvas Background (#FACC15)
val PureWhite = Color(0xFFFFFFFF)          // Cards, Floating Bar & Input Surfaces (#FFFFFF)
val BorderColor = Color(0xFFE2E8F0)        // Subtle Crisp Border (#E2E8F0)
val DisabledSurface = Color(0xFFF1F5F9)    // Neutral Disabled & Surface Variant (#F1F5F9)

// Semantic Status Badge Colors
val UnverifiedText = Color(0xFFB91C1C)      // Deep Crimson Text (#B91C1C)
val UnverifiedBg = Color(0xFFFEF2F2)        // Soft Red Tint (#FEF2F2)

val RiskyText = Color(0xFFC2410C)           // Warm Burnt Orange Text (#C2410C)
val RiskyBg = Color(0xFFFFEDD5)             // Soft Orange Tint (#FFEDD5)

val VerifiedText = Color(0xFF047857)        // Rich Emerald Green Text (#047857)
val VerifiedBg = Color(0xFFECFDF5)          // Soft Emerald Tint (#ECFDF5)

// Backward Compatibility Aliases (Seamless UI integration across codebase)
val PrimaryText = TextCharcoal
val SecondaryText = MutedSlateGray
val MutedText = MutedTrashGray
val PrimaryWhite = PureWhite
val PrimaryYellow = PrimaryAmberYellow
val SoftYellow = SoftYellowSurface
val JetBlack = DarkCharcoal
val DeepNavy = DarkCharcoal
val RoyalBlue = DarkCharcoal
val SunnyYellow = PrimaryAmberYellow
val SoftYellowBg = SoftYellowSurface
val OffWhiteBg = OffWhiteSurface
val CardBorder = BorderColor
val InputBg = DisabledSurface

val TextPrimary = TextCharcoal
val TextSecondary = MutedSlateGray
val TextMuted = MutedTrashGray

val SuccessGreen = VerifiedText
val WarningAmber = RiskyText
val ErrorRed = UnverifiedText

val SoftBlueBg = DisabledSurface
val SoftPurpleBg = DisabledSurface
val SoftGreenBg = VerifiedBg
val SoftAmberBg = RiskyBg
val SoftIndigoBg = SoftYellowSurface
val SoftRoseBg = UnverifiedBg
