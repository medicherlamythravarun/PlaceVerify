package com.example.placeverify.ui.theme

import androidx.compose.ui.graphics.Color

// ==============================================================================
// PlaceVerify Modern Material Design 3 Palette (60-30-10 Rule)
// ==============================================================================

// 60% Background Canvas: Warm off-white light neutral
val OffWhiteBg = Color(0xFFF5F7F8)         // Warm soft neutral screen canvas (#F5F7F8)
val OffWhiteSurface = OffWhiteBg

// Surface Cards: Pure White for elevated cards, modals & bottom navigation
val PureWhite = Color(0xFFFFFFFF)          // Cards & Surfaces (#FFFFFF)
val PrimaryWhite = PureWhite

// 30% Primary Brand Color: Dark Charcoal & Amber Gold
val DarkCharcoal = Color(0xFF0F172A)       // Deep Charcoal / Dark Container (#0F172A)
val JetBlack = DarkCharcoal
val DeepNavy = DarkCharcoal
val RoyalBlue = DarkCharcoal
val DarkSlateButton = Color(0xFF1E293B)

val PrimaryAmberYellow = Color(0xFFFACC15) // Vibrant Amber Gold (#FACC15)
val ActivePillYellow = Color(0xFFEAB308)    // Active Highlight Accent (#EAB308)
val ActiveDrawerYellow = PrimaryAmberYellow
val PrimaryYellow = PrimaryAmberYellow
val SunnyYellow = PrimaryAmberYellow

// Text Hierarchy
val TextCharcoal = Color(0xFF111827)       // Primary Heading Text (#111827)
val MutedSlateGray = Color(0xFF6B7280)     // Secondary Subtitle & Metadata (#6B7280)
val MutedTrashGray = Color(0xFF94A3B8)     // Caption & Muted Icons (#94A3B8)

val TextPrimary = TextCharcoal
val TextSecondary = MutedSlateGray
val TextMuted = MutedTrashGray
val PrimaryText = TextCharcoal
val SecondaryText = MutedSlateGray
val MutedText = MutedTrashGray

// 10% Tonal Pastel Accents (Low Saturation Tints with High Contrast Icons)
val SoftYellowSurface = Color(0xFFFEF9C3)   // Pastel Yellow (#FEF9C3)
val SoftYellowBg = SoftYellowSurface
val SoftYellow = SoftYellowSurface

val SoftBlueBg = Color(0xFFEFF6FF)         // Pastel Blue (#EFF6FF)
val SoftGreenBg = Color(0xFFF0FDF4)        // Pastel Green (#F0FDF4)
val SoftRoseBg = Color(0xFFFFF1F2)         // Pastel Rose / Red (#FFF1F2)
val SoftAmberBg = Color(0xFFFFEDD5)        // Pastel Amber / Orange (#FFEDD5)
val SoftPurpleBg = Color(0xFFF5F3FF)       // Pastel Purple (#F5F3FF)
val SoftIndigoBg = SoftYellowSurface

val BorderColor = Color(0xFFE2E8F0)        // Subtle Crisp Surface Border (#E2E8F0)
val CardBorder = BorderColor
val DisabledSurface = Color(0xFFF1F5F9)    // Surface Variant (#F1F5F9)
val InputBg = DisabledSurface

// Semantic Status Colors
val UnverifiedText = Color(0xFFDC2626)      // Crimson Red (#DC2626)
val UnverifiedBg = SoftRoseBg

val RiskyText = Color(0xFFD97706)           // Warm Amber Orange (#D97706)
val RiskyBg = SoftAmberBg

val VerifiedText = Color(0xFF16A34A)        // Emerald Green (#16A34A)
val VerifiedBg = SoftGreenBg

val SuccessGreen = VerifiedText
val WarningAmber = RiskyText
val ErrorRed = UnverifiedText
