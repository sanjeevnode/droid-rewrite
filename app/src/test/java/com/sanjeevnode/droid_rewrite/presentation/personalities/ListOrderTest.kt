package com.sanjeevnode.droid_rewrite.presentation.personalities

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ListOrderTest {
    private val list = listOf("a", "b", "c", "d")

    @Test
    fun movesAnItemDownAndUp() {
        assertEquals(listOf("b", "c", "a", "d"), list.moved(0, 2))
        assertEquals(listOf("d", "a", "b", "c"), list.moved(3, 0))
    }

    @Test
    fun outOfRangeOrSameIndexChangesNothing() {
        assertSame(list, list.moved(1, 1))
        assertSame(list, list.moved(-1, 2))
        assertSame(list, list.moved(0, 4))
    }

    @Test
    fun ordersByIdsAndKeepsUnknownOnesAtTheEnd() {
        assertEquals(listOf("c", "a", "b", "d"), list.orderedBy(listOf("c", "a")) { it })
        assertEquals(listOf("d", "c", "b", "a"), list.orderedBy(listOf("d", "c", "b", "a", "zzz")) { it })
    }
}
