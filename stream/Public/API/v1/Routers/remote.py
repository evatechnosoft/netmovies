# NetMovies — telefon kumandası: telefondan seçip televizyonda başlatma ve TV'yi sürme.
#
# Yayınlama/yansıtma DEĞİL: telefon yalnız NE yapılacağını söyler, akışı TV kendi
# çözer ve oynatır (kalite ve kaynak zinciri TV tarafında kalır, telefon pil harcamaz).
#
# Kuyruk bilerek BELLEKTE: tek hane, tek televizyon. Komut okununca silinir; sunucu
# yeniden başlarsa bekleyen komut kaybolur — kalıcı olması istenmez, eski bir komutun
# ertesi gün televizyonu açması istenmeyen davranış olur.
#
# Tek slot yerine kısa kuyruk: D-pad'de art arda basılan tuşlar birbirini ezmemeli.
# Uzun-yoklama (`wait`) ile tuş gecikmesi saniyelerden milisaniyelere iner; `wait`
# vermeyen eski istemciler eski davranışı (anında dön) aynen görür.

import asyncio
import json
import os
import time

import httpx
from starlette.responses import JSONResponse

from Core import Request
from Core.Modules import _pin
from .    import api_v1_router, api_v1_global_message

# Bekleyen komut bu süreden eskiyse yok sayılır (telefon gönderdi, TV kapalıydı).
_TTL_SECONDS   = 120
_QUEUE_MAX     = 32
# Uzun-yoklamada TV'nin bağlantıyı ne kadar açık tutabileceği tavan (sn).
# İstek middleware'i 30sn'de 504 veriyor (`_istek.py: istek_timeout`) — altında kalmalı.
_MAX_WAIT      = 25
# TV bu süre içinde yokladıysa "bağlı" sayılır (kumandadaki gösterge). Uzun-yoklama
# `_MAX_WAIT` sn askıda kalır; pencere ondan kısaysa TV beklerken "kapalı" görünür,
# ilk tuşta yoklama dönüp yenilenince "bağlı" olur (Dean: "play/pause yapınca bağlanıyor").
_ONLINE_WINDOW = _MAX_WAIT + 15

# Kumandanın gönderebileceği eylemler. Şema burada KAPALI tutulur: telefon TV'ye
# rastgele alan geçiremez, yalnız bilinen bir eylemi tetikler.
_KEYS      = {"UP", "DOWN", "LEFT", "RIGHT", "CENTER", "BACK", "HOME", "MENU"}
_TRANSPORT = {"play_pause", "seek", "volume", "stop"}
_SCREENS   = {"home", "browse", "following", "channels", "admin"}

_queue: asyncio.Queue = asyncio.Queue(maxsize=_QUEUE_MAX)
# TV'nin son yoklama zamanı — kumanda "televizyon açık mı" diye buna bakar.
_last_poll: float = 0.0
# TV'nin "şu an oynayan" bildirimi (birkaç saniyede bir). Bu kadar süredir
# gelmediyse oynatıcı kapanmış sayılır; kumandadaki şerit kaybolur.
_STATE_TTL = 20
_now: dict = {}


def _err(mesaj: str) -> dict:
    return {**api_v1_global_message, "result": {"ok": False, "error": mesaj}}


