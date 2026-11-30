package com.evaitec.netmovies.tv.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * "VLC'de oynat" (Dean, 30 Kas): alternatif oynatıcı. Kaynak `harici=1` ile istenir,
 * böylece sunucu her kaynağı kendi proxy'sinden geçirir — VLC Referer/başlık gönderemez.
 */
object HariciOynatici {
    const val VLC = "org.videolan.vlc"

    /** İlk kaynağın adresi; yoksa null. Proxy'li adres tam URL gelir. */
    internal fun ilkAdres(kaynaklar: List<StreamLink>): String? =
        kaynaklar.firstOrNull { it.url.startsWith("http") }?.url

    /** Sonuç metni ekranda gösterilir. */
    suspend fun oynat(context: Context, item: MediaItem, bolum: Int?): String {
        val kaynaklar = runCatching {
            Network.api.resolveSources(
                plugin = item.plugin,
                encodedUrl = item.url,
                title = item.title,
                episode = bolum?.let { it + 1 } ?: 0,
                mode = "fast",
                harici = "1",
            ).result?.sources.orEmpty()
        }.getOrElse { return "Kaynak alınamadı" }
        val adres = ilkAdres(kaynaklar) ?: return "Kaynak bulunamadı"
        val niyet = Intent(Intent.ACTION_VIEW)
            .setPackage(VLC)
            .setDataAndType(Uri.parse(adres), "video/*")
            .putExtra("title", item.title)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(niyet)
            PlaybackLog.info("oynatma", "VLC: ${item.title}")
            "VLC açılıyor"
        } catch (_: ActivityNotFoundException) {
            "VLC kurulu değil"
        }
    }
}
