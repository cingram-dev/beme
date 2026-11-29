package com.ingram.beme.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Luminous Warm Neutral Beauty Palette for BeMe.
 * 
 * Replaces the heavy, dark "moody glam" obsidian with a luminous, warm-neutral
 * foundation palette celebrating all shades of beauty — from fair porcelain and
 * rose blush to warm honey, neutral taupe, and deep bronze-caramel.
 */

// Foundations & Canvases
val NeutralAlabaster = Color(0xFFF9F6F0)     // Main luminous warm neutral app canvas
val CaviarObsidian = NeutralAlabaster        // Legacy root canvas alias
val SurfaceLow = Color(0xFFFFFFFF)          // Pure luminous card surface
val SurfaceMid = Color(0xFFF3EFE8)          // Soft warm oat/linen secondary surface
val SurfaceHigh = Color(0xFFE9E3D8)         // Warm neutral sand/stone surface

// Brand Accents
val ChampagneGold = Color(0xFFB5935A)       // Rich warm champagne gold with high editorial contrast
val RoseGoldBronze = Color(0xFFC48875)      // Soft neutral petal/blush rose
val AmberGlow = Color(0xFFD97706)           // Warm sunlit golden highlight

// Editorial Typography & Contrast
val CaviarEspresso = Color(0xFF1C1917)      // Deep warm espresso for crisp, readable typography
val TextPrimary = CaviarEspresso            // Primary text token
val SilkIvory = CaviarEspresso              // Legacy text token mapped to deep espresso for light backgrounds
val TextSecondary = Color(0xFF635B52)       // Warm neutral mocha/taupe for subtitles and secondary details
val TextMuted = Color(0xFF8E8478)           // Soft warm stone for timestamps, hints, and borders

// Borders & Dividers
val BorderSubtle = Color(0xFFE4DDD2)        // Delicate warm neutral card and input border
val CardShadowTint = Color(0x0F1C1917)      // Soft ambient card elevation tint
