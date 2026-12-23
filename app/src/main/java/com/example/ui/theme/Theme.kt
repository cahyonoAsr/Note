package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 12 curated Material 3 color palettes: default Terakota, 10 rich themes, + Pure Black AMOLED.
 */
enum class AppColorTheme(
    val id: Int,
    val label: String,
    val subtitle: String,
    val previewSwatch: Color,
    val previewAccent: Color
) {
    TERRACOTTA(0, "Terakota", "Hangat & Klasik", Color(0xFFC63E2A), Color(0xFFFFDAD4)),
    AMOLED_BLACK(11, "Layar Hitam AMOLED", "Hitam Pekat Hemat Daya", Color(0xFF000000), Color(0xFF7FD4FF)),
    OCEAN(1, "Samudra", "Biru Es & Jernih", Color(0xFF0B61A4), Color(0xFFD2E4FF)),
    EMERALD(2, "Zamrud", "Hijau Alam & Tenang", Color(0xFF146C43), Color(0xFFC4F1D8)),
    AMETHYST(3, "Amethyst", "Ungu Elegan & Modern", Color(0xFF6B3FA0), Color(0xFFEBD9FF)),
    SUNSET_AMBER(4, "Amber Senja", "Emas & Perunggu", Color(0xFFB25E00), Color(0xFFFFDFB8)),
    OBSIDIAN(5, "Obsidian", "Monokrom Minimalis", Color(0xFF2B2F36), Color(0xFFE2E6EC)),
    SAKURA(6, "Sakura", "Merah Muda Lembut", Color(0xFFB83B6E), Color(0xFFFFD8E7)),
    CORAL(7, "Koral Senja", "Koral Cerah & Hangat", Color(0xFFD14B36), Color(0xFFFFDBD3)),
    INDIGO_NIGHT(8, "Indigo Malam", "Biru Indigo Modern", Color(0xFF3949AB), Color(0xFFDCE1FF)),
    TROPICAL_TEAL(9, "Teal Tropis", "Toska Segar & Bersih", Color(0xFF00796B), Color(0xFFB2F0E8)),
    WARM_OLIVE(10, "Zaitun Hangat", "Hijau Sage Natural", Color(0xFF556B2F), Color(0xFFDCF0BA));

    companion object {
        fun fromId(id: Int): AppColorTheme = entries.firstOrNull { it.id == id } ?: TERRACOTTA
    }
}

private val TerracottaLightScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = TerracottaOnPrimary,
    primaryContainer = TerracottaPrimaryContainer,
    onPrimaryContainer = TerracottaOnPrimaryContainer,
    secondary = WarmSandSecondary,
    onSecondary = WarmSandOnSecondary,
    secondaryContainer = WarmSandSecondaryContainer,
    onSecondaryContainer = WarmSandOnSecondaryContainer,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = AmberOnTertiaryContainer,
    background = RoseBackgroundLight,
    onBackground = InkOnSurfaceLight,
    surface = RoseSurfaceLight,
    onSurface = InkOnSurfaceLight,
    surfaceVariant = RoseSurfaceVariantLight,
    onSurfaceVariant = InkOnSurfaceVariantLight,
    surfaceContainerLow = RoseSurfaceContainerLowLight,
    surfaceContainer = RoseSurfaceContainerLight,
    surfaceContainerHigh = RoseSurfaceContainerHighLight,
    outline = RoseOutlineLight,
    outlineVariant = RoseOutlineVariantLight
)

private val TerracottaDarkScheme = darkColorScheme(
    primary = TerracottaPrimaryDark,
    onPrimary = TerracottaOnPrimaryDark,
    primaryContainer = TerracottaPrimaryContainerDark,
    onPrimaryContainer = TerracottaOnPrimaryContainerDark,
    secondary = WarmSandSecondaryDark,
    onSecondary = WarmSandOnSecondaryDark,
    secondaryContainer = WarmSandSecondaryContainerDark,
    onSecondaryContainer = WarmSandOnSecondaryContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = AmberOnTertiaryDark,
    tertiaryContainer = AmberTertiaryContainerDark,
    onTertiaryContainer = AmberOnTertiaryContainerDark,
    background = EspressoBackgroundDark,
    onBackground = CreamOnSurfaceDark,
    surface = EspressoSurfaceDark,
    onSurface = CreamOnSurfaceDark,
    surfaceVariant = EspressoSurfaceVariantDark,
    onSurfaceVariant = CreamOnSurfaceVariantDark,
    surfaceContainerLow = EspressoSurfaceContainerLowDark,
    surfaceContainer = EspressoSurfaceContainerDark,
    surfaceContainerHigh = EspressoSurfaceContainerHighDark,
    outline = EspressoOutlineDark,
    outlineVariant = EspressoOutlineVariantDark
)

