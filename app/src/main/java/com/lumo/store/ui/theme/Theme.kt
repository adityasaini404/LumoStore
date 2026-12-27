package com.lumo.store.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val LumoShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Immutable
data class LumoVisualConfig(
    val isDark: Boolean = true,
    val cardStyle: String = "Luminous", // "Luminous", "Editorial", "Compact"
    val reduceMotion: Boolean = false,
    val rimGlowColor: Color = Color(0xFF8B7BFF)
)

val LocalLumoVisualConfig = staticCompositionLocalOf { LumoVisualConfig() }

data class LumoThemeSpec(
    val id: String,
    val tagline: String,
    val isDark: Boolean,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val onSurfaceVariant: Color,
    val overrideScheme: ColorScheme? = null
) {
    fun toColorScheme(): ColorScheme {
        if (overrideScheme != null) return overrideScheme
        return if (isDark) {
            val containerLowest = lerp(background, Color.Black, 0.35f)
            val containerLow = surface
            val container = lerp(surface, onBackground, 0.045f)
            val containerHigh = lerp(surfaceVariant, onBackground, 0.04f)
            val containerHighest = lerp(surfaceVariant, onBackground, 0.09f)
            darkColorScheme(
                primary = primary,
                onPrimary = if (primary.luminance() > 0.35f) Color(0xFF0B0E1E) else Color.White,
                primaryContainer = lerp(surface, primary, 0.28f),
                onPrimaryContainer = lerp(primary, Color.White, 0.86f),
                secondary = secondary,
                onSecondary = if (secondary.luminance() > 0.35f) Color(0xFF041D26) else Color.White,
                secondaryContainer = lerp(surface, secondary, 0.26f),
                onSecondaryContainer = lerp(secondary, Color.White, 0.86f),
                tertiary = tertiary,
                onTertiary = if (tertiary.luminance() > 0.35f) Color(0xFF03231A) else Color.White,
                tertiaryContainer = lerp(surface, tertiary, 0.26f),
                onTertiaryContainer = lerp(tertiary, Color.White, 0.86f),
                background = background,
                onBackground = onBackground,
                surface = background,
                onSurface = onBackground,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                surfaceDim = containerLowest,
                surfaceBright = containerHighest,
                surfaceContainerLowest = containerLowest,
                surfaceContainerLow = containerLow,
                surfaceContainer = container,
                surfaceContainerHigh = containerHigh,
                surfaceContainerHighest = containerHighest,
                outline = onBackground.copy(alpha = 0.20f),
                outlineVariant = onBackground.copy(alpha = 0.10f)
            )
        } else {
            val containerLowest = Color.White
            val containerLow = surface
            val container = lerp(surface, background, 0.45f)
            val containerHigh = surfaceVariant
            val containerHighest = lerp(surfaceVariant, onBackground, 0.05f)
            lightColorScheme(
                primary = primary,
                onPrimary = if (primary.luminance() > 0.6f) Color(0xFF0F172A) else Color.White,
                primaryContainer = lerp(Color.White, primary, 0.16f),
                onPrimaryContainer = lerp(primary, Color.Black, 0.52f),
                secondary = secondary,
                onSecondary = if (secondary.luminance() > 0.6f) Color(0xFF0F172A) else Color.White,
                secondaryContainer = lerp(Color.White, secondary, 0.16f),
                onSecondaryContainer = lerp(secondary, Color.Black, 0.52f),
                tertiary = tertiary,
                onTertiary = if (tertiary.luminance() > 0.6f) Color(0xFF0F172A) else Color.White,
                tertiaryContainer = lerp(Color.White, tertiary, 0.18f),
                onTertiaryContainer = lerp(tertiary, Color.Black, 0.52f),
                background = background,
                onBackground = onBackground,
                surface = background,
                onSurface = onBackground,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                surfaceDim = containerHigh,
                surfaceBright = Color.White,
                surfaceContainerLowest = containerLowest,
                surfaceContainerLow = containerLow,
                surfaceContainer = container,
                surfaceContainerHigh = containerHigh,
                surfaceContainerHighest = containerHighest,
                outline = onBackground.copy(alpha = 0.16f),
                outlineVariant = onBackground.copy(alpha = 0.09f)
            )
        }
    }
}

