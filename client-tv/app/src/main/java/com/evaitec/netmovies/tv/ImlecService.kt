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
    private var calisiyor = false
    private val gizle = Runnable { gorunum?.visibility = View.GONE }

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
            setImageResource(R.drawable.ic_imlec)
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
            if (h.dx != 0 || h.dy != 0) {
                x = (x + h.dx).coerceIn(0, genislik - 1)
                y = (y + h.dy).coerceIn(0, yukseklik - 1)
                ana.post { tasi() }
            }
            // h.eylem: loop straight back so the server runs the click at the new x/y.
        }
    }

    private fun tasi() {
        val v = gorunum ?: return
        val p = yerlesim ?: return
        p.x = x
        p.y = y
        v.visibility = View.VISIBLE
        runCatching { (getSystemService(WINDOW_SERVICE) as WindowManager).updateViewLayout(v, p) }
        ana.removeCallbacks(gizle)
        ana.postDelayed(gizle, GIZLE_MS)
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