private val OceanLightScheme = lightColorScheme(
    primary = Color(0xFF0B61A4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2E4FF),
    onPrimaryContainer = Color(0xFF001C37),
    secondary = Color(0xFF4F6076),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3E4FF),
    onSecondaryContainer = Color(0xFF0C1D30),
    tertiary = Color(0xFF006B6B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF9DF2F0),
    onTertiaryContainer = Color(0xFF002020),
    background = Color(0xFFF6FAFF),
    onBackground = Color(0xFF141C24),
    surface = Color(0xFFF6FAFF),
    onSurface = Color(0xFF141C24),
    surfaceVariant = Color(0xFFDCE5F2),
    onSurfaceVariant = Color(0xFF404A57),
    surfaceContainerLow = Color(0xFFEDF4FD),
    surfaceContainer = Color(0xFFE6EFFA),
    surfaceContainerHigh = Color(0xFFDDE8F6),
    outline = Color(0xFF707C8B),
    outlineVariant = Color(0xFFC1CEE0)
)

private val OceanDarkScheme = darkColorScheme(
    primary = Color(0xFFA0C9FF),
    onPrimary = Color(0xFF00325A),
    primaryContainer = Color(0xFF00497F),
    onPrimaryContainer = Color(0xFFD2E4FF),
    secondary = Color(0xFFB7C8E1),
    onSecondary = Color(0xFF213246),
    secondaryContainer = Color(0xFF38485E),
    onSecondaryContainer = Color(0xFFD3E4FF),
    tertiary = Color(0xFF76D8D6),
    onTertiary = Color(0xFF003737),
    tertiaryContainer = Color(0xFF005050),
    onTertiaryContainer = Color(0xFF9DF2F0),
    background = Color(0xFF0E151E),
    onBackground = Color(0xFFDFE8F3),
    surface = Color(0xFF0E151E),
    onSurface = Color(0xFFDFE8F3),
    surfaceVariant = Color(0xFF3D4856),
    onSurfaceVariant = Color(0xFFC1CEE0),
    surfaceContainerLow = Color(0xFF151E29),
    surfaceContainer = Color(0xFF1A2431),
    surfaceContainerHigh = Color(0xFF232F3F),
    outline = Color(0xFF8B97A7),
    outlineVariant = Color(0xFF3D4856)
)

private val EmeraldLightScheme = lightColorScheme(
    primary = Color(0xFF146C43),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC4F1D8),
    onPrimaryContainer = Color(0xFF002111),
    secondary = Color(0xFF4C6355),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFE9D7),
    onSecondaryContainer = Color(0xFF092014),
    tertiary = Color(0xFF2A6577),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBEEBFF),
    onTertiaryContainer = Color(0xFF001F28),
    background = Color(0xFFF5FBF7),
    onBackground = Color(0xFF141E18),
    surface = Color(0xFFF5FBF7),
    onSurface = Color(0xFF141E18),
    surfaceVariant = Color(0xFFD9EAE0),
    onSurfaceVariant = Color(0xFF3F4E45),
    surfaceContainerLow = Color(0xFFECF6F0),
    surfaceContainer = Color(0xFFE5F1EA),
    surfaceContainerHigh = Color(0xFFDCEBE2),
    outline = Color(0xFF6F7F75),
    outlineVariant = Color(0xFFBDD1C5)
)

