package com.evaitec.netmovies.tv.ui

import com.evaitec.netmovies.tv.data.kullaniciMesaji
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import com.evaitec.netmovies.tv.ui.theme.nmFocusRing
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.evaitec.netmovies.tv.data.MediaItem
import com.evaitec.netmovies.tv.data.Network
import com.evaitec.netmovies.tv.input.NmBackHandler
import com.evaitec.netmovies.tv.ui.theme.NmColor
import com.evaitec.netmovies.tv.ui.theme.NmDim
import com.evaitec.netmovies.tv.ui.theme.NmType
import com.evaitec.netmovies.tv.ui.theme.nmFocusRingOnly
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Arama, Gözat'ın içinden çıkıp KENDİ ekranı oldu: büyüteç ana ekranın sol
// üstünde ve doğrudan buraya girer. Gözat'ın kendi arama kutusu duruyor —
// oradaki arama kaynak rafları içinde kalır, buradaki bağımsızdır.
//
// Durum (sorgu + sonuçlar) MainActivity'de yaşayan `SearchState`'te tutulur:
// ekran bileşimden çıkınca `remember` ölüyor ve GERİ'den dönen kullanıcı aramayı
// baştan yazmak zorunda kalıyordu (Dean: "sonrasında tekrar girersek
// bulamıyoruz").

class SearchState {
    var query by mutableStateOf("")
    var results by mutableStateOf<List<MediaItem>?>(null)
    var loading by mutableStateOf(false)
    /** Last focused grid key — re-entry and screen return land on it. */
    var tus by mutableStateOf(0)
    /** Last searched term; the live search does not re-run it when the screen returns. */
    var aranan = ""
    /** YouTube araması: "video" (varsayılan), "liste" (oynatma listesi), "0" kapalı.
     *  Kapalı: açıkken asıl diziler kısa videoların altında kalıyordu (Dean, 6 Ekim). */
    var ytMod by mutableStateOf("video")   // Dean 8 Nov: video default, order video / playlist / off
}

