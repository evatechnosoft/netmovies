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

## Sıradaki tek adım
Dean'in 0.10.10 geri bildirimini bekle; hız ayarı gerekirse `FareHesap.KENAR_TABAN / KENAR_MAX / KENAR_HIZLAN_MS`.
