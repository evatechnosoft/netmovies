package com.evaitec.netmovies.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.zIndex
import androidx.tv.material3.ExperimentalTvMaterial3Api
import com.evaitec.netmovies.tv.ui.theme.NetMoviesTheme
import com.evaitec.netmovies.tv.ui.theme.NmColor
import com.evaitec.netmovies.tv.data.Library
import com.evaitec.netmovies.tv.data.MediaItem
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import com.evaitec.netmovies.tv.input.KeyBindings
import com.evaitec.netmovies.tv.ui.BrowseScreen
import com.evaitec.netmovies.tv.ui.HomeScreen
import com.evaitec.netmovies.tv.ui.KeyMapScreen
import com.evaitec.netmovies.tv.ui.TouchButton

class MainActivity : ComponentActivity() {

    companion object {
        /** Acilista "devam edelim mi" sorulan en buyuk kayit yasi (sn). Daha eski
         *  izleme kazayla kesilmis sayilmaz; Devam Et rafindan acilir. */
        private const val DEVAM_PENCERESI_SN = 30L * 60
        private const val PROFIL_PREFS = "netmovies_profil"
        private const val KEY_PIN_SORULDU = "pin_soruldu"
    }

    // Atanmamış cihaz bir kez sorulur: PIN profili bulur (Dean'in telefonu/tableti onun
    // geçmişini görür), Atla kendi geçmişinde bırakır. Sunucuya ulaşılamazsa sonraki açılışta.
    private fun pinSor(library: Library) {
        if (isFinishing) return
        val prefs = getSharedPreferences(PROFIL_PREFS, MODE_PRIVATE)
        val input = android.widget.EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "PIN"
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Profil PIN'i")
            .setMessage("Kendi izleme geçmişin için PIN gir. Atlarsan bu cihaz ayrı geçmiş tutar.")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("Tamam") { _, _ ->
                lifecycleScope.launch {
                    val r = runCatching {
                        com.evaitec.netmovies.tv.data.Network.api.profilPin(mapOf("pin" to input.text.toString())).result
                    }.getOrNull()
                    val cur = r?.current
                    val mesaj = when {
                        r == null -> "Sunucuya ulaşılamadı"
                        r.status == "ok" && cur != null -> "Profil: $cur"
                        r.status == "locked" -> "Çok fazla deneme, 5 dk sonra tekrar dene"
                        else -> "PIN yanlış"
                    }
                    android.widget.Toast.makeText(this@MainActivity, mesaj, android.widget.Toast.LENGTH_SHORT).show()
                    when {
                        r == null -> Unit
                        r.status == "ok" && cur != null -> {
                            prefs.edit().putBoolean(KEY_PIN_SORULDU, true).apply()
                            library.profiliUygula(cur)
                        }
                        else -> pinSor(library)
                    }
                }
            }
            .setNegativeButton("Atla") { _, _ -> prefs.edit().putBoolean(KEY_PIN_SORULDU, true).apply() }
            .show()
    }

    /** Önceki açılışta çökme olduysa yığın izi — ekrandaki şerit bunu gösterir. */
    private var cokmeIzi by mutableStateOf<List<String>?>(null)

    // Telefon kumandasındaki tuşu GERÇEK bir kumanda tuşuna çevirir. Sentetik olay
    // normal tuş yolundan aktığı için odak, oynatıcı ve buton-eşleme ayarları
    // kendiliğinden geçerli olur.
    private val tusKodlari = mapOf(
        "UP" to android.view.KeyEvent.KEYCODE_DPAD_UP,
        "DOWN" to android.view.KeyEvent.KEYCODE_DPAD_DOWN,
        "LEFT" to android.view.KeyEvent.KEYCODE_DPAD_LEFT,
        "RIGHT" to android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
        "CENTER" to android.view.KeyEvent.KEYCODE_DPAD_CENTER,
        "BACK" to android.view.KeyEvent.KEYCODE_BACK,
        "MENU" to android.view.KeyEvent.KEYCODE_MENU,
    )

    fun tusGonder(ad: String) {
        val kod = tusKodlari[ad] ?: return
        val an = android.os.SystemClock.uptimeMillis()
        dispatchKeyEvent(android.view.KeyEvent(an, an, android.view.KeyEvent.ACTION_DOWN, kod, 0))
        dispatchKeyEvent(android.view.KeyEvent(an, an + 1, android.view.KeyEvent.ACTION_UP, kod, 0))
    }

