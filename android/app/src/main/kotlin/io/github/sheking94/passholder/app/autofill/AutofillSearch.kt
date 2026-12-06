package io.github.sheking94.passholder.app.autofill

import android.content.Context
import android.view.autofill.AutofillId
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import io.github.sheking94.passholder.app.PassHolderApp
import io.github.sheking94.passholder.app.SecureClipboard
import io.github.sheking94.passholder.app.UiTexts
import io.github.sheking94.passholder.app.entries.matchesQuery
import io.github.sheking94.passholder.app.ui.AutofillSearchScreen
import io.github.sheking94.passholder.core.autofill.AppRequest
import io.github.sheking94.passholder.core.autofill.DatasetSpec
import io.github.sheking94.passholder.core.autofill.FillRequestPlan
import io.github.sheking94.passholder.core.autofill.datasetFor
import io.github.sheking94.passholder.core.autofill.planRequest
import io.github.sheking94.passholder.core.autofill.searchCandidates
import io.github.sheking94.passholder.core.p2p.CardFields
import io.github.sheking94.passholder.core.p2p.ContactFields
import io.github.sheking94.passholder.core.p2p.EntryContent
import io.github.sheking94.passholder.core.p2p.LabeledValue
import io.github.sheking94.passholder.core.p2p.LoginFields
import io.github.sheking94.passholder.core.p2p.PhoneEntry

/** An entry of the search screen; [fill] is its dataset for the request's fields, null when "Wpisz" is off. */
data class SearchRow(val entry: PhoneEntry, val fill: DatasetSpec<AutofillId>?)

/**
 * A value of an entry to copy: [label] is the button text, [clipLabel] the clipboard label. A [secret] goes through
 * SecureClipboard.copyPassword (marked sensitive, cleared after a minute), the rest through copyText.
 */
data class CopyAction(val label: String, val value: String, val secret: Boolean, val clipLabel: String)

/**
 * The search screen's decrypted rows and its status line (what was copied): survive a rotation, never in the saved
 * instance state or an Intent. [clear] drops both (the vault locked), [close] for good (the screen closed).
 */
class SearchModel : ViewModel() {
    var rows: List<SearchRow> by mutableStateOf(emptyList())
        private set
    var status: String? by mutableStateOf(null)
        private set

    /** Set by [close]: rows loaded later (afterUnlock still running on Dispatchers.IO) are dropped, not shown. */
    private var closed = false

    /** Shows [rows] loaded off the main thread, unless the screen was closed meanwhile. */
    @Synchronized
    fun show(rows: List<SearchRow>) {
        if (!closed) this.rows = rows
    }

    /** Copies [action] like the app does ([copyValue]) and says so on the status line; the screen stays open. */
    fun copy(context: Context, action: CopyAction) {
        status = copyValue(context, action)
    }

    /** The vault locked: drops the rows; the next unlock shows them again. */
    @Synchronized
    fun clear() {
        rows = emptyList()
        status = null
    }

    /** The screen closed for good: drops the rows and ignores any that arrive later. */
    @Synchronized
    fun close() {
        closed = true
        clear()
    }

    override fun onCleared() = close()
}

/**
 * The entries of the unlocked vault whose type fits the fields of [request], each with its dataset; empty when the
 * screen has nothing to fill. Decrypts the vault: call it off the main thread.
 */
fun loadRows(app: PassHolderApp, request: ParsedRequest): List<SearchRow> {
    val plan = planRequest(request.nodes) ?: return emptyList()
    // Verified flags decide whether a card may go to this page (D3), as for the automatic suggestions.
    return searchRows(plan, app.appTrust.verify(request.app), searchCandidates(plan.group, app.phoneStore.entries()))
}

/** [candidates] (entries of [plan]'s type) as rows, each with its dataset for [plan]'s fields of the [verified] app. */
fun searchRows(plan: FillRequestPlan<AutofillId>, verified: AppRequest, candidates: List<PhoneEntry>): List<SearchRow> =
    candidates.map { SearchRow(it, datasetFor(plan, verified, it)) }

/**
 * Whether [content] matches the search phrase [query]: name and summary like the main list ([matchesQuery]), and for a
 * login also its web addresses (spec: "nazwa, login, adresy").
 */
fun searchMatches(content: EntryContent, query: String): Boolean {
    if (matchesQuery(content, query)) return true
    val urls = (content.fields as? LoginFields)?.urls ?: return false
    return urls.any { it.contains(query.trim(), ignoreCase = true) }
}

/**
 * Puts [action]'s value on the clipboard: a secret through [SecureClipboard.copyPassword] (cleared after
 * [SecureClipboard.CLEAR_AFTER_MINUTES]), the rest through copyText. Returns the status text, as the app's copy buttons.
 */
fun copyValue(context: Context, action: CopyAction): String = if (action.secret) {
    SecureClipboard.copyPassword(context, action.clipLabel, action.value)
    UiTexts.copiedSecret(action.clipLabel)
} else {
    SecureClipboard.copyText(context, action.clipLabel, action.value)
    UiTexts.copied(action.clipLabel)
}

/**
 * The search screen of [model] for the autofill activities (the search suggestion, the unlock without matches):
 * copying stays here, [onFill] hands the row over, [onCancel] closes. Copying and [onFill] go through
 * [whileUnlocked] (AutofillAuthActivity.whileUnlocked): a vault locked meanwhile gives the unlock screen instead.
 */
@Composable
fun SearchContent(model: SearchModel, whileUnlocked: (() -> Unit) -> Unit, onFill: (SearchRow) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    AutofillSearchScreen(
        model.rows,
        model.status,
        { row -> whileUnlocked { onFill(row) } },
        { action -> whileUnlocked { model.copy(context, action) } },
        onCancel,
    )
}

/** The first value that is not empty, or "" when none. */
private fun List<LabeledValue>.firstValue(): String = firstOrNull { it.value.isNotEmpty() }?.value.orEmpty()

private val WHITESPACE = Regex("\\s+")

/** What the search screen offers to copy from [entry], empty values left out; a contact gives its first e-mail and phone. */
fun copyActions(entry: PhoneEntry): List<CopyAction> {
    val actions = when (val f = entry.content.fields) {
        is LoginFields -> listOf(
            CopyAction("Kopiuj login", f.username, secret = false, clipLabel = "login"),
            CopyAction("Kopiuj hasło", f.password, secret = true, clipLabel = "hasło"),
        )

        is CardFields -> listOf(
            // Digits only, as autofill fills it.
            CopyAction("Kopiuj numer", f.number.replace(WHITESPACE, ""), secret = true, clipLabel = "numer karty"),
            CopyAction("Kopiuj CVC", f.cvc, secret = true, clipLabel = "CVC"),
        )

        is ContactFields -> listOf(
            CopyAction("Kopiuj e-mail", f.emails.firstValue(), secret = false, clipLabel = "e-mail"),
            CopyAction("Kopiuj telefon", f.phones.firstValue(), secret = false, clipLabel = "telefon"),
        )

        else -> emptyList()
    }
    return actions.filter { it.value.isNotEmpty() }
}