def build_command(veri: dict) -> dict | str:
    """Ham isteği doğrulanmış komuta çevirir. Hata varsa metin döner."""
    tur = str(veri.get("type") or "play").strip().lower()

    if tur == "play":
        plugin = str(veri.get("plugin") or "").strip()
        url    = str(veri.get("url") or "").strip()
        if not plugin or not url:
            return "plugin ve url gerekli"
        try:
            episode = int(veri.get("episode") if veri.get("episode") not in (None, "") else -1)
        except (TypeError, ValueError):
            return "episode sayi olmali"
        return {
            "type"    : "play",
            "plugin"  : plugin,
            "url"     : url,
            "title"   : str(veri.get("title") or ""),
            "poster"  : str(veri.get("poster") or ""),
            # Telefon bölüm seçtiyse 0 tabanlı sıra; -1 = TV kayıttan/baştan karar verir.
            "episode" : max(episode, -1),
            # Oynayan bir şey varken TV "açayım mı?" diye sorar; True = sormadan geç
            # (uzaktan yönetim: karşıda onay verecek kimse/yol yok).
            "force"   : veri.get("force") is True,
        }

    if tur == "key":
        key = str(veri.get("key") or "").strip().upper()
        if key not in _KEYS:
            return f"gecersiz key: {key or '(bos)'}"
        return {"type": "key", "key": key}

    if tur == "transport":
        action = str(veri.get("action") or "").strip().lower()
        if action not in _TRANSPORT:
            return f"gecersiz action: {action or '(bos)'}"
        try:
            deger = float(veri.get("value") or 0)
        except (TypeError, ValueError):
            return "value sayi olmali"
        return {"type": "transport", "action": action, "value": deger}

    if tur == "text":
        # Yönetim → Telefon Kumandası → "TV'ye yaz" kapalıysa uç da kapalı olmalı.
        # Ayar şimdiye kadar yalnız telefondaki düğmeyi gizliyordu; uç metni kabul
        # etmeye devam ediyordu, yani kapatmanın gerçek bir karşılığı yoktu.
        from Public.Home.Libs import admin_config

        if not admin_config.load_config().get("rc_text_to_tv", True):
            return "TV'ye yazma kapalı (Yönetim → Telefon Kumandası)"

        # Alan adı bilerek `value` DEĞİL: transport'un `value`'su sayısaldır ve
        # istemci tarafında (Kotlin) aynı ada iki tip sığmaz.
        return {
            "type"   : "text",
            "text"   : str(veri.get("text") or "")[:200],
            "submit" : str(veri.get("submit") or "").lower() in ("1", "true", "evet"),
        }

    if tur == "nav":
        screen = str(veri.get("screen") or "").strip().lower()
        if screen not in _SCREENS:
            return f"gecersiz screen: {screen or '(bos)'}"
        return {"type": "nav", "screen": screen}

    if tur == "web":
        # Telefonda "Paylaş → TV'de aç": sayfa TV'nin kendi WebView'ında açılır.
        # Yalnız http(s): javascript:/file:/intent: şemaları TV'de çalıştırılmaz.
        adres = str(veri.get("url") or "").strip()
        if not adres.lower().startswith(("http://", "https://")) or len(adres) > 2000:
            return "url http(s) olmali"
        return {"type": "web", "url": adres}

    if tur == "notice":
        # Ev betikleri (altyazı bekçisi: "film hazır") TV'nin köşesinde kısa not gösterir.
        metin = str(veri.get("text") or "").strip()
        if not metin or len(metin) > 200:
            return "text 1-200 karakter olmali"
        return {"type": "notice", "text": metin}

    return f"gecersiz type: {tur}"


def enqueue(command: dict) -> None:
    """Komutu kuyruğa koyar. Kuyruk dolduysa EN ESKİSİ atılır — kumandada
    son basılan tuş, birikmiş eski tuşlardan daha değerlidir."""
    command["sent_at"] = int(time.time())
    while True:
        try:
            _queue.put_nowait(command)
            return
        except asyncio.QueueFull:
            try:
                _queue.get_nowait()
            except asyncio.QueueEmpty:
                return


def _next_fresh() -> dict | None:
    """Kuyruktan TTL'i geçmemiş ilk komutu verir, bayatları atar."""
    simdi = int(time.time())
    while True:
        try:
            cmd = _queue.get_nowait()
        except asyncio.QueueEmpty:
            return None
        if simdi - cmd.get("sent_at", 0) <= _TTL_SECONDS:
            return cmd


@api_v1_router.post("/remote/play")
async def remote_play(request: Request):
    """Telefon/web çağırır: bu içeriği televizyonda başlat.

    Eski istemciler (v0.1.56 ve öncesi APK, web içerik sayfası) bu ucu kullanır;
    `type` göndermezler ve `play` varsayılır."""
    veri = request.state.veri or {}
    cmd  = build_command({**veri, "type": "play"})
    if isinstance(cmd, str):
        return _err(cmd)

    enqueue(cmd)
    return {**api_v1_global_message, "result": {"ok": True}}


