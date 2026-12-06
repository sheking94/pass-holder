package io.github.sheking94.passholder.app.autofill

import io.github.sheking94.passholder.core.p2p.CardFields
import io.github.sheking94.passholder.core.p2p.ContactFields
import io.github.sheking94.passholder.core.p2p.EntryContent
import io.github.sheking94.passholder.core.p2p.EntryData
import io.github.sheking94.passholder.core.p2p.EntryFields
import io.github.sheking94.passholder.core.p2p.Hlc
import io.github.sheking94.passholder.core.p2p.LabeledValue
import io.github.sheking94.passholder.core.p2p.LoginFields
import io.github.sheking94.passholder.core.p2p.PhoneEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the search screen offers to copy for each entry type, and which phrases find an entry. */
class CopyActionsTest {
    private fun entry(fields: EntryFields) = PhoneEntry("e", 1, EntryData(EntryContent("Wpis", "", fields, emptyList()), Hlc(1, 0, "d")))

    @Test
    fun `login copies the login as text and the password as a secret`() {
        assertEquals(
            listOf(CopyAction("Kopiuj login", "jan", false, "login"), CopyAction("Kopiuj hasło", "pw", true, "hasło")),
            copyActions(entry(LoginFields("jan", "pw"))),
        )
    }

    @Test
    fun `card copies the number and the CVC as secrets`() {
        assertEquals(
            listOf(CopyAction("Kopiuj numer", "4111111111111111", true, "numer karty"), CopyAction("Kopiuj CVC", "123", true, "CVC")),
            copyActions(entry(CardFields("Jan", "4111 1111 1111 1111", "12/30", "123", "0000"))),
        )
    }

    @Test
    fun `contact copies the first e-mail and phone that are not empty`() {
        val contact = ContactFields(
            "Jan",
            "Kowalski",
            "",
            phones = listOf(LabeledValue("dom", ""), LabeledValue("komórka", "+48 600 100 200")),
            emails = listOf(LabeledValue("praca", "jan@example.com"), LabeledValue("dom", "j@example.org")),
            addresses = emptyList(),
        )
        assertEquals(
            listOf(
                CopyAction("Kopiuj e-mail", "jan@example.com", false, "e-mail"),
                CopyAction("Kopiuj telefon", "+48 600 100 200", false, "telefon"),
            ),
            copyActions(entry(contact)),
        )
    }

    @Test
    fun `empty values are left out`() {
        assertEquals(listOf(CopyAction("Kopiuj hasło", "pw", true, "hasło")), copyActions(entry(LoginFields("", "pw"))))
        assertEquals(emptyList<CopyAction>(), copyActions(entry(CardFields("", "", "", "", ""))))
    }

    @Test
    fun `search also matches a login's web address`() {
        val login = EntryContent("Praca", "", LoginFields("jan", "pw", urls = listOf("https://intranet.example.com")), emptyList())
        assertTrue(searchMatches(login, " Intranet "))
        assertTrue(searchMatches(login, "jan"))
        assertFalse(searchMatches(login, "github"))
    }
}
