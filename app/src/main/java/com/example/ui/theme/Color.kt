package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ==========================================
// WA Lead Saver - Light Identity Palette
// ==========================================

// Core surfaces
val ColorScreenBackground = Color(0xFFF3F6FA)
val ColorHeaderStart = Color(0xFF0F2D22)
val ColorHeaderEnd = Color(0xFF0A1D16)
val ColorCardBackground = Color(0xFFFFFFFF)
val ColorCardBorder = Color(0xFFD9E3EB)

// 2. Typography
val ColorTextPrimary = Color(0xFF122942)
val ColorTextSecondary = Color(0xFF485F73)
val ColorTextMuted = Color(0xFF536A7C)
val ColorTextSubtle = Color(0xFF586F7E)

// Brand
val ColorBrandGreen = Color(0xFF00766B)
val ColorBrandGreenDark = Color(0xFF07594F)
val ColorBrandGreenTranslucent = Color(0x2400766B)
val ColorBrandGreenGlow = Color(0x2800766B)
val ColorNotificationGlowSubtle = Color(0x0F00766B)

// 4. Accent & Neutral Tints
val ColorAccentBlue = Color(0xFF245DAB)
val ColorAccentBlueTranslucent = Color(0x245A8CE6)

val ColorAlertAmber = Color(0xFF905600)
val ColorAlertAmberTranslucent = Color(0x24905600)

val ColorDangerRed = Color(0xFFBA3347)
val ColorDangerRedTranslucent = Color(0x24BA3347)

// 5. Gradients
val HeaderGradient = Brush.verticalGradient(
    colors = listOf(ColorHeaderStart, ColorHeaderEnd)
)

val BrandGreenGradient = Brush.horizontalGradient(
    colors = listOf(ColorBrandGreenDark, ColorBrandGreen)
)

val AccuracyProgressGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF07594F), Color(0xFF00766B))
)

val BrandGreenGradientVertical = Brush.verticalGradient(
    colors = listOf(ColorBrandGreenDark, ColorBrandGreen)
)

// ==========================================
// Compatibility Aliases for Existing Components
// ==========================================
val CrmHeader = ColorHeaderStart
val CrmActiveEmerald = ColorBrandGreen
val CrmBackground = ColorScreenBackground
val CrmCardSurface = ColorCardBackground
val CrmCardElevated = ColorCardBackground
val CrmTextPrimary = ColorTextPrimary
val CrmTextSecondary = ColorTextSecondary
val CrmBorder = ColorCardBorder
val CrmBorderSubtle = ColorCardBorder
val CrmPaleEmerald = ColorBrandGreenTranslucent
val CrmPaleBlue = ColorAccentBlueTranslucent
val CrmPaleAmber = ColorAlertAmberTranslucent
val CrmPaleRed = ColorDangerRedTranslucent

val CrmPrimary = ColorBrandGreen
val CrmPrimaryGlow = ColorBrandGreenTranslucent
val CrmSelectedNavBg = ColorBrandGreenTranslucent
val CrmTextMuted = ColorTextMuted
val CrmSuccess = ColorBrandGreen
val CrmSuccessBg = ColorBrandGreenTranslucent
val CrmWarning = ColorAlertAmber
val CrmWarningBg = ColorAlertAmberTranslucent
val CrmDanger = ColorDangerRed
val CrmDangerBg = ColorDangerRedTranslucent
val CrmDangerCardBg = ColorCardBackground
val CrmDangerBorder = ColorDangerRed
val CrmInfoBlue = ColorAccentBlue
val CrmInfoBlueBg = ColorAccentBlueTranslucent
val CrmPurple = ColorAccentBlue
val CrmPurpleBg = ColorAccentBlueTranslucent
val CrmSlate = ColorTextSecondary
val CrmSlateBg = ColorCardBackground

val DashboardContentBg = ColorScreenBackground
val DashboardHeaderBg = ColorHeaderStart
val DashboardButtonPrimary = ColorBrandGreen
val DashboardSuccess = ColorBrandGreen
val DashboardWarning = ColorAlertAmber
val DashboardTextPrimary = ColorTextPrimary
val DashboardTextSecondary = ColorTextSecondary
val DashboardCardBg = ColorCardBackground
val DashboardCardBorder = ColorCardBorder
val DashboardLightGreenBg = ColorBrandGreenTranslucent
val DashboardLightGreenBorder = ColorCardBorder
val DashboardLightRedBg = ColorDangerRedTranslucent
val DashboardLightRedBorder = ColorDangerRed
val DashboardDanger = ColorDangerRed

val DarkEmeraldBg = ColorScreenBackground
val DarkEmeraldSurface = ColorCardBackground
val DarkEmeraldElevated = ColorCardBackground
val DarkEmeraldBorder = ColorCardBorder
val DarkEmeraldBorderLight = ColorCardBorder
val DarkEmeraldHeader = ColorHeaderStart

val WhatsAppGreen = ColorBrandGreen
val WhatsAppGreenLight = ColorBrandGreen
val WhatsAppGreenGlow = ColorBrandGreenTranslucent
val WhatsAppTeal = ColorBrandGreenDark
val WhatsAppDarkTeal = ColorHeaderStart
val WhatsAppTealAccent = ColorBrandGreen

val TextLightPrimary = ColorTextPrimary
val TextLightSecondary = ColorTextSecondary
val TextLightMuted = ColorTextMuted
val TextEmeraldAccent = ColorBrandGreen

val StatusActiveGreen = ColorBrandGreen
val StatusActiveDot = ColorBrandGreen
val StatusWarningAmber = ColorAlertAmber
val StatusWarningAmberBg = ColorAlertAmberTranslucent
val RemoveRed = ColorDangerRed
val RemoveRedLight = ColorDangerRedTranslucent
val RemoveRedDark = ColorDangerRed
val InfoBlue = ColorAccentBlue
val InfoBlueBg = ColorAccentBlueTranslucent
val PurpleAccent = ColorAccentBlue
val PurpleAccentBg = ColorAccentBlueTranslucent

val DarkTealHeader = ColorHeaderStart
val DarkTealHeaderDarker = ColorHeaderEnd
val WhatsAppTealLight = ColorBrandGreen
val AppBackground = ColorScreenBackground
val CardBackground = ColorCardBackground
val CardBorder = ColorCardBorder
val TextPrimary = ColorTextPrimary
val TextSecondary = ColorTextSecondary
val TextMuted = ColorTextMuted
val StatusInactiveGray = ColorTextMuted
