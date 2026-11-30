package com.evaitec.netmovies.tv.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
    fun emptyInputDoesNotCrash() {
        // Mi Box 30 Kas: EMPTY_BUFFER girdi → ByteBuffer.put(self) → IllegalArgumentException, oynatma açılmıyordu.
        val islemci = Diyalog.Islemci()
        islemci.configure(AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
        islemci.flush()
        islemci.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertEquals(0, islemci.output.remaining())
    }

    @Test
    fun passThroughCopiesSamplesWhenOff() {
        val islemci = Diyalog.Islemci()
        islemci.configure(AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
        islemci.flush()
        val girdi = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder())
        girdi.putShort(1).putShort(2).putShort(3).putShort(4).flip()
        islemci.queueInput(girdi)
        assertEquals(8, islemci.output.remaining())
    }

    @Test
    fun loudCenterClipsInsteadOfWrapping() {
        val (l, r) = Diyalog.karistir(30000, 30000)
        assertEquals(Short.MAX_VALUE, l)
        assertTrue(r > 0)
    }
}