// Material 3 Nocturne Indigo-Cyan (matches Lumo Store Logo)
private val LumoNocturneScheme = darkColorScheme(
    primary = Color(0xFF938BFF),
    onPrimary = Color(0xFF140D42),
    primaryContainer = Color(0xFF282266),
    onPrimaryContainer = Color(0xFFECEAFF),
    secondary = Color(0xFF38D4F5),
    onSecondary = Color(0xFF002A36),
    secondaryContainer = Color(0xFF0F384A),
    onSecondaryContainer = Color(0xFFD0F6FF),
    tertiary = Color(0xFF34E5B3),
    onTertiary = Color(0xFF003224),
    tertiaryContainer = Color(0xFF0D3D31),
    onTertiaryContainer = Color(0xFFC2FFEE),
    background = Color(0xFF090B16),
    onBackground = Color(0xFFF3F5FC),
    surface = Color(0xFF090B16),
    onSurface = Color(0xFFF3F5FC),
    surfaceVariant = Color(0xFF1D2238),
    onSurfaceVariant = Color(0xFFA6B0CC),
    surfaceDim = Color(0xFF06070F),
    surfaceBright = Color(0xFF252B45),
    surfaceContainerLowest = Color(0xFF05060C),
    surfaceContainerLow = Color(0xFF0E1222),
    surfaceContainer = Color(0xFF13182B),
    surfaceContainerHigh = Color(0xFF191F36),
    surfaceContainerHighest = Color(0xFF212844),
    outline = Color(0xFF606A8A),
    outlineVariant = Color(0xFF262D48)
)

// Material 3 Daylight Porcelain (matches Lumo Store Logo)
private val LumoDaylightScheme = lightColorScheme(
    primary = Color(0xFF4338CA),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E2FF),
    onPrimaryContainer = Color(0xFF17105E),
    secondary = Color(0xFF0284C7),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8F2FF),
    onSecondaryContainer = Color(0xFF05324D),
    tertiary = Color(0xFF0D9488),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCEFBF3),
    onTertiaryContainer = Color(0xFF053A35),
    background = Color(0xFFF6F8FE),
    onBackground = Color(0xFF101323),
    surface = Color(0xFFF6F8FE),
    onSurface = Color(0xFF101323),
    surfaceVariant = Color(0xFFE4E9F7),
    onSurfaceVariant = Color(0xFF4F5770),
    surfaceDim = Color(0xFFDCE2F2),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FBFF),
    surfaceContainer = Color(0xFFF0F3FC),
    surfaceContainerHigh = Color(0xFFE7ECF9),
    surfaceContainerHighest = Color(0xFFDDE4F5),
    outline = Color(0xFF76809C),
    outlineVariant = Color(0xFFCFD6EC)
)

object LumoThemes {
    val all: List<LumoThemeSpec> = listOf(
        LumoThemeSpec(
            id = "Lumo Nocturne",
            tagline = "Material 3 Indigo Prism",
            isDark = true,
            primary = Color(0xFF938BFF),
            secondary = Color(0xFF38D4F5),
            tertiary = Color(0xFF34E5B3),
            background = Color(0xFF090B16),
            surface = Color(0xFF13182B),
            surfaceVariant = Color(0xFF1D2238),
            onBackground = Color(0xFFF3F5FC),
            onSurfaceVariant = Color(0xFFA6B0CC),
            overrideScheme = LumoNocturneScheme
        ),
        LumoThemeSpec(
            id = "Lumo Daylight",
            tagline = "Material 3 Porcelain",
            isDark = false,
            primary = Color(0xFF4338CA),
            secondary = Color(0xFF0284C7),
            tertiary = Color(0xFF0D9488),
            background = Color(0xFFF6F8FE),
            surface = Color(0xFFF0F3FC),
            surfaceVariant = Color(0xFFE4E9F7),
            onBackground = Color(0xFF101323),
            onSurfaceVariant = Color(0xFF4F5770),
            overrideScheme = LumoDaylightScheme
        ),
        LumoThemeSpec(
            id = "AMOLED",
            tagline = "Pure OLED Pitch Black",
            isDark = true,
            primary = Color(0xFFA78BFA),
            secondary = Color(0xFF38BDF8),
            tertiary = Color(0xFF34D399),
            background = Color(0xFF000000),
            surface = Color(0xFF0B0C12),
            surfaceVariant = Color(0xFF161822),
            onBackground = Color(0xFFFFFFFF),
            onSurfaceVariant = Color(0xFFA0A7BC),
            overrideScheme = LumoNocturneScheme.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceDim = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF090B10),
                surfaceContainer = Color(0xFF10131C),
                surfaceContainerHigh = Color(0xFF171B27),
                surfaceContainerHighest = Color(0xFF202534),
                surfaceVariant = Color(0xFF1C202E)
            )
        ),
        LumoThemeSpec(
            id = "Obsidian Mint",
            tagline = "Emerald FOSS Horizon",
            isDark = true,
            primary = Color(0xFF4ADE80),
            secondary = Color(0xFF2DD4BF),
            tertiary = Color(0xFFFBBF24),
            background = Color(0xFF07110B),
            surface = Color(0xFF0E1D14),
            surfaceVariant = Color(0xFF172C20),
            onBackground = Color(0xFFE7F6EC),
            onSurfaceVariant = Color(0xFF98B8A4)
        )
    )

    fun isDarkForTheme(themeName: String, systemIsDark: Boolean): Boolean {
        return when (themeName) {
            "System Default", "System" -> systemIsDark
            else -> find(themeName).isDark
        }
    }

    fun find(name: String): LumoThemeSpec = when (name.lowercase()) {
        "dark", "orion dark", "lumo nocturne", "dusk", "cyber grape", "sunset", "rose quartz" -> all.first()
        "light", "orion light", "lumo daylight", "nordic ice" -> all[1]
        "amoled" -> all[2]
        "obsidian mint", "forest", "ocean" -> all[3]
        else -> all.firstOrNull { it.id.equals(name, ignoreCase = true) } ?: all.first()
    }
}