    // Açık içerik (Player). Telefondan "TV'de oynat" gelince bir şey OYNUYORSA doğrudan
    // geçilmez: `bekleyenUzak` dolar, ekranda "açayım mı?" kartı çıkar; OK = aç, GERİ = kal.
    // Tuşlar odaktan bağımsız burada (dispatchKeyEvent) yakalanır — oynatıcının kök
    // kutusu odağı geri alsa da kart tuşsuz kalmaz. Ekran boşsa eski davranış: hemen açılır.
    private var selected by mutableStateOf<MediaItem?>(null)
    private var bekleyenUzak by mutableStateOf<MediaItem?>(null)

    /** Kart telefondan gelen içeriği değil, açılıştaki "kaldığın yer"i soruyor. */
    private var bekleyenDevam by mutableStateOf(false)

    /** GERİ basılı tutulup çıkış tetiklendi mi — bırakma olayı ikinci kez işlenmesin. */
    private var uzunGeriYapildi = false

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        // Cokme seridi acikken ilk tus onu kapatir — dugmesine odak gitmiyordu
        // (Dean: "kapata basamiyoruz"). Odak sistemine hic guvenmiyoruz.
        if (cokmeIzi != null && event.action == android.view.KeyEvent.ACTION_DOWN) {
            cokmeIzi = null
            return true
        }
        val bekleyen = bekleyenUzak
        if (bekleyen == null) {
            // GERİ, Compose'un odak sistemine İNMEDEN önce ekranın işleyicisine
            // gider: odak grupları tuşu "ilk öğeye dön" diye yutuyordu.
            if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                    // GERİ'yi BASILI TUTMAK uygulamadan çıkarır. Tek basış artık
                    // hiçbir yerde çıkmıyor: ana ekranda yanlışlıkla bir basış
                    // uygulamayı kapatıyordu (Dean: "çıkması için basılı tutma
                    // koyalım, zaten istediğimde HOME ile çıkıyorum").
                    if (event.repeatCount > 0) {
                        if (!uzunGeriYapildi) { uzunGeriYapildi = true; finish() }
                        return true
                    }
                    uzunGeriYapildi = false
                    if (com.evaitec.netmovies.tv.input.BackBus.varMi()) return true
                } else if (event.action == android.view.KeyEvent.ACTION_UP) {
                    // Uzun basış çıkışı tetiklediyse bırakma olayı yutulur, yoksa
                    // ekran ayrıca bir GERİ daha işler.
                    if (uzunGeriYapildi) { uzunGeriYapildi = false; return true }
                    if (com.evaitec.netmovies.tv.input.BackBus.geri()) return true
                }
            }
            return super.dispatchKeyEvent(event)
        }
        // SAĞ/OK = gönderilene geç · SOL/GERİ = yayındakinde kal. Karar BIRAKMADA (UP)
        // verilir: DOWN'da kart kapanınca UP'ı kartsız dal alıyor, GERİ'nin UP'ı
        // BackBus'a gidip oynatıcıyı kapatıyordu (Dean: "geri tuşu çıkıyor").
        val gec = when (event.keyCode) {
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT, android.view.KeyEvent.KEYCODE_DPAD_CENTER,
            android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_MEDIA_PLAY,
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> true
            android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_BACK -> false
            else -> null
        }
        if (gec != null) {
            if (event.action == android.view.KeyEvent.ACTION_UP) {
                bekleyenUzak = null
                if (gec) selected = bekleyen
            }
            return true
        }
        // Açılıştaki devam kartı ana ekranın ÜSTÜNDE duruyor: başka bir tuşa
        // basmak kartı kapatıp tuşu ana ekrana geçirir, kullanıcı kilitlenmez.
        // Telefondan gelen kartta bu yok — oynayan filme tuş sızmamalı.
        if (bekleyenDevam && event.action == android.view.KeyEvent.ACTION_DOWN) {
            bekleyenUzak = null
            return super.dispatchKeyEvent(event)
        }
        return true   // kart açıkken diğer tuşlar oynatıcıya sızmaz
    }


    @OptIn(ExperimentalTvMaterial3Api::class)
    // Ses hafızası yalnız oynatıcıdaydı: kutu uykudan yüksek sesle uyanıyor, ana
    // ekranda ve oynatıcı açılana kadar ses tavanda kalıyordu (Dean, 3 Ekim).
    override fun onResume() {
        super.onResume()
        com.evaitec.netmovies.tv.data.ZimaUyandir.onPlanda = true
        com.evaitec.netmovies.tv.data.SesHafizasi.geriYukle(this)
    }

    // Ses Mi Box'a bağlı Bluetooth hoparlörden çıkıyor (Dean, 3 Ekim). Hoparlör
    // uygulama açıldıktan SONRA bağlanınca Android onun kendi (yüksek) düzeyini
    // açıyordu; onResume'daki geri yükleme kaçıyordu. Bağlandığı an yeniden uygula.
    private val sesCihazi = object : android.media.AudioDeviceCallback() {
        override fun onAudioDevicesAdded(eklenen: Array<out android.media.AudioDeviceInfo>) {
            val bt = eklenen.any {
                it.isSink && (it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
            }
            if (!bt) return
            // A2DP yolu birkaç yüz ms sonra etkinleşir; hemen yazılan düzey eski cihaza gider.
            window.decorView.postDelayed({
                com.evaitec.netmovies.tv.data.SesHafizasi.geriYukle(this@MainActivity)
            }, 1500)
        }
    }

    override fun onDestroy() {
        (getSystemService(AUDIO_SERVICE) as android.media.AudioManager)
            .unregisterAudioDeviceCallback(sesCihazi)
        super.onDestroy()
    }

    override fun onPause() {
        com.evaitec.netmovies.tv.data.ZimaUyandir.onPlanda = false
        com.evaitec.netmovies.tv.data.SesHafizasi.kaydet(this)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (getSystemService(AUDIO_SERVICE) as android.media.AudioManager)
            .registerAudioDeviceCallback(sesCihazi, null)
        com.evaitec.netmovies.tv.data.FeatureFlags.init(this)
        com.evaitec.netmovies.tv.data.ServerResolver.init(this)
        // Çökme izi: bu açılıştan önceki çökme varsa sunucuya gider, sonra silinir.
        com.evaitec.netmovies.tv.data.CrashLog.kur(this)
        com.evaitec.netmovies.tv.data.CrashLog.donmaBekcisi(this)
        com.evaitec.netmovies.tv.data.CrashLog.bekleyen(this)?.let { satirlar ->
            satirlar.forEach { com.evaitec.netmovies.tv.data.PlaybackLog.warn("cokme", it) }
            // Ekranda da göster: sunucuya gönderim ağa bağlı, iki turdur hiçbir iz
            // ulaşmadı (`client_log` boş). Şerit televizyonda okunur, fotoğrafı
            // yeter (Dean, 19 Eylül: "yine patlıyor").
            cokmeIzi = satirlar
            // Dosya OKUNUR OKUNMAZ silinir. Onceden "sunucuya ulasinca" siliniyordu;
            // gonderim tutmayinca ayni serit HER acilista geliyordu (Dean, 19 Eylul).
            // Satirlar bellekte, gonderim asagida yine 3 kez deneniyor.
            com.evaitec.netmovies.tv.data.CrashLog.temizle(this)
            lifecycleScope.launch {
                // Sunucu adresi açılışın ilk saniyelerinde henüz çözülmemiş olabilir:
                // tek deneme sessizce kaybediyordu.
                repeat(3) { deneme ->
                    val gonderildi = runCatching {
                        com.evaitec.netmovies.tv.data.Network.api.clientLog(
                            mapOf("lines" to (listOf("=== ÖNCEKİ AÇILIŞTA ÇÖKME ===") + satirlar))
                        )
                    }.isSuccess
                    if (gonderildi) return@launch
                    kotlinx.coroutines.delay(4000)
                }
            }
        }
        setContent {
            NetMoviesTheme {
                run {
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxSize().background(NmColor.Background)
                            // Watch air mouse: a ring visible from the couch instead of the tiny arrow.
                            .pointerHoverIcon(remember { com.evaitec.netmovies.tv.ui.buyukImlec() }, overrideDescendants = true)
                    ) {

                        // POC: harici nav kütüphanesi yok — state ile Home / Player / Buton Eşleme.
                        var showKeyMap by remember { mutableStateOf(false) }
                        var showTemizle by remember { mutableStateOf(false) }
                        var showRemote by remember { mutableStateOf(false) }
                        var showBrowse by remember { mutableStateOf(false) }
                        var showAdmin by remember { mutableStateOf(false) }
                        var webAdresi by remember { mutableStateOf<String?>(null) }
                        // Sayfa açıkken telefondan yazılan metin: sayfadaki kutuya gider, aramaya değil.
                        var webMetni by remember { mutableStateOf<com.evaitec.netmovies.tv.ui.WebMetni?>(null) }
                        var showFollowing by remember { mutableStateOf(false) }
                        var showYerel by remember { mutableStateOf(false) }
                        var showAgenda by remember { mutableStateOf(false) }
                        // Gözat'a ajandadan mı girildi: GERİ oraya dönsün, arama
                        // sonucu tek eşleşmeyse dizi doğrudan açılsın.
                        var ajandadanGeldi by remember { mutableStateOf(false) }
                        var ajandaBolumu by remember { mutableStateOf("") }
                        var showSearch by remember { mutableStateOf(false) }
                        // Canlı TV listesi oynatıcıya taşınır: kanal değiştirmek
                        // için ekrandan çıkmak gerekmesin.
                        var kanalListesi by remember { mutableStateOf<List<com.evaitec.netmovies.tv.data.MediaItem>>(emptyList()) }
                        // Arama durumu ekranın DIŞINDA yaşar: ekran bileşimden
                        // çıkınca `remember` ölüyor, dönüşte sonuç kayboluyordu.
                        val searchState = remember { com.evaitec.netmovies.tv.ui.SearchState() }
                        var showChannels by remember { mutableStateOf(false) }

                        // Aynı APK telefona da kuruluyor (leanback zorunlu değil).
                        // TELEFONDA seçilen içerik cihazda açılmaz, TELEVİZYONA gönderilir:
                        // Dean'in istediği akış "telefondan arat, seç, TV'de başlasın".
                        // Yansıtma değil — komut gider, akışı TV çözer.
                        // Telefon burada KUMANDADIR: cihazda oynatma yolu yok (uzun-bas
                        // menüsündeki Oynat da aynı komutu TV'ye gönderir).
                        // Kip ilk açılışta seçilir (KipSecimEkrani), Ayarlar'dan değişir.
                        // UiMode yalnız öneri: "telefonda izle" artık mümkün.
                        var kip by remember { mutableStateOf(com.evaitec.netmovies.tv.data.CihazKipi.oku(this@MainActivity)) }
                        val isTv = kip?.oynatBurada == true
                        // Telefon kiplerinde Gemini Nano durumu sorulur ve sunucuya
                        // bildirilir (docs/YZ-PLAN.md A4). TV'de hiç dokunulmaz.
                        androidx.compose.runtime.LaunchedEffect(kip) {
                            if (kip != null && kip != com.evaitec.netmovies.tv.data.CihazKipi.TV) {
                                com.evaitec.netmovies.tv.data.yz.NanoNiyet.baslat(this@MainActivity)
                            }
                        }
                        val scope = androidx.compose.runtime.rememberCoroutineScope()
                        val pick: (MediaItem) -> Unit = { item ->
                            if (isTv) {
                                selected = item
                            } else {
                                scope.launch {
                                    val ok = runCatching {
                                        com.evaitec.netmovies.tv.data.Network.api.remotePlay(
                                            plugin = item.plugin,
                                            url = com.evaitec.netmovies.tv.data.rawUrl(item.url),
                                            title = item.title.orEmpty(),
                                            poster = item.poster.orEmpty(),
                                        ).result.ok
                                    }.getOrDefault(false)
                                    android.widget.Toast.makeText(
                                        this@MainActivity,
                                        if (ok) "📺 TV'ye gönderildi: ${item.title.orEmpty()}"
                                        else "TV'ye gönderilemedi — sunucuya ulaşılamadı",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        }
                        // Bölüm seçilerek açma: TV'de doğrudan o bölüm, telefonda
                        // TV'ye o bölümle komut. `pick` ile aynı yol, tek farkı
                        // bölüm sırasının taşınması.
                        val pickEpisode: (MediaItem, Int) -> Unit = { item, idx ->
                            if (isTv) {
                                selected = item.copy(episode = idx, autoplay = true)
                            } else {
                                scope.launch {
                                    val ok = runCatching {
                                        com.evaitec.netmovies.tv.data.Network.api.remotePlay(
                                            plugin = item.plugin,
                                            url = com.evaitec.netmovies.tv.data.rawUrl(item.url),
                                            title = item.title.orEmpty(),
                                            poster = item.poster.orEmpty(),
                                            episode = idx,
                                        ).result.ok
                                    }.getOrDefault(false)
                                    android.widget.Toast.makeText(
                                        this@MainActivity,
                                        if (ok) "📺 TV'ye gönderildi: ${item.title.orEmpty()} · ${idx + 1}. bölüm"
                                        else "TV'ye gönderilemedi — sunucuya ulaşılamadı",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        }
                        var browseVaultMode by remember { mutableStateOf(false) }
                        // Gözat'ın yeri oynatıcıdan bağımsız yaşar: bir diziye girip
                        // GERİ ile çıkınca aynı kaynakta, aynı rafta, aynı posterde
                        // kalınır (Dean: "geri çıkınca taa başka yere atıyor").
                        val browseState = remember { com.evaitec.netmovies.tv.ui.BrowseState() }
                        // Ana ekran için aynısı: içerikten GERİ ile çıkınca raf ve
                        // poster odağı korunur.
                        val homePosition = remember { com.evaitec.netmovies.tv.ui.HomePosition() }
                        // Telefondan gelen metin: Gözat ekranının arama kutusuna düşer.
                        var kumandaMetni by remember { mutableStateOf<String?>(null) }

                        // "Ana sayfa": tüm ekranları kapat, uygulamanın ana ekranına dön.
                        // Üç yerden çağrılır — telefon kumandası (key HOME / nav home) ve
                        // oynatıcıdaki hızlı pad. Sistemin HOME tuşu DEĞİL: o tuş uygulamaya
                        // hiç gelmez (Android onu launcher'a verir), uygulamayı arka plana atar.
                        val anaSayfa = {
                            selected = null; showBrowse = false; showAdmin = false; webAdresi = null
                            showFollowing = false; showChannels = false; showKeyMap = false; showAgenda = false
                            showTemizle = false; showYerel = false
                            showSearch = false; showRemote = false
                        }

                        // ---------------------------------------------------- TELEFON KUMANDASI
                        // TEK yoklama döngüsü. Uzun-yoklama (wait=25) sayesinde komut sunucuya
                        // düşer düşmez gelir; 4 sn'lik turlarda her tuş ortalama iki saniye
                        // gecikiyordu ve D-pad kumanda gibi hissettirmiyordu.
                        //
                        // Tuşlar GERÇEK KeyEvent olarak enjekte edilir (dispatchKeyEvent): böylece
                        // Compose'un odak sistemi, oynatıcının tuş işleyicisi ve kullanıcının
                        // Buton Eşleme ayarları olduğu gibi geçerli kalır — kontrol mantığı
                        // kumanda için ikinci kez yazılmaz.
                        if (kip?.komutDinler == true) {
                            androidx.compose.runtime.LaunchedEffect(Unit) {
                                // System-wide pointer for the phone touchpad (needs overlay permission).
                                ImlecService.baslat(this@MainActivity)
                                val ses = getSystemService(android.content.Context.AUDIO_SERVICE)
                                    as android.media.AudioManager
                                while (true) {
                                    val sonuc = runCatching {
                                        com.evaitec.netmovies.tv.data.Network.api.remotePoll(wait = 25)
                                    }
                                    if (sonuc.isFailure) {
                                        // Sunucu kapalı/tünel düşük: saniyede iki istekle dövme.
                                        kotlinx.coroutines.delay(3000)
                                        continue
                                    }
                                    val cmd = sonuc.getOrNull()?.result ?: continue

                                    when (cmd.type) {
                                        "play" -> if (cmd.url.isNotBlank()) {
                                            val gelen = MediaItem(
                                                plugin = cmd.plugin,
                                                title = cmd.title.ifBlank { null },
                                                url = com.evaitec.netmovies.tv.data.encodedUrl(cmd.url),
                                                poster = cmd.poster.ifBlank { null },
                                                autoplay = true,
                                                episode = cmd.episode,
                                            )
                                            // Bir şey oynuyorsa sormadan kesme (Dean: "film
                                            // çalışırken direkt geçiş yapıyor").
                                            if (selected != null && !cmd.force) { bekleyenDevam = false; bekleyenUzak = gelen } else { bekleyenUzak = null; selected = gelen }
                                        }

                                        "key" -> when (cmd.key) {
                                            // HOME'u tuş olarak yollamak uygulamayı arka plana
                                            // atardı; kastedilen NetMovies'in ana ekranı.
                                            "HOME" -> anaSayfa()
                                            else -> tusGonder(cmd.key)
                                        }

                                        // Ses seviyesi ekrandan bağımsız: oynatıcı kapalıyken de
                                        // çalışsın diye sistem sesine gider.
                                        "transport" -> if (cmd.action == "volume") {
                                            ses.adjustStreamVolume(
                                                android.media.AudioManager.STREAM_MUSIC,
                                                if (cmd.value >= 0) android.media.AudioManager.ADJUST_RAISE
                                                else android.media.AudioManager.ADJUST_LOWER,
                                                android.media.AudioManager.FLAG_SHOW_UI,
                                            )
                                        } else {
                                            com.evaitec.netmovies.tv.data.RemoteBus.yayinla(cmd)
                                        }

                                        "text" -> if (webAdresi != null) {
                                            if (cmd.text.isNotBlank()) webMetni = com.evaitec.netmovies.tv.ui.WebMetni(cmd.text, cmd.submit)
                                        } else {
                                            if (!showBrowse) { browseVaultMode = false; showBrowse = true }
                                            kumandaMetni = cmd.text.ifBlank { null }
                                        }

                                        "web" -> if (cmd.url.startsWith("http")) webAdresi = cmd.url

                                        // Ev betiğinden kısa not ("film hazır"); oynatmayı bölmez.
                                        "notice" -> if (cmd.text.isNotBlank()) android.widget.Toast.makeText(
                                            this@MainActivity, cmd.text, android.widget.Toast.LENGTH_LONG,
                                        ).show()

                                        "nav" -> when (cmd.screen) {
                                            "home" -> anaSayfa()
                                            "browse" -> { browseVaultMode = false; showBrowse = true }
                                            "following" -> showFollowing = true
                                            "channels" -> showChannels = true
                                            "admin" -> showAdmin = true
                                        }
                                    }
                                }
                            }
                        }
                        val bindings = remember(this@MainActivity) { KeyBindings(this@MainActivity) }
                        // Buton eşlemesi sunucuda da duruyor: yeniden kurulumda ya da
                        // başka bir TV'de aynı düzen gelsin (Dean: "her yüklemede sıfırlanıyor").
                        androidx.compose.runtime.LaunchedEffect(Unit) { bindings.sunucudanYukle() }
                        val library = remember(this@MainActivity) { Library(this@MainActivity) }
                        // TV 15 sn'de bir konum yazıyor ama telefon listeyi yalnız açılışta
                        // çekiyordu: arka plandan dönünce Devam Et bayat kalıyordu. Öne
                        // gelince ve öndeyken dakikada bir tazele; arka planda durur.
                        androidx.compose.runtime.LaunchedEffect(library) {
                            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                                while (true) {
                                    library.sync()
                                    kotlinx.coroutines.delay(60_000)
                                }
                            }
                        }
                        // Profil sunucuda atanır (admin, ör. projektör → Eva); atanmamış cihaz kendi
                        // geçmişini tutar. Atama değişince yerel liste önbelleği o profile geçer.
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            runCatching {
                                com.evaitec.netmovies.tv.data.Network.api.profil(android.os.Build.MODEL).result.current
                            }.onSuccess { cur ->
                                if (cur == null) return@onSuccess
                                library.profiliUygula(cur)
                                val prefs = getSharedPreferences(PROFIL_PREFS, MODE_PRIVATE)
                                if (cur.startsWith("cihaz:") && !prefs.getBoolean(KEY_PIN_SORULDU, false)) pinSor(library)
                            }
                        }

                        // Izlerken uygulama arka planda oldurulurse (Ayarlar'a Bluetooth icin
                        // cikmak yetiyor) acilista ana ekrana dusuluyordu. Konum zaten sunucuda
                        // (15 sn'de bir yaziliyor): taze kayit varsa kart cikar, OK kaldigin
                        // yerden surdurur. Telefonda sorulmaz - orada oynatma yok.
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            if (isTv && selected == null && bekleyenUzak == null) {
                                library.sonKalinanYer(DEVAM_PENCERESI_SN)?.let {
                                    bekleyenDevam = true
                                    bekleyenUzak = it
                                }
                            }
                        }
                        val current = selected
                        when {
                            kip == null ->
                                com.evaitec.netmovies.tv.ui.KipSecimEkrani(
                                    oneri = com.evaitec.netmovies.tv.data.CihazKipi.oneri(this@MainActivity),
                                ) { secilen ->
                                    com.evaitec.netmovies.tv.data.CihazKipi.ayarla(this@MainActivity, secilen)
                                    kip = secilen
                                }
                            // key(url): içerik değişince oynatıcı SIFIRDAN kurulur. Anahtarsız
                            // hâlde telefondan gelen içerik aynı ExoPlayer'a düşüyor, efektler
                            // eski içeriği tutuyordu — R.J. Decker kaydı Terminatör 3'ün
                            // konum/süresiyle yazıldı (Dean, 30 Eylül). Eski oynatıcı 22 Kasım'da kalktı.
                            current != null ->
                                key(current.url) {
                                    com.evaitec.netmovies.tv.ui.player2.PlayerScreen2(
                                        item = current,
                                        bindings = bindings,
                                        library = library,
                                        onBack = { selected = null },
                                        kanallar = kanalListesi,
                                        onKanal = { selected = it },
                                    )
                                }
                            showKeyMap ->
                                KeyMapScreen(bindings = bindings, onBack = { showKeyMap = false })
                            showTemizle ->
                                com.evaitec.netmovies.tv.ui.DevamTemizleScreen(library = library, onBack = { showTemizle = false })
                            showRemote ->
                                com.evaitec.netmovies.tv.ui.RemoteScreen(
                                    url = com.evaitec.netmovies.tv.data.ServerResolver.uiBase().toString().trimEnd('/') + "/rc",
                                    onBack = { showRemote = false },
                                )
                            showAdmin ->
                                com.evaitec.netmovies.tv.ui.AdminScreen(onBack = { showAdmin = false })
                            webAdresi != null ->
                                // key: a second share replaces the page instead of reusing the old WebView.
                                androidx.compose.runtime.key(webAdresi) {
                                    com.evaitec.netmovies.tv.ui.WebEkrani(
                                        url = webAdresi!!,
                                        metin = webMetni,
                                        onMetinYazildi = { webMetni = null },
                                        onBack = { webAdresi = null; webMetni = null },
                                    )
                                }
                            showChannels ->
                                com.evaitec.netmovies.tv.ui.ChannelsScreen(
                                    onSelect = pick,
                                    onBack = { showChannels = false },
                                    onKanallar = { kanalListesi = it },
                                )
                            // Telefon kumandayken ızgara klavye anlamsız: telefonun kendi
                            // klavyesiyle arayan ekran; kart "Televizyonda oynat" ile gönderir.
                            showSearch && !isTv && com.evaitec.netmovies.tv.ui.theme.nmTelefon() ->
                                com.evaitec.netmovies.tv.ui.PhoneSearchScreen(onKapat = { showSearch = false })
                            showSearch ->
                                com.evaitec.netmovies.tv.ui.SearchScreen(
                                    state = searchState,
                                    onSelect = pick,
                                    onBack = { showSearch = false },
                                )
                            showAgenda ->
                                com.evaitec.netmovies.tv.ui.AgendaScreen(
                                    onBack = { showAgenda = false },
                                    // Ajandadaki satır oynatma adresi taşımıyor;
                                    // başlık telefon kumandasıyla aynı kanaldan
                                    // (remoteQuery) Gözat'ın aramasına düşer.
                                    onAra = { baslik, bolum ->
                                        kumandaMetni = baslik
                                        ajandaBolumu = bolum
                                        ajandadanGeldi = true
                                        showAgenda = false
                                        showBrowse = true
                                    },
                                    onCanli = { kanal -> showAgenda = false; selected = kanal },
                                )
                            showYerel ->
                                com.evaitec.netmovies.tv.ui.YerelScreen(
                                    onSelect = pick,
                                    onBack = { showYerel = false },
                                )
                            showFollowing ->
                                com.evaitec.netmovies.tv.ui.FollowingScreen(
                                    onSelect = pick,
                                    onBack = { showFollowing = false },
                                )
                            showBrowse ->
                                BrowseScreen(
                                    state = browseState,
                                    // Yetiskin kaynaklar NORMAL Gozat'ta hic gorunmez;
                                    // yalnizca Ozel Koleksiyon ekraninda listelenir.
                                    showVault = false,
                                    vaultMode = browseVaultMode,
                                    onSelect = pick,
                                    // Telefondan yazılan metin: geldiğinde arama kutusuna düşer.
                                    remoteQuery = kumandaMetni,
                                    onRemoteQueryUsed = { kumandaMetni = null },
                                    // Ajandadan gelen başlıkta tek eşleşme doğrudan açılır.
                                    otomatikAc = ajandadanGeldi,
                                    acilacakBolum = ajandaBolumu,
                                    onOpenChannels = { showChannels = true },
                                    // ...ve GERİ, gelinen yere döner: ajandadan girip
                                    // ana ekrana düşmek "teker teker dönmek" oluyordu.
                                    onBack = {
                                        showBrowse = false
                                        browseVaultMode = false
                                        if (ajandadanGeldi) {
                                            ajandadanGeldi = false
                                            showAgenda = true
                                        }
                                    }
                                )
                            else ->
                                androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                                    HomeScreen(
                                        position = homePosition,
                                        onSelect = pick,
                                        onSelectEpisode = pickEpisode,
                                        // Ana ekranda GERİ: liste aşağıdaysa en üste döner,
                                        // en üstteyken uygulamadan çıkar (TV alışkanlığı).
                                        onExit = { finish() },
                                        onOpenBrowse = { browseVaultMode = false; browseState.results = null; showBrowse = true },
                                        onOpenSearch = { showSearch = true },
                                        onOpenKeyMap = { showKeyMap = true },
                                        onOpenTemizle = { showTemizle = true },
                                        onOpenRemote = { showRemote = true },
                                        onOpenVault = { browseVaultMode = true; browseState.results = null; showBrowse = true },
                                        onOpenAdmin = { showAdmin = true },
                                        onOpenFollowing = { showFollowing = true },
                                        onOpenYerel = { showYerel = true },
                                        onOpenAgenda = { showAgenda = true },
                                        onOpenChannels = { showChannels = true },
                                        library = library,
                                    )
                                }
                        }

                        bekleyenUzak?.let { UzakOnayKarti(it.title.orEmpty(), bekleyenDevam) }

                        // En üstte: önceki açılıştaki çökme izi.
                        cokmeIzi?.let { satirlar ->
                            CokmeSeridi(satirlar) { cokmeIzi = null }
                        }
                    }
                }
            }
        }
    }

    // "Açayım mı?" kartı: oynayan filmin üstünde alt-orta, tuşlar dispatchKeyEvent'te.
    // Cevapsız kalırsa 30 sn sonra kendi kapanır; film kesintisiz sürer.
    @OptIn(ExperimentalTvMaterial3Api::class)
    @androidx.compose.runtime.Composable
    private fun UzakOnayKarti(baslik: String, devam: Boolean) {
        androidx.compose.runtime.LaunchedEffect(baslik) {
            kotlinx.coroutines.delay(30_000)
            bekleyenUzak = null
        }
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize().padding(bottom = 48.dp),
            contentAlignment = androidx.compose.ui.Alignment.BottomCenter,
        ) {
            androidx.compose.foundation.layout.Column(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(NmColor.SurfaceDialog)
                    .padding(horizontal = 28.dp, vertical = 18.dp),
            ) {
                // Yazı yok, simge var (Dean): OK = ⏭ yeni içeriğe geç · GERİ = ▶ sürdür.
                androidx.tv.material3.Text(
                    if (devam) "▶  $baslik" else "📱  $baslik",
                    color = NmColor.OnSurface,
                    fontSize = 22.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                androidx.tv.material3.Text(
                    if (devam) "◀ ✕        devam ▶" else "◀ sürdür        geç ⏭ ▶",
                    color = NmColor.Primary,
                    fontSize = 20.sp,
                    modifier = Modifier.padding(top = 6.dp).align(androidx.compose.ui.Alignment.CenterHorizontally),
                )
            }
        }
    }
}

/** Önceki açılıştaki çökmenin ilk satırları. Televizyonda okunur boyutta:
 *  sunucuya gönderim ağa bağlı, bu şerit fotoğraflanabiliyor. */
@androidx.compose.runtime.Composable
private fun CokmeSeridi(satirlar: List<String>, onKapat: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxWidth()
            .zIndex(20f)
            .padding(10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(androidx.compose.ui.graphics.Color(0xFF7F1D1D))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        androidx.compose.foundation.layout.Column {
            androidx.tv.material3.Text(
                text = "ÖNCEKİ AÇILIŞTA ÇÖKME (kurulu: v${BuildConfig.VERSION_NAME}) — fotoğrafla, herhangi bir tuş kapatır",
                color = androidx.compose.ui.graphics.Color.White,
                fontSize = 13.sp,
            )
            satirlar.take(8).forEach {
                androidx.tv.material3.Text(
                    // 160 karakter VerifyError mesajini tam ortasindan kesiyordu —
                    // asil neden ("register vN has type ...") kesilen kisimdaydi.
                    text = it.take(400),
                    color = androidx.compose.ui.graphics.Color(0xFFFECACA),
                    fontSize = 11.sp,
                )
            }
            TouchButton("Kapat", onKapat)
        }
    }
}
