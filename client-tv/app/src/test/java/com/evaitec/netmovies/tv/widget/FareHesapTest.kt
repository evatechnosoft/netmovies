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

    @Test fun `edge band detects both sides and the middle`() {
        assertEquals(-1, FareHesap.kenar(10f, 400, 50f))
        assertEquals(0, FareHesap.kenar(200f, 400, 50f))
        assertEquals(1, FareHesap.kenar(380f, 400, 50f))
        assertEquals(1, FareHesap.kenar(450f, 400, 50f))   // finger slid past the pad
    }

    @Test fun `edge glide starts slow, speeds up while held, then caps`() {
        val ilk = FareHesap.kenarAdim(0)
        val orta = FareHesap.kenarAdim(600)
        assertEquals(10, ilk)
        assert(orta in (ilk + 1) until 60)
        assertEquals(60, FareHesap.kenarAdim(1200))
        assertEquals(60, FareHesap.kenarAdim(60_000))
        assertEquals(10, FareHesap.kenarAdim(-5))
    }

    @Test fun `zero time does not divide by zero`() {
        assertEquals(1.6f * 3f / 2f, FareHesap.kat(50f, 50f, 0, 2f), 1e-4f)
    }
}
