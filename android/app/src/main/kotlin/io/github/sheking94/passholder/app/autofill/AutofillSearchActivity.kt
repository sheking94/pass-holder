package io.github.sheking94.passholder.app.autofill

/**
 * Opened by the system from the "Szukaj w PassHolder" suggestion. A stub for now: it closes at once without a
 * result. Task 4 of the manual search plan fills it in with the search screen (unlock, list, "Wpisz", copying).
 */
class AutofillSearchActivity : AutofillAuthActivity() {
    override fun prepare(): Boolean = false

    override fun afterUnlock(): AfterUnlock = AfterUnlock.Deliver(null)
}
