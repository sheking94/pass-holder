package io.github.sheking94.passholder.app

import android.app.Activity
import android.app.Instrumentation
import android.content.ClipboardManager
import android.content.Intent
import android.service.autofill.Dataset
import android.view.autofill.AutofillId
import android.view.autofill.AutofillManager
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.sheking94.passholder.app.autofill.AutofillSearchActivity
import io.github.sheking94.passholder.app.autofill.ParsedRequest
import io.github.sheking94.passholder.app.autofill.autofillId
import io.github.sheking94.passholder.core.autofill.AppRequest
import io.github.sheking94.passholder.core.autofill.AutofillNode
import io.github.sheking94.passholder.core.autofill.FieldDescriptor
import io.github.sheking94.passholder.core.p2p.EntryContent
import io.github.sheking94.passholder.core.p2p.LoginFields
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The screen of the "Szukaj w PassHolder" suggestion, started like the system starts it. The fill request comes from
 * the [PassHolderApp.autofillRequest] hook: one password field of com.example.other, which no login is tied to; the
 * vault has the login "Bank" to pick by hand. One test per class (Compose test roots leak between tests in one JVM).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
abstract class AutofillSearchTestBase {
    @get:Rule
    val compose = createEmptyComposeRule()
    protected lateinit var scenario: ActivityScenario<AutofillSearchActivity>
    protected val app: PassHolderApp = ApplicationProvider.getApplicationContext()
    protected val masterPassword = "Zażółć gęślą jaźń 2026"

    /** Whether the vault is open when the screen starts (the app was unlocked). */
    protected open val vaultOpen = false
    protected val passwordField = autofillId(2)

    @Before
    fun start() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        app.secretWrapper = TestSecretWrapper
        app.biometric = BiometricUnlock(app, SoftwareKeyProtector())
        app.fingerprintPrompt = FakeFingerprintPrompt()
        app.phoneStore.disconnect()
        app.settings.lockDelay = false
        app.phoneStore.createVault(masterPassword)
        app.phoneStore.upsertContent(
            "1",
            EntryContent("Bank", "", LoginFields("jan.kowalski", "s3cret-haslo", androidApps = listOf("com.example.bank")), emptyList()),
        )
        if (!vaultOpen) app.phoneStore.lock()
        val request = ParsedRequest(
            AppRequest("com.example.other", null, null),
            listOf(AutofillNode(passwordField, FieldDescriptor(type = "password", name = "password"), false)),
        )
        app.autofillRequest = { request }
        scenario = ActivityScenario.launchActivityForResult(Intent(app, AutofillSearchActivity::class.java))
    }

    @After
    fun stop() {
        scenario.close()
        app.leaveLock.cancel()
    }

    protected fun type(label: String, text: String) = compose.onNode(hasSetTextAction() and hasText(label)).performTextReplacement(text)

    protected fun click(text: String) = compose.onNodeWithText(text).performClick()

    protected fun waitFor(text: String) = compose.waitUntil(30_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    protected fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    protected fun unlock() {
        waitFor("Hasło główne")
        type("Hasło główne", masterPassword)
        click("Odblokuj")
    }

    protected fun waitForResult(): Instrumentation.ActivityResult {
        compose.waitUntil(30_000) { finishing() }
        return scenario.result
    }

    private fun finishing(): Boolean {
        if (scenario.state == Lifecycle.State.DESTROYED) return true
        var finishing = false
        scenario.onActivity { finishing = it.isFinishing }
        return finishing
    }

    protected fun Instrumentation.ActivityResult.dataset(): Dataset? =
        resultData?.getParcelableExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, Dataset::class.java)

    /** The fields the dataset fills (a hidden getter). */
    protected fun Dataset.fieldIds(): List<*> = javaClass.getMethod("getFieldIds").invoke(this) as List<*>
}

/** The vault is open: no unlock screen, the list at once; "Wpisz" hands the dataset over and the vault stays open. */
class AutofillSearchOpenVaultTest : AutofillSearchTestBase() {
    override val vaultOpen = true

