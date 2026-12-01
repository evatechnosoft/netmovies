package com.evaitec.netmovies.tv.widget

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.concurrent.thread
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Telefon ekranı dokunmatik pad: kutuya Bluetooth fare olarak gider
 * (`/api/v1/remote/fare` → host'taki scripts/bt_klavye.py). Web kumandadaki
 * fare kipinin yerli karşılığı; widget'tan ve ana ekrandan açılır.
 *
 * Sür = imleç (ivmeli), dokun = tıkla, iki parmak dikey = tekerlek.
 * Hareket birikir ve tek gönderici iş parçacığı 30 ms'de bir yollar: istek
 * sürerken gelen hareket kaybolmaz, bir sonrakine eklenir.
 */
class FareActivity : Activity() {

    private val kilit = Object()
    private var birikX = 0
    private var birikY = 0
    private var birikW = 0
    private val tiklar = ArrayDeque<Int>()
    @Volatile private var acik = true

    override fun onCreate(kayit: Bundle?) {
        super.onCreate(kayit)
        // Small panel at the bottom, home screen stays visible; tapping outside closes it.
        setFinishOnTouchOutside(true)
        val pad = TextView(this).apply {
            text = "sür: imleç · dokun: tıkla · iki parmak: kaydır"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#9A93B8"))
            textSize = 12f
            background = kose("#1B1830", 14)
            setOnTouchListener(Dokunus())
        }
        val alt = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(dugme("↩ Geri") { RemoteWidget.komutYolla(applicationContext, """{"type":"key","key":"BACK"}""") })
            addView(dugme("⌂ Ana ekran") { RemoteWidget.komutYolla(applicationContext, """{"type":"key","key":"HOME"}""") })
        }
        // Cursor style on the TV (prefs `imlec_stil`); applied on the next move.
        val stiller = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            for ((ad, yazi) in STILLER) addView(dugme(yazi) {
                RemoteWidget.postla(applicationContext, "/api/v1/prefs", """{"imlec_stil":"$ad"}""")
            })
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = kose("#0F0D1C", 18)
            setPadding(dp(10), dp(10), dp(10), dp(6))
            addView(stiller, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)))
            addView(pad, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(alt, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)))
        })
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, dp(PANEL_DP))
        window.setGravity(Gravity.BOTTOM)
        thread(isDaemon = true, name = "fare-gonder") { gonderDongusu() }
    }

    private fun kose(renk: String, yaricap: Int) = GradientDrawable().apply {
        setColor(Color.parseColor(renk))
        cornerRadius = dp(yaricap).toFloat()
    }

    override fun onDestroy() {
        acik = false
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun dugme(yazi: String, arkada: Boolean = true, is_: () -> Unit) = TextView(this).apply {
        text = yazi
        gravity = Gravity.CENTER
        textSize = 13f
        setTextColor(Color.WHITE)
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            if (arkada) thread(isDaemon = true) { is_() } else is_()
        }
    }

    private fun gonderDongusu() {
        while (acik) {
            val (dx, dy, w, tik) = synchronized(kilit) {
                val r = listOf(birikX, birikY, birikW, tiklar.removeFirstOrNull() ?: -1)
                birikX = 0; birikY = 0; birikW = 0
                r
            }
            if (dx != 0 || dy != 0 || w != 0) {
                RemoteWidget.postla(applicationContext, YOL, """{"dx":$dx,"dy":$dy,"w":$w,"b":0}""")
            }
            if (tik >= 0) RemoteWidget.postla(applicationContext, YOL, """{"b":$tik}""")
            Thread.sleep(ARALIK_MS)
        }
    }

    private inner class Dokunus : View.OnTouchListener {
        private var sonX = 0f
        private var sonY = 0f
        private var sonT = 0L
        private var basX = 0f
        private var basY = 0f
        private var basT = 0L
        private var gitti = false
        private var ikili = false
        private var kalanX = 0f
        private var kalanY = 0f
        private var tekerKalan = 0f

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    basX = e.x; basY = e.y; basT = e.eventTime
                    sonX = e.x; sonY = e.y; sonT = e.eventTime
                    gitti = false; ikili = false
                }
                MotionEvent.ACTION_POINTER_DOWN -> { ikili = true; sonY = ortaY(e) }
                MotionEvent.ACTION_POINTER_UP -> sonY = ortaY(e, haric = e.actionIndex)
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(e.x - basX, e.y - basY) >= DOKUN_PX * v.resources.displayMetrics.density) gitti = true
                    if (e.pointerCount >= 2) {
                        val y = ortaY(e)
                        tekerKalan += -(y - sonY) / TEKER_PX
                        sonY = y
                        val adim = tekerKalan.toInt()
                        tekerKalan -= adim
                        if (adim != 0) synchronized(kilit) { birikW += adim }
                    } else if (!ikili) {
                        val olcek = FareHesap.kat(e.x - sonX, e.y - sonY, e.eventTime - sonT, v.resources.displayMetrics.density)
                        kalanX += (e.x - sonX) * olcek
                        kalanY += (e.y - sonY) * olcek
                        val ix = kalanX.toInt(); val iy = kalanY.toInt()
                        kalanX -= ix; kalanY -= iy
                        if (ix != 0 || iy != 0) synchronized(kilit) { birikX += ix; birikY += iy }
                    }
                    sonX = e.x; sonY = if (e.pointerCount >= 2) sonY else e.y; sonT = e.eventTime
                }
                MotionEvent.ACTION_UP -> {
                    if (!gitti && !ikili && e.eventTime - basT < DOKUN_MS) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        synchronized(kilit) { tiklar.addLast(1); tiklar.addLast(0) }
                    }
                }
            }
            return true
        }

        private fun ortaY(e: MotionEvent, haric: Int = -1): Float {
            var t = 0f; var n = 0
            for (i in 0 until e.pointerCount) if (i != haric) { t += e.getY(i); n++ }
            return if (n == 0) e.y else t / n
        }
    }

    companion object {
        private const val YOL = "/api/v1/remote/fare"
        private const val ARALIK_MS = 30L
        private const val DOKUN_PX = 10
        private const val DOKUN_MS = 300L
        private const val TEKER_PX = 36f
        private const val PANEL_DP = 294
        private val STILLER = listOf("ok" to "➤ Küçük ok", "ok_buyuk" to "➤ Büyük ok", "nokta" to "● Nokta", "halka" to "◯ Halka")
    }
}

/** Pointer acceleration: slow strokes stay precise, fast ones cross the screen. */
object FareHesap {
    /** Multiplier for one move of ([dx],[dy]) px over [dtMs], on a screen of [yogunluk] px/dp. */
    fun kat(dx: Float, dy: Float, dtMs: Long, yogunluk: Float): Float {
        val hiz = hypot(dx, dy) / yogunluk / max(1L, dtMs)   // dp per ms
        // Same curve as the web remote: 1.6–4.8 TV px per finger dp.
        return TABAN * min(3f, max(1f, hiz * 1.5f)) / yogunluk
    }

    private const val TABAN = 1.6f
}
