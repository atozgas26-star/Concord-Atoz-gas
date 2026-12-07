package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// C&A GAS V9.7 — SIMPLE PREMIUM BLUE & WHITE BRAND PALETTE
// Primary Blue: #1769AA • Deep Blue: #124B7A • White: #FFFFFF
// Light Background: #F5F8FC • Text: #202B38
// Success: #16A34A • Warning: #E5A000 • Error: #DC2626
// ============================================================================

// Canonical C&A GAS v9.7 Brand Tokens (single source of truth)
val CaGasPrimaryBlue = Color(0xFF1769AA)
val CaGasDeepBlue = Color(0xFF124B7A)
val CaGasPureWhite = Color(0xFFFFFFFF)
val CaGasLightBg = Color(0xFFF5F8FC)
val CaGasTextPrimary = Color(0xFF202B38)
val CaGasTextSecondary = Color(0xFF526378)
val CaGasBorderSubtle = Color(0xFFD9E3EE)
val CaGasPrimarySoft = Color(0xFFE8F2FB)
val CaGasSuccess = Color(0xFF16A34A)
val CaGasSuccessSoft = Color(0xFFDCFCE7)
val CaGasWarning = Color(0xFFE5A000)
val CaGasWarningSoft = Color(0xFFFEF3C7)
val CaGasError = Color(0xFFDC2626)
val CaGasErrorSoft = Color(0xFFFEE2E2)

// Official C&A GAS Corporate Palette Tokens (mapped cleanly to v9.7 Blue & White system)
val MidnightNavyBrand = CaGasDeepBlue
val RoyalBluePrimary = CaGasPrimaryBlue
val RoyalBlueRich = CaGasDeepBlue
val SkyBlueSecondary = Color(0xFF2B82C9)
val SkyBlueBright = Color(0xFF2B82C9)
val SkyBlueSoft = CaGasPrimarySoft
val SkyBlueOnSoft = CaGasDeepBlue
val PlatinumWhiteBg = CaGasLightBg
val IceBlueBg = CaGasLightBg
val IceBlueTint = Color(0xFFEEF4FA)
val IceBlueBorder = CaGasBorderSubtle

// Semantic Stock Status Tokens
val StatusAvailableGreen = CaGasSuccess
val StatusAvailableGreenSoft = CaGasSuccessSoft
val StatusNormalBlue = CaGasPrimaryBlue
val StatusNormalBlueSoft = CaGasPrimarySoft
val StatusLowOrange = CaGasWarning
val StatusLowOrangeSoft = CaGasWarningSoft
val StatusOutRed = CaGasError
val StatusOutRedSoft = CaGasErrorSoft
val StatusFastMovingPurple = Color(0xFF1769AA)
val StatusFastMovingPurpleSoft = CaGasPrimarySoft

// Clean Light Surface Tokens
val BrightSilverTop = CaGasLightBg
val BrightSkyBlueMid = CaGasLightBg
val BrightIceBottom = Color(0xFFEBF2F9)
val BrightSilverSurface = CaGasLightBg
val GlossyCardWhite = CaGasPureWhite
val GlossyCardBlueTint = CaGasLightBg
val ChromeBorderLight = CaGasBorderSubtle
val ChromeBorderHighlight = CaGasPureWhite

// High-Contrast Light-Background Text Tokens (WCAG AA/AAA)
val DeepNavyText = CaGasTextPrimary
val DarkCharcoalImportant = CaGasDeepBlue
val DarkSlateSecondary = CaGasTextSecondary
val DarkCharcoalSecondary = DarkSlateSecondary

// High-Contrast Semantic Tokens
val SuccessDarkGreen = CaGasSuccess
val WarningDarkOrange = CaGasWarning
val ErrorDarkRed = CaGasError
val ElectricBlueTextLight = CaGasPrimaryBlue

// Consistent Category Palette (Clean Blue-first Harmony)
val CategoryElectricBlue = CaGasPrimaryBlue
val CategoryMetallicOrange = CaGasWarning
val CategoryEmeraldGreen = CaGasSuccess
val CategoryVioletBlue = CaGasDeepBlue

// Preserved Dark Mode Tokens (Deep Blue anchored)
val CinematicMidnightBlack = Color(0xFF0B1F33)
val DeepSpaceNavy = CaGasDeepBlue
val SpaceGlassSurface = Color(0xFF133352)
val SpaceGlassElevated = Color(0xFF1A4268)
val SpaceGlassBorder = Color(0xFF2B5B8A)
val NeonElectricBlue = CaGasPrimaryBlue
val NeonCyanGlow = Color(0xFF4AA3DF)
val MoltenOrangeGlow = CaGasWarning
val MoltenOrangeCore = Color(0xFFF0B429)
val ChromeSilverHighlight = CaGasLightBg
val ChromeSilverMid = Color(0xFFCBD5E1)
val ChromeSilverShadow = Color(0xFF64748B)