@api_v1_router.post("/remote/command")
async def remote_command(request: Request):
    """Kumanda çağırır: tuş, oynatma kontrolü, metin veya ekran değişimi."""
    veri = request.state.veri or {}
    # Güç kuyruğa girmez (TV uygulaması kapalıyken de çalışmalı): köprüye gider.
    # Widget tek uca yolladığı için burada da kabul edilir.
    if str(veri.get("type") or "").strip().lower() == "power":
        return await remote_power(request)
    cmd  = build_command(veri)
    if isinstance(cmd, str):
        return _err(cmd)
    if cmd["type"] == "web":
        oynat = await _oynatma_hedefi(cmd["url"])
        if oynat:
            # Telefon 6 sn'de okuma süresini doldurur; başlık (load_item, soğuk motorda
            # yt-dlp 5+ sn) arka planda gelir, komut sonra kuyruğa girer.
            _arka_plan.add(task := asyncio.create_task(_baslikla_kuyruga(oynat)))
            task.add_done_callback(_arka_plan.discard)
            return {**api_v1_global_message, "result": {"ok": True, "as": "play"}}

    # TV uygulaması önde değilse kuyruktaki tuşu okuyan olmaz (yoklama arka planda da
    # sürer, `_last_poll` bunu ayırt edemez): tuş köprüyle kutuya sistem tuşu gider.
    if cmd["type"] == "key" and (atv_tusu := _ATV_TUSLARI.get(cmd["key"])):
        if await _kutuda_baska_uygulama():
            return await _kopruye_tus(atv_tusu)

    enqueue(cmd)
    return {**api_v1_global_message, "result": {"ok": True, "as": cmd["type"]}}


# create_task sonucu tutulmazsa görev çöp toplayıcıya gidebilir.
_arka_plan: set = set()


async def _oynatma_hedefi(url: str) -> dict | None:
    """Paylaşılan bağlantı sağlayıcı sayfasıysa `play` komutu (paylas_hedefi.py)."""
    from ..Libs import fuck_dmca
    from ..Libs.paylas_hedefi import oynatma_komutu

    try:
        eklentiler = await fuck_dmca("/get_all_plugins") or []
    except Exception:
        return None   # motor yoksa sayfa yine açılır
    return oynatma_komutu(url, eklentiler if isinstance(eklentiler, list) else [])


async def _baslikla_kuyruga(oynat: dict) -> None:
    """Başlık boşsa Devam Et'te isimsiz kalır ve TV alternatif sağlayıcıda arayamaz."""
    from ..Libs import fuck_dmca

    try:
        detay = await asyncio.wait_for(
            fuck_dmca("/load_item", params={"plugin": oynat["plugin"], "encoded_url": oynat["url"]}), timeout=15.0,
        )
        if isinstance(detay, dict):
            oynat["title"]  = str(detay.get("title") or "")
            oynat["poster"] = str(detay.get("poster") or "")
    except Exception:
        pass   # başlıksız da oynar
    enqueue(oynat)


@api_v1_router.get("/remote/token")
async def remote_token(request: Request):
    """Telefon widget'ı evdeyken çağırır: giriş çerezinin değerini alır, tünelde
    `nm_giris` olarak taşır — Dean PIN girmek istemiyor ("benim TV, benim telefon").
    Değer PIN'in HMAC'i, PIN'i açığa çıkarmaz. Yalnız ev ağına verilir."""
    if not _pin.lan_istegi(request):
        return JSONResponse({"result": {"ok": False, "error": "giris gerekli"}}, status_code=401)
    pin = _pin.site_pin()
    return {**api_v1_global_message, "result": {"token": _pin.cerez_degeri(pin) if pin else ""}}