/** Son aranan metinler; cihazda kalır, oturum aşar. */
class SearchHistory(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("netmovies_search", Context.MODE_PRIVATE)

    fun all(): List<String> =
        prefs.getString("history", "").orEmpty()
            .split("\n")
            .filter { it.isNotBlank() }

    fun add(term: String) {
        val temiz = term.trim()
        if (temiz.isEmpty()) return
        // Aynı metin tekrar aranınca listede yukarı taşınır, ikinci kayıt açılmaz.
        val yeni = (listOf(temiz) + all().filterNot { it.equals(temiz, ignoreCase = true) }).take(MAX)
        prefs.edit().putString("history", yeni.joinToString("\n")).apply()
    }

    fun clear() = prefs.edit().remove("history").apply()

    private companion object {
        const val MAX = 40
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SearchScreen(state: SearchState, onSelect: (MediaItem) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val history = remember(context) { SearchHistory(context) }
    var gecmis by remember { mutableStateOf(history.all()) }
    var hepsiniGoster by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Keyboard choice survives app restarts (same prefs file as the history).
    val prefs = remember(context) { context.getSharedPreferences("netmovies_search", Context.MODE_PRIVATE) }
    var klavye by remember { mutableStateOf(KlavyeModu.bul(prefs.getString("klavye", null))) }

    NmBackHandler {
        // Sonuç ekranındayken GERİ arama listesine döner, oradan ana ekrana.
        if (state.results != null) state.results = null else onBack()
    }

    // Ağ hatası "sonuç yok" gibi görünmesin: ayrı mesaj + Tekrar dene.
    var aramaHatasi by remember { mutableStateOf<String?>(null) }

    var aramaIsi by remember { mutableStateOf<Job?>(null) }
    // Sesli arama (Dean, 29 Kas): kumanda mikrofonu sistemin konuşma tanımasıyla, Türkçe.
    var sesHatasi by remember { mutableStateOf<String?>(null) }

    // kaydet=false: live search from the grid keyboard; partial words must not fill history.
    fun ara(terim: String, kaydet: Boolean = true) {
        val temiz = terim.trim()
        if (temiz.isEmpty()) return
        // Only overwrite when different: trimming mid-typing would eat the space just typed.
        if (state.query.trim() != temiz) state.query = temiz
        state.aranan = temiz
        state.results = emptyList()
        state.loading = true
        aramaHatasi = null
        if (kaydet) {
            history.add(temiz)
            gecmis = history.all()
        }
        // Live search fires per pause; an older, slower reply must not overwrite a newer one.
        aramaIsi?.cancel()
        aramaIsi = scope.launch {
            state.results = try {
                Network.api.searchAll(temiz, yt = state.ytMod).result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aramaHatasi = e.kullaniciMesaji("Arama yapılamadı")
                emptyList()
            }
            state.loading = false
        }
    }

    // Debounced live search: every grid key press edits the query, a short pause searches.
    LaunchedEffect(state.query) {
        val temiz = state.query.trim()
        if (temiz == state.aranan) return@LaunchedEffect
        if (temiz.isEmpty()) {
            state.aranan = ""
            aramaIsi?.cancel()
            state.loading = false
            state.results = null
            return@LaunchedEffect
        }
        if (temiz.length < CANLI_ARAMA_EN_AZ) return@LaunchedEffect
        delay(CANLI_ARAMA_BEKLE_MS)
        ara(temiz, kaydet = false)
    }

    // A result picked from a live search is what Dean meant: that goes to history.
    val sec: (MediaItem) -> Unit = { oge ->
        history.add(state.query)
        gecmis = history.all()
        onSelect(oge)
    }

    val sesBaslatici = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { sonuc ->
        val metin = sonuc.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!metin.isNullOrBlank()) ara(metin)
    }
    fun sesBaslat() {
        val niyet = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Ne izlemek istersin?")
        // Konuşma tanıma uygulaması kaldırılmış kutuda çökme yerine düğmede uyarı.
        runCatching { sesBaslatici.launch(niyet) }.onFailure { sesHatasi = "🎤 Ses tanıma yok" }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = NmDim.SafeH)) {
        NmSearchHeader(
            title = "🔎  Arama",
            // Field always shown: it displays the grid's text and OK on it still opens
            // the system keyboard (LeanKey / phone bridge), reached with UP from the grid.
            open = true,
            query = state.query,
            onQueryChange = { state.query = it },
            onOpen = {},
            onSearch = { ara(state.query) },
            // System keyboard mode has no grid: focus starts on the field, OK opens LeanKey.
            autoFocus = klavye == KlavyeModu.NORMAL,
        )

        // YouTube varsayılan kapalı; açılırsa sonuçları listenin başında gelir.
        // Sonuç varken değiştirmek aynı metni yeniden arar.
        Row(
            modifier = Modifier.focusGroup().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("YouTube:", fontSize = NmType.Label, color = NmColor.OnSurfaceMuted)
            // Icon-only segmented control (Dean, 8 Nov): off / video / playlist.
            IkonSegment(YT_MODLAR, state.ytMod) { mod ->
                if (state.ytMod != mod) {
                    state.ytMod = mod
                    if (state.results != null && state.query.isNotBlank()) ara(state.query)
                }
            }
            SourceChip(sesHatasi ?: "🎤 Sesli", active = false, favori = false) { sesHatasi = null; sesBaslat() }
            Text("   Klavye:", fontSize = NmType.Label, color = NmColor.OnSurfaceMuted)
            KlavyeModu.entries.forEach { mod ->
                SourceChip(mod.etiket, active = klavye == mod, favori = false) {
                    klavye = mod
                    prefs.edit().putString("klavye", mod.anahtar).apply()
                }
            }
        }

        val sonucVar = !state.results.isNullOrEmpty()
        val sagdaIcerikVar = if (state.results != null) sonucVar || aramaHatasi != null else gecmis.isNotEmpty()
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(NmDim.SafeH / 2)) {
            val duzen = klavye.duzen()
            if (duzen != null) SearchKeyboard(
                duzen = duzen,
                sonTus = state.tus,
                onSonTus = { state.tus = it },
                // Returning to existing results: focus is left to the results, as before.
                ilkOdak = state.results == null,
                sagdaIcerikVar = sagdaIcerikVar,
                onTus = { state.query = tusUygula(state.query, it) },
            )
            Column(Modifier.weight(1f)) {
                when {
                    state.results != null -> {
                        // Snapshot: GERİ nulls state.results while the lazy grid still
                        // evaluates its item lambdas → NPE (crash 22 Oct 2026).
                        val sonuclar = state.results.orEmpty()
                        Text(
                            text = if (state.loading) "Aranıyor: ${state.query}…"
                                   else "Sonuç: ${state.query} (${sonuclar.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = NmType.RowTitle,
                            color = NmColor.OnSurface,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        val hata = aramaHatasi
                        if (hata != null && !state.loading) {
                            ErrorWithRetry(hata) { ara(state.query) }
                        } else if (sonuclar.isEmpty() && !state.loading) {
                            Kutu("Sonuç bulunamadı — başka bir yazım deneyin.")
                        } else {
                            LazyVerticalGrid(
                                modifier = Modifier.fillMaxSize().focusGroup(),
                                columns = GridCells.Adaptive(minSize = NmDim.GridPosterMin),
                                contentPadding = PaddingValues(bottom = NmDim.SafeV),
                                horizontalArrangement = Arrangement.spacedBy(NmDim.CardGap),
                                verticalArrangement = Arrangement.spacedBy(NmDim.CardGap),
                            ) {
                                items(sonuclar.size) { i ->
                                    val oge = sonuclar[i]
                                    BrowsePoster(oge) { sec(oge) }
                                }
                            }
                        }
                    }

                    gecmis.isEmpty() -> Kutu(if (duzen != null) "Soldaki harflerle yazın." else "Yukarıdaki alana OK ile yazın.")

                    else -> {
                        // Üstte son birkaç arama hızlı erişim için; listenin tamamı
                        // istenirse açılır (Dean: "üstte birkaç arama cümlesi, aşağı
                        // kadar doldurma, hepsini göster koyabiliriz").
                        val gosterilen = if (hepsiniGoster) gecmis else gecmis.take(KISA_GECMIS)
                        Text(
                            text = "Son Aramalar (${gecmis.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = NmType.RowTitle,
                            color = NmColor.OnSurface,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().focusGroup(),
                            contentPadding = PaddingValues(bottom = NmDim.SafeV),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(gosterilen.size) { i ->
                                GecmisSatiri(gosterilen[i]) { ara(gosterilen[i]) }
                            }
                            if (!hepsiniGoster && gecmis.size > KISA_GECMIS) {
                                item { GecmisSatiri("⤵  Hepsini göster (${gecmis.size})") { hepsiniGoster = true } }
                            }
                            item {
                                GecmisSatiri("🗑  Geçmişi temizle") {
                                    history.clear()
                                    gecmis = emptyList()
                                    hepsiniGoster = false
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val KISA_GECMIS = 6
private const val CANLI_ARAMA_EN_AZ = 2
private const val CANLI_ARAMA_BEKLE_MS = 600L

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun GecmisSatiri(metin: String, onSec: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(NmDim.CardRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) NmColor.SurfaceHigh else NmColor.Surface)
            .nmFocusRingOnly(focused, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable { onSec() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = metin,
            fontSize = NmType.Label,
            color = NmColor.OnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun Kutu(metin: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(metin, fontSize = NmType.Body, color = NmColor.OnSurfaceMuted)
    }
}

private val YT_MODLAR = listOf(
    "video" to Icons.Filled.PlayArrow,
    "liste" to Icons.AutoMirrored.Filled.PlaylistPlay,
    "0" to Icons.Filled.Block,
)

/** One pill split into icon segments; each segment is a separate focus target. */
@Composable
private fun IkonSegment(secenekler: List<Pair<String, ImageVector>>, secili: String, onSec: (String) -> Unit) {
    val dis = RoundedCornerShape(NmDim.PillRadius)
    Row(Modifier.clip(dis).background(NmColor.Surface)) {
        secenekler.forEach { (mod, ikon) ->
            var odak by remember { mutableStateOf(false) }
            val aktif = mod == secili
            Box(
                modifier = Modifier
                    .clip(dis)
                    .background(if (odak) NmColor.Primary else if (aktif) NmColor.PrimarySelected else NmColor.Surface)
                    .nmFocusRing(odak, dis)
                    .onFocusChanged { odak = it.isFocused }
                    .clickable { onSec(mod) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    ikon,
                    contentDescription = mod,
                    modifier = Modifier.size(22.dp),
                    colorFilter = ColorFilter.tint(if (odak) NmColor.OnPrimary else if (aktif) NmColor.OnSurface else NmColor.OnSurfaceMuted),
                )
            }
        }
    }
}
