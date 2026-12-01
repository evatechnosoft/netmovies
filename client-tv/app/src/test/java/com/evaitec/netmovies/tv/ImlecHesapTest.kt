package com.evaitec.netmovies.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImlecHesapTest {
    @Test
    fun glideReachesTargetWithoutOvershoot() {
        var x = 0f
        var kare = 0
        while (x != 100f) {
            val yeni = ImlecHesap.yaklas(x, 100f)
            assertTrue(yeni > x && yeni <= 100f)
            x = yeni
            kare++
        }
        // ~100 ms at 60 fps: smooth, but not laggy.
        assertTrue("kare=$kare", kare in 4..12)
    }

    @Test
    fun subPixelGapSnaps() {
        assertEquals(50f, ImlecHesap.yaklas(49.7f, 50f))
    }

    @Test
    fun unknownStyleIsSmallArrowWithTipHotspot() {
        assertEquals(R.drawable.ic_imlec_kucuk, ImlecHesap.stil("").resim)
        assertFalse(ImlecHesap.stil("garip").merkez)
    }

    @Test
    fun roundStylesClickAtCenter() {
        assertTrue(ImlecHesap.stil("nokta").merkez)
        assertTrue(ImlecHesap.stil("halka").merkez)
        assertEquals(R.drawable.ic_imlec, ImlecHesap.stil("ok_buyuk").resim)
    }
}