@api_v1_router.get("/remote/poll")
async def remote_poll(request: Request):
    """Televizyon çağırır: bekleyen komutu alır ve kuyruktan düşürür.

    `wait` verilirse komut gelene kadar (en çok o kadar saniye) bağlantı açık
    tutulur — D-pad'in kumanda gibi hissettirmesi buna bağlı."""
    global _last_poll
    _last_poll = time.time()

    try:
        wait = min(max(float((request.state.veri or {}).get("wait") or 0), 0), _MAX_WAIT)
    except (TypeError, ValueError):
        wait = 0

    cmd = _next_fresh()
    if cmd is None and wait:
        try:
            cmd = await asyncio.wait_for(_queue.get(), timeout=wait)
        except asyncio.TimeoutError:
            cmd = None
        else:
            # Bekleme sırasında bayatlamış olabilir (TV bağlantısı asılı kaldıysa).
            if int(time.time()) - cmd.get("sent_at", 0) > _TTL_SECONDS:
                cmd = None

    # Bekleme boyunca da TV hattaydı: son görülme, isteğin başı değil sonu.
    _last_poll = time.time()
    return {**api_v1_global_message, "result": cmd}


@api_v1_router.post("/remote/state")
async def remote_state(request: Request):
    """Televizyon çağırır: şu an ne oynuyor, neresinde. Kumanda şeridi buradan beslenir."""
    global _now
    veri = request.state.veri or {}
    try:
        position = max(float(veri.get("position") or 0), 0.0)
        duration = max(float(veri.get("duration") or 0), 0.0)
    except (TypeError, ValueError):
        return _err("position/duration sayi olmali")
    _now = {
        "title"    : str(veri.get("title") or "")[:200],
        "poster"   : str(veri.get("poster") or ""),
        "plugin"   : str(veri.get("plugin") or ""),
        "url"      : str(veri.get("url") or ""),
        "position" : position,
        "duration" : duration,
        "playing"  : str(veri.get("playing") or "").lower() in ("1", "true", "evet"),
        "at"       : time.time(),
    }
    return {**api_v1_global_message, "result": {"ok": True}}


def now_playing() -> dict | None:
    """Taze bildirim varsa oynayan içerik, yoksa None."""
    if not _now or time.time() - _now["at"] > _STATE_TTL:
        return None
    return {k: v for k, v in _now.items() if k != "at"}


@api_v1_router.get("/remote/status")
async def remote_status(request: Request):
    """Kumanda çağırır: televizyon yokluyor mu, kuyrukta bekleyen var mı, ne oynuyor."""
    return {**api_v1_global_message, "result": {
        "tv_online"   : bool(_last_poll) and (time.time() - _last_poll) <= _ONLINE_WINDOW,
        "last_poll"   : int(_last_poll) or None,
        "pending"     : _queue.qsize(),
        "now_playing" : now_playing(),
    }}


# Kutunun GÜCÜ kuyruktan geçmez: TV uygulaması kapalıyken de çalışması gerekir,
# dolayısıyla komutu yoklayacak bir istemci yok. Onun yerine host'ta çalışan köprü
# (scripts/atv_power.py) Android TV Remote protokolüyle kutuya doğrudan konuşur —
# konteyner LAN'a TCP açamıyor, host'a (host.docker.internal) açabiliyor.
_KOPRU_URL = os.getenv("ATV_BRIDGE_URL", "http://host.docker.internal:3311")


@api_v1_router.post("/remote/power")
async def remote_power(request: Request):
    """Kumanda çağırır: kutuyu KAPAT. Açmak ağdan mümkün değil — uykudaki kutu
    hiçbir portu dinlemiyor (bkz. scripts/atv_power.py: Kopru.guc)."""
    try:
        async with httpx.AsyncClient(timeout=httpx.Timeout(connect=3.0, read=10.0, write=3.0, pool=3.0)) as istemci:
            yanit = await istemci.get(f"{_KOPRU_URL}/guc")
        govde = yanit.json()
    except Exception as hata:
        # Köprü host'ta elle başlatılır; kapalıysa kullanıcı bunu görmeli.
        return _err(f"kopru yanit vermedi: {type(hata).__name__}")

    if not govde.get("ok"):
        return _err(str(govde.get("hata") or "kutuya ulasilamadi"))
    return {**api_v1_global_message, "result": {"ok": True, **govde}}


