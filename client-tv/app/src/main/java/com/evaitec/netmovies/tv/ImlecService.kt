package com.evaitec.netmovies.tv

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import androidx.core.app.ServiceCompat
import com.evaitec.netmovies.tv.data.Network
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Ağ imleci: telefon pad'inin hareketini (`/api/v1/remote/imlec`, uzun-yoklama)
 * alır ve hangi uygulama öndeyse onun üstüne bir imleç çizer. Tıklama ve
 * kaydırmayı sunucu ADB ile yapar (atv köprüsü); burası yalnız imlecin yerini
 * tutar ve her yoklamada bildirir. Bluetooth yok — BT fare kutunun BT
 * hoparlörünün sesini kesiyordu (29 Kas).
 *
 * Ön plan servisi: NetMovies arkadayken de yaşamalı. "Diğer uygulamaların
 * üstünde göster" izni yoksa hiç başlamaz (ADB: appops SYSTEM_ALERT_WINDOW).
 */
class ImlecService : Service() {

    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ana = Handler(Looper.getMainLooper())
    private var gorunum: ImageView? = null
    private var yerlesim: WindowManager.LayoutParams? = null
    private var genislik = 1920
    private var yukseklik = 1080
    @Volatile private var x = 960
    @Volatile private var y = 540
    // Drawn position glides toward (x, y) each frame: batched long-poll moves no longer jump.
    private var cizX = 960f
    private var cizY = 540f
    private var kareBekliyor = false
    private var stil = ImlecHesap.stil("")
    private var calisiyor = false
    private val gizle = Runnable { gorunum?.visibility = View.GONE }
    private val kare = Choreographer.FrameCallback { kareCiz() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this, BILDIRIM_ID, bildirim(),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        if (!calisiyor) {
            calisiyor = true
            imleciKur()
            kapsam.launch { dongu() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        kapsam.cancel()
        ana.removeCallbacks(gizle)
        gorunum?.let { runCatching { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it) } }
        super.onDestroy()
    }

    private fun imleciKur() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }.let {
            genislik = it.widthPixels
            yukseklik = it.heightPixels
        }
        x = genislik / 2
        y = yukseklik / 2
        cizX = x.toFloat()
        cizY = y.toFloat()
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = this@ImlecService.x
            y = this@ImlecService.y
        }
        val v = ImageView(this).apply {
            setImageResource(stil.resim)
            visibility = View.GONE
        }
        wm.addView(v, p)
        gorunum = v
        yerlesim = p
    }

    private suspend fun dongu() {
        while (kapsam.isActive) {
            val yanit = runCatching { Network.api.remoteImlec(wait = 25, x = x, y = y) }
            if (yanit.isFailure) {
                delay(3000)   // server down: don't hammer it
                continue
            }
            val h = yanit.getOrNull()?.result ?: continue
            val yeniStil = ImlecHesap.stil(h.stil)
            if (yeniStil != stil) ana.post { stilUygula(yeniStil) }
            if (h.dx != 0 || h.dy != 0) {
                x = (x + h.dx).coerceIn(0, genislik - 1)
                y = (y + h.dy).coerceIn(0, yukseklik - 1)
                ana.post { tasi() }
            }
            // h.eylem: loop straight back so the server runs the click at the new x/y.
        }
    }

    private fun stilUygula(yeni: ImlecHesap.Stil) {
        stil = yeni
        gorunum?.setImageResource(yeni.resim)
        yerlestir()
    }

    private fun tasi() {
        val v = gorunum ?: return
        if (v.visibility != View.VISIBLE) {
            // Hidden cursor reappears where it is, without sliding across the screen.
            cizX = x.toFloat(); cizY = y.toFloat()
            v.visibility = View.VISIBLE
        }
        if (!kareBekliyor) {
            kareBekliyor = true
            Choreographer.getInstance().postFrameCallback(kare)
        }
        ana.removeCallbacks(gizle)
        ana.postDelayed(gizle, GIZLE_MS)
    }

    private fun kareCiz() {
        kareBekliyor = false
        cizX = ImlecHesap.yaklas(cizX, x.toFloat())
        cizY = ImlecHesap.yaklas(cizY, y.toFloat())
        yerlestir()
        if (cizX != x.toFloat() || cizY != y.toFloat()) {
            kareBekliyor = true
            Choreographer.getInstance().postFrameCallback(kare)
        }
    }

    private fun yerlestir() {
        val v = gorunum ?: return
        val p = yerlesim ?: return
        // Centered styles: the click point (x, y) is the middle of the image.
        val kaydir = if (stil.merkez) v.drawable?.intrinsicWidth?.div(2) ?: 0 else 0
        p.x = cizX.toInt() - kaydir
        p.y = cizY.toInt() - kaydir
        runCatching { (getSystemService(WINDOW_SERVICE) as WindowManager).updateViewLayout(v, p) }
    }

    private fun bildirim(): Notification {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(KANAL, "Telefon imleci", NotificationManager.IMPORTANCE_MIN))
        return Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_imlec)
            .setContentTitle("Telefon imleci hazır")
            .build()
    }

    companion object {
        private const val KANAL = "imlec"
        private const val BILDIRIM_ID = 4410
        private const val GIZLE_MS = 5_000L

        /** TV açılışında çağrılır; izin yoksa sessizce hiçbir şey yapmaz. */
        fun baslat(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            runCatching { context.startForegroundService(Intent(context, ImlecService::class.java)) }
        }
    }
}

/** Cursor styles chosen from the phone pad (prefs `imlec_stil`) and the glide step. */
object ImlecHesap {
    data class Stil(val resim: Int, val merkez: Boolean)

    fun stil(ad: String?): Stil = when (ad) {
        "ok_buyuk" -> Stil(R.drawable.ic_imlec, merkez = false)
        "nokta" -> Stil(R.drawable.ic_imlec_nokta, merkez = true)
        "halka" -> Stil(R.drawable.ic_imlec_halka, merkez = true)
        else -> Stil(R.drawable.ic_imlec_kucuk, merkez = false)
    }

    /** One frame toward [hedef]: covers 45 % of the gap (~100 ms at 60 fps), snaps when sub-pixel. */
    fun yaklas(simdi: Float, hedef: Float): Float {
        val fark = hedef - simdi
        return if (kotlin.math.abs(fark) < 0.6f) hedef else simdi + fark * 0.45f
    }
}
