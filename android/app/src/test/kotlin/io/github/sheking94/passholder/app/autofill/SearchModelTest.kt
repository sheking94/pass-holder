package io.github.sheking94.passholder.app.autofill

import io.github.sheking94.passholder.core.p2p.EntryContent
import io.github.sheking94.passholder.core.p2p.EntryData
import io.github.sheking94.passholder.core.p2p.Hlc
import io.github.sheking94.passholder.core.p2p.LoginFields
import io.github.sheking94.passholder.core.p2p.PhoneEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The search screen's rows: shown after a lock and a new unlock, never after the screen closed. */
class SearchModelTest {
    private val row =
        SearchRow(PhoneEntry("e", 1, EntryData(EntryContent("Bank", "", LoginFields("jan", "pw"), emptyList()), Hlc(1, 0, "d"))), null)

    @Test
    fun `rows load again after a lock`() {
        val model = SearchModel()
        model.show(listOf(row))
        model.clear()
        assertTrue(model.rows.isEmpty())
        model.show(listOf(row))
        assertEquals(listOf(row), model.rows)
    }

    @Test
    fun `rows that arrive after the screen closed are dropped`() {
        val model = SearchModel()
        model.close()
        model.show(listOf(row))
        assertTrue(model.rows.isEmpty())
    }
}