private val EmeraldDarkScheme = darkColorScheme(
    primary = Color(0xFF8CD9AE),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF005230),
    onPrimaryContainer = Color(0xFFC4F1D8),
    secondary = Color(0xFFB3CDBB),
    onSecondary = Color(0xFF1E3528),
    secondaryContainer = Color(0xFF354B3E),
    onSecondaryContainer = Color(0xFFCFE9D7),
    tertiary = Color(0xFF9ACFE3),
    onTertiary = Color(0xFF003543),
    tertiaryContainer = Color(0xFF0C4D5F),
    onTertiaryContainer = Color(0xFFBEEBFF),
    background = Color(0xFF0E1712),
    onBackground = Color(0xFFDDEBE2),
    surface = Color(0xFF0E1712),
    onSurface = Color(0xFFDDEBE2),
    surfaceVariant = Color(0xFF3C4C42),
    onSurfaceVariant = Color(0xFFBDD1C5),
    surfaceContainerLow = Color(0xFF152019),
    surfaceContainer = Color(0xFF1A261F),
    surfaceContainerHigh = Color(0xFF233229),
    outline = Color(0xFF88998E),
    outlineVariant = Color(0xFF3C4C42)
)

private val AmethystLightScheme = lightColorScheme(
    primary = Color(0xFF6B3FA0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEBD9FF),
    onPrimaryContainer = Color(0xFF25005A),
    secondary = Color(0xFF625672),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8DBF9),
    onSecondaryContainer = Color(0xFF1E142C),
    tertiary = Color(0xFF8C4669),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E8),
    onTertiaryContainer = Color(0xFF390723),
    background = Color(0xFFFAF7FF),
    onBackground = Color(0xFF1C1822),
    surface = Color(0xFFFAF7FF),
    onSurface = Color(0xFF1C1822),
    surfaceVariant = Color(0xFFE6DDF1),
    onSurfaceVariant = Color(0xFF494352),
    surfaceContainerLow = Color(0xFFF4EEFC),
    surfaceContainer = Color(0xFFEEE6F8),
    surfaceContainerHigh = Color(0xFFE6DCF3),
    outline = Color(0xFF7A7384),
    outlineVariant = Color(0xFFCBC1D9)
)

private val AmethystDarkScheme = darkColorScheme(
    primary = Color(0xFFD3B6FF),
    onPrimary = Color(0xFF3C1270),
    primaryContainer = Color(0xFF532888),
    onPrimaryContainer = Color(0xFFEBD9FF),
    secondary = Color(0xFFCCC0DD),
    onSecondary = Color(0xFF332942),
    secondaryContainer = Color(0xFF4A3F5A),
    onSecondaryContainer = Color(0xFFE8DBF9),
    tertiary = Color(0xFFFFB0D2),
    onTertiary = Color(0xFF551A39),
    tertiaryContainer = Color(0xFF703051),
    onTertiaryContainer = Color(0xFFFFD8E8),
    background = Color(0xFF14111B),
    onBackground = Color(0xFFE8E1F0),
    surface = Color(0xFF14111B),
    onSurface = Color(0xFFE8E1F0),
    surfaceVariant = Color(0xFF474152),
    onSurfaceVariant = Color(0xFFCBC1D9),
    surfaceContainerLow = Color(0xFF1C1824),
    surfaceContainer = Color(0xFF221D2B),
    surfaceContainerHigh = Color(0xFF2C2637),
    outline = Color(0xFF948CA1),
    outlineVariant = Color(0xFF474152)
)

private val SunsetAmberLightScheme = lightColorScheme(
    primary = Color(0xFFB25E00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDFB8),
    onPrimaryContainer = Color(0xFF381A00),
    secondary = Color(0xFF745943),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDEC2),
    onSecondaryContainer = Color(0xFF2A1807),
    tertiary = Color(0xFF5A6331),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDEE8AA),
    onTertiaryContainer = Color(0xFF181E00),
    background = Color(0xFFFFF9F2),
    onBackground = Color(0xFF211A14),
    surface = Color(0xFFFFF9F2),
    onSurface = Color(0xFF211A14),
    surfaceVariant = Color(0xFFF3E2D2),
    onSurfaceVariant = Color(0xFF524438),
    surfaceContainerLow = Color(0xFFFEF2E6),
    surfaceContainer = Color(0xFFF9EADD),
    surfaceContainerHigh = Color(0xFFF3E2D4),
    outline = Color(0xFF847466),
    outlineVariant = Color(0xFFD6C3B3)
)