    @Test
    fun `an open vault shows the list at once and Wpisz returns the dataset`() {
        waitFor("Bank")
        assertFalse("no unlock screen", shown("Hasło główne"))
        click("Bank")
        click("Wpisz")
        val result = waitForResult()
        assertEquals(Activity.RESULT_OK, result.resultCode)
        val dataset = result.dataset()!!
        assertEquals(listOf<AutofillId>(passwordField), dataset.fieldIds())
        assertTrue(result.resultData!!.getBooleanExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT_EPHEMERAL_DATASET, false))
        // Opened by the app, not by this screen: the app keeps its own lock timing.
        assertTrue(app.phoneStore.isUnlocked)
    }
}

/** A locked vault: the master password, then the list; "Wpisz" returns the dataset and locks again (D1). */
class AutofillSearchUnlockTest : AutofillSearchTestBase() {
    @Test
    fun `a locked vault asks for the password, then shows the list`() {
        unlock()
        waitFor("Bank")
        assertEquals(Lifecycle.State.RESUMED, scenario.state)
        assertTrue(app.phoneStore.isUnlocked)
        click("Bank")
        click("Wpisz")
        val result = waitForResult()
        assertEquals(Activity.RESULT_OK, result.resultCode)
        assertEquals(listOf<AutofillId>(passwordField), result.dataset()!!.fieldIds())
        assertFalse("D1: the vault this screen opened locks again", app.phoneStore.isUnlocked)
    }
}

/** "Anuluj" on the list of a vault this screen opened: no result, the vault locked. */
class AutofillSearchCancelTest : AutofillSearchTestBase() {
    @Test
    fun `Anuluj gives no result and locks the vault this screen opened`() {
        unlock()
        waitFor("Bank")
        click("Anuluj")
        val result = waitForResult()
        assertEquals(Activity.RESULT_CANCELED, result.resultCode)
        assertNull(result.dataset())
        assertFalse(app.phoneStore.isUnlocked)
    }
}

/** "Kopiuj hasło" puts the password on the clipboard, says so, and the screen stays open. */
class AutofillSearchCopyTest : AutofillSearchTestBase() {
    override val vaultOpen = true

    @Test
    fun `copying the password keeps the screen open and shows the status`() {
        waitFor("Bank")
        click("Bank")
        click("Kopiuj hasło")
        waitFor("Skopiowano hasło. Schowek zostanie wyczyszczony za ${SecureClipboard.CLEAR_AFTER_MINUTES} min.")
        val clipboard = app.getSystemService(ClipboardManager::class.java)
        assertEquals("s3cret-haslo", clipboard.primaryClip!!.getItemAt(0).text.toString())
        assertEquals(Lifecycle.State.RESUMED, scenario.state)
    }
}

/**
 * The vault is open, then the app's own lock runs while the list is in front (onStart/onStop do not see it): "Kopiuj
 * hasło" copies nothing and brings the unlock screen back, the rows dropped.
 */
class AutofillSearchLockedCopyTest : AutofillSearchTestBase() {
    override val vaultOpen = true

    @Test
    fun `a lock while the list is open blocks copying and asks to unlock`() {
        waitFor("Bank")
        click("Bank")
        app.phoneStore.lock()
        click("Kopiuj hasło")
        waitFor("Hasło główne")
        assertFalse("rows dropped", shown("Bank"))
        assertNull(app.getSystemService(ClipboardManager::class.java).primaryClip)
        assertEquals(Lifecycle.State.RESUMED, scenario.state)
    }
}

/** As above for "Wpisz": no dataset goes back, the unlock screen is shown instead. */
class AutofillSearchLockedFillTest : AutofillSearchTestBase() {
    override val vaultOpen = true

    @Test
    fun `a lock while the list is open blocks Wpisz and asks to unlock`() {
        waitFor("Bank")
        click("Bank")
        app.phoneStore.lock()
        click("Wpisz")
        waitFor("Hasło główne")
        assertFalse("rows dropped", shown("Bank"))
        assertEquals(Lifecycle.State.RESUMED, scenario.state)
        var finishing = true
        scenario.onActivity { finishing = it.isFinishing }
        assertFalse("no result handed back", finishing)
    }
}
