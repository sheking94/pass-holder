package io.github.sheking94.passholder.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.sheking94.passholder.app.autofill.CopyAction
import io.github.sheking94.passholder.app.autofill.SearchRow
import io.github.sheking94.passholder.app.ui.AutofillSearchScreen
import io.github.sheking94.passholder.app.ui.PassHolderTheme
import io.github.sheking94.passholder.core.autofill.DatasetSpec
import io.github.sheking94.passholder.core.p2p.EntryContent
import io.github.sheking94.passholder.core.p2p.EntryData
import io.github.sheking94.passholder.core.p2p.Hlc
import io.github.sheking94.passholder.core.p2p.LoginFields
import io.github.sheking94.passholder.core.p2p.PhoneEntry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Manual search in autofill: the phrase narrows the list, a tapped row shows "Wpisz" and the copy buttons. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class AutofillSearchScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun row(id: String, name: String, username: String, password: String, fillable: Boolean = true) = SearchRow(
        PhoneEntry(id, 1, EntryData(EntryContent(name, "", LoginFields(username, password), emptyList()), Hlc(1, 0, "d"))),
        if (fillable) DatasetSpec(id, name, username, emptyList()) else null,
    )

    @Test
    fun `search narrows the list and a tapped row offers fill and copy`() {
        val copied = mutableListOf<CopyAction>()
        val rows = listOf(
            row("1", "github.com", "jan.kowalski@example.com", "Tajne-haslo-2026"),
            row("2", "gitlab.com", "jan.kowalski", "Inne-haslo-2026"),
            row("3", "bank.pl", "", "Bez-loginu-2026", fillable = false),
        )
        compose.setContent {
            PassHolderTheme {
                Surface(Modifier.fillMaxSize()) {
                    AutofillSearchScreen(
                        rows,
                        status = "Skopiowano hasło. Schowek zostanie wyczyszczony za 1 min.",
                        onFill = {},
                        onCopy = { copied += it },
                        onCancel = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Szukaj w PassHolder").assertExists()
        compose.onNodeWithText("gitlab.com").assertExists()
        // No values for the fields: "Wpisz" is off.
        compose.onNodeWithText("bank.pl").performClick()
        compose.onNodeWithText("Wpisz").assertIsNotEnabled()
        compose.onNodeWithText("Szukaj…").performTextInput("zzz")
        compose.onNodeWithText("Nic nie pasuje.").assertExists()
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("hub")
        compose.onNodeWithText("gitlab.com").assertDoesNotExist()
        compose.onNodeWithText("github.com").performClick()
        compose.onNodeWithText("Wpisz").assertIsEnabled()
        compose.onNodeWithText("Kopiuj login").assertExists()
        compose.onNodeWithText("Kopiuj hasło").performClick()
        assertEquals(listOf("Tajne-haslo-2026"), copied.map { it.value })
        compose.onNodeWithText("Anuluj").assertExists()
        compose.onNodeWithText("Skopiowano hasło. Schowek zostanie wyczyszczony za 1 min.").assertExists()
        compose.onRoot().captureRoboImage("screenshots/66-autouzupelnianie-szukaj.png")
    }
}
