package com.evaitec.netmovies.tv.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.OndemandVideo
import com.evaitec.netmovies.tv.data.DEVAM_DIZI
import com.evaitec.netmovies.tv.data.DEVAM_FILM
import com.evaitec.netmovies.tv.data.KisiselDuzen
import com.evaitec.netmovies.tv.data.baslikAnahtari
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.evaitec.netmovies.tv.input.NmBackHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.evaitec.netmovies.tv.HomeState
import com.evaitec.netmovies.tv.HomeViewModel
import com.evaitec.netmovies.tv.BuildConfig
import com.evaitec.netmovies.tv.data.ServerResolver
import com.evaitec.netmovies.tv.UpdateUi
import com.evaitec.netmovies.tv.UpdateViewModel
import com.evaitec.netmovies.tv.data.Library
import com.evaitec.netmovies.tv.data.MediaItem
import com.evaitec.netmovies.tv.data.Network
import com.evaitec.netmovies.tv.data.encodedUrl
import com.evaitec.netmovies.tv.data.episodeRef
import com.evaitec.netmovies.tv.data.parseEpisodeRef
import com.evaitec.netmovies.tv.ui.theme.NmColor
import com.evaitec.netmovies.tv.ui.theme.NmDim
import com.evaitec.netmovies.tv.ui.theme.NmType
import com.evaitec.netmovies.tv.ui.theme.nmBottomScrim
import com.evaitec.netmovies.tv.ui.theme.nmFocusRing
import com.evaitec.netmovies.tv.ui.theme.nmFocusRingOnly
import com.evaitec.netmovies.tv.ui.theme.nmFocusScale
import com.evaitec.netmovies.tv.ui.theme.nmScale

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TvTopBarButton(
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    compact: Boolean = false,   // yazısız ikon butonu (⚙ / 📱): dar, kare-ye yakın
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale = nmFocusScale(isFocused, label = "topBarBtnScale")
    val shape = RoundedCornerShape(NmDim.PillRadius)

    Box(
        modifier = modifier
            .nmScale(scale)
            .clip(shape)
            .background(if (isFocused) NmColor.Primary else NmColor.SurfaceHigh)
            .nmFocusRing(isFocused, shape)
            // `combinedClickable` zaten odaklanabilir yapar; ayrıca `focusable()`
            // eklemek buton başına İKİ odak hedefi üretiyordu — odak boş hedefe
            // düşünce OK basışı hiçbir yere gitmiyordu (Ayarlar açılmıyordu).
            .onFocusChanged { isFocused = it.isFocused }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = if (compact) 12.dp else 20.dp, vertical = if (compact) 8.dp else 11.dp),
    ) {
        Text(
            text = label,
            color = if (isFocused) NmColor.OnPrimary else NmColor.OnSurface,
            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
            fontSize = NmType.Label,
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeScreen(
    // Ekranın yeri (kaydırma, raf ve poster odağı) — oynatıcıdan GERİ ile
    // dönüldüğünde aynı posterde kalınsın diye DIŞARIDA tutulur.
    position: HomePosition,
    onSelect: (MediaItem) -> Unit,
    // Uzun-bas menüsünden bölüm seçildi: TV'de o bölüm açılır, telefonda TV'ye
    // o bölümle gönderilir.
    onSelectEpisode: (MediaItem, Int) -> Unit,
    // Telefonda kart TV'ye komut gönderir: tek dokunuşta gitmesin, önce menü
    // açılsın (Dean: "çok hızlı TV'ye yolluyor, kaydırmak için basmamla birlikte").
    // Televizyonda dokunuş zaten içeriği açar, menü uzun basışta.
    onExit: () -> Unit,
    onOpenBrowse: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenKeyMap: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenChannels: () -> Unit,
    library: Library,
    onOpenYerel: () -> Unit = {},
    onOpenRemote: () -> Unit = {},
    onOpenTemizle: () -> Unit = {},
    vm: HomeViewModel = viewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()

    when (val s = state) {
        is HomeState.Loading -> Center("Yükleniyor…")
        is HomeState.Error   -> {
            // İçerik yüklenemese bile Favoriler/İzlenenler doluysa onları göster.
            if (library.favorites.isEmpty() && library.watched.isEmpty()) {
                ErrorWithRetry(s.message, onRetry = vm::tekrarDene)
            } else {
                CategoryRows(position, emptyList(), library, onSelect, onSelectEpisode, onExit, onOpenBrowse, onOpenSearch, onOpenKeyMap, onOpenVault, onOpenAdmin, onOpenFollowing, onOpenAgenda, onOpenChannels, onOpenRemote, onOpenTemizle, onOpenYerel)
            }
        }
        is HomeState.Ready   -> {
            if (s.items.isEmpty() && library.favorites.isEmpty() && library.watched.isEmpty()) {
                ErrorWithRetry("İçerik yok", onRetry = vm::tekrarDene)
            } else {
                CategoryRows(position, s.items, library, onSelect, onSelectEpisode, onExit, onOpenBrowse, onOpenSearch, onOpenKeyMap, onOpenVault, onOpenAdmin, onOpenFollowing, onOpenAgenda, onOpenChannels, onOpenRemote, onOpenTemizle, onOpenYerel)
            }
        }
    }
}

// Bir rafın ana sayfada görünmesi için gereken en az poster sayısı.
private const val MIN_ROW_ITEMS = 4

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun CategoryRows(
    position: HomePosition,
    items: List<MediaItem>,
    library: Library,
    onSelect: (MediaItem) -> Unit,
    onSelectEpisode: (MediaItem, Int) -> Unit,
    onExit: () -> Unit,
    onOpenBrowse: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenKeyMap: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenRemote: () -> Unit = {},
    onOpenTemizle: () -> Unit = {},
    onOpenYerel: () -> Unit = {},
) {
    // Kategoriye göre grupla (web ana sayfadaki yatay raylar gibi). Sıra korunur.
    // Tek-iki posterlik raflar elenir: M3U grup adları ("Business", "Animation;Kids")
    // ekranı bir ton boş rafla dolduruyordu ve aşağı inmek işkenceydi.
    // Kaynağın "Yerli" adları Dean'in diliyle; aynı içerik iki tipten (serie +
    // serie_local) ya da iki sağlayıcıdan gelip rafta iki kez görünüyordu —
    // başlıkla tekilleşir.
    // "Bunu gösterme" denen başlıklar raflardan düşer (kişisel listelerden değil).
    val gizliBasliklar = KisiselDuzen.gizliBasliklar
    val groups = remember(items, gizliBasliklar) {
        items.filterNot { baslikAnahtari(it.title) in gizliBasliklar }
            .groupBy { rafAdi(it.category) }
            .mapValues { (_, v) -> v.distinctBy { it.title?.trim()?.lowercase() ?: it.url } }
            .filter { (k, v) -> v.size >= MIN_ROW_ITEMS || k == HomeViewModel.KANALLARIM_RAFI }
    }
    // Kişisel listeler TEK blok, ana sayfanın en üstünde: segment çipleri, altında
    // seçili listenin TAM ızgarası (Dean, 29 Eylül gece: "raf değil, poster sayfası").
    // İlk üçü Dean'in istediği; Takip/İzlenecek başka yerde görünmediği için sonda.
    // Boş liste çip olarak görünmez. Sırayı Dean çipe basılı tutup değiştirir
    // (Gözat kaynak çipleriyle aynı jest); sıra sunucuda (prefs).
    LaunchedEffect(Unit) { KisiselDuzen.yukle() }
    val segmentSirasi = KisiselDuzen.segmentSirasi
    val gizliSegmentler = KisiselDuzen.gizliSegmentler
    val segmentler = remember(library.watched, library.kayitlar, library.izlenen, library.favorites, library.izlenecek, library.takip, segmentSirasi, gizliSegmentler) {
        val (devamDizi, devamFilm) = library.watched.partition { it.mediaType == "serie" }
        listOf(
            DEVAM_DIZI to devamDizi,
            DEVAM_FILM to devamFilm,
            // Dizi başına TEK kart (Dean, 4 Ekim: "bölümler kendi içinde olmalı"): kart
            // diziyi açar, bölümler listede ● ile görünür. Rozet: bölüm sayısı + durum.
            "Kayıtlar" to library.kayitlar.groupBy { it.title.orEmpty().lowercase() }.values.map { grup ->
                val sirali = grup.sortedBy { parseEpisodeRef(it.episodeRef)?.let { (s, b) -> s * 1000 + b } ?: 0 }
                if (sirali.size == 1) sirali[0] else sirali.last().copy(
                    episodeRef = "",
                    lang = listOf("${sirali.size} bölüm") + sirali.flatMap { it.lang }.filter { it != Library.REC && !it.startsWith("S") }.distinct().take(1) + Library.REC,
                )
            }.sortedBy { it.title.orEmpty().lowercase() },
            "İzlediklerim" to library.izlenen.toList(),
            "Favoriler" to library.favorites.toList(),
            "Takip" to library.takip.toList(),
            "İzlenecek" to library.izlenecek.toList(),
        ).filter { it.second.isNotEmpty() && it.first !in gizliSegmentler }.let { liste ->
            val sira = siralaCipler(liste.map { it.first }, segmentSirasi)
            liste.sortedBy { sira.indexOf(it.first) }
        }
    }
    val secili = segmentler.firstOrNull { it.first == position.segment } ?: segmentler.firstOrNull()
    // Raf sırası Dean'in (29 Eylül): kişisel blok, Türk dizileri, Kanallarım,
    // Türkçe film, Türkçe dublaj dizi, Yeni Çıkanlar, gerisi.
    // remember ŞART: bu liste 500+ öğe taşıyor ve her recomposition'da yeniden
    // kurulursa raflar arasında gezinmek takılıyor.
    // Dean raf sırasını/gizliliği "Rafları düzenle"den değiştirir; kayıtlı sıra
    // varsayılanın üstüne biner, yeni raf varsayılan yerinden sona eklenir.
    val rafSirasi = KisiselDuzen.rafSirasi
    val gizliRaflar = KisiselDuzen.gizliRaflar
    val tumRaflar = remember(groups, secili) {
        val kalan = LinkedHashMap(groups)
        if (secili != null) kalan[KISISEL] = secili.second
        val once = RAF_SIRASI.mapNotNull { k -> kalan.remove(k)?.let { k to it } }
        once + kalan.toList()
    }
    val sections = remember(tumRaflar, rafSirasi, gizliRaflar) {
        val sira = siralaCipler(tumRaflar.map { it.first }, rafSirasi)
        tumRaflar.filterNot { it.first in gizliRaflar }.sortedBy { sira.indexOf(it.first) }
    }
    // Segment çiplerinin odak isteyicileri: şeritten YUKARI seçili çipe döner
    // (geometrik arama en yakın çipe gidiyordu, seçili olana değil).
    val cipOdak = remember { mutableMapOf<String, FocusRequester>() }

    // Kumanda yoklaması BURADA DEĞİL: tek döngü MainActivity'de. Ekran başına
    // döngü kurulduğunda oynatıcı açıkken kumanda ölüyordu (bkz. data/RemoteBus.kt).

    // Poster uzun-bas menüsü.
    var menuItem by remember { mutableStateOf<MediaItem?>(null) }

    // Ayarlar menüsü durumu
    var showSettingsMenu by remember { mutableStateOf(false) }
    var showRafDuzenle by remember { mutableStateOf(false) }

    // Başlangıç odağı — yoksa D-pad'de hiçbir şey seçilemiyor. Hedef ilk poster
    // DEĞİL, son kalınan poster: oynatıcıdan dönüşte kullanıcı çıktığı içeriği
    // bulmalı. Liste kısaldıysa (katalog tazelendi) sona kırpılır.
    val firstFocus = remember { FocusRequester() }
    val listState = position.listState
    val targetRow = position.row.coerceIn(0, (sections.size - 1).coerceAtLeast(0))
    val targetCard = position.card.coerceAtLeast(0)
    val firstKey = sections.firstOrNull()?.first
    LaunchedEffect(firstKey, sections.size) {
        if (targetRow > 0) runCatching { listState.scrollToItem(targetRow + 1) }  // 0 = TopBar
        repeat(6) {
            if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            withFrameNanos {}
        }
    }

    // Pad kapanınca odak raflara geri verilir. Pad'den listeden çıkarılan içerik
    // raftan da kalkıyor; odak o kartla birlikte yok oluyor, ne pad ne imleç
    // kalıyordu (Dean, 1 Ekim: "hiçbir şey hareket etmiyor"). Hedef kart sona kırpılır.
    LaunchedEffect(menuItem == null) {
        if (menuItem != null) return@LaunchedEffect
        repeat(6) {
            withFrameNanos {}
            if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }

    // GERİ tuşu: listede aşağıdayken uygulamadan ATMAZ — önce en üste döner.
    // TV alışkanlığı bu; kullanıcı rafların arasında gezerken yanlışlıkla çıkmasın.
    // En üstteyken ikinci GERİ çıkışa gider.
    val scope = rememberCoroutineScope()
    val atTop by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 } }
    // Modal (Ayarlar / poster menüsü) açıkken bu handler DEVRE DIŞI: GERİ tuşu
    // modalı kapatmalı, uygulamadan atmamalı. Modalın kendi handler'ı devralır.
    val modalOpen = showSettingsMenu || showRafDuzenle || menuItem != null
    val context = androidx.compose.ui.platform.LocalContext.current
    NmBackHandler(enabled = !modalOpen) {
        if (atTop) {
            // Ana ekranda tek GERİ artık çıkmıyor; çıkış GERİ'yi BASILI TUTMAK
            // (MainActivity.dispatchKeyEvent) ya da HOME. Yanlışlıkla bir basış
            // uygulamayı kapatıyordu (Dean). Sessiz kalınca GERİ "bozuk" sanılıyor.
            android.widget.Toast.makeText(context, "Çıkmak için GERİ'yi basılı tut", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            position.toTop()   // odak isteyicisi ilk postere taşınsın
            scope.launch {
                // Odak ÖNCE en üste alınır: sırası ters olunca liste 0'a kayıyor,
                // odak hâlâ aşağıdaki rafta kaldığı için Compose hemen geri
                // kaydırıyordu — GERİ "başa dönmüyor, raflar arası geziyor"
                // gibi görünüyordu (Dean).
                runCatching { firstFocus.requestFocus() }
                listState.animateScrollToItem(0)
                repeat(4) {
                    withFrameNanos {}
                    if (runCatching { firstFocus.requestFocus() }.isSuccess) return@launch
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            // Modal açıkken arkadaki raflar odak aramasından çıkarılır. Yoksa D-pad
            // aşağı basınca odak menüden çıkıp posterlerde geziniyordu.
            modifier = Modifier.fillMaxSize().focusProperties { canFocus = !modalOpen },
            contentPadding = PaddingValues(top = NmDim.SafeV, bottom = NmDim.SafeV + 16.dp),
            verticalArrangement = Arrangement.spacedBy(NmDim.RowGap),
        ) {
            item {
                TopBar(
                    onOpenBrowse = onOpenBrowse,
                    onOpenSearch = onOpenSearch,
                    onOpenRemote = onOpenRemote,
                    onOpenChannels = onOpenChannels,
                    onOpenAgenda = onOpenAgenda,
                    onOpenFollowing = onOpenFollowing,
                    onOpenYerel = onOpenYerel,
                    onOpenSettings = { showSettingsMenu = true },
                )
            }

            sections.forEachIndexed { sIndex, (title, list) ->
                // Başlık ve raf TEK öğe: ayrı öğelerken odak, henüz oluşturulmamış
                // alt raflara geçemiyor ve liste ortada takılıyordu (Dean: "gerilim
                // kalıyor ama oraya kadar inmiyor").
                item(key = "raf-$title") {
                    // Yatay kaydırma da geri verilir: odak uzaktaki bir karttaysa
                    // raf o karta kaydırılmazsa odak ekran dışında kalır.
                    val kisisel = title == KISISEL
                    // Segment değişince şerit baştan başlar.
                    val rowState = remember(if (kisisel) secili?.first else null) { LazyListState() }
                    LaunchedEffect(rowState, list.size) {
                        if (sIndex == targetRow && targetCard > 0) {
                            runCatching { rowState.scrollToItem(targetCard.coerceAtMost(list.lastIndex)) }
                        }
                    }
                    Column {
                        if (kisisel) {
                            // SAĞ/SOL çipten çipe geçer ve odaklanan çip seçilir;
                            // AŞAĞI şeride iner. Basılı tut → taşı (Tasima.kt).
                            val tasima = rememberTasima(segmentler.map { it.first }, segmentSirasi, KisiselDuzen::segmentSirasiYaz)
                            val segmentHarita = segmentler.toMap()
                            Row(
                                modifier = Modifier
                                    .focusGroup()
                                    .padding(start = com.evaitec.netmovies.tv.ui.theme.nmKenar()),
                                horizontalArrangement = Arrangement.spacedBy(NmDim.ChipGap),
                            ) {
                                tasima.sira.forEach { ad ->
                                  val liste = segmentHarita[ad].orEmpty()
                                  // key: taşınan çip aynı düğüm kalsın, odak onunla gitsin.
                                  androidx.compose.runtime.key(ad) {
                                    SegmentChip(
                                        label = if (tasima.tasinan == ad) tasimaEtiketi(ad) else "$ad  ${liste.size}",
                                        active = ad == secili?.first,
                                        tasiniyor = tasima.tasinan == ad,
                                        onLongPress = { tasima.baslat(ad) },
                                        onMove = { tasima.tasi(it) },
                                        modifier = Modifier
                                            .focusRequester(cipOdak.getOrPut(ad) { FocusRequester() })
                                            .onFocusChanged {
                                                if (it.isFocused && position.segment != ad) {
                                                    position.segment = ad
                                                    position.row = sIndex
                                                    position.card = 0
                                                }
                                            },
                                        onClick = {
                                            if (tasima.tasinan != null) tasima.bitir() else position.segment = ad
                                        },
                                        onFocusLost = { if (tasima.tasinan == ad) tasima.bitir() },
                                    )
                                  }
                                }
                            }
                            TasimaIpucu(
                                tasima.tasinan != null,
                                Modifier.padding(start = com.evaitec.netmovies.tv.ui.theme.nmKenar()),
                            )
                        } else {
                            Text(
                                text = title,
                                fontWeight = FontWeight.Medium,
                                fontSize = NmType.RowTitle,
                                color = NmColor.OnSurfaceMuted,
                                modifier = Modifier.padding(start = com.evaitec.netmovies.tv.ui.theme.nmKenar()),
                            )
                        }
                        val telefon = com.evaitec.netmovies.tv.ui.theme.nmTelefon()
                        val izgaraSutun = if (telefon) 5 else NmDim.RafPosterAdedi
                        val izgaraGenislik = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp -
                            com.evaitec.netmovies.tv.ui.theme.nmKenar() * 2 - NmDim.CardGap * (izgaraSutun - 1)) / izgaraSutun
                        val kart: @Composable (Int, MediaItem, Boolean) -> Unit = { index, item, ustSira ->
                            val hedef = sIndex == targetRow &&
                                index == targetCard.coerceAtMost(list.lastIndex)
                            val yukari = if (kisisel && ustSira) secili?.first?.let { cipOdak[it] } else null
                            // Telefonda kişisel ızgara 5 sütun: raf kartı (3,3'lük) fazla iri
                            // kalıyordu, ekrana az şey sığıyordu (Dean, 30 Eylül). Dıştaki
                            // width kazanır, PosterCard'ın raf genişliği ezilir.
                            val cardModifier = (if (hedef) Modifier.focusRequester(firstFocus) else Modifier)
                                .then(if (kisisel && telefon) Modifier.width(izgaraGenislik) else Modifier)
                                .then(if (yukari != null) Modifier.focusProperties { up = yukari } else Modifier)
                                .onFocusChanged {
                                    if (it.isFocused) { position.row = sIndex; position.card = index }
                                }
                            PosterCard(
                                item = item,
                                isFavorite = library.isFavorite(item),
                                kayitli = library.kayitli(item),
                                progress = library.progress[item.url] ?: 0f,
                                onClick = { onSelect(item) },
                                onLongPress = { menuItem = item },
                                modifier = cardModifier,
                            )
                        }
                        if (kisisel) {
                            // Izgara: LazyColumn içinde tembel ızgara kurulamaz; liste
                            // en fazla birkaç düzine, düz satırlar yeter.
                            val sutun = izgaraSutun
                            Column(
                                modifier = Modifier
                                    .focusGroup()
                                    .padding(horizontal = com.evaitec.netmovies.tv.ui.theme.nmKenar(), vertical = NmDim.RowPadV),
                                verticalArrangement = Arrangement.spacedBy(NmDim.CardGap),
                            ) {
                                list.chunked(sutun).forEachIndexed { satir, parca ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(NmDim.CardGap)) {
                                        parca.forEachIndexed { i, item -> kart(satir * sutun + i, item, satir == 0) }
                                    }
                                }
                            }
                        } else LazyRow(
                            modifier = Modifier.focusGroup(),
                            state = rowState,
                            contentPadding = PaddingValues(horizontal = com.evaitec.netmovies.tv.ui.theme.nmKenar(), vertical = NmDim.RowPadV),
                            horizontalArrangement = Arrangement.spacedBy(NmDim.CardGap),
                        ) {
                            // Anahtar: aynı içerik iki rafta olabildiği için indeksle eşsizleşir.
                            itemsIndexed(list, key = { index, it -> "${it.url}#$index" }) { index, item ->
                                kart(index, item, true)
                            }
                        }
                    }
                }
            }
        }

        menuItem?.let { item ->
            PosterMenu(
                item = item,
                library = library,
                onPlay = { menuItem = null; onSelect(item) },
                onPlayEpisode = { idx -> menuItem = null; onSelectEpisode(item, idx) },
                // Benzer seçimi aramadan bir katalog kartı döndürür: pad kapanmaz,
                // o içeriğe geçer — "benzerinin benzeri" zinciri tek ekranda gezilir.
                onOpenItem = { bulunan -> menuItem = bulunan },
                onClose = { menuItem = null },
            )
        }

        if (showRafDuzenle) {
            RafDuzenleMenu(
                raflar = tumRaflar.map { it.first },
                onClose = { showRafDuzenle = false },
            )
        }

        if (showSettingsMenu) {
            SettingsMenu(
                onOpenKeyMap = onOpenKeyMap,
                onOpenVault = onOpenVault,
                onOpenAdmin = onOpenAdmin,
                onOpenChannels = onOpenChannels,
                onOpenTemizle = onOpenTemizle,
                onOpenRafDuzenle = { showRafDuzenle = true },
                onClose = { showSettingsMenu = false }
            )
        }
    }
}

// Kişisel bloğun LazyColumn anahtarı; gerçek bir kategori adı olamaz.
private const val KISISEL = "@@kisisel"

// Kişisel bloğun varsayılan sekme sırası (boş olanlar ana sayfada görünmez).
private val SEGMENT_ADLARI = listOf(DEVAM_DIZI, DEVAM_FILM, "Kayıtlar", "İzlediklerim", "Favoriler", "Takip", "İzlenecek")

private val RAF_SIRASI = listOf(
    KISISEL,
    "Türk Dizileri",
    HomeViewModel.KANALLARIM_RAFI,
    "Türkçe Filmler",
    HomeViewModel.DUBLAJ_RAFI,
    "Yeni Çıkanlar",
)

internal fun rafAdi(kategori: String?): String = when (val k = kategori?.takeIf { it.isNotBlank() }) {
    null -> "Yeni Çıkanlar"
    "Yerli Diziler" -> "Türk Dizileri"
    "Yerli Filmler" -> "Türkçe Filmler"
    else -> k
}

// Kişisel blok segmenti: seçili = soluk mor zemin, odak = dolu mor + beyaz halka.
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SegmentChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tasiniyor: Boolean = false,
    onLongPress: () -> Unit = {},
    onMove: (Int) -> Unit = {},
    onFocusLost: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(NmDim.PillRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    tasiniyor -> NmColor.Star
                    focused -> NmColor.Primary
                    active -> NmColor.PrimarySelected
                    else -> NmColor.Surface
                },
            )
            .nmFocusRing(focused, shape)
            .onFocusChanged {
                if (focused && !it.isFocused) onFocusLost()
                focused = it.isFocused
            }
            .tasimaTuslari(tasiniyor, onLongPress, onMove, onClick)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            fontSize = NmType.RowTitle,
            maxLines = 1,
            fontWeight = if (active || focused || tasiniyor) FontWeight.Bold else FontWeight.Normal,
            color = when {
                tasiniyor -> androidx.compose.ui.graphics.Color.Black
                focused -> NmColor.OnPrimary
                else -> NmColor.OnSurface
            },
        )
    }
}

