package com.evaitec.netmovies.tv.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Açılış ve jeneriği kendiliğinden atla (Dean, 29 Kas: her bölümde SAĞ'a basmasın).
 * Açık: açılış işareti gelince atlanır, jenerikte geri sayım beklemeden sonraki bölüm.
 */
object OtoAtla {
    private const val PREFS = "player"
    private const val KEY = "oto_atla"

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
        PlaybackLog.info("oynatma", "otomatik atla ${if (deger) "açık" else "kapalı"}")
    }
}

/** Kumandaya dokunulmadan art arda bu kadar bölüm geçilince "Hâlâ izliyor musun?" sorulur. */
const val OTO_GECIS_SINIRI = 2

/** Bir sonraki otomatik geçiş yerine durup sorulmalı mı. */
fun halaIzliyorSorulsun(otoGecisSayisi: Int): Boolean = otoGecisSayisi >= OTO_GECIS_SINIRI
