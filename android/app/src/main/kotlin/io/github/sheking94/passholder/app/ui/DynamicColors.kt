package io.github.sheking94.passholder.app.ui

import android.content.Context
import androidx.annotation.ColorRes
import androidx.annotation.RequiresApi
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils

/**
 * The system's dynamic colours (Material You) built from the wallpaper's tonal palettes
 * (`system_accent1/2/3_*`, `system_neutral2_*`, Android 12+).
 *
 * Compose's own `dynamicLight/DarkColorScheme` read the ready-made roles (`system_primary_dark` …) from
 * Android 14 on. Samsung's One UI 6+ leaves those roles at Android's default blue, so on a Galaxy the app
 * stayed blue whatever the colour palette. The tonal palettes do follow the palette, on every phone, so
 * PassHolder maps them to the roles itself, the same way Compose does on Android 12–13.
 */
@RequiresApi(31)
internal fun systemColorScheme(context: Context, dark: Boolean): ColorScheme {
    val tones = SystemTones(context)
    return if (dark) darkScheme(tones) else lightScheme(tones)
}

/** Material tone (0 black … 100 white) → the step of the system palette's colour resources. */
private val TONE_STEPS =
    listOf(
        100 to 0, 99 to 10, 95 to 50, 90 to 100, 80 to 200, 70 to 300, 60 to 400,
        50 to 500, 40 to 600, 30 to 700, 20 to 800, 10 to 900, 0 to 1000,
    )

@RequiresApi(31)
private class SystemTones(private val context: Context) {
    private val primary = palette("system_accent1_")
    private val secondary = palette("system_accent2_")
    private val tertiary = palette("system_accent3_")

    // Compose takes "neutral variant" (a bit more colour) for the backgrounds on Android 12–13 as well.
    private val neutral = palette("system_neutral2_")

    fun primary(tone: Int) = primary.tone(tone)
    fun secondary(tone: Int) = secondary.tone(tone)
    fun tertiary(tone: Int) = tertiary.tone(tone)
    fun neutral(tone: Int) = neutral.tone(tone)

    private fun palette(prefix: String): TonalPalette =
        TonalPalette(TONE_STEPS.associate { (tone, step) -> tone to systemColor(prefix + step) })

    @Suppress("DiscouragedApi") // 13 steps × 4 palettes by name, instead of 52 constants written out
    private fun systemColor(name: String): Int {
        @ColorRes val id = context.resources.getIdentifier(name, "color", "android")
        return context.resources.getColor(id, context.theme)
    }
}

/**
 * The 13 tones the system gives. A tone in between (e.g. 6 for the dark background) is blended in CIELAB
 * between its two neighbours: a Material tone is CIELAB's L*, so the blend lands on that tone.
 */
internal class TonalPalette(private val tones: Map<Int, Int>) {
    fun tone(tone: Int): Color {
        tones[tone]?.let { return Color(it) }
        val below = tones.keys.filter { it < tone }.max()
        val above = tones.keys.filter { it > tone }.min()
        val ratio = (tone - below).toFloat() / (above - below)
        val blended = DoubleArray(3)
        ColorUtils.blendLAB(lab(tones.getValue(below)), lab(tones.getValue(above)), ratio.toDouble(), blended)
        return Color(ColorUtils.LABToColor(blended[0], blended[1], blended[2]))
    }

    private fun lab(color: Int) = DoubleArray(3).also { ColorUtils.colorToLAB(color, it) }
}

private fun lightScheme(t: SystemTones) = lightColorScheme(
    primary = t.primary(40),
    onPrimary = t.primary(100),
    primaryContainer = t.primary(90),
    onPrimaryContainer = t.primary(10),
    inversePrimary = t.primary(80),
    secondary = t.secondary(40),
    onSecondary = t.secondary(100),
    secondaryContainer = t.secondary(90),
    onSecondaryContainer = t.secondary(10),
    tertiary = t.tertiary(40),
    onTertiary = t.tertiary(100),
    tertiaryContainer = t.tertiary(90),
    onTertiaryContainer = t.tertiary(10),
    background = t.neutral(98),
    onBackground = t.neutral(10),
    surface = t.neutral(98),
    onSurface = t.neutral(10),
    surfaceVariant = t.neutral(90),
    onSurfaceVariant = t.neutral(30),
    inverseSurface = t.neutral(20),
    inverseOnSurface = t.neutral(95),
    outline = t.neutral(50),
    outlineVariant = t.neutral(80),
    scrim = t.neutral(0),
    surfaceBright = t.neutral(98),
    surfaceDim = t.neutral(87),
    surfaceContainer = t.neutral(94),
    surfaceContainerHigh = t.neutral(92),
    surfaceContainerHighest = t.neutral(90),
    surfaceContainerLow = t.neutral(96),
    surfaceContainerLowest = t.neutral(100),
    surfaceTint = t.primary(40),
)

private fun darkScheme(t: SystemTones) = darkColorScheme(
    primary = t.primary(80),
    onPrimary = t.primary(20),
    primaryContainer = t.primary(30),
    onPrimaryContainer = t.primary(90),
    inversePrimary = t.primary(40),
    secondary = t.secondary(80),
    onSecondary = t.secondary(20),
    secondaryContainer = t.secondary(30),
    onSecondaryContainer = t.secondary(90),
    tertiary = t.tertiary(80),
    onTertiary = t.tertiary(20),
    tertiaryContainer = t.tertiary(30),
    onTertiaryContainer = t.tertiary(90),
    background = t.neutral(6),
    onBackground = t.neutral(90),
    surface = t.neutral(6),
    onSurface = t.neutral(90),
    surfaceVariant = t.neutral(30),
    onSurfaceVariant = t.neutral(80),
    inverseSurface = t.neutral(90),
    inverseOnSurface = t.neutral(20),
    outline = t.neutral(60),
    outlineVariant = t.neutral(30),
    scrim = t.neutral(0),
    surfaceBright = t.neutral(24),
    surfaceDim = t.neutral(6),
    surfaceContainer = t.neutral(12),
    surfaceContainerHigh = t.neutral(17),
    surfaceContainerHighest = t.neutral(22),
    surfaceContainerLow = t.neutral(10),
    surfaceContainerLowest = t.neutral(4),
    surfaceTint = t.primary(80),
)