private val SunsetAmberDarkScheme = darkColorScheme(
    primary = Color(0xFFFFBA68),
    onPrimary = Color(0xFF5C2E00),
    primaryContainer = Color(0xFF834400),
    onPrimaryContainer = Color(0xFFFFDFB8),
    secondary = Color(0xFFE3C0A4),
    onSecondary = Color(0xFF422C19),
    secondaryContainer = Color(0xFF5B422D),
    onSecondaryContainer = Color(0xFFFFDEC2),
    tertiary = Color(0xFFC2CC90),
    onTertiary = Color(0xFF2C3408),
    tertiaryContainer = Color(0xFF424B1C),
    onTertiaryContainer = Color(0xFFDEE8AA),
    background = Color(0xFF19130E),
    onBackground = Color(0xFFF0E3D7),
    surface = Color(0xFF19130E),
    onSurface = Color(0xFFF0E3D7),
    surfaceVariant = Color(0xFF504338),
    onSurfaceVariant = Color(0xFFD6C3B3),
    surfaceContainerLow = Color(0xFF211A14),
    surfaceContainer = Color(0xFF272019),
    surfaceContainerHigh = Color(0xFF332A22),
    outline = Color(0xFF9F8E7F),
    outlineVariant = Color(0xFF504338)
)

private val ObsidianLightScheme = lightColorScheme(
    primary = Color(0xFF2B2F36),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2E6EC),
    onPrimaryContainer = Color(0xFF12151A),
    secondary = Color(0xFF535963),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE2EA),
    onSecondaryContainer = Color(0xFF161A20),
    tertiary = Color(0xFF3B6075),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDE7F8),
    onTertiaryContainer = Color(0xFF0A202D),
    background = Color(0xFFF8F9FA),
    onBackground = Color(0xFF16181C),
    surface = Color(0xFFF8F9FA),
    onSurface = Color(0xFF16181C),
    surfaceVariant = Color(0xFFE2E5EA),
    onSurfaceVariant = Color(0xFF464B53),
    surfaceContainerLow = Color(0xFFF1F3F5),
    surfaceContainer = Color(0xFFEBEEF1),
    surfaceContainerHigh = Color(0xFFE3E6EB),
    outline = Color(0xFF767C85),
    outlineVariant = Color(0xFFC6CCD4)
)

private val ObsidianDarkScheme = darkColorScheme(
    primary = Color(0xFFD2D8E0),
    onPrimary = Color(0xFF1A1E24),
    primaryContainer = Color(0xFF383E47),
    onPrimaryContainer = Color(0xFFECEFF4),
    secondary = Color(0xFFB8C0CC),
    onSecondary = Color(0xFF252A32),
    secondaryContainer = Color(0xFF3B414B),
    onSecondaryContainer = Color(0xFFDDE2EA),
    tertiary = Color(0xFF9ECBE4),
    onTertiary = Color(0xFF0B3548),
    tertiaryContainer = Color(0xFF224B60),
    onTertiaryContainer = Color(0xFFCDE7F8),
    background = Color(0xFF0C0D10),
    onBackground = Color(0xFFE6E8EC),
    surface = Color(0xFF0C0D10),
    onSurface = Color(0xFFE6E8EC),
    surfaceVariant = Color(0xFF3B4048),
    onSurfaceVariant = Color(0xFFC2C7D0),
    surfaceContainerLow = Color(0xFF14161B),
    surfaceContainer = Color(0xFF1A1D23),
    surfaceContainerHigh = Color(0xFF242830),
    outline = Color(0xFF8B919C),
    outlineVariant = Color(0xFF3B4048)
)

private val SakuraLightScheme = lightColorScheme(
    primary = Color(0xFFB83B6E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD8E7),
    onPrimaryContainer = Color(0xFF3E001E),
    secondary = Color(0xFF745662),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9E5),
    onSecondaryContainer = Color(0xFF2B151E),
    tertiary = Color(0xFF7C5635),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC1),
    onTertiaryContainer = Color(0xFF2E1500),
    background = Color(0xFFFFF8FA),
    onBackground = Color(0xFF22191C),
    surface = Color(0xFFFFF8FA),
    onSurface = Color(0xFF22191C),
    surfaceVariant = Color(0xFFF3DDE4),
    onSurfaceVariant = Color(0xFF524348),
    surfaceContainerLow = Color(0xFFFDF0F4),
    surfaceContainer = Color(0xFFF8E8EE),
    surfaceContainerHigh = Color(0xFFF2E0E7),
    outline = Color(0xFF847378),
    outlineVariant = Color(0xFFD7C2C8)
)

