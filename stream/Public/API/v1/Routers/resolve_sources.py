# NetMovies — oynatma kaynağı çözümleyicisi (istemcilerin TEK ucu).
#
# Engine zinciri kurar (seçili sağlayıcı → bölüm → alternatif sağlayıcılar),
# burada dil kuralı uygulanır ve her kaynağa okunur etiket eklenir. TV, telefon
# ve web aynı listeyi, aynı sırada, aynı etiketlerle görür — istemcide kural
# tekrarı yok.

import asyncio
import time
from urllib.parse import quote_plus

from CLI            import konsol
from Core           import Request
from .              import api_v1_router, api_v1_global_message
from ..Libs         import fuck_dmca, get_client_headers
from ..Libs.language import language_name, language_rank, order_by_language
from ..Libs.source_proxy import route_through_proxy
from ..Libs         import source_score
from ..Libs         import lang_memo
from ..Libs.title_rescue import alternatif_basliklar
from ..Libs              import kayit
from Public.Home.Libs    import admin_config, watch_store


def decorate(sources: list) -> list:
    """Dil kuralına göre sıralar ve her kaynağa `language` alanı ekler."""
    ordered = order_by_language(sources)
    for source in ordered:
        if isinstance(source, dict):
            rank = language_rank(source)
            source["language"] = {"rank": rank, "label": language_name(rank)}
    return ordered


def engelli_cikar(sources: list, title: str, cfg: dict) -> list:
    """Drops providers banned for this title in the admin config (title_blocked_providers)."""
    engelli = set((cfg.get("title_blocked_providers") or {}).get(watch_store.normalize_key(title), []))
    return [k for k in sources if not (isinstance(k, dict) and k.get("plugin") in engelli)] if engelli else sources


def _youtube_mu(source: object) -> bool:
    return isinstance(source, dict) and "youtube" in str(source.get("name") or "").lower()


def youtube_sona(sources: list) -> list:
    """Any YouTube source (also DDizi's own "YouTube (resmi)") goes behind native players (Dean, 5 Nov)."""
    return sorted(sources, key=_youtube_mu)


def _puanli_sira() -> str:
    """Engine'e verilecek tarama sırası: kanıtlanmış kaynak önde.

    Engine mekanizmayı (zinciri) tutar, hafıza burada: puan ve yıldız
    stream tarafındaki kalıcı veriden okunur. Veri yoksa boş döner ve
    engine kendi elle yazılmış listesine düşer.
    """
    puanlar = source_score.puanlar()
    try:
        from .prefs import _oku as _prefs_oku
        favoriler = _prefs_oku().get("fav_providers") or []
    except Exception:
        favoriler = []
    if not puanlar and not favoriler:
        return ""
    adaylar = sorted(set(list(puanlar.keys()) + list(favoriler)))
    return ",".join(source_score.sirala(adaylar, favoriler if isinstance(favoriler, list) else []))


# Resmi YouTube bölüm listesi (Dean, 4 Ekim: "her dizinin resmi kanalı var, ilk o
# yolu denesin"). Hızlı modda seçili sağlayıcıyla PARALEL sorulur, bulunursa ilk
# kaynak olur. Listesi olmayan başlık 12 saat yeniden sorulmaz (yabancı dizi her
# açılışta bir YouTube araması ödemesin).
_YT_YOK: dict[str, float] = {}
_YT_YOK_SURE = 12 * 3600
_YT_BEKLE    = 20.0


