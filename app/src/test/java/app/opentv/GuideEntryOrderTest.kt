/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv

import app.opentv.ui.channels.GuideEntryPolicy
import app.opentv.ui.channels.GuideEntryPolicy.Row
import org.junit.Assert.assertEquals
import org.junit.Test

class GuideEntryOrderTest {
    private val rows = listOf(Row(5, null, true), Row(2, "a", false), Row(3, "b", true))

    @Test
    fun nullHighlightUsesFirstVisibleTopEvenWhenRowsAreOutOfOrder() {
        assertEquals(3, GuideEntryPolicy.target(rows, null) { true })
        assertEquals(5, GuideEntryPolicy.target(rows, "b") { it != 3 })
        assertEquals(2, GuideEntryPolicy.target(rows, null) { it == 2 })
    }

    @Test
    fun highlightedRowStopsTheSearch() {
        val checked = mutableListOf<Int>()
        assertEquals(2, GuideEntryPolicy.target(rows, "a") { checked.add(it) })
        assertEquals(listOf(5, 2), checked)
    }
}
