# NetMovies — İndirilenler listesi: tarar, posterleri TMDB'den bulur, engine'in
# okuduğu /lists/indirilenler.m3u'yu yazar. Engine dosyanın mtime'ı değişince
# listeyi kendiliğinden yeniden okur (M3UPlaylist._tazele), restart gerekmez.

import asyncio
import os
import time

import httpx
from CLI               import konsol
from fastapi           import Response

from .                 import home_router
from .tmdb             import TMDB_API_KEY, _client
from ..Libs            import indirilenler

KOKLER      = {"sata": "/yerel/sata", "usb": "/yerel/usb"}
LISTE_YOLU  = os.getenv("INDIRILEN_LISTE", "/lists/indirilenler.m3u")
# Address the TV fetches files from (same as lists/demo.m3u); LAN only by design.
TABAN_URL   = os.getenv("YEREL_TABAN_URL", "http://192.168.0.186:3310").rstrip("/")
TARAMA_SN   = 300

# "ad|yıl" → tam poster adresi ("" = bulunamadı, tekrar aranmaz)
_poster_cache: dict[str, str] = {}


async def _poster(ad: str, yil: str) -> str:
    """Film araması yılla daraltılır: "Runner", "Allen" gibi adlar yılsız başka yapıma düşer."""
    anahtar = f"{ad}|{yil}".lower()
    if anahtar in _poster_cache or not TMDB_API_KEY:
        return _poster_cache.get(anahtar, "")
    try:
        yanit = await _client.get("https://api.themoviedb.org/3/search/movie", params={
            "api_key": TMDB_API_KEY, "language": "tr-TR", "query": ad, "year": yil, "include_adult": "false",
        })
        yanit.raise_for_status()
    except httpx.HTTPError:
        return ""   # network errors are not cached
    yol = next((r["poster_path"] for r in yanit.json().get("results") or [] if r.get("poster_path")), "")
    _poster_cache[anahtar] = f"https://image.tmdb.org/t/p/w500{yol}" if yol else ""
    return _poster_cache[anahtar]


async def liste_uret() -> str:
    """Tarar, M3U'yu üretir; içerik değiştiyse dosyaya yazar (engine'i boşuna tazelemez)."""
    ogeler    = await asyncio.to_thread(indirilenler.tara, KOKLER, time.time())
    posterler = {o["ad"]: await _poster(o["ad"], o["yil"]) for o in ogeler}
    metin     = indirilenler.m3u_metni(ogeler, TABAN_URL, posterler)
    try:
        with open(LISTE_YOLU, encoding="utf-8") as dosya:
            eski = dosya.read()
    except OSError:
        eski = None
    if metin != eski:
        try:
            with open(LISTE_YOLU, "w", encoding="utf-8") as dosya:
                dosya.write(metin)
        except OSError as hata:   # read-only/missing lists dir: endpoint still serves the list
            konsol.log(f"[yellow][!] İndirilenler listesi yazılamadı: {hata}")
    return metin


async def dongu():
    """Yeni indirmeler birkaç dakika içinde rafa düşsün."""
    while True:
        try:
            await liste_uret()
        except Exception as hata:   # a broken scan must not kill the loop; next round retries
            konsol.log(f"[yellow][!] İndirilenler taraması başarısız: {hata}")
        await asyncio.sleep(TARAMA_SN)


@home_router.get("/yerel/indirilenler.m3u")
async def indirilenler_m3u():
    return Response(content=await liste_uret(), media_type="audio/x-mpegurl; charset=utf-8")