# Kumanda tuşu → Android TV Remote tuş adı (scripts/atv_power.py `/tus/<AD>`).
_ATV_TUSLARI = {
    "UP": "DPAD_UP", "DOWN": "DPAD_DOWN", "LEFT": "DPAD_LEFT", "RIGHT": "DPAD_RIGHT",
    "CENTER": "DPAD_CENTER", "BACK": "BACK", "HOME": "HOME", "MENU": "MENU",
}
_TV_PAKETI = "com.evaitec.netmovies.tv"
_KOPRU_TIMEOUT = httpx.Timeout(connect=2.0, read=5.0, write=2.0, pool=2.0)


def baska_uygulama_mi(saglik: dict) -> bool:
    """Köprünün /saglik yanıtı: kutu uyanık ve önde NetMovies dışında bir uygulama var mı."""
    uygulama = str(saglik.get("uygulama") or "")
    return bool(saglik.get("uyanik")) and bool(uygulama) and uygulama != _TV_PAKETI


async def _kutuda_baska_uygulama() -> bool:
    # Köprü yoksa/bozuksa eski davranış (kuyruk) sürer; tuş kaybolmaz.
    try:
        async with httpx.AsyncClient(timeout=_KOPRU_TIMEOUT) as istemci:
            return baska_uygulama_mi((await istemci.get(f"{_KOPRU_URL}/saglik")).json())
    except (httpx.HTTPError, ValueError):
        return False


async def _kopruye_tus(ad: str):
    try:
        async with httpx.AsyncClient(timeout=_KOPRU_TIMEOUT) as istemci:
            govde = (await istemci.get(f"{_KOPRU_URL}/tus/{ad}")).json()
    except (httpx.HTTPError, ValueError) as hata:
        return _err(f"kopru yanit vermedi: {type(hata).__name__}")
    if not govde.get("ok"):
        return _err(str(govde.get("hata") or "kutuya ulasilamadi"))
    return {**api_v1_global_message, "result": {"ok": True, "as": "system_key"}}


# Fare: telefon dokunmatik yüzeyi → host'taki BT HID köprüsü (scripts/bt_klavye.py, UDP).
# UDP çünkü hareket akışında kaybolan bir paket önemsiz, bekleme önemli.
_FARE_HEDEF = (os.getenv("BT_FARE_HOST", "host.docker.internal"), int(os.getenv("BT_FARE_PORT", "3313")))
_FARE_SINIR = 2000


def fare_paketi(veri: dict) -> bytes | str:
    """İstemci gövdesini doğrula, köprünün beklediği JSON'a çevir."""
    try:
        dx, dy, w = (int(veri.get(k, 0)) for k in ("dx", "dy", "w"))
        b = int(veri.get("b", 0))
    except (TypeError, ValueError):
        return "dx/dy/w/b tamsayı olmalı"
    if b not in (0, 1, 2, 4):
        return "b 0/1/2/4 olmalı"
    sinirla = lambda v: max(-_FARE_SINIR, min(_FARE_SINIR, v))
    return json.dumps({"dx": sinirla(dx), "dy": sinirla(dy), "w": max(-20, min(20, w)), "b": b}).encode()


class _UdpGonder(asyncio.DatagramProtocol):
    pass


_fare_tasima: asyncio.DatagramTransport | None = None


@api_v1_router.post("/remote/fare")
async def remote_fare(request: Request):
    global _fare_tasima
    try:
        veri = await request.json()
    except ValueError:
        return _err("gövde JSON değil")
    paket = fare_paketi(veri if isinstance(veri, dict) else {})
    if isinstance(paket, str):
        return _err(paket)
    if _FARE_YOLU != "bt":
        imlec.ekle(**json.loads(paket))
        return {**api_v1_global_message, "result": {"ok": True, "yol": "ag"}}
    if _fare_tasima is None or _fare_tasima.is_closing():
        _fare_tasima, _ = await asyncio.get_running_loop().create_datagram_endpoint(
            _UdpGonder, remote_addr=_FARE_HEDEF)
    _fare_tasima.sendto(paket)
    return {**api_v1_global_message, "result": {"ok": True, "yol": "bt"}}