val ObsidianMidnight = Color(0xFF0E2A47)
val ObsidianDeep = CaGasDeepBlue
val ObsidianSurface = Color(0xFF133352)
val ObsidianElevated = Color(0xFF1A4268)
val ObsidianBorder = Color(0xFF2B5B8A)
val ObsidianBorderSubtle = Color(0xFF1F4770)

val RoyalElectricBlue = CaGasPrimaryBlue
val RoyalBlueDeep = CaGasDeepBlue
val SignatureRoyalBackground = CaGasLightBg
val SignatureRoyalSurface = CaGasPureWhite
val SignatureRoyalElevated = CaGasLightBg
val SignatureRoyalBorder = CaGasBorderSubtle
val ElectricBlueBright = CaGasPrimaryBlue
val ElectricBlueGlow = Color(0xFF3A8FD1)
val ElectricBlueSoft = CaGasPrimarySoft
val ElectricBlueOnSoft = CaGasDeepBlue

val MetallicOrange = CaGasWarning
val MetallicOrangeBright = Color(0xFFF0B429)
val MetallicOrangeGold = CaGasWarning
val MetallicOrangeSoft = CaGasWarningSoft
val MetallicOrangeOnSoft = Color(0xFF784B00)

val ArcticWhite = CaGasPureWhite
val PureWhite = CaGasPureWhite
val ArcticSurfaceSubtle = CaGasLightBg

val PlatinumSilver = Color(0xFFE2EAF2)
val PlatinumOutline = CaGasBorderSubtle
val PlatinumMuted = Color(0xFFCBD5E1)
val PlatinumDark = Color(0xFF334155)

// Semantic & Preserved Corporate Tokens
val BrandGreenPrimary = CaGasSuccess
val BrandGreenDark = CaGasDeepBlue
val BrandGreenLight = Color(0xFF22C55E)
val BrandGreenContainer = CaGasSuccessSoft
val BrandGreenOnContainer = Color(0xFF0F5132)

val BrandRedSecondary = CaGasError
val BrandRedBright = Color(0xFFEF4444)
val BrandRedContainer = CaGasErrorSoft
val BrandRedOnContainer = Color(0xFF7F1D1D)

val SlateTertiary = CaGasTextSecondary
val SlateContainer = Color(0xFFE5EDF5)
val SlateOnContainer = CaGasTextPrimary

val AmberWarning = CaGasWarning
val AmberContainer = CaGasWarningSoft
val AmberOnContainer = Color(0xFF784B00)

val LightBackground = CaGasLightBg
val LightSurface = CaGasPureWhite
val LightSurfaceVariant = CaGasLightBg
val LightOutline = CaGasBorderSubtle
val LightOutlineVariant = Color(0xFFD9E3EE)
val TextPrimaryLight = CaGasTextPrimary
val TextSecondaryLight = CaGasTextSecondary

// Dark Theme Tokens
val DarkGreenPrimary = Color(0xFF4AA3DF)
val DarkGreenOnPrimary = CaGasPureWhite
val DarkGreenContainer = Color(0xFF133352)
val DarkGreenOnContainer = Color(0xFFE8F2FB)

val DarkRedSecondary = Color(0xFFFF6B6B)
val DarkRedOnSecondary = Color(0xFF450A0A)
val DarkRedContainer = Color(0xFF5C1722)
val DarkRedOnContainer = Color(0xFFFECACA)

val DarkBackground = ObsidianMidnight
val DarkSurface = ObsidianSurface
val DarkSurfaceVariant = ObsidianElevated
val DarkOutline = ObsidianBorder
val DarkOutlineVariant = ObsidianBorderSubtle
val DarkHeaderStart = CaGasDeepBlue
val DarkHeaderEnd = CaGasPrimaryBlue
val TextPrimaryDark = CaGasPureWhite
val TextSecondaryDark = Color(0xFFE2E8F0)

// Secondary Theme Presets (kept compatible)
val TealPrimary = Color(0xFF0D9488)
val TealContainer = Color(0xFFCCFBF1)
val TealOnContainer = Color(0xFF042F2E)
val TealSecondary = CaGasPrimaryBlue
val TealSecondaryContainer = CaGasPrimarySoft
val TealSecondaryOnContainer = CaGasDeepBlue
val TealBackground = Color(0xFFF0FDFA)
val TealSurfaceVariant = Color(0xFFE0F7F4)

val FlamePrimary = CaGasWarning
val FlameContainer = CaGasWarningSoft
val FlameOnContainer = Color(0xFF784B00)
val FlameSecondary = CaGasPrimaryBlue
val FlameSecondaryContainer = CaGasPrimarySoft
val FlameSecondaryOnContainer = CaGasDeepBlue
val FlameBackground = Color(0xFFFFFAF5)
val FlameSurfaceVariant = Color(0xFFFFF3DC)