private val SakuraDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB0CE),
    onPrimary = Color(0xFF640A36),
    primaryContainer = Color(0xFF8C2453),
    onPrimaryContainer = Color(0xFFFFD8E7),
    secondary = Color(0xFFE3BDCB),
    onSecondary = Color(0xFF422933),
    secondaryContainer = Color(0xFF5A3F4A),
    onSecondaryContainer = Color(0xFFFFD9E5),
    tertiary = Color(0xFFEFBD94),
    onTertiary = Color(0xFF48290C),
    tertiaryContainer = Color(0xFF613F20),
    onTertiaryContainer = Color(0xFFFFDCC1),
    background = Color(0xFF191114),
    onBackground = Color(0xFFF0DFE4),
    surface = Color(0xFF191114),
    onSurface = Color(0xFFF0DFE4),
    surfaceVariant = Color(0xFF514348),
    onSurfaceVariant = Color(0xFFD6C2C8),
    surfaceContainerLow = Color(0xFF22191C),
    surfaceContainer = Color(0xFF291F23),
    surfaceContainerHigh = Color(0xFF34292D),
    outline = Color(0xFF9F8C92),
    outlineVariant = Color(0xFF514348)
)

private val CoralLightScheme = lightColorScheme(
    primary = Color(0xFFD14B36),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBD3),
    onPrimaryContainer = Color(0xFF3F0700),
    secondary = Color(0xFF775750),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDAD2),
    onSecondaryContainer = Color(0xFF2C1510),
    tertiary = Color(0xFF6E5D2E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF9E1A6),
    onTertiaryContainer = Color(0xFF241A00),
    background = Color(0xFFFFF8F6),
    onBackground = Color(0xFF231917),
    surface = Color(0xFFFFF8F6),
    onSurface = Color(0xFF231917),
    surfaceVariant = Color(0xFFF5DDD8),
    onSurfaceVariant = Color(0xFF534340),
    surfaceContainerLow = Color(0xFFFEF1EE),
    surfaceContainer = Color(0xFFFAE9E5),
    surfaceContainerHigh = Color(0xFFF4E1DC),
    outline = Color(0xFF85736F),
    outlineVariant = Color(0xFFD8C2BD)
)

private val CoralDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB4A5),
    onPrimary = Color(0xFF671306),
    primaryContainer = Color(0xFF932B1B),
    onPrimaryContainer = Color(0xFFFFDBD3),
    secondary = Color(0xFFE7BDB4),
    onSecondary = Color(0xFF442A24),
    secondaryContainer = Color(0xFF5D3F39),
    onSecondaryContainer = Color(0xFFFFDAD2),
    tertiary = Color(0xFFDCC58C),
    onTertiary = Color(0xFF3D2F04),
    tertiaryContainer = Color(0xFF554519),
    onTertiaryContainer = Color(0xFFF9E1A6),
    background = Color(0xFF1A1110),
    onBackground = Color(0xFFF1DFDB),
    surface = Color(0xFF1A1110),
    onSurface = Color(0xFFF1DFDB),
    surfaceVariant = Color(0xFF524340),
    onSurfaceVariant = Color(0xFFD7C2BD),
    surfaceContainerLow = Color(0xFF231917),
    surfaceContainer = Color(0xFF2A1F1D),
    surfaceContainerHigh = Color(0xFF352927),
    outline = Color(0xFFA08C88),
    outlineVariant = Color(0xFF524340)
)

private val IndigoNightLightScheme = lightColorScheme(
    primary = Color(0xFF3949AB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE1FF),
    onPrimaryContainer = Color(0xFF001453),
    secondary = Color(0xFF595E72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDEE2FA),
    onSecondaryContainer = Color(0xFF161B2C),
    tertiary = Color(0xFF75546F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD7F5),
    onTertiaryContainer = Color(0xFF2C1229),
    background = Color(0xFFFBFBFF),
    onBackground = Color(0xFF191B23),
    surface = Color(0xFFFBFBFF),
    onSurface = Color(0xFF191B23),
    surfaceVariant = Color(0xFFE2E4F1),
    onSurfaceVariant = Color(0xFF454754),
    surfaceContainerLow = Color(0xFFF3F4FC),
    surfaceContainer = Color(0xFFECEDF8),
    surfaceContainerHigh = Color(0xFFE5E7F4),
    outline = Color(0xFF767886),
    outlineVariant = Color(0xFFC6C8D6)
)

