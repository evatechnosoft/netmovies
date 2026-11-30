package com.evaitec.netmovies.tv.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgresifMiTest {
    @Test
    fun singleFilesAreProgressive() {
        assertTrue(progresifMi("http://ev:3310/demo/sintel.mkv"))
        assertTrue(progresifMi("http://ev:3310/demo/a.mp4"))
        assertTrue(progresifMi("http://ev:3310/proxy/video?url=https://x/y.webm&t=1"))
    }

    @Test
    fun playlistsStayHls() {
        assertFalse(progresifMi("https://x/master.m3u8"))
        assertFalse(progresifMi("https://x/index.m3u8/seg.mp4"))
        assertFalse(progresifMi("https://x/playlist"))
    }
}