@Composable
fun LumoTheme(
    themeName: String = "Lumo Nocturne",
    useDynamicColor: Boolean = false,
    customAccentArgb: Long? = null,
    cardStyle: String = "Luminous",
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val effectiveIsDark = LumoThemes.isDarkForTheme(themeName, systemDark)

    val spec = if (themeName.equals("System Default", ignoreCase = true) || themeName.equals("System", ignoreCase = true)) {
        if (systemDark) LumoThemes.all[0] else LumoThemes.all[1]
    } else {
        LumoThemes.find(themeName)
    }

    val baseScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (effectiveIsDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        spec.toColorScheme()
    }

    val targetScheme = if (!useDynamicColor && customAccentArgb != null) {
        val accent = Color(customAccentArgb)
        baseScheme.copy(
            primary = accent,
            onPrimary = if (accent.luminance() > 0.4f) Color(0xFF0F172A) else Color.White,
            primaryContainer = if (effectiveIsDark) lerp(spec.surface, accent, 0.28f) else lerp(Color.White, accent, 0.16f),
            onPrimaryContainer = if (effectiveIsDark) lerp(accent, Color.White, 0.86f) else lerp(accent, Color.Black, 0.52f)
        )
    } else {
        baseScheme
    }

    val animDuration = if (reduceMotion) 0 else 280
    val primary by animateColorAsState(targetScheme.primary, tween(animDuration), label = "t_pri")
    val onPrimary by animateColorAsState(targetScheme.onPrimary, tween(animDuration), label = "t_onpri")
    val primaryContainer by animateColorAsState(targetScheme.primaryContainer, tween(animDuration), label = "t_pric")
    val onPrimaryContainer by animateColorAsState(targetScheme.onPrimaryContainer, tween(animDuration), label = "t_onpric")
    val secondary by animateColorAsState(targetScheme.secondary, tween(animDuration), label = "t_sec")
    val secondaryContainer by animateColorAsState(targetScheme.secondaryContainer, tween(animDuration), label = "t_secc")
    val onSecondaryContainer by animateColorAsState(targetScheme.onSecondaryContainer, tween(animDuration), label = "t_onsecc")
    val tertiary by animateColorAsState(targetScheme.tertiary, tween(animDuration), label = "t_ter")
    val background by animateColorAsState(targetScheme.background, tween(animDuration), label = "t_bg")
    val onBackground by animateColorAsState(targetScheme.onBackground, tween(animDuration), label = "t_onbg")
    val surface by animateColorAsState(targetScheme.surface, tween(animDuration), label = "t_surf")
    val onSurface by animateColorAsState(targetScheme.onSurface, tween(animDuration), label = "t_onsurf")
    val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, tween(animDuration), label = "t_surfv")
    val onSurfaceVariant by animateColorAsState(targetScheme.onSurfaceVariant, tween(animDuration), label = "t_onsurfv")
    val surfaceContainerLowest by animateColorAsState(targetScheme.surfaceContainerLowest, tween(animDuration), label = "t_scll")
    val surfaceContainerLow by animateColorAsState(targetScheme.surfaceContainerLow, tween(animDuration), label = "t_scl")
    val surfaceContainer by animateColorAsState(targetScheme.surfaceContainer, tween(animDuration), label = "t_sc")
    val surfaceContainerHigh by animateColorAsState(targetScheme.surfaceContainerHigh, tween(animDuration), label = "t_sch")
    val surfaceContainerHighest by animateColorAsState(targetScheme.surfaceContainerHighest, tween(animDuration), label = "t_schh")

    val smoothScheme = targetScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest
    )

    val visualConfig = LumoVisualConfig(
        isDark = effectiveIsDark,
        cardStyle = cardStyle,
        reduceMotion = reduceMotion,
        rimGlowColor = smoothScheme.primary
    )

    CompositionLocalProvider(LocalLumoVisualConfig provides visualConfig) {
        MaterialTheme(
            colorScheme = smoothScheme,
            typography = LumoTypography,
            shapes = LumoShapes,
            content = content
        )
    }
}
