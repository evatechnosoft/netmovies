package com.evaitec.netmovies.tv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.evaitec.netmovies.tv.data.MediaItem
import com.evaitec.netmovies.tv.data.Network
import com.evaitec.netmovies.tv.data.kullaniciMesaji
import com.evaitec.netmovies.tv.input.NmBackHandler
import com.evaitec.netmovies.tv.ui.theme.NmColor
import com.evaitec.netmovies.tv.ui.theme.NmDim
import com.evaitec.netmovies.tv.ui.theme.NmType
import java.net.URLEncoder

// Yerel: ev sunucusuna indirilen filmler (qBittorrent klasörleri). Sunucu bunları
// M3U eklentisinin "İndirilenler" grubu olarak yayınlıyor (Routers/indirilenler.py);
// burada ayrı sekme, Canlı TV kanallarına karışmasın (Dean, 4 Ara).
internal const val YEREL_EKLENTI = "M3UPlaylist"
internal const val YEREL_GRUP = "İndirilenler"

internal fun yerelSorgusu(): Pair<String, String> =
    URLEncoder.encode("m3u://group/$YEREL_GRUP", "UTF-8") to URLEncoder.encode(YEREL_GRUP, "UTF-8")

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun YerelScreen(onSelect: (MediaItem) -> Unit, onBack: () -> Unit) {
    var filmler by remember { mutableStateOf<List<MediaItem>?>(null) }
    var hata by remember { mutableStateOf<String?>(null) }
    var deneme by remember { mutableIntStateOf(0) }
    val ilk = remember { FocusRequester() }

    NmBackHandler { onBack() }

    LaunchedEffect(deneme) {
        hata = null
        val (url, kategori) = yerelSorgusu()
        runCatching { Network.api.getMainPage(YEREL_EKLENTI, 1, url, kategori).result }
            .onSuccess { liste -> filmler = liste.map { it.copy(plugin = YEREL_EKLENTI, category = YEREL_GRUP) } }
            .onFailure { hata = it.kullaniciMesaji("Yerel filmler alınamadı") }
    }
    LaunchedEffect(filmler) { if (!filmler.isNullOrEmpty()) runCatching { ilk.requestFocus() } }

    Column(Modifier.fillMaxSize().padding(horizontal = NmDim.SafeH, vertical = NmDim.SafeV)) {
        Text(
            text = "💾 Yerel — ${filmler?.size ?: 0} film",
            fontSize = NmType.ScreenTitle,
            fontWeight = FontWeight.Bold,
            color = NmColor.OnSurface,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        val liste = filmler
        when {
            hata != null -> ErrorWithRetry(hata!!) { deneme++ }
            liste == null -> Text("Yükleniyor…", color = NmColor.OnSurfaceMuted, fontSize = NmType.Body)
            liste.isEmpty() -> Text("Henüz indirilmiş film yok.", color = NmColor.OnSurfaceMuted, fontSize = NmType.Body)
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(liste) { i, film ->
                    Column {
                        BrowsePoster(film, if (i == 0) Modifier.focusRequester(ilk) else Modifier) { onSelect(film) }
                        Text(
                            text = film.title.orEmpty(),
                            fontSize = NmType.Caption,
                            color = NmColor.OnSurface,
                            maxLines = 2,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
