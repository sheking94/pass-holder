package io.github.sheking94.passholder.app.autofill

import android.view.autofill.AutofillId
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import io.github.sheking94.passholder.app.PassHolderApp
import io.github.sheking94.passholder.app.entries.matchesQuery
import io.github.sheking94.passholder.core.autofill.DatasetSpec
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
 * The search screen's decrypted rows: survive a rotation, never in the saved instance state or an Intent.
 * [clear] drops them (the vault locked, the screen closed).
 */
class SearchModel : ViewModel() {
    var rows: List<SearchRow> by mutableStateOf(emptyList())

    fun clear() {
        rows = emptyList()
    }

    override fun onCleared() = clear()
}

/**
 * The entries of the unlocked vault whose type fits the fields of [request], each with its dataset; empty when the
 * screen has nothing to fill. Decrypts the vault: call it off the main thread.
 */
fun loadRows(app: PassHolderApp, request: ParsedRequest): List<SearchRow> {
    val plan = planRequest(request.nodes) ?: return emptyList()
    // Verified flags decide whether a card may go to this page (D3), as for the automatic suggestions.
    val verified = app.appTrust.verify(request.app)
    return searchCandidates(plan.group, app.phoneStore.entries()).map { SearchRow(it, datasetFor(plan, verified, it)) }
}

/**
 * Whether [content] matches the search phrase [query]: name and summary like the main list ([matchesQuery]), and for a
 * login also its web addresses (spec: "nazwa, login, adresy").
 */
fun searchMatches(content: EntryContent, query: String): Boolean {
    if (matchesQuery(content, query)) return true
    val urls = (content.fields as? LoginFields)?.urls ?: return false
    return urls.any { it.contains(query.trim(), ignoreCase = true) }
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
            CopyAction(
                "Kopiuj e-mail",
                f.emails.firstOrNull {
                    it.value.isNotEmpty()
                }?.value.orEmpty(),
                secret = false,
                clipLabel = "e-mail",
            ),
            CopyAction(
                "Kopiuj telefon",
                f.phones.firstOrNull {
                    it.value.isNotEmpty()
                }?.value.orEmpty(),
                secret = false,
                clipLabel = "telefon",
            ),
        )

        else -> emptyList()
    }
    return actions.filter { it.value.isNotEmpty() }
}
