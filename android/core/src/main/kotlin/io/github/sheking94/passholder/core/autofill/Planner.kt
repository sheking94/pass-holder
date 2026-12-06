package io.github.sheking94.passholder.core.autofill

import io.github.sheking94.passholder.core.p2p.CardFields
import io.github.sheking94.passholder.core.p2p.ContactFields
import io.github.sheking94.passholder.core.p2p.LoginFields
import io.github.sheking94.passholder.core.p2p.PhoneEntry

/** A fillable field of the screen; [isList] marks a choice field whose value is an option index. */
data class AutofillNode<Id>(val id: Id, val field: FieldDescriptor, val isList: Boolean)

sealed interface NodeValue {
    data class Text(val value: String) : NodeValue
    data class ListIndex(val index: Int) : NodeValue
}

enum class FillGroup { LOGIN, CARD, CONTACT }

data class DatasetSpec<Id>(val entryId: String, val title: String, val subtitle: String, val values: List<Pair<Id, NodeValue>>)

/** The fields of one group with their kinds. */
data class FillRequestPlan<Id>(val group: FillGroup, val nodes: List<Pair<AutofillNode<Id>, FieldKind>>)

private const val MAX_DATASETS = 10

private val CARD_KINDS = setOf(
    FieldKind.CC_NAME,
    FieldKind.CC_NUMBER,
    FieldKind.CC_EXP,
    FieldKind.CC_EXP_MONTH,
    FieldKind.CC_EXP_YEAR,
    FieldKind.CC_CSC,
)

fun <Id> planRequest(nodes: List<AutofillNode<Id>>): FillRequestPlan<Id>? {
    val classified = nodes.mapNotNull { n -> classifyField(n.field)?.let { n to it } }
    val kinds = classified.map { it.second }.toSet()
    val group = when {
        FieldKind.USERNAME in kinds || FieldKind.PASSWORD in kinds -> FillGroup.LOGIN

        kinds.any { it in CARD_KINDS } -> FillGroup.CARD

        kinds.any { it != FieldKind.EMAIL && it != FieldKind.NEW_PASSWORD } -> FillGroup.CONTACT

        FieldKind.EMAIL in kinds -> FillGroup.LOGIN

        // a lone e-mail field is the first step of a login
        else -> return null
    }
    val inGroup = classified.filter { (_, kind) ->
        when (group) {
            FillGroup.LOGIN -> kind == FieldKind.USERNAME || kind == FieldKind.PASSWORD || kind == FieldKind.EMAIL

            FillGroup.CARD -> kind in CARD_KINDS

            FillGroup.CONTACT ->
                kind !in CARD_KINDS && kind != FieldKind.USERNAME &&
                    kind != FieldKind.PASSWORD && kind != FieldKind.NEW_PASSWORD
        }
    }
    return FillRequestPlan(group, inGroup)
}

private fun cardAllowed(request: AppRequest): Boolean {
    // A browser page without a reported scheme counts as http (review V3-N5).
    val plainBrowser = request.browserVerified && pageScheme(request) != "https"
    return !plainBrowser || request.webDomain == "localhost"
}

private fun <Id> valuesFor(plan: FillRequestPlan<Id>, entry: PhoneEntry): List<Pair<Id, NodeValue>> {
    val fillPlan = planFor(entry.content) ?: return emptyList()
    val hasUsername = plan.nodes.any { it.second == FieldKind.USERNAME }
    return plan.nodes.mapNotNull { (node, kind) ->
        val value = fillValue(fillPlan, kind, node.field, hasUsername) ?: return@mapNotNull null
        if (node.isList) {
            val index = node.field.options?.indexOfFirst { it.value == value } ?: -1
            if (index < 0) null else node.id to NodeValue.ListIndex(index)
        } else {
            node.id to NodeValue.Text(value)
        }
    }
}

private fun subtitle(entry: PhoneEntry): String = when (val f = entry.content.fields) {
    is LoginFields -> f.username
    is CardFields -> f.number.filter { it in '0'..'9' }.takeLast(4).let { if (it.isEmpty()) "" else "•••• $it" }
    is ContactFields -> listOf(f.firstName, f.lastName).filter { it.isNotEmpty() }.joinToString(" ")
    else -> ""
}

/** All [entries] whose type matches [group], in input order and without the dataset limit (manual search). */
fun searchCandidates(group: FillGroup, entries: List<PhoneEntry>): List<PhoneEntry> = entries.filter {
    when (group) {
        FillGroup.LOGIN -> it.content.fields is LoginFields
        FillGroup.CARD -> it.content.fields is CardFields
        FillGroup.CONTACT -> it.content.fields is ContactFields
    }
}

/**
 * The dataset of one [entry] for [plan], or null when it has no value for the plan's fields
 * or is a card and [request] is not allowed to receive cards. Does not check domain/app match.
 */
fun <Id> datasetFor(plan: FillRequestPlan<Id>, request: AppRequest, entry: PhoneEntry): DatasetSpec<Id>? {
    if (entry.content.fields is CardFields && !cardAllowed(request)) return null
    val values = valuesFor(plan, entry)
    if (values.isEmpty()) return null
    return DatasetSpec(entry.id, entry.content.name, subtitle(entry), values)
}

fun <Id> planDatasets(plan: FillRequestPlan<Id>, request: AppRequest, entries: List<PhoneEntry>): List<DatasetSpec<Id>> {
    val candidates: List<PhoneEntry> = when (plan.group) {
        FillGroup.LOGIN -> matchApp(request, searchCandidates(FillGroup.LOGIN, entries)) {
            val f = it.content.fields as LoginFields
            AppCandidate(it.content.name, f.urls, f.androidApps)
        }

        FillGroup.CARD, FillGroup.CONTACT -> searchCandidates(plan.group, entries)
    }
    return candidates.asSequence()
        .mapNotNull { datasetFor(plan, request, it) }
        .take(MAX_DATASETS)
        .toList()
}
