package io.github.sheking94.passholder.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.graphics.ColorUtils
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sheking94.passholder.app.ui.PassHolderTheme
import io.github.sheking94.passholder.app.ui.TonalPalette
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

// One @Test per class: Compose leaks between tests of one class (see ScreenTests.kt).

/**
 * Android 12+: PassHolderTheme takes the system's dynamic colours (Material You) from the tonal palettes
 * (system_accent1_*), not from the ready-made roles that Samsung leaves blue on Android 14+.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DynamicThemeColorsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `android 12 and newer use the system's tonal palette`() {
        var primary = Color.Unspecified
        var expected = Color.Unspecified
        compose.setContent {
            // Light theme: primary is tone 40 = step 600 of the first accent palette.
            expected = Color(LocalContext.current.getColor(android.R.color.system_accent1_600))
            PassHolderTheme { primary = MaterialTheme.colorScheme.primary }
        }
        compose.waitForIdle()
        assertEquals(expected, primary)
    }
}

/** A tone between the system's 13 steps is blended in CIELAB, so its L* is the tone. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class TonalPaletteTest {
    @Test
    fun `in-between tones land on their lightness`() {
        val gray = { l: Int -> ColorUtils.LABToColor(l.toDouble(), 0.0, 0.0) }
        val palette = TonalPalette(listOf(100, 99, 95, 90, 80, 70, 60, 50, 40, 30, 20, 10, 0).associateWith(gray))
        assertEquals(Color(gray(10)), palette.tone(10))
        for (tone in listOf(98, 96, 94, 92, 87, 24, 22, 17, 12, 6, 4)) {
            val lab = DoubleArray(3)
            ColorUtils.colorToLAB(palette.tone(tone).toArgb(), lab)
            assertEquals("tone $tone", tone.toDouble(), lab[0], 0.6)
        }
    }
}

/** Before Android 12 there are no system colours: PassHolder's own navy scheme stays. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class FallbackThemeColorsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `older androids keep the navy scheme`() {
        var primary = Color.Unspecified
        compose.setContent { PassHolderTheme { primary = MaterialTheme.colorScheme.primary } }
        compose.waitForIdle()
        assertEquals(Color(0xFF1E3A5F), primary)
    }
}
