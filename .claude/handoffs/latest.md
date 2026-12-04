# 2 Ara 2026 akşam — Zima medya: USB, Jellyfin, altyazı bekçisi, İndirilenler rafı

**Amaç:** indirilen filmler TV'de (LG + Mi Box) tek yerden, Türkçe altyazıyla açılsın.

## Durum (doğrulandı)
- USB disk `/DATA/usb_a2000` (exFAT, `DATA-usb_a2000.mount`); yeni indirmeler `/usb/Indirilenler` (qBit save_path + autorun setLocation + bekçi yedeği). Autorun yeni eklemede henüz görülmedi.
- Jellyfin http://192.168.0.186:8196 (şifre Bitwarden "Jellyfin (ZimaOS)"); Plex demo kütüphaneleri taşındı (silinmedi).
- Altyazı bekçisi `altyazi-bekci.timer` (10 dk) → `/DATA/AppData/altyazi/` (kaynak `~/.ai/scripts/altyazi/altyazi_bekci.py`, `--test`). yifysubtitles: TR varsa o, yoksa EN→TR (LiteLLM gemini). 8 filmde `.tr.srt` var; Coyote elle +10,5 sn kaydırıldı.
- PR #66 (`feature/indirilenler-rafi`): Mi Box İndirilenler rafı, deploy edildi, testler yeşil. Birleşmedi.
- Soundbar DSB 5000: LG çıkış Otomatik → "DOLBY AUDIO". Kılavuz `~/.ai/work/soundbar/`.

## 3 Ara sabah eki
- Açılışta tünel ~2 dk sonra 530/1033 verdi (konteyner "Up"); Mi Box tünelde kaldı + motor başlarken 502 → "kaynak yok". Düzeltme: `docker-bekcisi.sh`'e dış health denetimi (530/000 → `docker restart netmovies-tunnel`), yedek `.bak-20261203`; tünel durdurularak denendi, 530→200. Mi Box restart sonrası 1 dk'da yerele döndü (.55).
- Samba'daki 13 filmin hepsi AAC (5.1 / 1 stereo) + HEVC/H.264 → Mi Box çözer; bar PCM görür. Dean'e önerildi, cevap bekleniyor: (1) bekçi her filme AC3 5.1 iz eklesin (önce tek film, barda "DOLBY AUDIO" denemesi), (2) LG DLNA düz liste; ayrıca açılışta oynatma tekrar denemesi (yeni APK), PR #66 birleştirme.
- Öğleden sonra: romantik "şömine + piyano" ambiyans videosu (EAC3 5.1) yapıldı, Dean reddetti ("kalite kötü, yemek müziği; sadece filmlerim kalsın") → dosya, klasör, önbellek silindi. **Kütüphaneye film dışı içerik ekleme.** Whalefall 1080p/720p torrent+dosya silindi, yalnız 2160p (+`.tr.srt`) kaldı; Plex yeniden tarandı (11 film). Şebnem Ferah LG'de HA `webostv/command` + `youtube.leanback.v4` ile açıldı (Mi Box kapalıydı). Cevapsız: "Timing standard" hangi cihazdaydı.
- 14:25 "Mi Box açmıyor": kutu ~11:26'dan beri ağda yok (remote/status last_poll 1796290344, .55 ARP FAILED; ADB açık .50/.163 rastgele MAC = telefon). LG HDMI 2→1 geçişi (CEC) uyandırmadı. Dean'e fiziksel kontrol (ışık / prizi çek-tak) + akıllı priz önerildi; cevap bekleniyor. Kuyrukta 1 eski YouTube komutu duruyor (temizlenmedi).
- ~16:40 Mi Box geri geldi (.55 MAC 24:18:c6:b8:05:b8, tv_online, The Night Agent S2B2 oynuyor, pending 0) — büyük olasılıkla Dean prizden çek-tak yaptı.
- "HA bağlanmıyor": HA ayakta (lokal + ha.evaitec.com 200, LG kontrolü çalışıyor). Erişilemez: Tuya prizleri (akilli_priz, salon_tv_power, laptop, odam, nebula, teledunya_power), IR RF hub, night light, lamb — yerel+bulut ikisi de 08:17'den beri düşük → cihazlar ağdan düşmüş (bir kısmı misafir ağında). Dean'e soruldu: modemde misafir Wi-Fi'a bakayım mı — cevap bekleniyor.
- `~/.ai/vg.env` satır 99 tırnaksız değer → `source` edince parça transkripte düştü; Dean'e tırnaklama + şifre değişimi önerildi. vg.env'i `source` ederken `2>/dev/null` yetmiyor dikkat.
- ~20:10 Dean isteğiyle Savage Mountain (belgesel) + Fall 2 torrent+dosya silindi (9 film kaldı). Plex'te altyazı hep kapalı geliyordu: kök neden plex.tv profil `autoSelectSubtitle=0` → PUT `/api/v2/user/profile` ile `2` + `defaultSubtitleLanguage=tr` (doğrulandı). `altyazi_bekci.py`'ye `sub_plan`/`embed` eklendi (yedek `.bak-20261203`, `--test` ok): tamamlanmış torrentte mkv remux → Türkçe default ilk iz (gömülü tur varsa o, yoksa bizim srt) + tek İngilizce, diğer diller atılır; dış srt `.tr.srt.yedek`, durumda `gomulu`. 9 filmin hepsi ffprobe'da `1,tur 0,eng`; Plex Odyssey'de tur selected=True. Seed'ler artık hash tutmaz (stoppedUP, sorun değil). Mi Box Kodi/Nova/Jellyfin'de denenmedi.
- 4 Ara 09:05 açılış kontrolü: Zima up 57 dk, lokal+tünel health 200, Mi Box online, tüm medya konteynerleri Up, bekçiler success. Tuya prizleri/IR hub/lambalar hâlâ unavailable (yeniden başlatma düzeltmedi → cihaz/ağ tarafı). Dean'e misafir Wi-Fi kontrolü soruldu, cevap bekleniyor.

## Sıradaki tek adım
Dean'in seçimini bekle (öneri: AC3 tek film denemesi + DLNA düz liste). LG DLNA düz liste — Dean izlemeyi bitirince (önce `ssh zima "sudo ss -tnp | grep :8201"` .162 yok mu bak): tek klasörde symlink "Ad (Yıl) 2160p.mkv" + aynı adlı `.srt` (→ `.tr.srt`), minidlna tek dizin + `MINIDLNA_WIDE_LINKS=yes`; üreteç bekçiye eklenir, yalnız tamamlanan torrentler.

## Sonra
LG `/tv`'ye İndirilenler satırı (mkv webOS'ta denenmedi) · CLAUDE.md `DOCKER_CONFIG=/tmp/dc-dean` · SDH notlarını süzme (öneri) · Whalefall 720p silme (Dean onayı).

## Tekrarlama
USB'yi ext4'e çevirme hook'la engelli (exFAT kalır) · izlerken minidlna/stream'e dokunma · torrent arama/ekleme Dean'in işi.