async def _youtube_kaynaklari(params: dict, istemci_basliklari: dict) -> list:
    baslik = str(params.get("title") or "").strip()
    if (
        params.get("mode") != "fast" or params.get("plugin") == "YouTube" or not baslik
        or params.get("episode_no") in (None, "") or time.time() - _YT_YOK.get(baslik, 0) < _YT_YOK_SURE
    ):
        return []
    basla = time.time()
    try:
        sonuc = await asyncio.wait_for(fuck_dmca(
            "/resolve_sources",
            params = {
                "plugin": "YouTube", "title": baslik, "mode": "fast",
                "encoded_url": f"https://www.youtube.com/results?search_query={quote_plus(baslik)}",
                "episode_no": params.get("episode_no"), "season_no": params.get("season_no") or 1,
            },
            timeout = _YT_BEKLE, client_headers = istemci_basliklari,
        ), _YT_BEKLE)
    except Exception:
        return []   # yavaş/düşen YouTube hızlı yolu bekletmez; tam zincir onu yine tarar
    kaynaklar = [k for k in ((sonuc or {}).get("sources") or []) if isinstance(k, dict) and k.get("plugin") == "YouTube"]
    # Bütçe dolarak boş döndüyse liste "yok" değil "yavaş"tır: hatırlanmaz, sonraki
    # açılışta (motor önbelleği ısınmış) yeniden denenir.
    if not kaynaklar and time.time() - basla < _YT_BEKLE - 2:
        _YT_YOK[baslik] = time.time()
    return kaynaklar


