package com.gabai.presentation.theme

import androidx.compose.ui.graphics.Color

// GabAI Brand Colors -- sampled straight from the logo (logo_gabai.png): the
// speech-bubble gradient runs Periwinkle -> Ocean -> Teal -> Mint, and the
// robot's face is Navy. gabai-web and gabai-console use the same values in
// their globals.css, so change all three together.
//
// CrisisRed is a deliberately separate, unchanged semantic color for SEVERE
// escalation badges, error states, and the Emergency Support banner -- it must
// never be swapped for a decorative accent, so urgency signaling stays distinct
// from the brand palette. WarningAmber is likewise semantic ("pending", "needs
// attention") and never a brand color.
val Periwinkle = Color(0xFF5E7EC6)
val Ocean = Color(0xFF3899BC)
val Teal = Color(0xFF13B0AE)
val Mint = Color(0xFF7AC3A2)
val Navy = Color(0xFF212F4A)

val CrisisRed = Color(0xFFEF4444)
val WarningAmber = Color(0xFFF4B740)

// Solid fills for the dashboard/wellness/history tiles, which carry white
// icons and text. Each is a deepened logo color that keeps >= 4.5:1 against
// white, and they work unchanged on both the light and dark backgrounds.
val TileTeal = Color(0xFF0B7A78)
val TilePeriwinkle = Color(0xFF4A68B0)
val TileMint = Color(0xFF2F7F62)
val TileOcean = Color(0xFF26759A)

// Dashboard bento: every quick-action card is a soft tint with dark text and
// a solid icon badge, so the cards read as one calm set instead of competing
// color blocks.

val LightTintTeal = Color(0xFFE0F4F3)
val LightTintPeriwinkle = Color(0xFFE6ECF9)
val LightTintMint = Color(0xFFE2F3EA)
val LightTintOcean = Color(0xFFE0EFF6)

val DarkTintTeal = Color(0xFF12353C)
val DarkTintPeriwinkle = Color(0xFF1E2A4D)
val DarkTintMint = Color(0xFF163A30)
val DarkTintOcean = Color(0xFF14324A)
val DarkBadgeOcean = Color(0xFF7CC4E0)

// The menu (dashboard) cards keep the app's original palette: solid
// green/indigo/pink/coral cards with white content, as before the theme moved
// to the logo's colors. Menu cards only -- the rest of the app uses the logo
// palette above.
val MenuGreen = Color(0xFF3CB878)
val MenuIndigo = Color(0xFF5C6EDB)
val MenuPink = Color(0xFFF0568C)
val MenuCoral = Color(0xFFED9455)

// Dark mode: the same four colors as deep, muted card fills (bright fills
// glow on a navy background), each with a bright icon badge and a thin border
// in that badge color so every card keeps its color identity.
val DarkMenuGreenFill = Color(0xFF163B2C)
val DarkMenuIndigoFill = Color(0xFF1F2752)
val DarkMenuPinkFill = Color(0xFF43182C)
val DarkMenuCoralFill = Color(0xFF3D2618)

val DarkMenuGreenBadge = Color(0xFF6FD9A3)
val DarkMenuIndigoBadge = Color(0xFF9AA4EE)
val DarkMenuPinkBadge = Color(0xFFF48CB0)
val DarkMenuCoralBadge = Color(0xFFF2A770)

// Dark icon on each bright badge.
val DarkMenuGreenOnBadge = Color(0xFF0D3D25)
val DarkMenuIndigoOnBadge = Color(0xFF23285F)
val DarkMenuPinkOnBadge = Color(0xFF4A1027)
val DarkMenuCoralOnBadge = Color(0xFF4A2A0F)

val DarkMenuTitle = Color(0xFFF8FAFC)
val DarkMenuSubtitle = Color(0xFFE2E8F0)

// Emergency Support card: a warm red tint with a red border and a solid red
// icon badge, so it reads as urgent at a glance without shouting.
val LightEmergencyContainer = Color(0xFFFDE7E4)
val LightEmergencyBorder = Color(0xFFF3A9A1)
val LightEmergencyBadge = Color(0xFFDC2626)
val DarkEmergencyContainer = Color(0xFF3A1518)
val DarkEmergencyBorder = Color(0xFF7F1D1D)
val DarkEmergencyBadge = Color(0xFFEF4444)

// Light Theme Colors
// Primary is a deepened logo teal rather than the logo teal itself: M3 uses
// primary as a text color too (TextButtons such as "Listen", links, focused
// field labels), and the logo teal is only 2.7:1 on white. This one is 5.2:1
// on white and carries white content at the same ratio.
val LightPrimary = Color(0xFF0B7A78)
val LightOnPrimary = Color.White
val LightPrimaryContainer = Color(0xFFD3F1EF)
val LightOnPrimaryContainer = Color(0xFF0B4F4E)

val LightSecondary = Color(0xFF4A68B0)
val LightOnSecondary = Color.White
val LightSecondaryContainer = Color(0xFFE1E8F7)
val LightOnSecondaryContainer = Color(0xFF23366B)

val LightTertiary = Mint
val LightOnTertiary = Navy
val LightTertiaryContainer = Color(0xFFDDF2E8)
val LightOnTertiaryContainer = Color(0xFF1D5A44)

val LightBackground = Color.White
val LightOnBackground = Navy
val LightSurface = Color.White
val LightOnSurface = Navy
val LightSurfaceVariant = Color(0xFFF1F6F8)
val LightOnSurfaceVariant = Color(0xFF5B6B85)

val LightError = CrisisRed
val LightOnError = Color.White
val LightErrorContainer = Color(0xFFFEE2E2)
val LightOnErrorContainer = Color(0xFF7F1D1D)

val LightOutline = Color(0xFFDCE5EC)

// Dark Theme Colors -- grounded in the robot face's navy rather than black.
val DarkPrimary = Color(0xFF3CC9C4)
val DarkOnPrimary = Color(0xFF0F1726)
val DarkPrimaryContainer = Color(0xFF0E5856)
val DarkOnPrimaryContainer = Color(0xFFC6F0EE)

val DarkSecondary = Color(0xFF9DB2EC)
val DarkOnSecondary = Color(0xFF0F1726)
val DarkSecondaryContainer = Color(0xFF2D3F70)
val DarkOnSecondaryContainer = Color(0xFFE1E8F7)

val DarkTertiary = Color(0xFF8FD6B6)
val DarkOnTertiary = Color(0xFF0F1726)
val DarkTertiaryContainer = Color(0xFF1D5A44)
val DarkOnTertiaryContainer = Color(0xFFDDF2E8)

val DarkBackground = Color(0xFF0F1726)
val DarkOnBackground = Color(0xFFE6EDF5)
val DarkSurface = Color(0xFF172135)
val DarkOnSurface = Color(0xFFE6EDF5)
val DarkSurfaceVariant = Color(0xFF212D45)
val DarkOnSurfaceVariant = Color(0xFFA3B1C6)

val DarkError = Color(0xFFF87171)
val DarkOnError = Color(0xFF7F1D1D)
val DarkErrorContainer = Color(0xFF7F1D1D)
val DarkOnErrorContainer = Color(0xFFFEE2E2)

val DarkOutline = Color(0xFF2E3B55)