# ----------------------------------------------------------------- ağ imleci
# Varsayılan yol: Bluetooth yok. TV uygulaması ekranın üstüne kendi imlecini
# çizer ve hareketi buradan uzun-yoklamayla alır; tıklama/kaydırma, TV'nin bir
# sonraki yoklamada bildirdiği konumda ADB ile (atv köprüsü) yapılır. BT yolu
# (FARE_YOLU=bt) kutunun BT hoparlörünün sesini kesiyordu (29 Kas).
_FARE_YOLU = os.getenv("FARE_YOLU", "ag").strip().lower()


class Imlec:
    """Telefon hareketlerini TV yoklayana kadar biriktirir.

    Tıklama TV'ye ulaşan harekete göre yapılmalı: eylem önce TV'ye "var" diye
    bildirilir (bekleyen), TV hareketi uygulayıp yeni konumla yoklayınca orada
    yürütülür. TV ucu kimliksiz olduğu için tıklama yalnız korumalı /remote/fare
    bir eylem bıraktıysa olur; TV ucu yalnız konum verebilir."""

    def __init__(self) -> None:
        self.dx = self.dy = 0
        self.eylem: list[tuple[str, int]] = []
        self.bekleyen: list[tuple[str, int]] = []
        self.olay = asyncio.Event()

    def ekle(self, dx: int = 0, dy: int = 0, w: int = 0, b: int = 0) -> None:
        self.dx += dx
        self.dy += dy
        if w:
            self.eylem.append(("w", w))
        if b == 1:
            self.eylem.append(("tik", 0))
        if self.dx or self.dy or self.eylem:
            self.olay.set()

    def al(self) -> dict:
        sonuc = {"dx": self.dx, "dy": self.dy, "eylem": bool(self.eylem)}
        self.bekleyen.extend(self.eylem)
        self.dx = self.dy = 0
        self.eylem = []
        self.olay.clear()
        return sonuc

    def konumda(self) -> list[tuple[str, int]]:
        hazir, self.bekleyen = self.bekleyen, []
        return hazir


imlec = Imlec()


async def _konumda_yap(tur: str, deger: int, x: int, y: int) -> None:
    yol = f"/dokun?x={x}&y={y}" if tur == "tik" else f"/kaydir?x={x}&y={y}&w={deger}"
    try:
        async with httpx.AsyncClient(timeout=_KOPRU_TIMEOUT) as istemci:
            await istemci.get(_KOPRU_URL + yol)
    except httpx.HTTPError:
        pass  # box asleep / bridge down: a lost click is harmless


@api_v1_router.get("/remote/imlec")
async def remote_imlec(request: Request):
    """Televizyon çağırır (uzun-yoklama): biriken imleç hareketi.
    `x`,`y` TV'nin şimdiki imleç konumu (ekran pikseli); bekleyen tıklama orada yapılır."""
    veri = request.state.veri or {}
    try:
        wait = min(max(float(veri.get("wait") or 0), 0), _MAX_WAIT)
    except (TypeError, ValueError):
        wait = 0
    try:
        x, y = int(veri.get("x")), int(veri.get("y"))
    except (TypeError, ValueError):
        x = y = -1
    if 0 <= x <= 8000 and 0 <= y <= 8000:
        for tur, deger in imlec.konumda():
            asyncio.create_task(_konumda_yap(tur, deger, x, y))
    if wait and not imlec.olay.is_set():
        try:
            await asyncio.wait_for(imlec.olay.wait(), timeout=wait)
        except asyncio.TimeoutError:
            pass
    from .prefs import _oku as _prefs_oku  # geç içe aktarma: döngüsel import'u önler
    # Cursor style is picked on the phone pad; the TV learns it with each move.
    return {**api_v1_global_message, "result": {**imlec.al(), "stil": str(_prefs_oku().get("imlec_stil") or "")}}
