package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Warm Terracotta & Rose-Parchment Palette inspired by Google Keep Material You
val TerracottaPrimary = Color(0xFFC63E2A)
val TerracottaOnPrimary = Color(0xFFFFFFFF)
val TerracottaPrimaryContainer = Color(0xFFFFDAD4)
val TerracottaOnPrimaryContainer = Color(0xFF410000)

val WarmSandSecondary = Color(0xFF775751)
val WarmSandOnSecondary = Color(0xFFFFFFFF)
val WarmSandSecondaryContainer = Color(0xFFFFDAD4)
val WarmSandOnSecondaryContainer = Color(0xFF2C1511)

val AmberTertiary = Color(0xFF8C5D00)
val AmberOnTertiary = Color(0xFFFFFFFF)
val AmberTertiaryContainer = Color(0xFFFFDFAA)
val AmberOnTertiaryContainer = Color(0xFF2D1B00)

val RoseBackgroundLight = Color(0xFFFFF8F6)
val RoseSurfaceLight = Color(0xFFFFF8F6)
val RoseSurfaceVariantLight = Color(0xFFF5DDD9)
val RoseSurfaceContainerLowLight = Color(0xFFFFF0ED)
val RoseSurfaceContainerLight = Color(0xFFFCEAE6)
val RoseSurfaceContainerHighLight = Color(0xFFF6E4E0)
val RoseOutlineLight = Color(0xFF857370)
val RoseOutlineVariantLight = Color(0xFFD8C2BE)
val InkOnSurfaceLight = Color(0xFF231918)
val InkOnSurfaceVariantLight = Color(0xFF534340)

// Dark Theme Tokens
val TerracottaPrimaryDark = Color(0xFFFFB4A7)
val TerracottaOnPrimaryDark = Color(0xFF690200)
val TerracottaPrimaryContainerDark = Color(0xFF930D00)
val TerracottaOnPrimaryContainerDark = Color(0xFFFFDAD4)

val WarmSandSecondaryDark = Color(0xFFE7BDB6)
val WarmSandOnSecondaryDark = Color(0xFF442925)
val WarmSandSecondaryContainerDark = Color(0xFF5D3F3A)
val WarmSandOnSecondaryContainerDark = Color(0xFFFFDAD4)

val AmberTertiaryDark = Color(0xFFF9C055)
val AmberOnTertiaryDark = Color(0xFF4A2E00)
val AmberTertiaryContainerDark = Color(0xFF6A4400)
val AmberOnTertiaryContainerDark = Color(0xFFFFDFAA)

val EspressoBackgroundDark = Color(0xFF1A1110)
val EspressoSurfaceDark = Color(0xFF1A1110)
val EspressoSurfaceVariantDark = Color(0xFF534340)
val EspressoSurfaceContainerLowDark = Color(0xFF231918)
val EspressoSurfaceContainerDark = Color(0xFF271D1C)
val EspressoSurfaceContainerHighDark = Color(0xFF322826)
val EspressoOutlineDark = Color(0xFFA08C89)
val EspressoOutlineVariantDark = Color(0xFF534340)
val CreamOnSurfaceDark = Color(0xFFF1DFDC)
val CreamOnSurfaceVariantDark = Color(0xFFD8C2BE)

// Semantic Status Colors
val VaultEncryptedGreen = Color(0xFF1E7E4E)
val VaultEncryptedGreenDark = Color(0xFF7AD9A3)
val SyncPulseAmber = Color(0xFFC47F00)

// Note Card Pastel Palette (Light & Dark variants)
data class NoteColorOption(
    val index: Int,
    val name: String,
    val lightBg: Color,
    val darkBg: Color
)

val NoteCardColors = listOf(
    NoteColorOption(0, "Default", Color(0xFFFFF8F6), Color(0xFF231918)),
    NoteColorOption(1, "Koral", Color(0xFFFDE2DC), Color(0xFF5C2B25)),
    NoteColorOption(2, "Persik", Color(0xFFFDEBD0), Color(0xFF5A3B1E)),
    NoteColorOption(3, "Pasir", Color(0xFFFCF6CE), Color(0xFF4E471E)),
    NoteColorOption(4, "Mint", Color(0xFFDCF2DF), Color(0xFF214229)),
    NoteColorOption(5, "Sage", Color(0xFFD6EFEF), Color(0xFF1C3F41)),
    NoteColorOption(6, "Langit", Color(0xFFDCEBF9), Color(0xFF1E374F)),
    NoteColorOption(7, "Lavender", Color(0xFFEBE1FA), Color(0xFF392B52)),
    NoteColorOption(8, "Mawar", Color(0xFFFBE0EE), Color(0xFF54273D)),
    NoteColorOption(9, "Batu", Color(0xFFEBE4E1), Color(0xFF3A3230))
)