@api_v1_router.get("/resolve_sources")
async def resolve_sources(request: Request):
    params = dict(request.state.veri or {})
    # External player (VLC) can't send Referer/headers: every source goes through our proxy.
    harici = str(params.pop("harici", "")) == "1"

    # Hazır kayıt varsa ilk kaynak odur; hızlı modda motora hiç gidilmez —
    # internet yokken de anında oynar (Kayıtlar, Libs/kayit.py).
    hazir = kayit.hazir_kayit(str(params.get("title") or ""), params.get("season_no"), params.get("episode_no"), params.get("episode"))
    yerel = None
    if hazir:
        yerel = {
            "plugin"   : "Kayıt",
            "name"     : f"⏺ Kayıt · {hazir.get('kaynak') or 'sunucu diski'}",
            "url"      : f"{str(request.base_url).rstrip('/')}/proxy/kayit/{hazir['id']}/{hazir['giris']}",
            "language" : {"rank": 0, "label": "Kayıt"},
        }
        if params.get("mode") == "fast":
            konsol.log(f"[green]▶ resolve:[/] kayıttan · {hazir['title']} {hazir.get('episode_ref', '')}")
            return {**api_v1_global_message, "result": {"mode": "fast", "count": 1, "sources": [yerel], "episodes": [], "diagnostics": []}}

    # Alternatif tarama ağır olabilir: engine'in kendi timeout'una alan bırak.
    timeout = 25.0 if params.get("mode") == "fast" else 60.0
    # Tarama sırası: engine'in sabit listesi yerine kanıta dayalı sıra.
    # Boşsa engine varsayılanını kullanır.
    sira = _puanli_sira()
    if sira:
        params["order"] = sira

    istemci_basliklari = get_client_headers(request)
    basla = time.time()
    result, youtube = await asyncio.gather(
        fuck_dmca(
            "/resolve_sources",
            params         = params,
            timeout        = timeout,
            client_headers = istemci_basliklari,
        ),
        _youtube_kaynaklari(params, istemci_basliklari),
    )

    # Fast mode where the selected provider only has YouTube (DDizi): Dean wants other
    # providers tried first (5 Nov) — run the full chain, YouTube stays as last resort.
    hizli = (result or {}).get("sources") if isinstance(result, dict) else None
    # An explicitly chosen YouTube video (plugin=YouTube) is the user's pick: keep it.
    if params.get("mode") == "fast" and params.get("plugin") != "YouTube" and hizli and params.get("title") and all(_youtube_mu(k) for k in hizli):
        # TV read timeout is 45 s for the whole call; spend only what is left.
        kalan = 40.0 - (time.time() - basla)   # under the 44 s route limit (_istek.py)
        try:
            tam = await asyncio.wait_for(fuck_dmca(
                "/resolve_sources", params = {**params, "mode": "full"},
                timeout = kalan, client_headers = istemci_basliklari,
            ), kalan) if kalan > 5 else None
        except Exception:
            tam = None   # YouTube still plays; the client's own full call follows
        if isinstance(tam, dict) and (tam.get("sources") or []):
            konsol.log(f"[yellow]↻ resolve:[/] hızlı yanıt yalnız YouTube — tam zincir: {len(tam['sources'])} kaynak")
            result = tam

    # Zincirin TAMAMI boş döndüyse başlık kurtarma: sağlayıcı aramaları harfi
    # harfine çalışıyor, "the odyssey" sıfır sonuç veriyor. Kaybedecek bir şey
    # kalmadığında başlığın başka yazılışları denenir. Normal akışta hiç
    # çalışmaz — maliyeti yalnız zaten başarısız olmuş çözümlemede.
    if (
        isinstance(result, dict)
        and not (result.get("sources") or [])
        and params.get("mode") != "fast"
        and params.get("title")
    ):
        for aday in await alternatif_basliklar(str(params["title"])):
            konsol.log(f"[yellow]↻ başlık kurtarma:[/] '{params['title']}' → '{aday}'")
            kurtarma = await fuck_dmca(
                "/resolve_sources",
                params         = {**params, "title": aday},
                timeout        = timeout,
                client_headers = istemci_basliklari,
            )
            if isinstance(kurtarma, dict) and (kurtarma.get("sources") or []):
                kurtarma = {**kurtarma}
                kurtarma.setdefault("diagnostics", [])
                kurtarma["diagnostics"] = list(kurtarma["diagnostics"]) + [{
                    "level": "info", "stage": "kurtarma",
                    "message": f"başlık '{params['title']}' sonuç vermedi, '{aday}' ile bulundu",
                }]
                result = kurtarma
                break

    if isinstance(result, dict):
        # `fuck_dmca` sonucu 180sn cache'liyor ve AYNI nesneyi döndürüyor. Aşağıdaki
        # `result["sources"] = ...` ataması doğrudan cache'teki kaydı değiştiriyordu:
        # ikinci çağrı proxy URL'ini bir kez daha sarıyor, üçüncüsü bir kez daha —
        # `/proxy/video?url=…/proxy/video?url=…` ve 403. Kopya üzerinde çalışılır.
        result   = {**result}
        base_url = str(request.base_url).rstrip("/")
        result["sources"] = route_through_proxy(decorate(result.get("sources") or []), base_url, hepsi=harici)
        # Zincirin yan ürünü: bu içerikte hangi diller var. Katalog yanıtı bunu
        # poster rozetine çevirir — kart çizilirken zincir koşturulamaz.
        lang_memo.kaydet(
            str(params.get("title") or ""),
            [s["language"]["rank"] for s in result["sources"] if isinstance(s, dict) and s.get("language")],
        )
        if youtube:
            resmi = route_through_proxy(decorate(youtube), base_url)
            adresler = {k.get("url") for k in resmi}
            # Last, not first: Dean 5 Nov — YouTube opened before the provider's own source.
            result["sources"] = [k for k in result["sources"] if k.get("url") not in adresler] + resmi
        result["sources"] = youtube_sona(result["sources"])
        if params.get("plugin") == "YouTube":   # explicitly chosen video stays first
            result["sources"].sort(key=lambda k: not _youtube_mu(k))
        result["sources"] = engelli_cikar(result["sources"], str(params.get("title") or ""), admin_config.load_config())
        if yerel:   # dil hafızasına girmez: kaydın dili kaynağınkidir, rozet bozulmasın
            result["sources"] = [yerel] + result["sources"]
        first = result["sources"][0]["language"]["label"] if result["sources"] else "yok"
        konsol.log(
            f"[green]▶ resolve:[/] {params.get('plugin', '?')} · mod={params.get('mode', 'full')} · "
            f"{len(result['sources'])} kaynak · ilk sıra: {first}"
        )

    return {**api_v1_global_message, "result": result}
