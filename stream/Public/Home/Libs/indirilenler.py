# NetMovies — İndirilenler: ev sunucusundaki indirilmiş filmler (qBittorrent
# klasörleri) M3U listesine dönüşür; engine'in M3U eklentisi "İndirilenler"
# rafında gösterir, dosyalar stream'in /yerel StaticFiles bağlantısından
# (Range destekli) oynar. Dolby Demo listesiyle aynı yol.

import os
import re
from urllib.parse import quote

VIDEO_UZANTILARI = (".mkv", ".mp4", ".m4v", ".avi")
GRUP             = "İndirilenler"
# Last write younger than this = qBittorrent is probably still writing the file.
YAZILIYOR_SN     = 120

_KLASOR = re.compile(r"^(?P<ad>.+?)\s*\((?P<yil>\d{4})\)")
_KALITE = re.compile(r"\[(\d{3,4}p)\]", re.I)
# KekikStream's clean_title strips "(2026)" and "2160p"/"4K" from card titles; these labels survive.
_KALITE_ADI = {"2160p": "UHD", "1080p": "FHD", "720p": "HD"}


def tara(kokler: dict[str, str], simdi: float) -> list[dict]:
    """Her kökün film klasörlerini tarar (klasör başına bir kart, en yeni önce).

    `kokler`: URL öneki → dizin ("sata" → "/yerel/sata"). `_altyazi` gibi `_`/`.`
    ile başlayan klasörler, video olmayan dosyalar ve sample'lar atlanır.
    """
    ogeler: list[dict] = []
    for onek, kok in kokler.items():
        try:
            klasorler = [k for k in os.scandir(kok) if k.is_dir() and not k.name.startswith(("_", "."))]
        except OSError:
            continue
        for klasor in klasorler:
            try:
                dosyalar = [d for d in os.scandir(klasor.path) if d.is_file()]
            except OSError:
                continue
            videolar = [
                d for d in dosyalar
                if d.name.lower().endswith(VIDEO_UZANTILARI) and "sample" not in d.name.lower()
            ]
            if not videolar:
                continue
            video = max(videolar, key=lambda d: d.stat().st_size)
            mtime = video.stat().st_mtime
            # shortcut: qBittorrent API answers only localhost (403 from the container), so an
            # in-progress file is detected by recent writes; a paused partial torrent still lists.
            if simdi - mtime < YAZILIYOR_SN:
                continue

            esle   = _KLASOR.match(klasor.name)
            ad     = esle["ad"].strip() if esle else klasor.name
            yil    = esle["yil"] if esle else ""
            kalite = _KALITE.search(klasor.name)
            baslik = f"{ad} ({yil})" if yil else ad
            if kalite:
                baslik += f" · {_KALITE_ADI.get(kalite[1].lower(), kalite[1])}"

            altyazi = f"{video.name.rsplit('.', 1)[0]}.tr.srt"
            ogeler.append({
                "ad"     : ad,
                "yil"    : yil,
                "baslik" : baslik,
                "video"  : f"{onek}/{klasor.name}/{video.name}",
                "altyazi": f"{onek}/{klasor.name}/{altyazi}" if any(d.name == altyazi for d in dosyalar) else "",
                "mtime"  : mtime,
            })
    ogeler.sort(key=lambda o: o["mtime"], reverse=True)
    return ogeler


def m3u_metni(ogeler: list[dict], taban: str, posterler: dict[str, str]) -> str:
    """Taranan öğeleri M3U'ya yazar. `taban`: TV'nin eriştiği stream adresi.

    `tvg-subtitle` bizim uzantımız: M3U eklentisi bunu oynatıcıya altyazı olarak verir.
    """
    satirlar = ["#EXTM3U"]
    for o in ogeler:
        oznitelik = f'group-title="{GRUP}" tvg-logo="{posterler.get(o["ad"], "")}"'
        if o["altyazi"]:
            oznitelik += f' tvg-subtitle="{taban}/yerel/{quote(o["altyazi"])}"'
        # The M3U title is everything after the last comma; keep it comma-free.
        satirlar.append(f"#EXTINF:-1 {oznitelik},{o['baslik'].replace(',', ' ')}")
        satirlar.append(f"{taban}/yerel/{quote(o['video'])}")
    return "\n".join(satirlar) + "\n"