private val IndigoNightDarkScheme = darkColorScheme(
    primary = Color(0xFFB7C4FF),
    onPrimary = Color(0xFF0F2278),
    primaryContainer = Color(0xFF243792),
    onPrimaryContainer = Color(0xFFDCE1FF),
    secondary = Color(0xFFC2C6DD),
    onSecondary = Color(0xFF2B3042),
    secondaryContainer = Color(0xFF414659),
    onSecondaryContainer = Color(0xFFDEE2FA),
    tertiary = Color(0xFFE3BADA),
    onTertiary = Color(0xFF432740),
    tertiaryContainer = Color(0xFF5B3D57),
    onTertiaryContainer = Color(0xFFFFD7F5),
    background = Color(0xFF10121B),
    onBackground = Color(0xFFE4E5F0),
    surface = Color(0xFF10121B),
    onSurface = Color(0xFFE4E5F0),
    surfaceVariant = Color(0xFF444654),
    onSurfaceVariant = Color(0xFFC6C8D6),
    surfaceContainerLow = Color(0xFF181A24),
    surfaceContainer = Color(0xFF1F212D),
    surfaceContainerHigh = Color(0xFF2A2D3B),
    outline = Color(0xFF9092A0),
    outlineVariant = Color(0xFF444654)
)

private val TropicalTealLightScheme = lightColorScheme(
    primary = Color(0xFF00796B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB2F0E8),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E3),
    onSecondaryContainer = Color(0xFF06201C),
    tertiary = Color(0xFF436278),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC8E6FF),
    onTertiaryContainer = Color(0xFF001E2F),
    background = Color(0xFFF5FCFB),
    onBackground = Color(0xFF161D1C),
    surface = Color(0xFFF5FCFB),
    onSurface = Color(0xFF161D1C),
    surfaceVariant = Color(0xFFDAE5E2),
    onSurfaceVariant = Color(0xFF3F4947),
    surfaceContainerLow = Color(0xFFECF6F4),
    surfaceContainer = Color(0xFFE5F0EE),
    surfaceContainerHigh = Color(0xFFDDEAE8),
    outline = Color(0xFF6F7977),
    outlineVariant = Color(0xFFBEC9C6)
)

private val TropicalTealDarkScheme = darkColorScheme(
    primary = Color(0xFF83D5C9),
    onPrimary = Color(0xFF003730),
    primaryContainer = Color(0xFF005047),
    onPrimaryContainer = Color(0xFFB2F0E8),
    secondary = Color(0xFFB1CCC7),
    onSecondary = Color(0xFF1C3531),
    secondaryContainer = Color(0xFF334B47),
    onSecondaryContainer = Color(0xFFCCE8E3),
    tertiary = Color(0xFFACCBE4),
    onTertiary = Color(0xFF123348),
    tertiaryContainer = Color(0xFF2B4A60),
    onTertiaryContainer = Color(0xFFC8E6FF),
    background = Color(0xFF0D1514),
    onBackground = Color(0xFFDDE5E3),
    surface = Color(0xFF0D1514),
    onSurface = Color(0xFFDDE5E3),
    surfaceVariant = Color(0xFF3F4947),
    onSurfaceVariant = Color(0xFFBEC9C6),
    surfaceContainerLow = Color(0xFF141D1B),
    surfaceContainer = Color(0xFF1A2422),
    surfaceContainerHigh = Color(0xFF242F2D),
    outline = Color(0xFF889390),
    outlineVariant = Color(0xFF3F4947)
)

private val WarmOliveLightScheme = lightColorScheme(
    primary = Color(0xFF556B2F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCF0BA),
    onPrimaryContainer = Color(0xFF152002),
    secondary = Color(0xFF5A6249),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDFE7C7),
    onSecondaryContainer = Color(0xFF171E0B),
    tertiary = Color(0xFF396660),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBCECE4),
    onTertiaryContainer = Color(0xFF00201C),
    background = Color(0xFFFAFBF3),
    onBackground = Color(0xFF1B1D16),
    surface = Color(0xFFFAFBF3),
    onSurface = Color(0xFF1B1D16),
    surfaceVariant = Color(0xFFE3E6D6),
    onSurfaceVariant = Color(0xFF46493E),
    surfaceContainerLow = Color(0xFFF3F5EB),
    surfaceContainer = Color(0xFFEDEFE4),
    surfaceContainerHigh = Color(0xFFE7E9DD),
    outline = Color(0xFF76796C),
    outlineVariant = Color(0xFFC6C9BA)
)

