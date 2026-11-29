package com.evaitec.netmovies.tv.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HalaIzliyorTest {
    @Test
    fun `iki otomatik gecise kadar sormaz`() {
        assertFalse(halaIzliyorSorulsun(0))
        assertFalse(halaIzliyorSorulsun(1))
    }

    @Test
    fun `iki otomatik gecisten sonra sorar`() {
        assertTrue(halaIzliyorSorulsun(2))
        assertTrue(halaIzliyorSorulsun(5))
    }
}
