package com.evaitec.netmovies.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HariciOynaticiTest {
    @Test
    fun firstAbsoluteUrlWins() {
        val kaynaklar = listOf(StreamLink(url = ""), StreamLink(url = "http://ev:3310/proxy/video?url=x"), StreamLink(url = "http://b"))
        assertEquals("http://ev:3310/proxy/video?url=x", HariciOynatici.ilkAdres(kaynaklar))
    }

    @Test
    fun noSourceGivesNull() {
        assertNull(HariciOynatici.ilkAdres(emptyList()))
    }
}
