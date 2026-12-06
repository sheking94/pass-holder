package io.github.sheking94.passholder.app.autofill

import android.app.assist.AssistStructure
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.autofill.AutofillManager
import android.view.inputmethod.InlineSuggestionsRequest
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModelProvider
import io.github.sheking94.passholder.app.PassHolderApp

/**
 * Opened by the system from the "Odblokuj PassHolder" suggestion of a locked vault. After the master password
 * or the fingerprint it hands the suggestions for the same fill request back to the system
 * (EXTRA_AUTHENTICATION_RESULT); see [AutofillAuthActivity] for the unlock, the D1 lock and cancelling. When no entry
 * matches but the vault has entries of the fields' type, the search screen opens instead; "Wpisz" hands back a
 * response with that one entry, which the system shows as a suggestion (it cannot fill a response at once).
 */
class AutofillUnlockActivity : AutofillAuthActivity() {
    private lateinit var search: SearchModel
    private lateinit var request: ParsedRequest
    private var inline: InlineSuggestionsRequest? = null

    override fun prepare(): Boolean {
        // Here, on the main thread (afterUnlock runs on Dispatchers.IO), and first: onCancelled needs it also
        // when there is no request.
        search = ViewModelProvider(this)[SearchModel::class.java]
        val parsed = try {
            app.autofillRequest(intent)
        } catch (e: Exception) {
            Log.w(PassHolderApp.TAG, "Autofill unlock: unreadable request", e)
            null
        } ?: return false
        request = parsed
        inline = intent.inlineSuggestionsRequest()
        return true
    }

    override fun afterUnlock(): AfterUnlock {
        val answer = try {
            answerAfterUnlock(app, request, inline) { searchPendingIntent(this).intentSender }
        } catch (e: Exception) {
            // The vault is open; without suggestions the system just shows none.
            Log.w(PassHolderApp.TAG, "Autofill unlock: building the response failed", e)
            null
        }
        if (answer is UnlockedAnswer.Search) {
            search.show(answer.rows)
            return AfterUnlock.Stay
        }
        val response = (answer as? UnlockedAnswer.Respond)?.response
        return AfterUnlock.Deliver(response?.let { Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, it) })
    }

    @Composable
    override fun UnlockedContent() = SearchContent(search, ::whileUnlocked, ::fill, ::cancel)

    /** "Wpisz": a response with only this row, and the save request as for the suggestions. */
    private fun fill(row: SearchRow) {
        val spec = row.fill ?: return
        val response = ResponseBuilder(this, inline).single(spec, saveSpecFor(app, request))
        finishAfterUnlock(Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, response))
    }

    override fun onLockedWhileOpen() = search.clear()

    override fun onCancelled() = search.close()
}

/** The screen the suggestion was shown for; the system puts it into the intent of the unlock screen. */
internal fun Intent.assistStructure(): AssistStructure? = parcelable(AutofillManager.EXTRA_ASSIST_STRUCTURE)

/** The keyboard's request for suggestions in its strip (API 30+), for the response after the unlock. */
private fun Intent.inlineSuggestionsRequest(): InlineSuggestionsRequest? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) parcelable(AutofillManager.EXTRA_INLINE_SUGGESTIONS_REQUEST) else null
