package io.github.sheking94.passholder.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sheking94.passholder.app.ui.PassHolderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

// One @Test per class: Compose leaks between tests of one class (see ScreenTests.kt).

/** Android 12+: PassHolderTheme takes the system's dynamic colours (Material You). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DynamicThemeColorsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `android 12 and newer use the system's dynamic colour scheme`() {
        var primary = Color.Unspecified
        var expected = Color.Unspecified
        compose.setContent {
            expected = dynamicLightColorScheme(LocalContext.current).primary
            PassHolderTheme { primary = MaterialTheme.colorScheme.primary }
        }
        compose.waitForIdle()
        assertEquals(expected, primary)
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
