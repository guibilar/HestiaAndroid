package com.guibilar.financeinsights.core.logic

import com.guibilar.financeinsights.core.api.ApiJson
import com.guibilar.financeinsights.core.model.Account
import com.guibilar.financeinsights.core.model.AccountUpdate
import com.guibilar.financeinsights.core.model.StatementFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The statement formats of the accounts: EQ Bank, and a format of a newer server that the app does not know. */
class StatementFormatTest {
    private fun account(format: String) =
        """{"id":"a","name":"EQ savings","type":"Savings","format":"$format","plan":"None"}"""

    @Test
    fun `an EQ Bank account loads with its label`() {
        val accounts = ApiJson.decodeFromString<List<Account>>("[${account("EqBank")}]")
        assertEquals(StatementFormat.EqBank, accounts.single().format)
        assertEquals("EQ Bank", formatLabel(accounts.single().format))
    }

    @Test
    fun `a format that the app does not know leaves the list loading`() {
        val accounts = ApiJson.decodeFromString<List<Account>>("[${account("Cibc")},${account("Tangerine")}]")
        assertEquals(listOf(StatementFormat.Cibc, StatementFormat.Other), accounts.map { it.format })
        assertFalse(StatementFormat.Other in StatementFormat.choices)
    }

    @Test
    fun `an edit leaves an unknown format out`() {
        assertEquals("""{"name":"EQ savings"}""", ApiJson.encodeToString(AccountUpdate.serializer(), AccountUpdate("EQ savings", null)))
    }
}