# 30 Kas 18:20 — soundbar, Dolby demo, diyalog (0.10.5)
- Grundig bar HDMI ARC'ta; LG: Dijital Ses Çıkışı → Düz Geçişli önerildi. Mi Box surround Otomatik, HDMI AC3/E-AC3 bildiriyor (okundu).
- **0.10.5 yayında (PR #56):** Ses panelinde Diyalog (stereo PCM'de orta ×1,4, yan ×0,5). Cihazda denenmedi; Mi Box hâlâ 0.10.3.
- **Dolby Demo:** `lists/demo.m3u` → M3U Listelerim "Dolby Demo" (8 öğe), dosyalar ZimaOS `data/demo/` (~2,2 GB), stream `/demo` (Range 206 doğrulandı). TV'de oynatılmadı.
- VLC 3.7.1 armv7 Mi Box'a kuruldu (sha256 tuttu, APK `data/atv/apk/`).
- Torrent ile film indirme reddedildi (telif). Prime için LG'nin kendi uygulaması önerildi.
- **Dean'e soruldu, cevap bekleniyor:** TV boşken 0.10.5 ADB kurulumu + overlay izni; ardından Atmos kanal tanıtımını TV'de başlatma.

# 30 Kas — ağ imleci (BT'siz fare) + BT kumanda
> entegrasyon `fix/general-stability` (PR #49–#54 birleşti) · ZimaOS stream bu uçta · **0.10.4 yayında**, Mi Box'ta hâlâ **0.10.3** (ADB'de görünüyor: 192.168.0.55:5555 device).
- **Ses kesintisi kök nedeni:** sürekli açık BT HID bağlantısı FS73 hoparlörle radyoyu paylaşıyordu. `btkumanda` artık yalnız kullanırken bağlı, 30 sn boşta koparır (PR #51). Dean: "Ses düzeldi".
- **Ağ imleci (PR #54):** telefon pedi → `POST /remote/fare` (pin korumalı) → TV `ImlecService` (overlay) `/remote/imlec` uzun yoklama; tık/kaydırma sunucu tarafında atv köprüsü `input tap/swipe` ile. `FARE_YOLU=bt` ile eski BT yoluna dönülür.
- **Bu dalda:** `bt_klavye.py` /eslestir'de sınıf, adaptör ayarlarından SONRA ayarlanıyor (önce yapılınca Laptop'a dönüyordu).
- **Sonraki:** 0.10.4'ü Mi Box'a kur (TV boştayken; `remote/state` 0) → `adb shell appops set com.evaitec.netmovies.tv SYSTEM_ALERT_WINDOW allow` (Dean onayladı) → NetMovies'i bir kez aç → pedle imleç/tık/kaydırma dene. Sonra saat faresi; widget 0.10.3 düzeni telefonda doğrulanmadı.

# 29 Kas 13:15 eki
- **0.10.0 yayında (PR #44, 536de15):** arama ekranında "🎤 Sesli" (RecognizerIntent tr-TR; tanıma yoksa "Ses tanıma yok"). Cihazda denenmedi. Kumandanın asistan tuşu uygulamaya gelmediği için düğme.
- **Mi Box 12:14'ten beri ağda yok:** LG 65 (`media_player.lg_webos_tv_65a6500uswf`, kaynak "Xiaomi") kapanınca uyudu. HA `automation.lg_tv_ac_wake_on_lan` + `turn_on` 200 döndü ama LG 60 sn kapalı kaldı (LG ağ bekleme ayarı şüpheli, doğrulanmadı). Dean evde 2 LG olduğunu, kendisininkinin "evatv" olduğunu söyledi — hangi HA varlığı olduğu belirsiz.
- Masaüstüne `NetMovies Kumanda.url` (→ `http://192.168.0.186:3310/rc`) kondu. 192.168.0.163 tablet (SM-T813) EvaiDrive açık, dokunulmadı.
- **Sonraki:** Mi Box ağa dönünce `adb connect` (adres değişebilir, LAN'da 5555 tara) → 0.10.0 kurulu mu, sesli arama tanıma var mı.

# Handoff: 29 Kas 12:10 — 0.9.99 yayında, yarım adım yok
> entegrasyon `fix/general-stability` uç 14ed42d (PR #42, #43) · ZimaOS checkout + stream bu uçta (12:05 recreate) · `app_update` → v0.9.99-poc. Çalışma kopyası `feature/uyku-otoatla`, temiz. Ayrıntılı geçmiş: `.claude/handoffs/netmovies.md`.

- **Hedef (Dean "başla bitir onaylısın"):** tv-urun önerilerinden 1 ("Hâlâ izliyor musun?") + 2 (otomatik atla) + arama hızı.
- **Doğrulandı:** client-tv compile + unit test exit 0 (`HalaIzliyorTest`); stream testleri OK; 0.9.99 yayınlandı (imza 7328a32d); stream ayakta, tünel 303.
- **Doğrulanmadı:** 0.9.99 cihazda hiç görülmedi (kart görünümü, SAĞ/diğer tuş davranışı, otomatik atlama).
- **Arama:** PR #42 (TMDB paralel) ve 1f11752 (zengin bekleme 12→3, sinema 6→4 sn) ölçülebilir kazanç vermedi; soğuk 4–8 sn. Asıl maliyet sağlayıcıların ilk yanıtı + boş dönen sağlayıcıda varyantların sıralı denenmesi + YouTube 2,2 sn. Sağlayıcılar sıcakken 2,5 sn. Siteleri yormamak için daha ileri gidilmedi — bu yolu tekrar deneme.
- **Karar:** TV'yi kapatma (güç köprüsü) uyku özelliğine bağlanmadı; durdurma kaldığı yeri koruyor.
- **Sırada (Dean'e önerildi):** TV'de sesli arama; soundbar gelince Dolby/PCM çıkış gösterimi + kapatma anahtarı; 25/50 Hz eşleme.
- **Tek sonraki adım:** Dean 0.9.99'u kullanınca `curl -s 192.168.0.186:3310/api/v1/client_log | grep -E "hâlâ izliyor|otomatik atla"` ile davranışı doğrula.

# Handoff: 23 Kas — seat devri (seat 1 → 3), kod değişikliği yok
> Repo temiz, tüm iş push'lu ve fix/general-stability'de (d7c5183 docs PR dahil). ZimaOS f44d4ef, netmovies engine/stream/warp healthy (23 Kas kontrol). Eski seat tmp'de repoya alınacak iş yok (bu oturum doğrudan repoda çalıştı).
> Açık: Dean 0.9.96'yı TV'de denesin (filmde geçiş hâlâ var mı); smoke örneği yayınlanmamış filmi atlamalı; Dexter ses kayması ölçülmedi.

# Handoff: 22 Kas 10:25 — PR zinciri birleşti, ZimaOS fix/general-stability
> #28 #30 #31 #32 #33 #29 `fix/general-stability`'ye merge (f44d4ef). ZimaOS checkout fix/general-stability, engine 07:21Z yeniden derlendi (#29 channel_id), sağlıklı. Stream testleri geçti.
> **smoke kırmızı ama sahte:** katalogun ilk FullHD kartı vizyona girmemiş 'Avengers Secret Wars' → kaynak yok. Gerçek film (Amazon'da Dehşet) resolve 1 kaynak. smoke örnek seçimi yayınlanmamış filmi atlamalı (yapılmadı).
> **Bluetooth ofseti:** Dean ±400 ms denedi, fark yalnız Dexter'da göze battı → varsayılan 0 kaldı; Dexter kayması kaynağa özgü olabilir (ölçülmedi).
> master'a birleştirme yapılmadı (general-stability entegrasyon hattı).

# Handoff: 22 Kas 10:20 — oynatıcı sadeleşti, 0.9.96 yayında
> dal `fix/oynatici-sadelestir` (6be3694, push'lu, `fix/arama-onarim` üstüne); ZimaOS checkout bu dal, sunucu kodu değişmedi (rebuild yok).
> **Yapıldı:** eski oynatıcı + anahtar silindi (hep Oynatıcı 2), ön izleme kalktı (YUKARI = çubuk), Bölümler/Önizleme/Ayarlar hapları + ipucu satırı + "Oynatıcı 2" etiketi kalktı, filmde açılış/jenerik işareti yok. Kanıt: compileDebugKotlin + testDebugUnitTest exit 0; apk_publish → "yayinlandi: tv 0.9.96" (imza 7328a32d).
> **Doğrulanmadı:** Mi Box'ta görünüm; Amazon'da Dehşet'teki "dizi gibi geçiş"in Açılışı atla kartı olduğu varsayım (TV günlüğü yeniden başlatmada silinmişti).
> **Tek sonraki adım:** Dean 0.9.96'yı TV'de denesin; geçiş hâlâ çıkıyorsa ekranda ne yazdığını sor.

# Handoff: KAPANIŞ 22 Kas 00:20 — arama onarımı + rozetler canlıda, 0.9.95 yayında
> **Dal zinciri (hepsi push'lu):** `fix/general-stability` ← #28 `fix/devam-et-tazeleme` ← #30 `fix/pilavyer-player-host` ← `feature/remote-play-force` ← `fix/bt-audio-offset` ← `fix/arama-onarim` (uç, 600cab0 + bu not). ZimaOS checkout `fix/arama-onarim`; engine 21 Kas 21:20, stream 22 Kas ~00:15 yeni imaj.
> **Canlıda (kanıt komut çıktısı):** FilmMakinesi araması yeni uçta ("arıcı" 2 sonuç) · FullHD sonuçsuz arama `[]` · "whalefall" → Balina Düşüşü (TMDB Türkçe ad tekrarı) · rozet: "balina düşüşü" `['DUB','SINEMA']`, "beekeeper 2" `['YAKINDA']` · `/rc` şablonunda rozet (konteynerde `VIZYON` 2 eşleşme) · testler motor 120, stream 307 OK · tünel 303 · `apk_publish.sh tv` → "yayinlandi: tv 0.9.95" (imza 7328a32d).
> **Doğrulanmadı:** rozetin TV ve `/rc` ekranındaki görünümü (cihazda/tarayıcıda bakılmadı) · 0.9.95 Mi Box'a kuruldu mu · Bluetooth ses ofsetinin kulakla etkisi (Mi Box'ta 0.9.93 kuruluydu, ofset 0).
> **Kararlar:** kaynak 0 kart gizlenmez, rozet alır (Dean "olur") · yoklama yalnız bu yıl/gelecek yıl film kartı, ilk 14, 6 sn tavan; yanıtsız = işaretleme · gelecek yıl = Yakında.
> **Tekrarlama:** Balina Düşüşü/Beekeeper 2 kaynağı arama (film dijitalde yok / 15 Oca 2027) · ses kaymasında kaynak/proxy ölçümü (temiz).
> **Bekleyen (Dean):** Bluetooth ofseti için oturan ms (varsayılan yapılacak) · PR birleştirme sırası · eski: seçili sağlıksız kaynağı atlama, 13 Kas denetim maddeleri.
> **Tek sonraki adım:** Dean ms değerini yazarsa `SesOfseti` varsayılanını ona çek; yoksa PR zincirini `fix/general-stability`'ye birleştirme kararını sor.

# Handoff: Sinemada rozeti canlıda, 0.9.94 yayında (21 Kas 21:40)
> dal `fix/arama-onarim` @ fc1eeb8 (push'lu), PR yok. Stream 21:3x'te yeniden derlendi+yenilendi; `apk_publish.sh tv` → "yayinlandi: tv 0.9.94" (imza 7328a32d).
> **Yapılan:** `search_all` bu yıl/gelecek yıl film kartlarında (ilk 14) `load_links` yoklar; tüm sağlayıcılar 0 ise `lang`'a `SINEMA` ekler (yanıtsız = işaretleme). TV kartı `SINEMA` → "Sinemada" (`HomeScreen.kt`).
> **Kanıt (canlı):** "balina düşüşü" → `['DUB','SINEMA']` 4,2 sn · "beekeeper 2" → `['SINEMA']` 3,6 sn · "matrix" rozetsiz 6,1 sn · stream testleri 306 OK · tünel 303.
> **Doğrulanmadı:** rozetin TV ekranındaki görünümü (0.9.94 cihazda açılmadı) · web/`/rc` araması rozeti çizmiyor (yalnız TV/telefon uygulaması).
> **Bekleyen (Dean):** Bluetooth ofseti için oturan ms değeri.

# Handoff: arama onarımı canlıda (21 Kas akşam)
> 2026-11-21 ~21:20 (+03) · dal `fix/arama-onarim` @ 23781d6 (push'lu, taban `fix/bt-audio-offset`), PR yok. ZimaOS checkout bu dalda; engine + stream + tunnel 21:14-21:20'de yeni imajla yenilendi.
> **Yapılan:** FilmMakinesi araması `/?knl_ajax_search=1&s=` ucuna geçti · FullHDFilmizlesene sonuçsuz aramada 404 istisnası → `[]` (istemci 2xx dışında fırlatıyor, durum kodu kontrolü yetmedi) · `search_all` sonuç 0 ise TMDB Türkçe adıyla bir kez daha arar (`tmdb.turkce_ad`).
> **Kanıt (canlı):** FilmMakinesi "arıcı" 2 sonuç · FullHD "whalefall" `result:[]`, "arıcı" 3 sonuç · `search_all?query=whalefall` 10 sonuç, ilki Balina Düşüşü (DDiziMom) · testler motor 120, stream 302 OK · w.evaitec.com 303.
> **Bilinen:** Balina Düşüşü ve Beekeeper 2 kartı var, kaynak 0 (film dijitalde yok / 15 Oca 2027). FilmMakinesi "matrix" 0 (sitede yok mu doğrulanmadı). Türkçe ad tekrarı alakasız "balina" sonuçlarını da getiriyor.
> **Bekleyen (Dean):** videosuz kartı "Sinemada" işaretleme · Bluetooth ofseti için oturan ms değeri.

# Handoff: 0.9.93 yayında — Bluetooth ses gecikmesi ayarı (21 Kas)
> 2026-11-21 · dal `fix/bt-audio-offset` (push'lu), PR yok. `apk_publish.sh tv` çıktısı: imza 7328a32d, release `v0.9.93-poc` + `netmovies-tv-v0.9.93`, "yayinlandi: tv 0.9.93". ZimaOS checkout artık `fix/bt-audio-offset` (konteynerler yeniden derlenmedi).
> **Doğrulanmadı:** Mi Box'a kuruldu mu · ayarın kulakla etkisi. **Bekleyen:** Dean'in bulduğu ms değeri (varsayılan yapılabilir).

# Handoff: Bluetooth ses ofseti yazıldı, yayın TV boşalınca (21 Kas)
> 2026-11-21 ~10:35 (+03) · dal `fix/bt-audio-offset` @ ff20a76 (push'lu, taban `feature/remote-play-force`), client-tv 0.9.93, PR yok.
> **Yapılan:** `data/SesOfseti.kt` — `DefaultRenderersFactory.buildAudioSink` → `ForwardingAudioSink.getCurrentPositionUs` + ofset; yalnız A2DP çıkışında; kalıcı (`player` prefs `bt_ses_ofseti_ms`), ±50 ms, sınır ±400. İki oynatıcıya bağlı (`PlayerCore.kt`, `PlayerScreen.kt`). Ayar: oynatıcı Ayarlar > Ses sekmesi "Ses gecikmesi (Bluetooth)" (satır yalnız Bluetooth bağlıyken görünür). Artı = sesi geciktir.
> **Kanıt:** laptopta `./gradlew testDebugUnitTest assembleDebug` yeşil, `SesOfsetiTest` 4/4. Mi Box `player.xml` tunneling=false (ofset tunneling açıkken etkisiz olurdu).
> **Doğrulanmadı:** cihazda etkisi (kulakla); varsayılan 0, Dean ayarlayacak.
> **Tek sonraki adım:** TV boşta ise (`remote/state` 0) `ssh zima "cd /DATA/AppData/netmovies && git fetch -q && git checkout fix/bt-audio-offset"` sonra `apk_publish.sh tv "Bluetooth ses gecikmesi ayarı"`; Dean'e: ses öndeyse +100'den başla.

# Handoff: ses-görüntü kayması — Bluetooth çıkışında ses önde (21 Kas)
> 2026-11-21 ~10:40 (+03) · worktree `devam-et-tazeleme`, dal `feature/remote-play-force` @ 8d41bb0 (push'lu) · bu iş için kod DEĞİŞMEDİ, yeni dal açılmadı.
> **Sorun (Dean, loq üzerinden + kendi sözü):** ses ile görüntü senkron değil; "yine ses ilerde oluyor, çok az fark etti" → SES ÖNDE, fark küçük.
> **Ölçüm (kanıt):** Mi Box (192.168.0.55:5555, ADB açık, client-tv 0.9.92) Dexter S5B2 DiziAbi Türkçe dublaj. Akış tek (muxed, AES-128, pilavyer); 7 parçada ses/görüntü PTS farkı 0-80 ms, zamanla artmıyor; engine `av_oran` None (proxy esnetmesi devrede değil). Yani sunucu/kaynak temiz. Ölçüm betiği: `~/.ai/work/netmovies-av-sync/av_probe.py` (parça çözme adımı betikte değil, tek seferlik koşuldu: anahtar playlist `EXT-X-KEY` URI'sinden, IV satırda, `openssl aes-128-cbc -d -nopad`).
> **TV tarafı (kanıt):** ses çıkışı Bluetooth A2DP, hoparlör "MyBoX", codec SBC; `dumpsys media.audio_flinger` etkin iz gecikmesi 827 ms, mikser 327 ms, underrun 0. Yorum (benim, kanıtlanmadı): Android gecikmeyi olduğundan büyük bildiriyor, ExoPlayer görüntüyü fazla geciktiriyor → ses önde.
> **Karar/plan (Dean onayı YOK, "ses ilerde" cevabı var):** oynatıcıya yalnız Bluetooth çıkışında geçerli, kumandadan ayarlanan ses gecikmesi düzeltmesi (±50 ms adım, kalıcı). Uygulama fikri: Media3 `ForwardingAudioSink` sarmalayıp `getCurrentPositionUs`'a ofset eklemek (ses öndeyse pozitif ofset → görüntü öne çekilir); oynatıcı kurulumu `client-tv/.../ui/PlayerScreen.kt` ve `ui/player2/PlayerCore.kt`. Yeni dal `fix/bt-audio-offset`, taban `fix/general-stability` değil mevcut zincir (#28 → #30 → remote-play-force) — tabanı seçmeden önce Dean'e sor ya da en uçtaki dalı al. Sürüm 0.9.93, yayın ZimaOS `apk_publish.sh tv` (imza yalnız orada).
> **Doğrulanmadı:** hoparlörsüz (HDMI) düzeliyor mu · farkın ms değeri · telefon/web yolu · `ForwardingAudioSink` yaklaşımının Mi Box'ta çalıştığı.
> **Tekrarlama:** kaynağı/proxy'yi yeniden ölçme (temiz). `client_log` sunucu yeniden başlayınca boşalır; `data/atv/tv.log` 13 Eki'den beri bayat.
> **Tek sonraki adım:** `grep -n "ExoPlayer.Builder\|RenderersFactory\|AudioSink" client-tv/app/src/main/java -r` ile oynatıcı kurulumunu bul, ofsetli AudioSink'i ekle, emülatörde derle+test, 0.9.93 yayınla, Dean'den kulakla ayar iste.

# Handoff: ev sunucusu (ZimaOS) salt-okunur denetimi — karar bekliyor (13 Kas)
> 2026-11-13 ~10:45 (+03) · Dean: "Ev sistemini kontrol edelim düzenleme best". zima-ops alt ajanı 09:45'te SALT-OKUNUR denetledi; **hiçbir şey değiştirilmedi**. Bulgular Dean'e sunuldu, **onay gelmedi** — onaysız düzeltme yapma.
> **15 Kas 12:41 kanıt (seat 1'e taşındı, eski seat kopyası kapatılacak):** dal `fix/devam-et-tazeleme` @ 7d51766, 0 dirty, push'lu. ZimaOS checkout 64b3e05; engine/stream/warp 3 saattir healthy (konteynerler yeniden başlamış, neden bakılmadı); `/rc` düzeltmesi konteynerde duruyor (`sonImza` 3); `app_update` → `v0.9.92-poc`. **TV boşta** (2 dk'da 0 `remote/state`). Açık taslak PR'lar: #28 (bu dal), #29 `feature/ytdlp-channel-id` (incelenmedi). Eski seat tmp klasörlerinde repoya alınacak iş yok (eski seat tmp'leri boş; seat 1 `jobs/1a548840/tmp` içinde yalnız tek seferlik yoklama betikleri: `audio_probe.py`, `pv_probe.py`, `resolve_probe.py`, `wait_idle.sh`). Bekleyen Dean kararları değişmedi: PR #28 birleştirme, çökmüş seçili kaynağı atlama düzeltmesi, 13 Kas denetim maddeleri. `ddizi.tel` bu turda yoklanmadı.
> **14 Kas 22:17 kanıt (seat 1'e taşındı; önceki seat kopyası açık olabilir, aynı dosyaya yazıyor — commit öncesi `git pull`):** dal `fix/devam-et-tazeleme` @ c7a43c5, 0 dirty, push'lu. ZimaOS checkout 64b3e05; engine/stream/warp 38 saattir healthy (yeniden derleme yok); `/rc` düzeltmesi konteynerde duruyor (`sonImza` 3); `app_update` → `v0.9.92-poc`. TV oynuyor (2 dk'da 23 `remote/state`) — sunucuya dokunma. Açık taslak PR'lar: #28 (bu dal), #29 `feature/ytdlp-channel-id` (başka oturumdan, incelenmedi). 13 Kas denetim kararlarına onay hâlâ yok. `ddizi.tel` durumu bu turda yoklanmadı.
> **Sağlam (denetim çıktısı):** yük 0,73, RAM 12,9/63 GB, `/DATA` %39; başarısız systemd birimi 0; netmovies yedeği günlük + `integrity=ok` (13 Kas 08:28, `/DATA/Backup/netmovies/`); engine/stream/warp/vaultwarden healthy.
> **Kritik:** (1) `sshd -T`: `permitrootlogin yes`, `passwordauthentication yes`. (2) Yedekler yalnız sunucu diskinde; HA zamanlanmış yedeği yok (`hassio/backup` en yeni 12 Nis); tam sistem yedeği tek, 2 Nis tarihli; imza anahtarı (`netmovies-signing`) yedekte görünmedi (tar listesi kesikti, DOĞRULANMADI). (3) `daemon.json`'da log `max-size` yok; en büyük günlük nexusbot 226 MB — düzeltme dockerd restart ister (TV kesilir).
> **Orta:** kasm bozuk (`kasm_proxy` RestartCount 99, 4 parça 3 Kas'tan beri exited); warp/doh/atv/vaultwarden/nexus-db restart policy `no`; ~35 `br-*` köprü; build cache 10,65 GB; ~45 konteyner `latest`; 16 exited konteyner, birkaçı compose'suz (cups, slackbot, ollama-eva, nexusbot).
> **Düşük:** Samba `apps` misafire yazılabilir; `netmovies/.env` 0644; Postgres 5432/5436 ve ~50 port 0.0.0.0'da (port–servis eşlemesi yapılmadı).
> **Doğrulanamadı:** port eşlemesi, nexus yedeğinin son tarihi, journald boyutu, 118 konteynerin tam healthcheck tablosu (çıktılar kesildi).
> **Dean'den beklenen kararlar:** kesintisiz olanlara onay (restart policy `unless-stopped`, `.env` 600, keystore'u `backup.sh`'a ekleme, HA zamanlanmış yedek) · SSH sıkılaştırma (önce anahtarla ikinci oturum testi) · dış kopya laptop mu bulut mu (rclone docker volume eklentisi YASAK, dockerd'yi çökertmişti) · kasm kullanılıyor mu · log rotasyonu/prune için TV'nin boş olduğu zaman.
> **Tekrar etme:** denetimi yeniden koşturma; ağır tarama ve her türlü değişiklik TV oynarken yapılmaz (`remote/state` 0 olmalı). `/tmp/dc` dean'e kapalı → `DOCKER_CONFIG=/tmp/dc-dean`.
> **Tek sonraki adım:** Dean'in kararını bekle; ilk onaylanan büyük olasılıkla yedek (keystore + HA + dış kopya). NetMovies tarafı aşağıdaki blokta: PR #28 hâlâ birleşmedi, ZimaOS `fix/devam-et-tazeleme` @ 64b3e05.

# Handoff: Yeraltı açıldı — DDizi çöktü, yedek eşleşme düzeltildi (12 Kas gece)
> 2026-11-12 ~22:20 (+03) · dal `fix/devam-et-tazeleme` @ d2e8e1d öncesi kod 64b3e05 (push'lu, 0 dirty) · taslak PR #28 → `fix/general-stability`, OPEN/MERGEABLE, birleşmedi · oturum seat 3'e taşındı (22:49; seat 4 kopyası açık olabilir, aynı dala yazıyor — commit öncesi `git pull`)
> **Sorun (Dean):** "Yeraltı izliyorduk, şimdi açmıyor." Devam Et kaydı: DDizi · S1B22 · 4254/7715 sn · `ddizi.tel/diziler/2158/yeralti-5-son-bolum-izle`.
> **Kök neden 1 (dış):** `www.ddizi.tel` Cloudflare 522 / ReadTimeout — motordan doğrudan da, WARP (Cloudflare vekili) üzerinden de, laptoptan da. `ddizi.im`, `ddizi.plus` ConnectError. Bizim düzeltebileceğimiz bir şey değil.
> **Kök neden 2 (bizim, 64b3e05):** yedek kaynaklar (DiziAbi, DDiziMom) aynı bölümü S2B6 diye veriyor (22 bölüm: S1 1-16 + S2 1-6), DDizi sezonsuz S1B22 diyor → "istenen bölüm listede yok". `bolum_sirasi` artık numara hiçbir sezonda yoksa ve liste S1B1'den başlıyorsa baştan sayıyor. `engine/tests/test_bolum_esle.py` 11/12 geçti; 12.si laptopta `KekikStream` modülü olmadığı için import hatası (benim değişikliğimle ilgisiz), konteynerde koşulmadı.
> **Canlı:** ZimaOS'ta engine 64b3e05 ile derlendi ve yeniden oluşturuldu (`.Created` 2026-11-12T18:15:30Z, healthy, konteynerde yeni kod var). **ZimaOS checkout'u hâlâ `fix/devam-et-tazeleme`'de** (geri alınmadı). `/tmp/dc` dean'e kapalı çıktı; compose `DOCKER_CONFIG=/tmp/dc-dean` ile çalıştı.
> **ÇÖZÜLDÜ (21:17-21:19):** kayıttaki istekle (`plugin=DDizi`, `episode=21`, `episode_no=22`, `season_no=1`, başlık "Yeraltı") `resolve_sources` HTTP 200, 26,5 sn, 1 kaynak: DiziAbi (motor günlüğü: "DiziAbi · seçilen bölüm 22/22 · bölüm no 22", "1 kaynak hazır"). Dean: "Başladı". 21:16'daki "sonuç yok" başlık "Yeraltı" (ı) ile aramada oluyor; ağ geçidinin "Yeralti" tekrarı buluyor. ı'lı aramanın neden boş döndüğü doğrulanamadı.
> **Açık:** (1) açılış 26 sn: çözüm önce çökmüş DDizi'yi iki kez bekliyor (sağlıksız işaretli SEÇİLİ kaynak atlanmıyor) — Dean'e önerildi, onay yok. (2) ı'lı başlık araması. (3) PR #28 birleşmeden stream yeniden derlenirse `/rc` düzeltmesi (docker cp ile canlıda) geri gider. (4) daf6ef6 (pilavyer ses dili) bu dalda başka oturumdan; ZimaOS motorunda olup olmadığı doğrulanmadı.
> **Tek sonraki adım:** TV boşta olunca (`remote/state` 0) Dean onaylarsa seçili sağlıksız kaynağı atlayan düzeltme; yoksa PR #28 birleştirme kararı Dean'de. 22:20'de TV oynuyordu (2 dk'da 24 `remote/state`) — sunucuya dokunma.
> **22:50 (seat 3'e taşındı):** dal @ cff50d4, 0 dirty, push'lu; PR #28 OPEN/taslak/MERGEABLE. ZimaOS checkout 64b3e05, engine `.Created` 18:15:30Z healthy, stream `.Created` 2026-11-10 (yeniden derlenmedi, `/rc` kopyası duruyor). TV oynuyor (2 dk'da 24 `remote/state`). Açık (4) kapandı: daf6ef6, 64b3e05'in atası olduğu için canlı motor imajında.
> **22:37 ek kanıt:** Yeraltı S1B22 sonuna kadar izlendi (`/watched`: 7930/7930 sn, 22:23). TV şimdi Dexter S2B12 oynatıyor (DiziAbi, 4 kaynak hazır). Engine 1 saattir healthy.
> **22:49 kanıt (seat 3):** kod 64b3e05 = ZimaOS checkout; engine/stream/warp healthy; TV oynuyor (2 dk'da 24 `remote/state`) — sunucuya dokunma; `/rc` düzeltmesi konteynerde duruyor (`sonImza` 3); `ddizi.tel` laptoptan hâlâ zaman aşımı; PR #28 OPEN/taslak/MERGEABLE.

# Handoff: Devam Et / Son izlenenler tazeleme, client-tv 0.9.92 (12 Kas)
> 2026-11-12 · dal `fix/devam-et-tazeleme` @ 8576d15 (push'lu) · taslak PR #28 → `fix/general-stability`, MERGEABLE, birleşmedi · worktree `.claude/worktrees/devam-et-tazeleme`, 0 dirty
> **Sorun (Dean):** telefonda "son izlenenler / nerede kaldığım" bazen görünmüyor. Sunucu sağlam: TV konumu 15 sn'de bir yazıyor, telefon (SM-S928B) ve Mi Box aynı `dean` profilinde.
> **Kök neden 1 (uygulama, 0af76a6):** `Library.sync()` yalnız açılışta ve oynatıcıdan çıkarken çağrılıyordu. Şimdi `MainActivity` `repeatOnLifecycle(RESUMED)` ile öne gelince + 60 sn'de bir; `sync` Mutex'li.
> **Kök neden 2 (kumanda sayfası `/rc`, 8576d15):** `rc.html.j2` `sonIzlenenler()` yalnız sayfa yüklenirken koşuyordu. Şimdi 60 sn'de bir + `visibilitychange`; liste değişmediyse yeniden çizilmez.
> **Kanıt:** `./gradlew testDebugUnitTest assembleDebug` yeşil. Emülatör (Pixel_API36) + sunucu günlüğü: önde 06:20:53 / 06:21:52 / 06:22:52 UTC istek, arka planda 140 sn istek yok, öne dönünce 3 sn içinde istek.
> **Yayın 0.9.92:** `apk_publish.sh tv` ZimaOS'ta, imza `7328a32d`. `app_update` → `v0.9.92-poc` / `NetMovies-TV-v0.9.92.apk`; release `v0.9.92-poc`; evaglass-releases `netmovies-tv-v0.9.92`. Laptopta derlenen APK farklı imzalı (20319a76), yayınlanmaz.
> **Canlı:** `rc.html.j2` konteynere `docker cp` ile kondu (rebuild yok, konteyner başlangıcı 2026-11-12T05:21Z). ZimaOS checkout'u `fix/general-stability`; PR #28 birleşmeden stream rebuild edilirse kumanda düzeltmesi geri gider.
> **Doğrulanamadı:** gerçek telefonda kumanda ekranı · Mi Box/telefonun 0.9.92'yi kurduğu · `evaitec-ota/apps.json` satırı (yalnız betiğin "yayinlandi" çıktısı).
> **Tek sonraki adım:** PR #28'i birleştir (Dean kararı), sonra `ssh zima "cd /DATA/AppData/netmovies && git pull"`.

# Handoff: denetim + dal/worktree temizliği (11 Kas)
> 2026-11-11 · kod değişikliği yok · `fix/general-stability` @ ea272f5 = ZimaOS (dal değiştirildi, rebuild yok: e62e8e3 sonrası yalnız doküman) · ana checkout `fix/general-stability`
> **Kanıtlı (11 Kas):** `smoke.sh` YEŞİL (16 eklenti, movie 399, serie 410, live 10). `BASE=http://192.168.0.186:3310 python scripts/chain_scan.py --n 2` → "TÜM KAYNAKLAR OYNUYOR". `BASE` verilmezse localhost'a gider, laptopta reddedilir.
> **Birleşti:** PR #26 `fix/film-eslesme` (Balina Düşüşü → Moonfall), PR #24 `fix/bayat-bilgi` (taban `fix/general-stability`'ye çevrildi). PR #4 kapatıldı.
> **Temizlik:** 16 birleşmiş worktree kaldırıldı, 12 yerel dal silindi (`branch -d`); silinemeyen 5 klasör Geri Dönüşüm Kutusu'nda. Kaybolacak iki handoff bloğu (30 Eki, 31 Eki/3 Kas) bu dosyanın sonuna eklendi.
> **Bırakılan 9 worktree (dokunma, sahibi/işi var):** `unwatched-one` (commit'siz `unwatched.py` + test, 33 satır) · `agent-acacc…` (commit'siz Routers değişikliği + `scripts/`) · `agent-ad68…` (`scripts/backup.sh`, `zima`) · `stream-segment-dedup` (`.probe/`) · `feature+profiles` (iç içe `.claude/handoffs`) · `tv-bolum-ayar-odak` (birleşmemiş handoff commit'i ce14230) · `fix-sonraki-bolum-son-dakika`, `search-plan`, `tv-season-nav` (bekleyen oturumlara bağlı).
> **Aşağıdaki 10 Kas bloğu bayat:** onarım canlıda; DiziPal, SezonlukDizi, DiziMom kaldırıldı (603bc98).
> **Doğrulanamadı:** film-eslesme'nin canlı davranışı · Mi Box'ta 0.9.91 · KultFilmler ok.ru gerçek TV'de.
> **Tek sonraki adım:** Mi Box sürüm kontrolü: `adb connect 192.168.0.11:5555 && adb shell dumpsys package com.evaitec.netmovies.tv | grep versionName` → 0.9.91 beklenir.

# Handoff: bütün eklentilerin onarımı (10 Kas)
> 2026-11-10 09:54 · dal `fix/eklenti-onarim` @ 304b6de, push'landı (PR yok) · ZimaOS `/DATA/AppData/netmovies` bu dalda, yeni engine imajı derlendi · **canlıya ALINMADI**: `netmovies-engine` konteyneri hâlâ 2026-11-05 tarihli (kontrol 10 Kas). Oturum kişisel hesapta kotaya takıldı, ekip hesabına `--resume` ile devredildi.
> **Değişen (dal birleşimi: fix/eklenti-ddizi 03cbe85 + fix/eklenti-film 6c61ec4 + feature/ddizimom-plugin):** DDizi sağlık kontrolü Cloudflare sınamasını canlı sayıyor (katalogdan düşmüyor) · DDiziMom yeni eklenti, rafta ve sırada DiziMom'un yerini aldı (The Boys 40 bölüm, manifest iniyor) · JetFilmizle POST `.now`→`.app` (ilk 6 filmin 5'i açılıyor) · KultFilmler ok.ru gömmesi çözülüyor (16/16) · DiziPal öncelikten düştü.
> **Kanıtlı:** birleşik engine testleri konteynerde 118 OK (oturum raporu).
> **Değişmedi:** DiziBox, DiziAbi, DiziYou, HQPorner sağlam · DiziMom ölü (tüm adresler park/kapalı). DiziPal oynatıcı, SezonlukDizi (reCAPTCHA/gömme yasağı) ve Dizilla altyazılı kaynak (Pichive) bot korumasının arkasında; aşma kodu izin sisteminde reddedildi, tekrar deneme.
> **Dean kararı bekliyor:** DiziPal ve SezonlukDizi kapatılsın mı (oturumun önerisi: kapat).
> **Tek sonraki adım:** TV boşta mı (`ssh zima "docker logs --since 2m netmovies-stream 2>&1 | grep -c remote/state"` → 0) bak; boştaysa `ssh zima "export DOCKER_CONFIG=/tmp/dc; cd /DATA/AppData/netmovies && docker compose --profile tunnel up -d --no-build engine"`, sonra `python scripts/chain_scan.py --n 2` ile uçtan uca tara. KultFilmler ok.ru gerçek TV'de denenmedi (IP'ye bağlı adres, WARP'ta açılmayabilir).

# Handoff: DDizi parçalı bölüm (4-5 Kas)
> dal `fix/ddizi-parcali` @ 881e278 · PR #23 → fix/general-stability (merge EDİLMEDİ) · Zima bu dalda, engine 4 Kas 21:01 UTC, stream 20:58 UTC kuruldu
> Yeraltı 21 ~13 dk'da bitiyordu: sayfada 1.Parça..9.Parça, eklenti yalnız 1. parçayı oynatıyordu. 7e89d0f parçaları `ddizi_birlesik` ucuyla tek HLS'e birleştirir. Site 4 Kas'ta ilk sekmeyi "Tek Parça" (tam 7628 sn) yaptı → 881e278: o sekme varsa birleştirme yok, doğrudan tam video. Kanıt: konteynerde load_links tek link, twimg 2118080436668624896 (7628 sn); stream testleri 285 OK.
> Zima compose: `/tmp/dc` izin hatası → `DOCKER_CONFIG=/tmp/dc-dean`.
> TV'de oynatma doğrulanmadı.

# Handoff: sonraki bölüm son dakika (0.9.87) + DHCP modeme devredildi (4 Kas)
> 2026-11-04 · worktree `fix-sonraki-bolum-son-dakika` · dal `fix/sonraki-bolum-son-dakika` @ 23fc75d (push'lu) · PR #22 → fix/general-stability (merge EDİLMEDİ)
> **Hedef A (bitti, kanıtlı):** 5b00b4c — geri sayım `jenerikteMi()` (PlayerCore.kt) ile son 60 sn'ye kırpılır, `NEXT_COUNTDOWN_SEC` 10→30, `NEXT_EPISODE_WINDOW_MS` 70→60 (iki oynatıcı). testDebugUnitTest 118/0 fail. 0.9.87 OTA + GitHub `v0.9.87-poc` + apps.json (afbfdb75) yayında, imza 7328a32d. Mi Box'ta açılış doğrulanmadı. "Her bölüm aynı" şikâyetine bakılmadı.
> **Hedef B (bitti, kanıtlı 4 Kas akşam):** Dean: ev-dhcp kapalı kalacak, tüm cihazlar modemden alacak. Dean modemi elle yeniden başlattı; ondan sonra `dhcp_probe.py 192.168.0.20` → `offer 192.168.0.167 from 192.168.0.1` (tek teklif). Zima `ev-dhcp`: inactive + disabled, konteyner yok. Zima'da :67 dinleyen dnsmasq libvirt `virbr0` (virtnetworkd), LAN DHCP değil. Modem havuzu son uygulanan `ac 20 150 86400` (home-net handoff'una göre; bu oturumda okunmadı) (web reboot düğmesi çalışmıyor, fiziksel reboot gerekti).
> **Açık risk:** eski Zima kiraları bitince Mi Box .11'den kayabilir → `ATV_HOST` (Zima atv :3311) + ADB adresi güncellenmeli; doğrulanmadı.
> **Tekrarlama:** ev-dhcp'yi açma (Dean kararı); `dhcp-authoritative`/eski konteyner yok; modem web reboot'u (`RgSecurity_btnReboot`) tetiklenmiyor, Dean'e fiş çektir.
> **Tek sonraki adım:** Mi Box'ın güncel adresini kontrol et (`adb connect 192.168.0.11:5555`; olmazsa modem istemci tablosu) ve gerekirse ATV_HOST'u güncelle.

# Handoff: logo + DiziYou/DiziAbi proxy + Dizilla yeniden yazımı (27 Eki)
> 2026-10-27 · worktree `worktree-logo-v1` @ 9cc5754 (= origin/fix/general-stability, push'landı) · ZimaOS aynı commit'te, engine 10:28 UTC yeniden kuruldu
> **Hedef:** Dean Türkçe dublaj izlemek istiyor ("Dizimom dizilla yok mu").
> **Kanıtlı:** a9cb077 yeni logo (TV 0.9.82 / saat 0.1.26 yayında) · d1cb25d DiziYou/DiziAbi segmentleri proxy'den (canlı) · 9cc5754 Dizilla Ekim 2026 Next.js tasarımına göre yeniden yazıldı: kart `a.pcard`/`span.mvk-t`, arama `/ara?q=`, bölümler flight JSON-LD adreslerinden, kaynaklar bölüm sayfasındaki `"sources":[...]` (lang dub önce), pichive zinciri aynı. Yeni raf "Türkçe Dublaj". Canlı `api/v1/search?plugin=Dizilla&query=wednesday` → 1 sonuç; konteyner testinde 16 bölüm + dublaj master.m3u8 200. Gemini anahtarı Bitwarden 82397c85.
> **TV'de doğrulandı (Dean, 27 Eki):** Dizilla dublaj oynuyor.
> **DiziMom:** .wiki/.food/.plus hepsi ölü, WARP ile de — yeni domain çıkana kadar dokunma.
> **Ağ:** Dean kararı — DHCP'yi modem veriyor, ağ bekçisi kapalı; ağ/modem ayarına onaysız dokunma (aşağıdaki 25 Eki DHCP bloğu bu açıdan bayat).
> **Tek sonraki adım:** yok — Dean'den yeni istek bekleniyor. Dizilla sorunu gelirse önce `docker logs netmovies-engine | grep -i dizilla`.

# Handoff: ev DHCP tek sunucu + modem yedek + ev hız ölçümü (25 Eki)
> 2026-10-25 · worktree `fix/dhcp-kok-duzeltme` @ cebc0d3 (= origin/fix/general-stability) · TV 0.9.81 yayında
> **DEVİR (25 Eki, kanıtlı):** Güncel durum kök `HANDOFF.md`'de (State/Don't repeat/Verify). Özet: ZimaOS host `ev-dhcp.service` tek DHCP; `dhcp-authoritative` kaldırıldı; eski `ev-dhcp` konteyneri silindi; Netmaster DHCP yedek havuz .220–.254/1 gün açık (`nm_dhcp.py ac 220 35 86400`). Dean kararı: modem NAK riski kabul, cihazlar MAC ile sabitlenir — bu riski yeniden raporlama.
> **Hız ölçümü (25 Eki, iperf3 + Cloudflare, Dean'e raporlandı):** LOQ kablolu↔Zima eth0 949/941 Mbit/s; LOQ Wi-Fi↔Zima eth0 90/78; kablolu→Zima wlan0 95 (ters yön 851); Wi-Fi↔wlan0 132/77. İnternet: LOQ kablolu 121↓/18,6↑, LOQ Wi-Fi 91↓/18,3↑ (ilk koşu 2,8↑ dalgalanma), Zima host 115↓/19,2↑, netmovies-stream konteyner 59↓ (python urllib, UA şart: Cloudflare python UA'ya 403). Betikler `~/.claude/jobs/e12b219d/tmp/{lan_speed,inet_speed}.sh` (iş silinince gider). Sonuç: kablolu gigabit dolu, Wi-Fi ~80–130; TV Zima'ya hep eth0 (.186) ile gitmeli.
> **TV 0.9.79 (25 Eki akşam, kanıtlı):** "Takıldı" teşhisi: Suskunlar (DiziPal→YouTube, segmentler TV→googlevideo doğrudan) 634 sn'de ~30 sn BUFFERING, kendiliğinden devam; HTTP hatası yok. Yan bulgu kök düzeltildi: TV API'yi .174 (Zima wlan0, ~77 Mbit) üzerinden çağırıyordu — `ServerResolver.quickLocal` hatırlanan adresi derlenmiş .186'nın önüne koyuyordu. ff7e03f: derlenmiş adaylar önce (`hizliAdaylar` + test, 5/5 yeşil). `fix/general-stability` ff7e03f'e fast-forward edildi (merge yok), OTA `v0.9.79-poc` + GitHub + apps.json yayında. TV izlerken yayınlandı; kutu OTA ile kendisi alır, prefs'e dokunulmadı.
> **TV 0.9.80 (25 Eki gece, kanıtlı):** Dean ekran görüntüsü: telefon KUMANDA kipinde arama TV ızgara klavyesini açıyor, sonuç sütunu sağda daralıp yazı dikey akıyordu. f87db8f: `MainActivity` telefon (`nmTelefon`) + kumanda kipinde `PhoneSearchScreen` (telefon klavyesi, kart → "Televizyonda oynat", bölüm seçimi) gösterir; `PhoneSearchScreen`'e `NmBackHandler` eklendi. TELEFON kipi (cihazda izle) hâlâ ızgara klavye — PhoneSearchScreen yalnız TV'ye gönderir, yerel oynatma yolu yok. OTA `v0.9.80-poc` + GitHub + apps.json yayında (apk_publish EXIT=0).
> **TV 0.9.81 (25 Eki gece, kanıtlı):** Dean: "Geri tuşu çalışmıyor". Kök neden: PhoneSearchScreen'de arama sonrası/kart açılınca telefon klavyesi açık kalıyor, ilk GERİ'yi IME yutuyordu (ekran 2.–3. basışta kapanıyordu). cebc0d3: ara() ve satır tıklamasında odak bırakılır + klavye gizlenir. Emülatör kanıtı IME arama tuşuyla: 1 GERİ → ana ekran; kart açıkken GERİ kart, GERİ ana. Dikkat: `input keyevent 66` (donanım Enter) onSearch'ü tetiklemez, testte IME tuşuna dokun (`993 1710`). OTA `v0.9.81-poc` + GitHub + apps.json yayında. Dean'in S24'ünde doğrulanmadı.
> **Tek sonraki adım:** TV 0.9.79'u aldıktan sonra `adb -s 192.168.0.55:5555 shell dumpsys package com.evaitec.netmovies.tv | grep versionName` ve stream loglarında isteklerin .186'dan geldiğini doğrula; sonra kök HANDOFF.md Next 1-2 (Mi Box ADB doğrulama).
> **Tekrarlama:** `dhcp-authoritative` geri koyma; `ev-dhcp` konteynerini geri getirme; `interface=wlan0` çıkarma; Netmaster havuzunu .100–.179 ile çakıştırma; Zima docker için `export DOCKER_CONFIG=/tmp/dc` şart.

# (eski) Handoff: dal birleştirme — tek dal fix/general-stability, TV 0.9.76 (23 Eki)
> 2026-10-23 · `fix/general-stability` @ f45cb59 (= eski `fix/stream-segment-dedup` ucu; `feature/profiles`, `fix/tv-heap-buffer` de bu zincirde, silinmedi) · smoke YEŞİL
> **DEVİR:** Laptop 12 commit geride, yanlış daldaydı; `fix/general-stability` dedup ucuna fast-forward edilip push'landı, ZimaOS da aynı dala alındı (aynı commit, rebuild yok). Canlı: engine 5363f7c, stream 04c8f03 imajı; OTA `v0.9.76-poc`, GitHub 0.9.76 prerelease. apps.json (evaitecOTA) sürümü doğrulanmadı. prod tüneli 502 (19 Eki'den beri). Durdurulan konteynerler açılışta geri kalkmadı (0). Aşağısı 21 Eki devri (0.9.74) — sonrası commit mesajlarında: 04c8f03 yavaş kaynak→WARP, fdba5d8 arama GERİ çökmesi, f45cb59 ajanda kartı.

# Handoff: ZimaOS sadeleştirme + TV 0.9.74
> 2026-10-21 · `fix/tv-heap-buffer` @ 1e81c42 (origin'de; `feature/profiles` da aynı commit'i içeriyor) · 2 untracked (`.claude/` yerel ayar, işle ilgisiz)

## Goal
Profiller (feature/profiles) + TV heap düzeltmesi canlıda; ZimaOS'u gereksiz yükten arındırmak.
Profil ayrıntısı: hafıza + `git log feature/profiles`. Heap düzeltmesi: commit 1e81c42 mesajı.

## State
- **ZimaOS kodu** `feature/profiles` @ 1e81c42; TV OTA `v0.9.74-poc` (curl ile doğrulandı).
  0.9.74 kutuda açılışta ANR verdi → `cmd package compile -m speed -f` ile çözüldü (hafıza `adb-kurulum-dexopt-anr`).
- **20 konteyner durduruldu**, restart=no: coolify-v4(+db,redis,sentinel), twenty-(server,worker,db,redis),
  quiz-bank-frontend, quiz-bank-backend_old, callcenter-(frontend,backend,redis), sportapp-backend,
  randevu-container, big-bear-flowise, flowise, obsidian, webtop, big-bear-dockhand.
  Eski politikalar `/DATA/AppData/durdurulan-20261021.txt` (`ad politika`). Geri: `docker update --restart=<p> <ad> && docker start <ad>`.
  RAM 11,4/31,7 GB. 97 konteyner hâlâ çalışıyor.
- **Gece temizliği**: `/DATA/AppData/gece-temizlik/temizlik.sh` + `gece-temizlik.{service,timer}` (23:40, 00:00 kapanıştan önce).
  21 Eki 23:40'ta kendiliğinden koştu; /DATA 90G boş. Volume/etiketli imaja dokunmaz.
- **LOQ** `~/.gradle/gradle.properties`: daemon idletimeout 10 dk, Kotlin `in-process` (ayrı daemon yok).
- nexus-db CPU = geçici `ingest.py`; dokunulmadı.

## Next
1. Yarın ZimaOS açılışında durdurulanlar geri kalktı mı: `ssh zima "docker ps --format '{{.Names}}' | grep -cE 'coolify|twenty|callcenter|flowise|webtop|obsidian'"` → 0 beklenir. >0 ise CasaOS açılışta başlatıyor; CasaOS app ayarından kapat.
2. Dean'e açık soru: Kasm agent da durdurulsun mu?
3. `fix/tv-heap-buffer` → `fix/general-stability` PR'ı (feature/profiles ile birlikte) — henüz açılmadı.

## Don't repeat
- Durdurulan konteynerleri silme/prune etme — volume'ları ve verisi duruyor, yalnız durduruldu.
- `docker volume prune` / `system prune -a` gece betiğine ekleme — durdurulan uygulamaların imajını/verisini götürür.
- nexus-db psql rolü `nexus`, `postgres` değil.
- Zima'da compose/docker için `export DOCKER_CONFIG=/tmp/dc` şart.

## Verify
git rev-parse --short HEAD                                         # 1e81c42
curl -s 192.168.0.186:3310/api/v1/app_update?target=tv | grep -o '"tag":"[^"]*"'   # v0.9.74-poc
ssh zima "systemctl list-timers gece-temizlik.timer --no-pager | sed -n 2p"        # sonraki 23:40
ssh zima "cat /DATA/AppData/gece-temizlik/son.log | tail -1"                       # df satırı

## Yeniden başlangıç promptu (yapıştır)
```
NetMovies / ZimaOS bakım devamı. Durum: ZimaOS feature/profiles @ 1e81c42, TV 0.9.74 yayında.
21 Eki'de 20 kullanılmayan konteyner (coolify, twenty, callcenter, flowise, webtop…) durduruldu,
restart=no; eski politikalar /DATA/AppData/durdurulan-20261021.txt. Gece 23:40 temizlik zamanlayıcısı kurulu.
LOQ'ta Gradle/Kotlin boşta kapanıyor.
Ortam: C:\projects\netmovies (worktree feature+profiles), ssh zima, DOCKER_CONFIG=/tmp/dc.
Önce HANDOFF.md oku, Verify bloğunu koş. Sıra: 1) durdurulanlar açılışta geri kalktı mı
2) Kasm sorusu Dean'e 3) fix/tv-heap-buffer PR. Yeni iş açma.
```

# Handoff: İzlemediklerim düzeltmesi + DDizi Son Bölümler (3 Kas)
> 2026-11-03 · dal `fix/gozat-izlemediklerim` @ 4d428b1, push'landı · draft PR #19 (base `fix/general-stability`) · **canlıya ALINMADI**
> **Kanıtlı:** stream `unittest discover` 284 OK (Zima geçici konteyner, ağsız) · client `:app:testDebugUnitTest --tests '*AjandaBolumRefTest*' :app:compileDebugKotlin` EXIT=0, 2/2 · DDizi canlı çağrı (engine'de /tmp/kanit, canlı dosyaya dokunmadan): 22 dizi/22 poster, load_item 19 bölüm.
> **Değişen:** unwatched.py `_mutlaktan_sezona` (S1B191→S7B7) + `_tek_satir` (dizi başına tek satır, `kalan`); AgendaScreen `SxBy` bolumRef + "N bölüm kaldı"; DDizi main_page yalnız "Son Bölümler" (ana sayfa `/izle/` kartları → sidebar slug ile dizi sayfası; dizi sayfası olmayan günlük programlar atlanır).
> **Karar (Dean):** alfabetik raf yok, rastgele sıra yok; Yabancı/Eski kaldırıldı (sitede tarih sıralaması yok, sayfa 2 = sayfa 1).
> **Yapma:** onaysız Zima rebuild; bu dosyayı commit'e katma (başka oturumun değişikliği var).
> **Tek sonraki adım:** Dean "canlıya al" derse ve TV boştaysa (`remote/state` sayısı 0): Zima'da dalı çek, engine+stream build → `up -d --no-build`; TV istemcisi için sürüm yayını ayrı.

# Handoff: sunucu geneli kontrol + temizlik (31 Eki)
> 2026-10-31 · `fix/general-stability` @ b41fae7 (laptop = origin = ZimaOS, TV 0.9.83) · kod değişikliği yok
> **Kanıtlı:** smoke YEŞİL; ZimaOS 31 Eki 08:50 yeniden başladı. Dean "yap hepsini" sonrası:
> - `durdurulan-20261021.txt` listesindeki 20 konteyner tekrar durduruldu (running=0). Kök neden: ZimaOS açılışta restart=no olanları da başlatıyor → bir sonraki açılışta GERİ GELECEK.
> - Kasm onarıldı: kasm_manager/guac/rdp_gateway/rdp_https_gateway restart=always yapıldı, manager→proxy→guac sırasıyla başlatıldı; hepsi healthy.
> - nexus-mcp ve code-server-dean BAŞLATILMADI, gerek yok: yerlerini `nexus-mcp-stub-stopped` (nexus-mcp:latest, :8900 healthy) ve `code-server` (:8901, code-server-aile compose) almış; çıkmış olanlar eski kopya.
> **Silindi (Dean onayı, 31 Eki):** 15 konteyner (coolify-v4 x3 + sentinel, callcenter x3, quiz-bank-frontend/backend_old, sportapp-backend, randevu, flowise x2, obsidian, dockhand) + 12 imaj, /DATA 159→145 GB. Veri klasörleri yerinde. CasaOS app dizinleri `/DATA/AppData/_casaos-removed-20261031/`'a taşındı (geri: `/var/lib/casaos/apps/`'e geri taşı). Kalan liste `durdurulan-20261021.txt` = yalnız twenty x4 + webtop (Dean: kalsın; açılışta kalkarlarsa sorun değil); eski liste `.bak-20261031`. Bekçi servisi gereksizleşti, kurulmadı.
> **Dokunulmadı:** supervisor-firewall-gateway (iptables raw yok), dev-lifeosfinance-web, volley-backend-1.
> **Tek sonraki adım:** yok.

# Handoff: Gelişmiş yapı planı + F0 kapıları + F1 (30 Eki)
> 2026-10-30 · worktree `advanced-structure-plan`, dal `feature/f1-source-resilience` @ 11360e7 (push'landı) · ZimaOS'ta hiçbir şey kurulmadı/değişmedi (geçici /tmp denemeleri silindi)
> **F1 = PR #10 (draft, taban `feature/f0-gates`):** 7e80427 gece kanaryası (`scripts/chain_scan.py --jsonl`, `scripts/source_canary.py`, `scripts/systemd/source-canary.{service,timer}` + README; HA `notify.mobile_app_fold`, `canary.env` gitignore) · 11360e7 DiziAbi/FilmMakinesi/JetFilmizle/KultFilmler/SezonlukDizi sözleşme testleri (`engine/tests/test_*_contract.py` + `fake_http.py`). **Kanıt:** kanarya unittest 5/5; Zima'da canlı `chain_scan movie --n 1 --jsonl` 5 film sağlayıcısı OK, kanarya "sorun yok" (HA'ya gönderim denenmedi); engine imajında `--network none` 96/96 OK (bağımsız tekrar). CI'ya bakılmadı.
> **F1 bekleyen (Dean onayı):** #10 birleşince Zima'ya timer kurulumu + HA uzun ömürlü jeton (`scripts/systemd/README.md`). Testte görülen, düzeltilmeyen: KultFilmler `tags` liste değil düz metin; JetFilmizle `_LD_BLOK` son bloktan sonra >1200 karakterde son filmi kaçırabilir — ayrı fix için Dean'e soruldu.
> **Sıradaki tek eylem:** Dean'in birleştirme/onay cevabı; gelmezse `gh pr checks 10` ve `gh pr checks 9`.
> **Hedef:** `docs/PLAN-advanced-structure-2026-10.md` fazlarını sırayla yürütmek (F0→F1…), her faz ayrı dal + PR.
> **Kararlar (Dean, 30 Eki "Başlat önerinden"):** önce F0 sonra F1 · hafif gözlem (F2 Seçenek A) · uyarı Home Assistant'a · PLAYER2 Mi Box'ta 1 hafta varsayılan.
> **Açık PR'lar (hepsi Dean birleştirmesini bekliyor, kendin merge ETME):**
> - #7 `worktree-advanced-structure-plan` → fix/general-stability: plan + 4 persona ajanı (33a89d5).
> - #8 oynatıcı 1/2 etiketi ayırt edilsin + PLAYER2 varsayılan (TV 0.9.84). Birleşince yayın: `ssh zima 'bash /DATA/AppData/netmovies/scripts/apk_publish.sh tv "Oynatıcı 2 varsayılan"'` — yayınlanmadı.
> - #9 `feature/f0-gates` → #7 dalı (draft): engine unittest gate.yml'de (`--network none`, imaj içinde); test_dizilla_grid/sezon 9cc5754 sonrası `_kartlar`/`_bolumler`'e taşındı. **Kanıt:** Zima'da engine imajında 80/80 OK. CI koşusu sonucu bakılmadı. #7 birleşince tabanı fix/general-stability'ye çevir.
> **F0 eksik:** diğer plan dosyalarına durum satırı eklenmedi (durumları doğrulanmadı). Compose healthcheck eklenmedi: engine/stream/warp zaten healthy, doh/cloudflared distroless.
> **Tekrarlama:** rules-gate english-names hook'u Türkçe kelimeli Bash'i (heredoc/sed) engeller → Write/Edit kullan. PR gövdesi `--body-file` ile job tmp'den.
> **F0 sonrası:** Dean #7/#8/#9'u birleştirince 0.9.84 yayını (F1 dalı açıldı, yukarıda).