// Üst bar bir GEZİNME çubuğudur: marka (ana sayfa) + Canlı TV · Ajanda · Listem.
// Bu üçü Ayarlar menüsünün içine gömülüydü; en çok kullanılan ekranlar iki adım
// uzaktaydı (Dean: "üstünde gezebilelim, yanına diğerlerini koyalım").
// Arama tam genişlikte bir çubuktu ve bandın tamamını yiyordu — küçük bir büyüteç
// düğmesine indi, sekmelere yer açtı.
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun TopBar(
    onOpenBrowse: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenYerel: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    // Telefonda yedi öğe tek satıra sığmıyordu; son düğmeler ekran dışına taşıyordu.
    // Telefonda daha dar aralık, daha küçük logo var. 📱 düğmesi yok: telefon zaten kumandanın kendisi.
    val telefon = com.evaitec.netmovies.tv.ui.theme.nmTelefon()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusGroup()
            .padding(horizontal = com.evaitec.netmovies.tv.ui.theme.nmKenar(), vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(if (telefon) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        var odakAdi by remember { mutableStateOf<String?>(null) }
        fun ad(isim: String) = Modifier.onFocusChanged {
            if (it.isFocused) odakAdi = isim else if (odakAdi == isim) odakAdi = null
        }
        val updateVm: UpdateViewModel = viewModel()
        val guncelleme by updateVm.ui.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { updateVm.recheckIfStale() }
        // Güncelleme varken marka kısalır, düğme onun yerine oturur: satır uzamasın
        // (Dean, 3 Ekim: "ismin yerine gelsin, kısa isim ve güncelle butonu").
        val guncellemeVar = guncelleme !is UpdateUi.Idle && guncelleme !is UpdateUi.UpToDate
        Text(
            text = if (guncellemeVar) "NM" else "NetMovies",
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (telefon) NmType.Body else NmType.Wordmark,
            color = NmColor.Primary,
            maxLines = 1,
            modifier = Modifier.padding(end = 4.dp),
        )
        // Güncelleme ayrı bir şeritti (UpdateBanner, üst barın ÜSTÜNDE): D-pad yukarı
        // çıkarken önce bar düğmelerinde geziyor, sonra bir satır daha çıkıyordu
        // (Dean: "tek satırda her şey olsun"). Şimdi markanın yanında bir düğme;
        // güncel/boşta iken görünmez.
        when (val u = guncelleme) {
            is UpdateUi.Available ->
                TvTopBarButton("⬆ ${u.info.tag}", onClick = { updateVm.download(u.info) }, compact = true, modifier = ad("Güncelle"))
            is UpdateUi.NeedsPermission ->
                TvTopBarButton("🔓 İzin", onClick = { updateVm.grantInstallPermission(u.info) }, compact = true, modifier = ad("Kurulum izni"))
            is UpdateUi.Downloading ->
                TvTopBarButton("⏬ ${u.tag}", onClick = {}, compact = true, modifier = ad("İndiriliyor"))
            is UpdateUi.Opened ->
                TvTopBarButton("📦 ${u.tag}", onClick = {}, compact = true, modifier = ad("Kurulum açıldı"))
            is UpdateUi.Failed ->
                TvTopBarButton("⚠", onClick = { updateVm.check(verbose = true) }, compact = true, modifier = ad("Güncelleme kontrol edilemedi — tekrar"))
            UpdateUi.Idle, is UpdateUi.UpToDate -> {}
        }
        // Büyüteç SOL BAŞTA: en sık kullanılan giriş, sağ uçta kaybolmasın
        // (Dean: "arama butonu ana ekran sol üstte olsun, sadece büyüteç").
        // Artık Gözat'ı değil kendi arama ekranını açıyor; Gözat'ın kendi
        // arama kutusu yerinde duruyor.
        // Hepsi yalnız İKON: metinli düğmeler dar ekranda satır sarıyor ve
        // "Aja/nda" gibi kırpılmış etiketler çıkıyordu (Dean: "üstte yazılar
        // kalmasın"). Gözat aramanın hemen yanında, başta.
        // İkonun adı yalnız odaktayken, ikonların sağında tek yerde yazılır: kalıcı
        // yazı yok (Dean'in isteği), ama "🗓 neydi?" diye basıp denemek de gerekmez.
        TvTopBarButton("🔎", onClick = onOpenSearch, compact = true, modifier = ad("Ara"))
        TvTopBarButton("▦", onClick = onOpenBrowse, compact = true, modifier = ad("Kaynaklar"))
        TvTopBarButton("🗓", onClick = onOpenAgenda, compact = true, modifier = ad("Ajanda"))
        TvTopBarButton("★", onClick = onOpenFollowing, compact = true, modifier = ad("Listem"))
        TvTopBarButton("💾", onClick = onOpenYerel, compact = true, modifier = ad("Yerel"))
        if (telefon) {
            val baglam = androidx.compose.ui.platform.LocalContext.current
            TvTopBarButton("🖱️", onClick = {
                baglam.startActivity(android.content.Intent(baglam, com.evaitec.netmovies.tv.widget.FareActivity::class.java))
            }, compact = true, modifier = ad("Fare"))
        }
        Text(
            text = odakAdi.orEmpty(),
            fontSize = NmType.Label,
            color = NmColor.OnSurfaceMuted,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        // 📱 kumanda düğmesi kaldırıldı (Dean: "TV sürümünde kumanda kalksın"); telefon zaten kumanda.
        TvTopBarButton("⚙", onClick = onOpenSettings, compact = true, modifier = ad("Ayarlar"))
    }
}

// 📱: tek dokunuş, uygulama içinde RemoteScreen (tarayıcıya atmaz).

// OK bu süre basılı kalırsa posterde joystick açılır (kumanda tekrar yollamasa da).
private const val UZUN_BASIS_MS = 500L

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun PosterCard(
    item: MediaItem,
    isFavorite: Boolean,
    kayitli: Boolean = false,
    progress: Float = 0f,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // D-pad focus → "büyüteç": kart büyür, beyaz odak halkası, üstte kalır.
    // combinedClickable → OK tek bas = oynat, OK basılı tut = menü (favori vb.).
    var focused by remember { mutableStateOf(false) }
    // `combinedClickable(onLongClick=)` yalnız DOKUNMADA tetikleniyor: kumandanın
    // OK'unu basılı tutmak hiçbir şey yapmıyordu (Dean, hem LG hem Mi Box).
    // Framework uzun basışta ACTION_DOWN'u FLAG_LONG_PRESS / repeatCount>0 ile
    // tekrarlar; bırakıştaki ACTION_UP yutulur, yoksa menü açılır açılmaz
    // arkasından kart da açılır.
    var uzunBasildi by remember { mutableStateOf(false) }
    // Kumanda yolu: onKeyEvent clickable'dan SONRA duruyordu — odak hedefinin altında
    // kaldığı için olay ona hiç ulaşmıyordu; uzun basış Mi Box'ta hiç açılmadı.
    // onPreviewKeyEvent clickable'dan ÖNCE: OK'un tamamı burada, tek-bas/uzun-bas
    // kararı tek yerde. Tekrar göndermeyen kumanda için süre dolunca da açılır.
    val scope = rememberCoroutineScope()
    var uzunZamanlayici by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val uzunBas = {
        if (!uzunBasildi) {
            uzunBasildi = true
            onLongPress()
        }
    }
    val scale = nmFocusScale(focused, NmDim.FocusScaleCard, label = "posterScale")
    val shape = RoundedCornerShape(NmDim.CardRadius)
    Box(
        modifier = modifier
            .width(com.evaitec.netmovies.tv.ui.theme.nmRafPosterGenisligi())
            .aspectRatio(2f / 3f)
            .nmScale(scale)
            .zIndex(if (focused) 1f else 0f)
            .clip(shape)
            .background(NmColor.SurfaceHigh)
            .nmFocusRingOnly(focused, shape)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { ke ->
                val ne = ke.nativeKeyEvent
                if (ne.keyCode != android.view.KeyEvent.KEYCODE_DPAD_CENTER &&
                    ne.keyCode != android.view.KeyEvent.KEYCODE_ENTER &&
                    ne.keyCode != android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                ) {
                    false
                } else {
                    when (ne.action) {
                        android.view.KeyEvent.ACTION_DOWN ->
                            if (ne.repeatCount == 0) {
                                uzunBasildi = false
                                uzunZamanlayici?.cancel()
                                uzunZamanlayici = scope.launch {
                                    kotlinx.coroutines.delay(UZUN_BASIS_MS)
                                    uzunBas()
                                }
                            } else if (ne.isLongPress || ne.repeatCount > 0) {
                                uzunBas()
                            }
                        android.view.KeyEvent.ACTION_UP -> {
                            uzunZamanlayici?.cancel()
                            if (!uzunBasildi) onClick()
                            uzunBasildi = false
                        }
                    }
                    true
                }
            }
            // Dokunma yolu (telefon): uzun basış pointer'la burada.
            .combinedClickable(onClick = onClick, onLongClick = onLongPress),
    ) {
        PosterImage(poster = item.poster, title = item.title)
        // Başlık degradesi — poster ne olursa olsun yazı okunur kalsın.
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(64.dp)
                .background(nmBottomScrim),
        )
        // İzlenen oran — Devam Et rafında nerede kaldığın tek bakışta görünsün.
        if (progress > 0f) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(NmColor.TrackIdle),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(NmColor.Primary),
                )
            }
        }
        if (isFavorite) {
            Text(
                text = "★",
                color = NmColor.Star,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
            )
        }
        // Hazır kaydı var: sol üstte kırmızı ● (internetsiz oynar); puan yanına kayar.
        if (kayitli) {
            Text(
                text = Library.REC,
                color = NmColor.Rec,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            )
        }
        // TMDB puanı — sol üstte, okunsun diye kendi zemininde.
        item.rating?.let { puan ->
            Text(
                text = "★ %.1f".format(puan),
                color = NmColor.Star,
                fontSize = NmType.Caption,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = if (kayitli) 26.dp else 6.dp, top = 6.dp)
                    .clip(RoundedCornerShape(NmDim.PillRadius))
                    .background(NmColor.ScrimSoft)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        // Başlık sol altta, dil rozetleri sağ alt köşede tek harf (A = altyazı,
        // D = dublaj). Üç tam etiket dar kartta sığmayıp "O/R/J" diye dikey
        // kırılıyordu (Dean, 8 Ekim: "A ve D sadece köşe bandı kalsın alt sağda").
        // Aynı satırda durdukları için başlık kaç satır olursa olsun çakışmazlar.
        val rozetler = item.lang.mapNotNull {
            when (it) {
                "ALT"       -> "A"
                "DUB"       -> "D"
                // Sunucu, hiçbir sağlayıcısı kaynak vermeyen yeni filmi böyle işaretler.
                "SINEMA"    -> "Sinemada"
                "YAKINDA"   -> "Yakında"
                Library.REC -> it
                else        -> null
            }
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 8.dp, end = 6.dp, bottom = 7.dp),
        ) {
            Text(
                text = item.title.orEmpty(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontSize = NmType.Label,
                lineHeight = NmType.Label * 1.15f,
                color = NmColor.OnSurface,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f),
            )
            if (rozetler.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(NmDim.PillRadius))
                        .background(NmColor.ScrimSoft)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    rozetler.forEach { rozet ->
                        Text(
                            text = rozet,
                            maxLines = 1,
                            softWrap = false,
                            fontSize = NmType.Caption,
                            fontWeight = FontWeight.Bold,
                            color = when (rozet) {
                                "D"         -> NmColor.Primary
                                Library.REC -> NmColor.Rec
                                else        -> NmColor.OnSurface
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Menüdeki kaynak yoklamasının hâli. Oynat satırının sonuna yazılır ki basmadan
 * önce çalışıp çalışmayacağı görünsün.
 */
private sealed interface Yoklama {
    object Baslamadi : Yoklama
    object Suruyor : Yoklama
    /** `diller` sunucunun dil etiketleri — dublaj var mı, basmadan önce görünsün. */
    data class Bulundu(val adet: Int, val diller: List<String> = emptyList()) : Yoklama
    object Yok : Yoklama

    fun kuyruk(): String = when (this) {
        Baslamadi     -> ""
        Suruyor       -> "   ·  kaynak yoklanıyor…"
        is Bulundu    -> "   ·  $adet kaynak ✓" + diller.joinToString(", ", prefix = "  ·  ").takeIf { diller.isNotEmpty() }.orEmpty()
        Yok           -> "   ·  kaynak bulunamadı"
    }
}

// Poster uzun-bas pad'i — tam sayfa DEĞİL. Dean (22 Eylül): "koca bir liste
// açıyor... 4 yön tuşu gibi pad, hiçbir özellik tam sayfa olmasın."
// Merkez oynatır, her yön kendi küçük katmanını açar, GERİ bir katman geri alır.
//
//            ▲ Bölümler
//   ◀ Özet+Benzerler   ▶ OYNAT   ● Kayıt ▶ (kayıtlıysa siler)
//            ▼ Listeler
//
// Gezinme index'le yapılır, Compose odak ağacına GÜVENİLMEZ: aynı hata oynatıcıda
// iki kez yaşandı (odak katman üstü karta inmiyor).
private enum class PadMod { PAD, BOLUM, LISTE, OZET, BENZER }

/** Alt sıradaki liste düğmeleri — sıra ekranda göründüğü sıradır. */
private val LISTE_SIRASI = listOf(
    Library.LISTE_IZLENECEK,
    Library.LISTE_TAKIP,
    "favori",
    Library.LISTE_KAYIT_TAKIP,   // ⏺ devamı insin (Dean, 4 Ekim)
    // Netflix/Disney+ deseni: tek başlığı Devam Et'ten çıkar. İlerleme sunucuda
    // silindiği için geri alınamaz → iki basış (ilki "emin misin" sorar).
    LISTE_DEVAMDAN_CIKAR,
    // YouTube "ilgilenmiyorum" deseni: başlık raflarda/Yeni Çıkanlar'da görünmez;
    // geri açmak tekrar basmak ya da Ayarlar → Rafları düzenle.
    LISTE_GOSTERME,
    // Alternatif oynatıcı (Dean, 30 Kas): seçili bölüm ya da film VLC'de açılır.
    LISTE_VLC,
)
private val LISTE_ETIKET = listOf("İzlenecek", "Takip", "Favori", "Devamı insin ⏺", "Devam Et'ten çıkar", "Raflarda gösterme", "VLC'de oynat")
private const val LISTE_VLC = "vlc"
private const val LISTE_DEVAMDAN_CIKAR = "devamdan_cikar"
private const val LISTE_GOSTERME = "gosterme"

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PosterMenu(
    item: MediaItem,
    library: Library,
    onPlay: () -> Unit,
    onPlayEpisode: (Int) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onClose: () -> Unit,
) {
    // Tek `load_item` isteği: bölümler DE özet DE buradan gelir. Film ise
    // `episodes` boş döner ve YUKARI yönü hiç çizilmez.
    var detay by remember(item.url) { mutableStateOf<com.evaitec.netmovies.tv.data.ItemDetails?>(null) }
    LaunchedEffect(item.url) {
        detay = runCatching { Network.api.loadItem(item.plugin, item.url, item.title, item.mediaType.ifBlank { null }).result }.getOrNull()
    }
    val bolumler = detay?.episodes.orEmpty()

    // Seçilen bölüm ve onun kaynak yoklaması. Bölüm seçince DOĞRUDAN oynatmak,
    // kaynak yoksa oynatıcıyı açıp kapatıyordu — izleyen "bir şey oldu, kapandı"
    // görüyordu (Dean, 17 Eylül). Sonuç OYNAT'ın üstünde yazılı durur.
    var secilenBolum by remember(item.url) { mutableStateOf<Int?>(null) }
    var yoklama by remember(item.url) { mutableStateOf<Yoklama>(Yoklama.Baslamadi) }

    LaunchedEffect(item.url, secilenBolum, bolumler.size) {
        // Dizide bölüm seçilmeden yoklama yapılmaz: hangi bölümün kaynağına
        // bakılacağı belli değil, boşuna zincir taraması olur.
        if (bolumler.isNotEmpty() && secilenBolum == null) {
            yoklama = Yoklama.Baslamadi
            return@LaunchedEffect
        }
        yoklama = Yoklama.Suruyor
        yoklama = runCatching {
            Network.api.resolveSources(
                plugin = item.plugin,
                encodedUrl = item.url,
                title = item.title,
                episode = secilenBolum?.let { it + 1 } ?: 0,
                mode = "fast",
            ).result?.sources.orEmpty()
        }.fold(
            onSuccess = { kaynaklar ->
                if (kaynaklar.isEmpty()) Yoklama.Yok
                else Yoklama.Bulundu(
                    kaynaklar.size,
                    // Dil sıralı geldiği için sıra korunur: dublaj varsa en başta yazar.
                    kaynaklar.mapNotNull { it.language?.label?.takeIf { l -> l.isNotBlank() } }.distinct(),
                )
            },
            onFailure = { Yoklama.Yok },
        )
    }

    // Benzerler yalnız SAĞ'a basınca yüklenir: her kart açılışında TMDB'ye gitmek,
    // çoğu açılışta hiç bakılmayan bir liste için istek demek.
    var benzerler by remember(item.url) { mutableStateOf<List<com.evaitec.netmovies.tv.data.SimilarItem>?>(null) }
    var benzerDurum by remember(item.url) { mutableStateOf("") }
    var benzerIdx by remember(item.url) { mutableStateOf(0) }
    // ⏺ Kayıt: dizide bölüm seçilmemişse önce bölüm listesi açılır, OK kaydeder.
    var kayitIcin by remember(item.url) { mutableStateOf(false) }
    var kayitDurum by remember(item.url) { mutableStateOf("") }

    var mod by remember(item.url) { mutableStateOf(PadMod.PAD) }
    var bolumIdx by remember(item.url) { mutableStateOf(0) }
    var listeIdx by remember(item.url) { mutableStateOf(0) }
    var cikarOnay by remember(item.url) { mutableStateOf(false) }
    val bolumState = rememberLazyListState()
    val benzerState = rememberLazyListState()
    val ozetState = rememberScrollState()
    val kapsam = rememberCoroutineScope()
    val menuContext = androidx.compose.ui.platform.LocalContext.current

    var takvim by remember(item.url) { mutableStateOf<com.evaitec.netmovies.tv.data.ShowSchedule?>(null) }
    LaunchedEffect(mod, bolumler.size) {
        if (mod == PadMod.OZET && takvim == null && bolumler.isNotEmpty()) {
            takvim = runCatching { Network.api.showSchedule(item.title.orEmpty()).result }.getOrNull()
        }
    }

    LaunchedEffect(mod) {
        // Benzerler Özet'in altında (Dean, 3 Ekim): Özet açılınca yüklenir.
        if ((mod == PadMod.OZET || mod == PadMod.BENZER) && benzerler == null) {
            benzerDurum = "Benzerler aranıyor…"
            benzerler = runCatching {
                Network.api.similar(item.title.orEmpty(), if (bolumler.isNotEmpty()) "serie" else "movie").result
            }.getOrElse { emptyList() }
            benzerDurum = if (benzerler.isNullOrEmpty()) "Benzer bulunamadı" else ""
        }
    }

    // Seçili satır listenin görünmeyen yerine kayarsa kullanıcı neyi seçtiğini
    // göremez: her adımda o satıra kaydırılır.
    LaunchedEffect(bolumIdx, mod) {
        if (mod == PadMod.BOLUM && bolumler.isNotEmpty()) {
            runCatching { bolumState.scrollToItem(bolumIdx.coerceIn(0, bolumler.lastIndex)) }
        }
    }
    LaunchedEffect(benzerIdx, mod) {
        val adet = benzerler?.size ?: 0
        if (mod == PadMod.BENZER && adet > 0) {
            runCatching { benzerState.scrollToItem(benzerIdx.coerceIn(0, adet - 1)) }
        }
    }

    fun oynat() {
        secilenBolum?.let(onPlayEpisode) ?: onPlay()
    }

    fun kaydet(idx: Int?) {
        kayitDurum = Library.REC + " Kaydediliyor…"
        kapsam.launch { kayitDurum = library.kaydet(item, bolumler, idx) }
    }

    // Seçili bölümün (Kayıtlar listesinden gelen kartta kartın) kaydı: varsa ● siler.
    fun mevcutKayit(): MediaItem? {
        val ep = secilenBolum?.let { bolumler.getOrNull(it) }
        val ref = if (ep != null) episodeRef(ep.season, ep.episode, secilenBolum ?: 0)
            else if (bolumler.isEmpty()) "" else item.episodeRef.ifBlank { null } ?: return null
        return library.kayitBul(item.title, ref)
    }

    fun listeUygula(i: Int) {
        when (LISTE_SIRASI.getOrNull(i)) {
            LISTE_DEVAMDAN_CIKAR -> when {
                library.devamKaydi(item) == null -> kayitDurum = "Devam Et'te değil"
                !cikarOnay -> { cikarOnay = true; kayitDurum = "Çıkarılsın mı? OK'a tekrar bas" }
                else -> {
                    cikarOnay = false
                    kapsam.launch {
                        val kayit = library.devamKaydi(item)
                        kayitDurum = if (kayit != null && library.removeWatched(listOf(kayit.contentKey))) "Devam Et'ten çıkarıldı" else "Çıkarılamadı"
                    }
                }
            }
            LISTE_GOSTERME -> {
                KisiselDuzen.baslikGizleGoster(item.title)
                kayitDurum = if (KisiselDuzen.gizliMi(item)) "Raflarda gösterilmeyecek" else "Raflarda yeniden görünür"
            }
            LISTE_VLC -> {
                kayitDurum = "VLC için kaynak aranıyor…"
                kapsam.launch { kayitDurum = com.evaitec.netmovies.tv.data.HariciOynatici.oynat(menuContext, item, secilenBolum) }
            }
            Library.LISTE_IZLENECEK -> library.toggleListe(item, Library.LISTE_IZLENECEK)
            Library.LISTE_TAKIP     -> library.toggleListe(item, Library.LISTE_TAKIP)
            Library.LISTE_KAYIT_TAKIP -> library.toggleListe(item, Library.LISTE_KAYIT_TAKIP)
            else                    -> library.toggleFavorite(item)
        }
    }

    /** Benzer seçimi katalog kartı değil, bir BAŞLIK: aramaya beslenir. */
    fun benzerAc(secim: com.evaitec.netmovies.tv.data.SimilarItem) {
        benzerDurum = "Aranıyor: " + secim.title
        kapsam.launch {
            val bulunan = runCatching {
                Network.api.searchAll(secim.title).result.orEmpty().firstOrNull()
            }.getOrNull()
            if (bulunan == null) benzerDurum = "Katalogda yok: " + secim.title
            else onOpenItem(bulunan)
        }
    }

    // Kartın kendi tuş işleyicisi. `true` = tüketildi; arkadaki raflar hiçbir tuş
    // görmez (modal açıkken `canFocus = false` zaten odak aramasını da kesiyor).
    fun tus(code: Int): Boolean {
        val bolumVar = bolumler.isNotEmpty()
        when (mod) {
            PadMod.PAD -> when (code) {
                android.view.KeyEvent.KEYCODE_DPAD_UP    -> if (bolumVar) mod = PadMod.BOLUM
                android.view.KeyEvent.KEYCODE_DPAD_DOWN  -> mod = PadMod.LISTE
                android.view.KeyEvent.KEYCODE_DPAD_LEFT  -> mod = PadMod.OZET
                android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    val mevcut = mevcutKayit()
                    when {
                        mevcut != null -> kapsam.launch { kayitDurum = library.kayitSil(mevcut) }
                        bolumVar && secilenBolum == null -> { kayitIcin = true; mod = PadMod.BOLUM }
                        else -> kaydet(secilenBolum)
                    }
                }
                android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                android.view.KeyEvent.KEYCODE_ENTER      -> oynat()
                else -> return false
            }
            PadMod.BOLUM -> when (code) {
                android.view.KeyEvent.KEYCODE_DPAD_UP   -> if (bolumIdx == 0) mod = PadMod.PAD else bolumIdx--
                android.view.KeyEvent.KEYCODE_DPAD_DOWN -> bolumIdx = (bolumIdx + 1).coerceAtMost(bolumler.lastIndex)
                android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                android.view.KeyEvent.KEYCODE_ENTER     ->
                    if (kayitIcin) { kayitIcin = false; secilenBolum = bolumIdx; mod = PadMod.PAD; kaydet(bolumIdx) }
                    else { secilenBolum = bolumIdx; onPlayEpisode(bolumIdx) }
                android.view.KeyEvent.KEYCODE_BACK      -> { kayitIcin = false; mod = PadMod.PAD }
                else -> return false
            }
            PadMod.LISTE -> when (code) {
                android.view.KeyEvent.KEYCODE_DPAD_LEFT  -> { listeIdx = (listeIdx - 1).coerceAtLeast(0); cikarOnay = false }
                android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> { listeIdx = (listeIdx + 1).coerceAtMost(LISTE_SIRASI.lastIndex); cikarOnay = false }
                android.view.KeyEvent.KEYCODE_DPAD_UP    -> mod = PadMod.PAD
                android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                android.view.KeyEvent.KEYCODE_ENTER      -> listeUygula(listeIdx)
                android.view.KeyEvent.KEYCODE_BACK       -> mod = PadMod.PAD
                else -> return false
            }
            PadMod.OZET -> when (code) {
                android.view.KeyEvent.KEYCODE_DPAD_UP    -> kapsam.launch { ozetState.scrollTo((ozetState.value - 120).coerceAtLeast(0)) }
                android.view.KeyEvent.KEYCODE_DPAD_DOWN  ->
                    // Özetin sonu: benzerler şeridine in.
                    if (ozetState.value >= ozetState.maxValue && !benzerler.isNullOrEmpty()) mod = PadMod.BENZER
                    else kapsam.launch { ozetState.scrollTo(ozetState.value + 120) }
                android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                android.view.KeyEvent.KEYCODE_BACK       -> mod = PadMod.PAD
                else -> return false
            }
            PadMod.BENZER -> when (code) {
                android.view.KeyEvent.KEYCODE_DPAD_UP    -> mod = PadMod.OZET
                android.view.KeyEvent.KEYCODE_DPAD_LEFT  -> benzerIdx = (benzerIdx - 1).coerceAtLeast(0)
                android.view.KeyEvent.KEYCODE_DPAD_RIGHT ->
                    benzerIdx = (benzerIdx + 1).coerceAtMost(((benzerler?.size ?: 1) - 1).coerceAtLeast(0))
                android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                android.view.KeyEvent.KEYCODE_ENTER      -> benzerler?.getOrNull(benzerIdx)?.let { benzerAc(it) }
                android.view.KeyEvent.KEYCODE_BACK       -> mod = PadMod.PAD
                else -> return false
            }
        }
        return true
    }

    // Pad'i AÇAN uzun basış hâlâ basılı: framework OK'un ACTION_DOWN tekrarlarını
    // yeni odaklanan düğüme — yani pad'e — göndermeye devam ediyor. Pad o tekrarı
    // "OK'a basıldı" sayıp ORTA düğmeyi (Oynat) anında çalıştırıyordu: kullanıcı
    // henüz parmağını kaldırmadan komut gidiyordu. Pad, kendi gördüğü ilk
    // BIRAKMAYA kadar hiçbir tuşu işlemez.
    var tusHazir by remember(item.url) { mutableStateOf(false) }

    val kartFocus = remember { FocusRequester() }
    // Tek `requestFocus()` ilk karede henüz yerleşmemiş düğümde sessizce başarısız
    // olur; tuşlar o zaman hiçbir yere gitmez (oynatıcıda aynı tuzak yaşandı).
    LaunchedEffect(item.url) {
        repeat(8) {
            if (runCatching { kartFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            withFrameNanos {}
        }
    }
    NmBackHandler(enabled = true) { if (mod == PadMod.PAD) onClose() else mod = PadMod.PAD }
    // LISTE de panelsiz: üç küçük ikon yoncanın ☆ kolunun altında açılır (Dean,
    // 1 Ekim: "arka tarafa gerek yok, alt tuşa basınca 3 küçük ikonlu buton").
    val panelsiz = mod == PadMod.PAD || mod == PadMod.LISTE

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Yarı saydam zemin: pad küçük, arkadaki raflar görünür kalsın —
            // "hiçbir özellik tam sayfa olmasın".
            .background(NmColor.ScrimSoft)
            .zIndex(10f)
            .focusRequester(kartFocus)
            .onKeyEvent { ke ->
                val ne = ke.nativeKeyEvent
                when (ne.action) {
                    android.view.KeyEvent.ACTION_UP -> { tusHazir = true; true }
                    // Pad'i açan basışın tekrarları yutulur (bkz. `tusHazir`).
                    android.view.KeyEvent.ACTION_DOWN -> if (tusHazir) tus(ne.keyCode) else true
                    else -> true
                }
            }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                // PAD: panel YOK. Dean: "arka alan ve açıklamaya gerek yok, küçük bir
                // joystick gibi yeterli" — beş ikon ekranın üstünde serbest durur.
                // Alt modlar (bölüm listesi, özet, benzerler) panelde kalır.
                // Alt modlar TV'de 620dp. Telefonda (~411dp) panel ekran dışına taşıyordu,
                // Bölümler ve Özet görünmüyordu. Artık ekrandan dar kalıyor.
                .then(if (panelsiz) Modifier.wrapContentWidth() else Modifier.padding(horizontal = 16.dp).widthIn(max = 620.dp).fillMaxWidth())
                .wrapContentHeight()
                .clip(RoundedCornerShape(NmDim.PanelRadius))
                .then(
                    if (panelsiz) Modifier
                    else Modifier.background(NmColor.SurfaceHigh).padding(18.dp),
                ),
        ) {
            // PAD modunda künye de yok: joystick tek başına. Alt modlarda afişli
            // künye hangi içerikte olduğunu taşır.
            if (!panelsiz) {
                // Künye — hangi içerikte olduğun her katmanda görünür.
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .width(62.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(NmDim.CardRadius)),
                    ) {
                        PosterImage(poster = detay?.poster ?: item.poster, title = item.title)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = detay?.title ?: item.title.orEmpty(),
                            fontSize = NmType.RowTitle,
                            fontWeight = FontWeight.Bold,
                            color = NmColor.OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val kunye = listOfNotNull(
                            detay?.yearText?.takeIf { it.isNotBlank() },
                            detay?.ratingText?.takeIf { it.isNotBlank() }?.let { "★ " + it },
                            detay?.tagsText?.takeIf { it.isNotBlank() },
                        ).joinToString("  ·  ")
                        if (kunye.isNotBlank()) {
                            Text(
                                text = kunye,
                                fontSize = NmType.Caption,
                                color = NmColor.OnSurfaceMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val diller = (yoklama as? Yoklama.Bulundu)?.diller.orEmpty()
                        if (diller.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { diller.forEach { Rozet(it) } }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
            }

            when (mod) {
                // YONCA: dört küçük ikon + ortada oynat. Yazı yok — Dean: "isim
                // yazmasına gerek yok, küçük sadece ikon". Ne olduğu alt satırdaki
                // ipucu şeridinde yazar, düğmenin üstünde değil.
                PadMod.PAD, PadMod.LISTE -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Detay gelmediyse kol soluk ama "bölüm yok" demek değil.
                        YoncaKol("☰", aktif = bolumler.isNotEmpty() || detay == null, onTap = { tus(android.view.KeyEvent.KEYCODE_DPAD_UP) })
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            YoncaKol("ℹ", onTap = { tus(android.view.KeyEvent.KEYCODE_DPAD_LEFT) })
                            YoncaOrta(onTap = { tus(android.view.KeyEvent.KEYCODE_DPAD_CENTER) })
                            YoncaKol(Library.REC, renk = NmColor.Rec, onTap = { tus(android.view.KeyEvent.KEYCODE_DPAD_RIGHT) })
                        }
                        YoncaKol("☆", onTap = { tus(android.view.KeyEvent.KEYCODE_DPAD_DOWN) })
                        if (kayitDurum.isNotBlank()) {
                            Text(kayitDurum, fontSize = NmType.Caption, color = NmColor.OnSurface)
                        }
                        if (mod == PadMod.LISTE) {
                            val ikonlar = listOf(
                                Icons.Filled.Bookmark,
                                Icons.Filled.Visibility,
                                Icons.Filled.Star,
                                Icons.Filled.FiberManualRecord,
                                Icons.Filled.History,
                                Icons.Filled.VisibilityOff,
                                Icons.Filled.OndemandVideo,
                            )
                            val listede = listOf(
                                library.inIzlenecek(item), library.inTakip(item), library.isFavorite(item), library.inKayitTakip(item),
                                library.devamKaydi(item) != null, KisiselDuzen.gizliMi(item), false,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ikonlar.forEachIndexed { i, ikon ->
                                    ListeIkonu(ikon, secili = i == listeIdx, listede = listede[i]) {
                                        listeIdx = i; listeUygula(i)
                                    }
                                }
                            }
                            // Dört yazısız ikon: seçili olanın adı altta, yoksa ⏺ ile ☆ karışır.
                            Text(
                                LISTE_ETIKET.getOrElse(listeIdx) { "" } + if (listede.getOrElse(listeIdx) { false }) " ✓" else "",
                                fontSize = NmType.Caption,
                                color = NmColor.OnSurface,
                            )
                        }
                    }
                }

                // YUKARI: bölümler — küçük liste, pad'in içinde kalır.
                PadMod.BOLUM -> {
                    SutunBasligi("Bölümler (" + bolumler.size + ")", true)
                    LazyColumn(state = bolumState, modifier = Modifier.heightIn(max = 260.dp)) {
                        // Oynatıcıdaki bölüm listesiyle aynı satır (Dean, 4 Ekim): numara,
                        // ad, izlenen ✓, kalınan ▶, kayıtlı ●.
                        val kalinan = secilenBolum ?: item.episode.takeIf { it >= 0 }
                        itemsIndexed(bolumler) { i, ep ->
                            BolumSatiri(
                                ep = ep,
                                index = i,
                                oynuyor = i == kalinan,
                                izlendi = kalinan != null && i < kalinan,
                                secili = i == bolumIdx,
                                kayitli = library.kayitBul(item.title, episodeRef(ep.season, ep.episode, i)) != null,
                            ) { bolumIdx = i; secilenBolum = i; onPlayEpisode(i) }
                        }
                    }
                }

                // SOL: özet — orta boy, kaydırılabilir; altında benzerler şeridi.
                PadMod.OZET, PadMod.BENZER -> {
                    SutunBasligi("Özet", true)
                    Column(Modifier.heightIn(max = 240.dp).verticalScroll(ozetState)) {
                        // Dizide takvim en üstte: son çıkan bölüm ve sıradaki bölümün
                        // tarihi (Dean). Filmde ve TMDB'de bulunamazsa hiç yer kaplamaz.
                        takvimSatirlari(takvim).forEach { satir ->
                            Text(satir, fontSize = NmType.Caption, color = NmColor.OnSurface, fontWeight = FontWeight.SemiBold)
                        }
                        if (takvim != null) Spacer(Modifier.height(8.dp))
                        Text(
                            text = detay?.description?.takeIf { it.isNotBlank() } ?: "Özet yok.",
                            fontSize = NmType.Caption,
                            color = NmColor.OnSurfaceMuted,
                        )
                    }

                    // Benzerleri — yatay şerit. Katalog kartı değil, TMDB başlığı.
                    Spacer(Modifier.height(10.dp))
                    SutunBasligi("Benzerleri", mod == PadMod.BENZER)
                    if (benzerDurum.isNotBlank()) {
                        Text(benzerDurum, fontSize = NmType.Caption, color = NmColor.OnSurfaceMuted)
                    }
                    LazyRow(
                        state = benzerState,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(benzerler.orEmpty()) { i, b ->
                            Column(Modifier.width(92.dp).pointerInput(i) {
                                detectTapGestures { benzerIdx = i; benzerAc(b) }
                            }) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(NmDim.CardRadius))
                                        .nmFocusRing(i == benzerIdx, RoundedCornerShape(NmDim.CardRadius)),
                                ) {
                                    PosterImage(poster = b.poster, title = b.title)
                                }
                                Text(
                                    text = b.title,
                                    fontSize = NmType.Caption,
                                    color = if (i == benzerIdx) NmColor.OnSurface else NmColor.OnSurfaceMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // İpucu şeridi PAD/LISTE modunda yok: joystick açıklamasız durur.
            if (!panelsiz) {
                Text(
                    text = when (mod) {
                        PadMod.PAD    -> ""
                        PadMod.LISTE  -> ""
                        PadMod.BOLUM  -> if (kayitIcin) "▲▼ gez   OK kaydet   GERİ pad" else "▲▼ gez   OK oynat   GERİ pad"
                        PadMod.OZET   -> "▲▼ kaydır, sonda benzerler   GERİ pad"
                        PadMod.BENZER -> "◀▶ gez   OK ara ve aç   ▲ özet   GERİ pad"
                    },
                    fontSize = NmType.Caption,
                    color = NmColor.OnSurfaceFaint,
                    textAlign = if (mod == PadMod.PAD) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
            }
        }
    }
}

/** "2026-10-01" -> "1 Eki 2026". Biçim tanınmazsa olduğu gibi döner. */
private fun tarihYaz(iso: String): String = runCatching {
    java.time.LocalDate.parse(iso)
        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale("tr")))
}.getOrDefault(iso)

/** Özet'in takvim satırları. Boş alanlar atlanır; bitmiş dizi bunu söyler. */
internal fun takvimSatirlari(t: com.evaitec.netmovies.tv.data.ShowSchedule?): List<String> {
    if (t == null) return emptyList()
    val satirlar = mutableListOf<String>()
    if ((t.last_episode ?: 0) > 0) {
        satirlar += "Son bölüm: S${t.last_season}B${t.last_episode}" +
            (t.last_date?.takeIf { it.isNotBlank() }?.let { " · " + tarihYaz(it) } ?: "")
    }
    if ((t.next_episode ?: 0) > 0 && !t.next_date.isNullOrBlank()) {
        satirlar += "Sıradaki: S${t.next_season}B${t.next_episode}" +
            (t.next_name?.takeIf { it.isNotBlank() }?.let { " «$it»" } ?: "") +
            " · " + tarihYaz(t.next_date)
    } else if (t.status == "Ended" || t.status == "Canceled") {
        satirlar += "Dizi tamamlandı"
    } else if (satirlar.isNotEmpty()) {
        satirlar += "Sıradaki bölüm tarihi henüz açıklanmadı"
    }
    return satirlar
}

@Composable
private fun SutunBasligi(text: String, aktif: Boolean) {
    Text(
        text = text,
        fontSize = NmType.Caption,
        fontWeight = FontWeight.Bold,
        color = if (aktif) NmColor.Primary else NmColor.OnSurfaceMuted,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

/** Yoncanın bir yön kolu: tek ikon, küçük kare. Pasifse soluk çizilir.
 *  Dokunma: telefonda pad yalnız tuşla sürülüyordu, kollar dokunuşa kördü (Dean,
 *  26 Eylül: "basılı tutma telefonda çalışmıyor"). `clickable` DEĞİL: odak
 *  hedefi olur, kumandada tuşu pad kutusundan çalardı; dokunuş odak almaz. */
@Composable
private fun YoncaKol(ikon: String, aktif: Boolean = true, renk: androidx.compose.ui.graphics.Color? = null, onTap: () -> Unit) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .pointerInput(Unit) { detectTapGestures { onTap() } }
            .clip(RoundedCornerShape(NmDim.RowRadius))
            .background(NmColor.SurfaceHigh),   // panelsiz joystickte yarı saydam zemin afişte kayboluyordu
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = ikon,
            fontSize = NmType.Body,
            color = if (!aktif) NmColor.OnSurfaceFaint else renk ?: NmColor.OnSurface,
        )
    }
}

/** Liste ikonu (izlenecek / takip / beğendim): yazısız. Listedeyse sarı + ✓. */
@Composable
private fun ListeIkonu(
    ikon: androidx.compose.ui.graphics.vector.ImageVector,
    secili: Boolean,
    listede: Boolean,
    onTap: () -> Unit,
) {
    val shape = RoundedCornerShape(NmDim.RowRadius)
    val renk = when {
        secili -> NmColor.OnPrimary
        listede -> NmColor.Star
        else -> NmColor.OnSurface
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .pointerInput(Unit) { detectTapGestures { onTap() } }
            .clip(shape)
            .background(if (secili) NmColor.Primary else NmColor.SurfaceHigh)
            .nmFocusRing(secili, shape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            ikon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(renk),
        )
        if (listede) Text(
            "✓",
            fontSize = NmType.Caption,
            color = renk,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp),
        )
    }
}

/** Yoncanın ortası: OK'un doğrudan çalıştırdığı eylem (oynat), hep vurgulu. */
@Composable
private fun YoncaOrta(onTap: () -> Unit) {
    val shape = RoundedCornerShape(NmDim.RowRadius)
    Box(
        modifier = Modifier
            .size(58.dp)
            .pointerInput(Unit) { detectTapGestures { onTap() } }
            .clip(shape)
            .background(NmColor.Primary)
            .nmFocusRing(true, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text("▶", fontSize = NmType.Body, fontWeight = FontWeight.Bold, color = NmColor.OnPrimary)
    }
}

/** Kart içindeki tek satır. Seçim index'ten gelir — Compose odağı kullanılmaz. */
@Composable
private fun KartSatir(
    label: String,
    secili: Boolean,
    isaretli: Boolean = false,
    buyuk: Boolean = false,
) {
    val shape = RoundedCornerShape(NmDim.RowRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .background(if (secili) NmColor.Primary else NmColor.ScrimSoft)
            .nmFocusRing(secili, shape)
            .padding(horizontal = 14.dp, vertical = if (buyuk) 14.dp else 9.dp),
    ) {
        Text(
            text = if (isaretli) "•  $label" else label,
            fontSize = if (buyuk) NmType.Body else NmType.Caption,
            fontWeight = if (secili || buyuk) FontWeight.Bold else FontWeight.Medium,
            color = if (secili) NmColor.OnPrimary else NmColor.OnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Rozet(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(NmDim.PillRadius))
            .background(NmColor.ScrimSoft)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, fontSize = NmType.Caption, color = NmColor.OnSurface)
    }
}


// Ortak modal kabuğu: scrim + panel + başlık. Menülerin görünümü tek yerden gelir.
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ModalCard(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(NmDim.PanelRadius)

    // Modal açılınca odak İÇERİ taşınır. Bu yoktu: odak arkadaki "Ayarlar" butonunda
    // kalıyor, D-pad aşağı menüyü değil alttaki film raflarını geziyordu.
    // İlk kare henüz yerleşmemiş olabilir → birkaç kare boyunca denenir.
    val panelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(8) {
            if (runCatching { panelFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            withFrameNanos { }
        }
    }

    // GERİ modalı kapatır (arkadaki ana ekran handler'ı modal açıkken kapalıdır).
    NmBackHandler(enabled = true) { onClose() }

    Box(
        // Ortadaki kutu ekranı kaplıyordu: menü ve bölüm listesi sağ alta,
        // dar bir sütuna alındı; arkadaki raflar görünür kalır (Dean).
        Modifier.fillMaxSize().background(NmColor.ScrimSoft).padding(NmDim.SafeArea),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Column(
            modifier = Modifier
                .width(NmDim.DialogWidth * 0.72f)
                // Kutu ekranin tamamini kapliyordu: dort satirlik menu icin bos bir
                // sutun uzayip gidiyordu (Dean, 17 Eylul: "cok uzun bir liste fakat
                // ici bos"). Yukseklik icerik kadar, uzun listede kaydirmaya duser.
                .wrapContentHeight()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .clip(shape)
                .background(NmColor.SurfaceDialog)
                .nmFocusRing(false, shape)
                .focusRequester(panelFocus)
                .focusGroup()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = NmType.RowTitle,
                color = NmColor.Primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            content()
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MenuRow(label: String, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(NmDim.RowRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isFocused) NmColor.Primary else NmColor.Surface)
            .nmFocusRing(isFocused, shape)
            .onFocusChanged { isFocused = it.isFocused }
            // `clickable` zaten odaklanabilir yapar; ayrıca `focusable()` eklemek
            // satır başına İKİ odak hedefi üretiyor ve D-pad'de bir aşağı basış
            // yutuluyordu. Tek hedef bırakıldı.
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            fontSize = NmType.Body,
            color = if (isFocused) NmColor.OnPrimary else NmColor.OnSurface,
            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun Center(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, fontSize = NmType.Body, color = NmColor.OnSurfaceMuted)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingsMenu(
    onOpenKeyMap: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenTemizle: () -> Unit,
    onOpenRafDuzenle: () -> Unit,
    onClose: () -> Unit,
    updateVm: UpdateViewModel = viewModel(),
) {
    val updateState by updateVm.ui.collectAsStateWithLifecycle()
    ModalCard(title = "Ayarlar", onClose = onClose) {
        // Yüklü sürüm hep görünür: "güncelleme geldi mi" sorusu tahminle değil,
        // ekrandaki numarayla cevaplanır.
        // Düz yazı: satır odak alıyor ama OK hiçbir şey yapmıyordu.
        Text(
            "Sürüm: ${BuildConfig.RELEASE_TAG}",
            fontSize = NmType.Label,
            color = NmColor.OnSurfaceMuted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        // Güncelleme şeridi ekranın en üstünde; oraya ulaşmak için D-pad ile iki kez
        // yukarı çıkmak gerekiyordu. Aynı eylem burada da, doğrudan erişilebilir.
        // Durum satırı menüde KALIR: eskiden kontrol menüyü kapatıyor, sonuç ana
        // ekranın şeridinde beliriyordu — kullanıcı hiçbir şey olmadı sanıyordu.
        when (val u = updateState) {
            is UpdateUi.Available ->
                MenuRow("⬆  Güncelle: ${u.info.tag}", onClick = { onClose(); updateVm.download(u.info) })
            is UpdateUi.NeedsPermission ->
                MenuRow("🔓  Kurulum iznini aç", onClick = { onClose(); updateVm.grantInstallPermission(u.info) })
            is UpdateUi.Downloading ->
                MenuRow("⏬  İndiriliyor: ${u.tag}", onClick = {})
            is UpdateUi.Opened ->
                MenuRow("📦  Kurulum açıldı: ${u.tag}", onClick = {})
            is UpdateUi.UpToDate ->
                MenuRow("✔  Güncel (${u.tag}) — tekrar kontrol et", onClick = { updateVm.check(verbose = true) })
            is UpdateUi.Failed ->
                MenuRow("⚠  ${u.message} — tekrar dene", onClick = { updateVm.check(verbose = true) })
            UpdateUi.Idle ->
                MenuRow("⬆  Güncellemeyi kontrol et", onClick = { updateVm.check(verbose = true) })
        }
        MenuRow("⚙  Buton Eşleme", onClick = { onClose(); onOpenKeyMap() })
        // Kip sıfırlanır, etkinlik yeniden kurulur: ilk açılış seçim ekranı gelir.
        val kipContext = androidx.compose.ui.platform.LocalContext.current
        MenuRow(
            "📺  Cihaz kipi: " + (com.evaitec.netmovies.tv.data.CihazKipi.oku(kipContext)?.kisa ?: "—") + " — değiştir",
            onClick = {
                com.evaitec.netmovies.tv.data.CihazKipi.sifirla(kipContext)
                (kipContext as? android.app.Activity)?.recreate()
            },
        )
        // Teşhis: telefonda Gemini Nano var mı. Dokununca yeniden sorulur. TV'de gösterilmez.
        if (com.evaitec.netmovies.tv.data.CihazKipi.oku(kipContext) != com.evaitec.netmovies.tv.data.CihazKipi.TV) {
            val nano by com.evaitec.netmovies.tv.data.yz.NanoNiyet.durum.collectAsState()
            MenuRow(
                "🤖  YZ: " + (nano?.etiket ?: "kontrol ediliyor"),
                onClick = { com.evaitec.netmovies.tv.data.yz.NanoNiyet.baslat(kipContext) },
            )
        }
        // Tek satır: eskiden önce "Göster" bayrağı çevrilip Ayarlar TEKRAR açılıyordu.
        // İki adımın ikincisi bulunamıyordu; koleksiyon doğrudan açılıyor.
        // Kilit ikonu yok: PIN/parola YOK, güvenlik vaat edilmiyor.
        // Listem ve Ajanda üst barda (★ / 🗓); burada ikinci kopyaları vardı.
        MenuRow("🧹  Devam Et'i temizle", onClick = { onClose(); onOpenTemizle() })
        MenuRow("☰  Rafları düzenle", onClick = { onClose(); onOpenRafDuzenle() })
        MenuRow("🗂  Koleksiyon", onClick = { onClose(); onOpenVault() })
        // Web'deki /admin paneli — gizli kaynak/kategori, öne çıkanlar, puan eşiği.
        MenuRow("🛠  Yönetim Paneli", onClick = { onClose(); onOpenAdmin() })
        MenuRow("✕  Kapat", onClose)
    }
}

// Ana sayfa raflarını sırala/gizle (Infuse/Plex deseni). OK raf gizler/gösterir,
// basılı tut → ▲▼ taşır (Gözat çipleriyle aynı jest, dikey). Altta "Raflarda
// gösterme" denen başlıklar; OK geri getirir.
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RafDuzenleMenu(raflar: List<String>, onClose: () -> Unit) {
    val tasima = rememberTasima(raflar, KisiselDuzen.rafSirasi, KisiselDuzen::rafSirasiYaz)
    ModalCard(title = "Rafları düzenle", onClose = onClose) {
        Text("OK gizle/göster · basılı tut → ▲▼ taşı", fontSize = NmType.Caption, color = NmColor.OnSurfaceMuted)
        tasima.sira.forEachIndexed { konum, raf ->
            androidx.compose.runtime.key(raf) {
                val gizli = raf in KisiselDuzen.gizliRaflar
                val ad = if (raf == KISISEL) "Kişisel listeler" else raf
                DuzenSatiri(
                    label = when {
                        tasima.tasinan == raf -> "▲  $ad  ▼"
                        gizli -> "🚫  $ad"
                        else -> "👁  $ad"
                    },
                    soluk = gizli,
                    tasiniyor = tasima.tasinan == raf,
                    konum = konum,
                    onLongPress = { tasima.baslat(raf) },
                    onMove = { tasima.tasi(it) },
                    onFocusLost = { if (tasima.tasinan == raf) tasima.bitir() },
                ) {
                    if (tasima.tasinan != null) tasima.bitir() else KisiselDuzen.rafGizleGoster(raf)
                }
            }
        }
        TasimaIpucu(tasima.tasinan != null, metin = "▲ ▼ taşı · OK bırak · GERİ iptal")
        // Kişisel listelerin alt sekmeleri: aynı jest, ayrı sıra/gizlilik kaydı.
        val segTasima = rememberTasima(SEGMENT_ADLARI, KisiselDuzen.segmentSirasi, KisiselDuzen::segmentSirasiYaz)
        Text("Kişisel listeler — sekmeler", fontSize = NmType.Caption, color = NmColor.OnSurfaceMuted)
        segTasima.sira.forEachIndexed { konum, ad ->
            androidx.compose.runtime.key("seg:$ad") {
                val gizli = ad in KisiselDuzen.gizliSegmentler
                DuzenSatiri(
                    label = when {
                        segTasima.tasinan == ad -> "▲  $ad  ▼"
                        gizli -> "🚫  $ad"
                        else -> "👁  $ad"
                    },
                    soluk = gizli,
                    tasiniyor = segTasima.tasinan == ad,
                    konum = konum,
                    onLongPress = { segTasima.baslat(ad) },
                    onMove = { segTasima.tasi(it) },
                    onFocusLost = { if (segTasima.tasinan == ad) segTasima.bitir() },
                ) {
                    if (segTasima.tasinan != null) segTasima.bitir() else KisiselDuzen.segmentGizleGoster(ad)
                }
            }
        }
        val gizliBasliklar = KisiselDuzen.gizliBasliklar.sorted()
        if (gizliBasliklar.isNotEmpty()) {
            Text("Raflarda gösterilmeyenler — OK geri getirir", fontSize = NmType.Caption, color = NmColor.OnSurfaceMuted)
            gizliBasliklar.forEach { b -> MenuRow("↩  $b", onClick = { KisiselDuzen.baslikGizleGoster(b) }) }
        }
        MenuRow("✕  Kapat", onClose)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun DuzenSatiri(
    label: String,
    soluk: Boolean,
    tasiniyor: Boolean,
    konum: Int,
    onLongPress: () -> Unit,
    onMove: (Int) -> Unit,
    onFocusLost: () -> Unit,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(NmDim.RowRadius)
    // Taşınan satır kaydırılan panelin dışına çıkmasın.
    val gorunur = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(konum, tasiniyor) { if (tasiniyor) runCatching { gorunur.bringIntoView() } }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(gorunur)
            .clip(shape)
            .background(
                when {
                    tasiniyor -> NmColor.Star
                    isFocused -> NmColor.Primary
                    else -> NmColor.Surface
                },
            )
            .nmFocusRing(isFocused, shape)
            .onFocusChanged {
                if (isFocused && !it.isFocused) onFocusLost()
                isFocused = it.isFocused
            }
            .tasimaTuslari(tasiniyor, onLongPress, onMove, onClick, dikey = true)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            fontSize = NmType.Body,
            color = when {
                tasiniyor -> androidx.compose.ui.graphics.Color.Black
                isFocused -> NmColor.OnPrimary
                soluk -> NmColor.OnSurfaceFaint
                else -> NmColor.OnSurface
            },
            fontWeight = if (isFocused || tasiniyor) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
