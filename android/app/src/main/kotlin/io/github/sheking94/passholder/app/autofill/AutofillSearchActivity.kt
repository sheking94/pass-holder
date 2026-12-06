package io.github.sheking94.passholder.app.autofill

import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.autofill.AutofillManager
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModelProvider
import io.github.sheking94.passholder.app.PassHolderApp

/**
 * Opened by the system from the "Szukaj w PassHolder" suggestion: the search screen over the entries whose type fits
 * the fields. A vault open at the start skips the unlock. "Wpisz" hands one Dataset back to the system, which fills
 * it at once (EXTRA_AUTHENTICATION_RESULT); see [AutofillAuthActivity] for the unlock, the D1 lock and cancelling.
 */
class AutofillSearchActivity : AutofillAuthActivity() {
    private lateinit var search: SearchModel
    private lateinit var request: ParsedRequest

    override val skipsUnlockWhenOpen = true

    override fun prepare(): Boolean {
        // Here, on the main thread (afterUnlock runs on Dispatchers.IO), and first: onCancelled needs it also
        // when there is no request.
        search = ViewModelProvider(this)[SearchModel::class.java]
        val parsed = try {
            app.autofillRequest(intent)
        } catch (e: Exception) {
            Log.w(PassHolderApp.TAG, "Autofill search: unreadable request", e)
            null
        } ?: return false
        request = parsed
        return true
    }

    override fun afterUnlock(): AfterUnlock {
        // Loaded before the screen shows, so the list is there at once.
        search.show(loadRows(app, request))
        return AfterUnlock.Stay
    }

    @Composable
    override fun UnlockedContent() = SearchContent(search, ::whileUnlocked, ::fill, ::cancel)

    /** "Wpisz": the row's values as one Dataset, filled by the system at once. */
    private fun fill(row: SearchRow) {
        val spec = row.fill ?: return
        // No inline presentation: the dataset is filled, not shown in the keyboard strip.
        val dataset = ResponseBuilder(this, null).dataset(0, spec)
        val data = Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, dataset)
        // The "Szukaj w PassHolder" suggestion stays for the next use instead of being replaced by this dataset.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            data.putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT_EPHEMERAL_DATASET, true)
        }
        finishAfterUnlock(data)
    }

    override fun onLockedWhileOpen() = search.clear()

    override fun onCancelled() = search.close()
}
