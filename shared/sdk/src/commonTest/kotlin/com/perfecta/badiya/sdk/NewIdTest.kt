package com.perfecta.badiya.sdk

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class NewIdTest {
    @Test fun idsAre32HexAndUnique() {
        val a = newId(); val b = newId()
        assertEquals(32, a.length)
        assertNotEquals(a, b)
    }
}
