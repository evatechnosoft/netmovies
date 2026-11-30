package com.evaitec.netmovies.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiyalogTest {
    @Test
    fun centerIsBoosted() {
        // Same signal on both sides = pure dialog: louder, still equal.
        val (l, r) = Diyalog.karistir(1000, 1000)
        assertEquals(1400.toShort(), l)
        assertEquals(l, r)
    }

    @Test
    fun sidesAreReduced() {
        // Opposite signals = pure ambience: halved.
        val (l, r) = Diyalog.karistir(1000, -1000)
        assertEquals(500.toShort(), l)
        assertEquals((-500).toShort(), r)
    }

    @Test
    fun loudCenterClipsInsteadOfWrapping() {
        val (l, r) = Diyalog.karistir(30000, 30000)
        assertEquals(Short.MAX_VALUE, l)
        assertTrue(r > 0)
    }
}
