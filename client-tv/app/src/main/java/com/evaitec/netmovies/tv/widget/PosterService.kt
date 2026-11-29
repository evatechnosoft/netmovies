package com.evaitec.netmovies.tv.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.evaitec.netmovies.tv.R

/**
 * Widget poster destesinin (StackView) adaptörü. Liste ağdan RemoteWidget'ta
 * çekilip saklanır; burada yalnız saklanan yanıt okunur ve posterler (disk
 * önbellekli) indirilir — onDataSetChanged arka iş parçacığında çalışır.
 */
class PosterService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Fabrika(applicationContext)

    private class Fabrika(private val context: Context) : RemoteViewsFactory {
        private var ogeler: List<RemoteWidget.Companion.Oge> = emptyList()
        private var gorseller: List<Bitmap?> = emptyList()

        override fun onCreate() = Unit
        override fun onDestroy() = Unit

        override fun onDataSetChanged() {
            ogeler = RemoteWidget.listeOgeleri(RemoteWidget.listeGovdesi(context))
            gorseller = ogeler.map { o -> o.poster.takeIf { it.isNotBlank() }?.let { RemoteWidget.gorselAl(context, it) } }
        }

        override fun getCount() = ogeler.size

        override fun getViewAt(konum: Int): RemoteViews {
            val oge = ogeler.getOrNull(konum)
            return RemoteViews(context.packageName, R.layout.widget_poster_oge).apply {
                if (oge == null) return@apply
                gorseller.getOrNull(konum)?.let { setImageViewBitmap(R.id.widget_oge_poster, it) }
                setTextViewText(R.id.widget_oge_ad, oge.baslik)
                // Template (EYLEM_OYNAT) gets this card's query as its body.
                setOnClickFillInIntent(R.id.widget_oge, Intent().putExtra(RemoteWidget.EK_GOVDE_ADI, oge.sorgu))
            }
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(konum: Int) = ogeler.getOrNull(konum)?.sorgu?.hashCode()?.toLong() ?: konum.toLong()
        override fun hasStableIds() = true
    }
}