private val WarmOliveDarkScheme = darkColorScheme(
    primary = Color(0xFFC0D49E),
    onPrimary = Color(0xFF28360D),
    primaryContainer = Color(0xFF3E4E1F),
    onPrimaryContainer = Color(0xFFDCF0BA),
    secondary = Color(0xFFC3CBAC),
    onSecondary = Color(0xFF2C331E),
    secondaryContainer = Color(0xFF424A33),
    onSecondaryContainer = Color(0xFFDFE7C7),
    tertiary = Color(0xFFA0D0C8),
    onTertiary = Color(0xFF013732),
    tertiaryContainer = Color(0xFF1F4E48),
    onTertiaryContainer = Color(0xFFBCECE4),
    background = Color(0xFF12140E),
    onBackground = Color(0xFFE3E5D9),
    surface = Color(0xFF12140E),
    onSurface = Color(0xFFE3E5D9),
    surfaceVariant = Color(0xFF45483D),
    onSurfaceVariant = Color(0xFFC6C9BA),
    surfaceContainerLow = Color(0xFF1A1C16),
    surfaceContainer = Color(0xFF21241C),
    surfaceContainerHigh = Color(0xFF2B2E26),
    outline = Color(0xFF909385),
    outlineVariant = Color(0xFF45483D)
)

private val AmoledBlackScheme = darkColorScheme(
    primary = Color(0xFF7FD4FF),
    onPrimary = Color(0xFF002438),
    primaryContainer = Color(0xFF0C2A3E),
    onPrimaryContainer = Color(0xFFD6F1FF),
    secondary = Color(0xFFB5C7D9),
    onSecondary = Color(0xFF182736),
    secondaryContainer = Color(0xFF161D24),
    onSecondaryContainer = Color(0xFFD8E6F5),
    tertiary = Color(0xFF8BE8C8),
    onTertiary = Color(0xFF003023),
    tertiaryContainer = Color(0xFF0C2D24),
    onTertiaryContainer = Color(0xFFCFFCEB),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F5F8),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF2F5F8),
    surfaceVariant = Color(0xFF161A20),
    onSurfaceVariant = Color(0xFFB3BCC6),
    surfaceContainerLow = Color(0xFF07090C),
    surfaceContainer = Color(0xFF0E1217),
    surfaceContainerHigh = Color(0xFF161C24),
    outline = Color(0xFF4C5764),
    outlineVariant = Color(0xFF222A33)
)

val NotaVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun resolveColorScheme(colorThemeId: Int, darkTheme: Boolean): ColorScheme =
    when (AppColorTheme.fromId(colorThemeId)) {
        AppColorTheme.TERRACOTTA -> if (darkTheme) TerracottaDarkScheme else TerracottaLightScheme
        AppColorTheme.OCEAN -> if (darkTheme) OceanDarkScheme else OceanLightScheme
        AppColorTheme.EMERALD -> if (darkTheme) EmeraldDarkScheme else EmeraldLightScheme
        AppColorTheme.AMETHYST -> if (darkTheme) AmethystDarkScheme else AmethystLightScheme
        AppColorTheme.SUNSET_AMBER -> if (darkTheme) SunsetAmberDarkScheme else SunsetAmberLightScheme
        AppColorTheme.OBSIDIAN -> if (darkTheme) ObsidianDarkScheme else ObsidianLightScheme
        AppColorTheme.SAKURA -> if (darkTheme) SakuraDarkScheme else SakuraLightScheme
        AppColorTheme.CORAL -> if (darkTheme) CoralDarkScheme else CoralLightScheme
        AppColorTheme.INDIGO_NIGHT -> if (darkTheme) IndigoNightDarkScheme else IndigoNightLightScheme
        AppColorTheme.TROPICAL_TEAL -> if (darkTheme) TropicalTealDarkScheme else TropicalTealLightScheme
        AppColorTheme.WARM_OLIVE -> if (darkTheme) WarmOliveDarkScheme else WarmOliveLightScheme
        AppColorTheme.AMOLED_BLACK -> AmoledBlackScheme
    }

@Composable
fun NotaVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorThemeId: Int = 0,
    content: @Composable () -> Unit
) {
    val colorScheme = resolveColorScheme(colorThemeId, darkTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = NotaVaultShapes,
        content = content
    )
}
