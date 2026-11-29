package com.evaitec.netmovies.tv.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class FareHesapTest {
    @Test fun `slow stroke is 1_6 tv px per finger dp`() {
        // 3 px/dp screen, 3 px in 16 ms = slow → base multiplier per px.
        assertEquals(1.6f / 3f, FareHesap.kat(3f, 0f, 16, 3f), 1e-4f)
    }

    @Test fun `fast stroke is capped at 3x`() {
        assertEquals(1.6f * 3f / 3f, FareHesap.kat(600f, 0f, 16, 3f), 1e-4f)
    }

    @Test fun `zero time does not divide by zero`() {
        assertEquals(1.6f * 3f / 2f, FareHesap.kat(50f, 50f, 0, 2f), 1e-4f)
    }
}
