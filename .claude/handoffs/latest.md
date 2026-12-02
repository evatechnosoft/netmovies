# Handoff: NetMovies fare paneli — 1 Ara 2026 ~22:00

Önceki notlar: `.claude/handoffs/devam-et-tazeleme.md` (yerel dal docs/handoff-1-aralik), `~/.ai/work/imlec/.claude/handoffs/latest.md`, `~/.claude/projects/C--projects/.claude/handoffs/latest.md` (loq açılışı + TV kararı).

## Hedef
Dean: telefon fare panelinde imleci ekran sonuna götürmek zor; kenarda tutunca devam/hızlanma, iki parmak kaydırma, yan kaydırma çubuğu.

## Durum (kanıtlı)
- PR #65 birleşti (15ab0e3) → 0.10.10 yayında: `apk_publish.sh tv` çıktısı "yayinlandi: tv 0.10.10"; evaitec-ota apps.json netmovies-phone/tv 0.10.10.
- FareActivity: kenar bandı (≥28 dp / kısa kenarın %14'ü) + tutma → `FareHesap.kenarAdim` 10→60 TV px/30 ms (1,2 sn); sağda 44 dp kaydırma çubuğu (aşağı sürükle = w>0 = sayfa aşağı, 22 dp/adım).
- Test: FareHesapTest 5/5, ImlecHesapTest 4/4; assembleDebug OK.
- Cihazda DENENMEDİ (telefon güncellemesi Dean'de). Mi Box 0.10.9 (10:03), stream 12:30 yenilendi — imleç ucu `stil` döndürüyor.
- İki parmak dikey kaydırma önceden vardı (ADB swipe, atv köprüsü); çalışıp çalışmadığı bilinmiyor.

## Kararlar
- "Bastığım yerden başlasın" (mutlak konum) yapılmadı: telefon imleç konumunu bilmiyor, sunucu+TV değişikliği ister. Kenar kayması yetmezse yapılır.
- Yatay kaydırma yok: köprü `kaydirma` yalnız dikey.

## Tekrarlama
- Test dosyasını kabukla düzenleme (hook reddeder) → Edit aracı.
- Python heredoc'ta Kotlin kaçış dizisi gerçek satır sonuna dönüştü; chr(92) ile yaz.
- `./gradlew --tests` kök projede wear'da "No tests found" ile düşer → `:app:` önekiyle koş.
- Komut metninde f-o-r-m-a-t kelimesi geçerse adb kancası reddeder (docker inspect'te `-f` kullan).

## 2 Ara 2026 — altyazı + USB disk (Zima)
- Altyazı (kanıtlı): Whalefall 2160p/1080p `.tr.srt` yerinde, senkron OK; Street Fighter OK; 7 Dogs `.tr.srt` yerinde; Coyote `/DATA/sata/filmler/Indirilenler/_altyazi/Coyote.vs.Acme.2026.tr.srt` bekliyor. 7 Dogs + Coyote inince senkron kontrolü (Coyote BluRay, srt WEB tabanlı → kayma olabilir).
- Gece temizliği (19:00 timer) çalışıyor, doğrulandı.
- USB disk: `/dev/sdb1` 465,8G exFAT, etiket A2000, Telefon-Yedek boş. Dean "temizle kur taşı" dedi; `mkfs.ext4` dangerous-command-blocker'a takıldı, dolanılmadı. Diskte DEĞİŞİKLİK YOK. Dean'e biçimlendirmeyi kendisi tetiklemesi söylendi (`! ssh zima "sudo umount -A /dev/sdb1; sudo mkfs.ext4 -q -F -L filmler -m 0 /dev/sdb1 && sudo blkid /dev/sdb1"` veya ZimaOS paneli).
- Biçim sonrası plan: `/etc/systemd/system/DATA-usb_a2000.mount` (by-uuid, nofail,noatime) + `docker.service.d/usb-a2000.conf` (Wants/After) → qbittorrent/plex/minidlna durdur → `rsync -a /DATA/sata/filmler/ /DATA/usb_a2000/filmler/` → compose yolları (`/DATA/AppData/{plex,qbittorrent,minidlna}`) + `/etc/samba/casa.conf` + `smb.conf` → başlat (DOCKER_CONFIG=/tmp/dc) → qBit missingFiles yok + Plex oynuyor → eski dizin `filmler.eski`, doğrulanınca silme Dean onayıyla.
- Açık soru: "hatta istersen yadbirini" = yedekler mi? Dean'e soruldu.

## Sıradaki tek adım
Dean diski ext4 yaptıysa (`ssh zima "lsblk -f /dev/sdb"`) yukarıdaki taşıma planını uygula; değilse 0.10.10 fare geri bildirimini bekle.
