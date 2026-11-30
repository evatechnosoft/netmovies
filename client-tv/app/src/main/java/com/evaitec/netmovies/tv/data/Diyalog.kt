package com.evaitec.netmovies.tv.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Diyalog modu (Dean, 30 Kas: soundbar'da konuşma netliği). Stereo kaynakta konuşma
 * ortada (L+R) durur; orta öne alınır, yanlar (efekt/müzik) kısılır. Dolby gibi
 * sıkıştırılmış ses bara olduğu gibi geçtiği için işlemciye hiç gelmez — onu bar işler.
 */
object Diyalog {
    private const val PREFS = "player"
    private const val KEY = "diyalog"
    private const val ORTA = 1.4f
    private const val YAN = 0.5f

    var acik by mutableStateOf(false)
        private set
    private var yuklendi = false

    fun yukle(context: Context) {
        if (yuklendi) return
        yuklendi = true
        acik = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun ayarla(context: Context, deger: Boolean) {
        acik = deger
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, deger).apply()
        PlaybackLog.info("ses", "diyalog ${if (deger) "açık" else "kapalı"}")
    }

    /** Bir stereo örnek çifti: orta güçlenir, yan kısılır, taşma kırpılır. */
    internal fun karistir(sol: Short, sag: Short): Pair<Short, Short> {
        val orta = (sol + sag) / 2f * ORTA
        val yan = (sol - sag) / 2f * YAN
        return kirp(orta + yan) to kirp(orta - yan)
    }

    private fun kirp(x: Float): Short = x.coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat()).toInt().toShort()

    /** Yalnız 16 bit stereo PCM'de etkin; mod kapalıyken veriyi aynen kopyalar (yeniden yapılandırma gerekmesin). */
    @UnstableApi
    class Islemci : BaseAudioProcessor() {
        override fun onConfigure(girdi: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
            if (girdi.encoding == C.ENCODING_PCM_16BIT && girdi.channelCount == 2) girdi
            else AudioProcessor.AudioFormat.NOT_SET

        override fun queueInput(girdi: ByteBuffer) {
            // Empty input is the shared EMPTY_BUFFER, same object as our initial output: put(self) throws.
            if (!girdi.hasRemaining()) return
            val cikti = replaceOutputBuffer(girdi.remaining()).order(ByteOrder.nativeOrder())
            val kaynak = girdi.order(ByteOrder.nativeOrder())
            if (!acik) {
                cikti.put(kaynak)
            } else {
                while (kaynak.remaining() >= 4) {
                    val (l, r) = karistir(kaynak.getShort(), kaynak.getShort())
                    cikti.putShort(l).putShort(r)
                }
                kaynak.position(kaynak.limit())
            }
            cikti.flip()
        }
    }
}
