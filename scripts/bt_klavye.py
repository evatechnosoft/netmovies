"""Classic Bluetooth HID keyboard + mouse on the host BlueZ (hci0): the phone remote moves a real
pointer on the Mi Box (any app), HA presses keys.

Why classic, not BLE: the Mi Box and LG connect to keyboards over BR/EDR; the BLE attempt bonded
without HID. A sleeping Mi Box does NOT answer classic paging (EHOSTDOWN, 29 Nov) — this cannot wake
it. Host setup: bluetoothd with `-P input` (PSM 17/19 free) and device class 0x002540, see
docker-compose.yml `btkumanda`. The HID descriptor is cached at pairing: after changing REPORT_MAP
the host must forget + re-pair.

HTTP :3312  GET /tus/<ad>[?mac=..] · /eslestir · /durum
UDP  :3313  {"dx":int,"dy":int,"w":int,"b":0|1}  pointer move / wheel / left button (stream /remote/fare)
Both accept only loopback and docker-bridge sources, never the home LAN.
"""
import asyncio
import ipaddress
import json
import os
import socket
import subprocess
import time
from urllib.parse import parse_qs, urlsplit

from dbus_next import BusType, Variant
from dbus_next.aio import MessageBus
from dbus_next.service import ServiceInterface, method

BLUEZ = "org.bluez"
ADAPTER = "/org/bluez/hci0"
NAME = "NetMovies Kumanda"
PORT = 3312
UDP_PORT = 3313
SINIF = "0x002540"   # peripheral, keyboard + pointing
# Host the pointer goes to when nothing is connected yet (Mi Box BT address).
HEDEF = os.getenv("BT_HEDEF", "24:18:C6:B8:2C:C8").upper()
PSM_CTRL, PSM_INTR = 0x11, 0x13
HID_UUID = "00001124-0000-1000-8000-00805f9b34fb"
# Docker bridges live in 10/8 and 172.16/12 here; the home LAN is 192.168/16.
IZINLI = [ipaddress.ip_network(n) for n in ("127.0.0.0/8", "10.0.0.0/8", "172.16.0.0/12")]
ADIM = 40          # max pointer step per HID report (int8 limit is 127; smaller = smoother)
ARALIK = 0.008     # seconds between split reports (~125 Hz)
# The box shares one radio between this link and its Bluetooth speaker (A2DP);
# an always-on HID link made the speaker stutter (29 Nov). Link lives only while used.
BOSTA = float(os.getenv("BT_BOSTA_SN", "30"))

# Report 1: keyboard (8 bytes), report 2: consumer control (16-bit usage),
# report 3: mouse (buttons, x, y, wheel as int8).
REPORT_MAP = bytes([
    0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, 0x01,
    0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02,
    0x95, 0x01, 0x75, 0x08, 0x81, 0x01,
    0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65, 0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81, 0x00,
    0xC0,
    0x05, 0x0C, 0x09, 0x01, 0xA1, 0x01, 0x85, 0x02,
    0x15, 0x00, 0x26, 0xFF, 0x03, 0x19, 0x00, 0x2A, 0xFF, 0x03, 0x75, 0x10, 0x95, 0x01, 0x81, 0x00,
    0xC0,
    0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x85, 0x03, 0x09, 0x01, 0xA1, 0x00,
    0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01, 0x95, 0x03, 0x75, 0x01, 0x81, 0x02,
    0x95, 0x01, 0x75, 0x05, 0x81, 0x03,
    0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06,
    0xC0, 0xC0,
])

KEYS = {
    "power": (2, 0x0030), "home": (2, 0x0223), "back": (2, 0x0224),
    "volup": (2, 0x00E9), "voldown": (2, 0x00EA), "mute": (2, 0x00E2),
    "up": (1, 0x52), "down": (1, 0x51), "left": (1, 0x50), "right": (1, 0x4F),
    "ok": (1, 0x28), "enter": (1, 0x28), "space": (1, 0x2C),
}

SDP = f"""<?xml version="1.0" encoding="UTF-8" ?>
<record>
 <attribute id="0x0001"><sequence><uuid value="0x1124" /></sequence></attribute>
 <attribute id="0x0004"><sequence>
  <sequence><uuid value="0x0100" /><uint16 value="0x0011" /></sequence>
  <sequence><uuid value="0x0011" /></sequence></sequence></attribute>
 <attribute id="0x0005"><sequence><uuid value="0x1002" /></sequence></attribute>
 <attribute id="0x0006"><sequence><uint16 value="0x656e" /><uint16 value="0x006a" /><uint16 value="0x0100" /></sequence></attribute>
 <attribute id="0x0009"><sequence><sequence><uuid value="0x1124" /><uint16 value="0x0101" /></sequence></sequence></attribute>
 <attribute id="0x000d"><sequence><sequence>
  <sequence><uuid value="0x0100" /><uint16 value="0x0013" /></sequence>
  <sequence><uuid value="0x0011" /></sequence></sequence></sequence></attribute>
 <attribute id="0x0100"><text value="{NAME}" /></attribute>
 <attribute id="0x0101"><text value="Keyboard" /></attribute>
 <attribute id="0x0102"><text value="Evaitec" /></attribute>
 <attribute id="0x0200"><uint16 value="0x0100" /></attribute>
 <attribute id="0x0201"><uint16 value="0x0111" /></attribute>
 <attribute id="0x0202"><uint8 value="0x40" /></attribute>
 <attribute id="0x0203"><uint8 value="0x00" /></attribute>
 <attribute id="0x0204"><boolean value="true" /></attribute>
 <attribute id="0x0205"><boolean value="true" /></attribute>
 <attribute id="0x0206"><sequence><sequence><uint8 value="0x22" /><text encoding="hex" value="{REPORT_MAP.hex()}" /></sequence></sequence></attribute>
 <attribute id="0x0207"><sequence><sequence><uint16 value="0x0409" /><uint16 value="0x0100" /></sequence></sequence></attribute>
 <attribute id="0x020b"><uint16 value="0x0100" /></attribute>
 <attribute id="0x020c"><uint16 value="0x0c80" /></attribute>
 <attribute id="0x020d"><boolean value="true" /></attribute>
 <attribute id="0x020e"><boolean value="true" /></attribute>
</record>"""


def report(rid: int, usage: int) -> bytes:
    body = bytes([0, 0, usage, 0, 0, 0, 0, 0]) if rid == 1 else usage.to_bytes(2, "little")
    return bytes([0xA1, rid]) + body


def release(rid: int) -> bytes:
    return bytes([0xA1, rid]) + (bytes(8) if rid == 1 else bytes(2))


def mouse(dx: int, dy: int, wheel: int = 0, button: int = 0) -> bytes:
    i8 = lambda v: max(-127, min(127, v)) & 0xFF  # noqa: E731
    return bytes([0xA1, 3, button & 1, i8(dx), i8(dy), i8(wheel)])


def split(dx: int, dy: int) -> list[tuple[int, int]]:
    """Large deltas become several small steps sent ~8 ms apart: the pointer glides instead of jumping."""
    n = max(1, -(-max(abs(dx), abs(dy)) // ADIM))
    out, px, py = [], 0, 0
    for i in range(1, n + 1):
        x, y = round(dx * i / n), round(dy * i / n)
        out.append((x - px, y - py))
        px, py = x, y
    return out


def izinli(ip: str) -> bool:
    try:
        adres = ipaddress.ip_address(ip)
    except ValueError:
        return False
    return any(adres in ag for ag in IZINLI)


class Profile(ServiceInterface):
    path = "/nm/hid"

    def __init__(self):
        super().__init__("org.bluez.Profile1")

    @method()
    def Release(self):
        pass

    @method()
    def NewConnection(self, device: "o", fd: "h", props: "a{sv}"):
        pass

    @method()
    def RequestDisconnection(self, device: "o"):
        pass


class Agent(ServiceInterface):
    """Just-works pairing; the adapter is pairable only inside the /eslestir window."""
    path = "/nm/agent"

    def __init__(self):
        super().__init__("org.bluez.Agent1")

    @method()
    def Release(self):
        pass

    @method()
    def RequestConfirmation(self, device: "o", passkey: "u"):
        print("eslestirme", device, flush=True)

    @method()
    def RequestAuthorization(self, device: "o"):
        print("yetki", device, flush=True)

    @method()
    def AuthorizeService(self, device: "o", uuid: "s"):
        pass

    @method()
    def RequestPinCode(self, device: "o") -> "s":
        return "0000"

    @method()
    def RequestPasskey(self, device: "o") -> "u":
        return 0

    @method()
    def DisplayPasskey(self, device: "o", passkey: "u", entered: "q"):
        print("passkey", device, passkey, flush=True)

    @method()
    def DisplayPinCode(self, device: "o", pincode: "s"):
        print("pin", device, pincode, flush=True)

    @method()
    def Cancel(self):
        pass


def l2cap() -> socket.socket:
    return socket.socket(socket.AF_BLUETOOTH, socket.SOCK_SEQPACKET, socket.BTPROTO_L2CAP)


class Hosts:
    """Connected HID hosts: mac -> [control, interrupt] sockets."""

    def __init__(self):
        self.conns: dict[str, list] = {}
        self.son = float("-inf")

    def dokun(self, sure: float = 0.0) -> None:
        """Mark use; `sure` keeps the link allowed that much longer (pairing window)."""
        self.son = max(self.son, time.monotonic() + sure)

    def aktif(self) -> bool:
        return time.monotonic() - self.son < BOSTA

    def add(self, mac: str, psm: int, sock: socket.socket) -> None:
        pair = self.conns.setdefault(mac, [None, None])
        idx = 0 if psm == PSM_CTRL else 1
        if pair[idx]:
            pair[idx].close()
        pair[idx] = sock
        print("baglandi", mac, hex(psm), flush=True)

    def drop(self, mac: str) -> None:
        for s in self.conns.pop(mac, [None, None]):
            if s:
                s.close()
        print("koptu", mac, flush=True)

    def ready(self) -> list[str]:
        return [m for m, (c, i) in self.conns.items() if c and i]

    async def connect(self, mac: str) -> None:
        loop = asyncio.get_running_loop()
        for psm in (PSM_CTRL, PSM_INTR):
            s = l2cap()
            s.setblocking(False)
            await asyncio.wait_for(loop.sock_connect(s, (mac, psm)), 15)
            self.add(mac, psm, s)
            loop.create_task(self.watch(mac, s))

    async def press(self, name: str, macs: list[str]) -> list[str]:
        rid, usage = KEYS[name]
        self.dokun()
        sent = []
        for mac in macs:
            intr = self.conns.get(mac, [None, None])[1]
            if not intr:
                continue
            try:
                intr.send(report(rid, usage))
                await asyncio.sleep(0.08)
                intr.send(release(rid))
                sent.append(mac)
            except OSError:
                self.drop(mac)
        return sent

    async def pointer(self, dx: int, dy: int, wheel: int, button: int) -> None:
        self.dokun()
        targets = self.ready()
        if not targets:
            try:
                await self.connect(HEDEF)
            except (OSError, asyncio.TimeoutError):
                return  # box asleep / out of range: drop the move, the next one retries
            targets = self.ready()
        steps = split(dx, dy) if (dx or dy) else [(0, 0)]
        for i, (x, y) in enumerate(steps):
            w = wheel if i == 0 else 0
            for mac in targets:
                intr = self.conns.get(mac, [None, None])[1]
                try:
                    if intr:
                        intr.send(mouse(x, y, w, button))
                except OSError:
                    self.drop(mac)
            if i + 1 < len(steps):
                await asyncio.sleep(ARALIK)

    async def watch(self, mac: str, s: socket.socket) -> None:
        loop = asyncio.get_running_loop()
        try:
            while await loop.sock_recv(s, 64):
                pass  # host output reports (LEDs) and handshakes; nothing to do
        except OSError:
            pass
        if mac in self.conns and s in self.conns[mac]:
            self.drop(mac)


async def listen(psm: int, hosts: Hosts) -> None:
    loop = asyncio.get_running_loop()
    srv = l2cap()
    srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    srv.bind((socket.BDADDR_ANY, psm))
    srv.listen(4)
    srv.setblocking(False)
    while True:
        conn, addr = await loop.sock_accept(srv)
        if not hosts.aktif():
            conn.close()  # box reconnecting on its own while idle: keep the radio free
            continue
        conn.setblocking(False)
        hosts.add(addr[0], psm, conn)
        loop.create_task(hosts.watch(addr[0], conn))


def sinif_ayarla() -> None:
    """Keyboard class; without it the box lists us as a laptop and won't offer HID.
    bluetoothd resets it on every start (main.conf Class / ExecStartPost did not stick)."""
    try:
        subprocess.run(["hciconfig", "hci0", "class", SINIF], check=True, timeout=5)
    except (OSError, subprocess.SubprocessError) as hata:
        print("sinif ayarlanamadi", hata, flush=True)


async def adapter_props(bus: MessageBus, **props: Variant) -> None:
    obj = bus.get_proxy_object(BLUEZ, ADAPTER, await bus.introspect(BLUEZ, ADAPTER))
    p = obj.get_interface("org.freedesktop.DBus.Properties")
    for k, v in props.items():
        await p.call_set("org.bluez.Adapter1", k, v)


async def main() -> None:
    bus = await MessageBus(bus_type=BusType.SYSTEM).connect()
    profile, agent = Profile(), Agent()
    bus.export(profile.path, profile)
    bus.export(agent.path, agent)
    root = bus.get_proxy_object(BLUEZ, "/org/bluez", await bus.introspect(BLUEZ, "/org/bluez"))
    await root.get_interface("org.bluez.ProfileManager1").call_register_profile(
        profile.path, HID_UUID, {"ServiceRecord": Variant("s", SDP), "Role": Variant("s", "server"),
                                 "RequireAuthentication": Variant("b", True),
                                 "RequireAuthorization": Variant("b", False)})
    am = root.get_interface("org.bluez.AgentManager1")
    await am.call_register_agent(agent.path, "NoInputNoOutput")
    await am.call_request_default_agent(agent.path)
    await adapter_props(bus, Powered=Variant("b", True), Alias=Variant("s", NAME))
    sinif_ayarla()

    hosts = Hosts()
    for psm in (PSM_CTRL, PSM_INTR):
        asyncio.get_running_loop().create_task(listen(psm, hosts))
    async def bekci() -> None:
        while True:
            await asyncio.sleep(5)
            if hosts.conns and not hosts.aktif():
                for mac in list(hosts.conns):
                    hosts.drop(mac)

    asyncio.get_running_loop().create_task(bekci())
    print("hazir", flush=True)

    hareketler: asyncio.Queue = asyncio.Queue(maxsize=256)

    class Fare(asyncio.DatagramProtocol):
        def datagram_received(self, data: bytes, addr) -> None:
            if not izinli(addr[0]):
                return
            try:
                m = json.loads(data)
                hareketler.put_nowait((int(m.get("dx", 0)), int(m.get("dy", 0)),
                                       int(m.get("w", 0)), int(m.get("b", 0))))
            except (ValueError, TypeError, AttributeError, asyncio.QueueFull):
                pass

    async def fare_isci() -> None:
        while True:
            dx, dy, w, b = await hareketler.get()
            # Moves that piled up while the previous glide ran are merged into one.
            while not hareketler.empty() and b == 0:
                nx, ny, nw, nb = hareketler.get_nowait()
                if nb:
                    await hosts.pointer(dx, dy, w, 0)
                    dx, dy, w, b = nx, ny, nw, nb
                    break
                dx, dy, w = dx + nx, dy + ny, w + nw
            await hosts.pointer(dx, dy, w, b)

    loop = asyncio.get_running_loop()
    await loop.create_datagram_endpoint(Fare, local_addr=("0.0.0.0", UDP_PORT))
    loop.create_task(fare_isci())

    async def handle(reader: asyncio.StreamReader, writer: asyncio.StreamWriter) -> None:
        if not izinli(writer.get_extra_info("peername")[0]):
            writer.close()
            return
        line = (await reader.readline()).decode(errors="ignore").split()
        url = urlsplit(line[1] if len(line) > 1 else "/")
        mac = (parse_qs(url.query).get("mac") or [""])[0].upper()
        try:
            if url.path.startswith("/tus/") and url.path[5:] in KEYS:
                targets = [mac] if mac else hosts.ready()
                if mac and mac not in hosts.ready():
                    await hosts.connect(mac)
                body = {"ok": True, "gonderildi": await hosts.press(url.path[5:], targets)}
            elif url.path == "/eslestir":
                hosts.dokun(600)
                await adapter_props(bus, Pairable=Variant("b", True), PairableTimeout=Variant("u", 600),
                                    Discoverable=Variant("b", True), DiscoverableTimeout=Variant("u", 600))
                # After the props: setting them resets the class back to Laptop.
                sinif_ayarla()
                body = {"ok": True, "sure_sn": 600}
            elif url.path == "/durum":
                body = {"ok": True, "bagli": hosts.ready()}
            else:
                body = {"ok": False, "tuslar": sorted(KEYS)}
        except (OSError, asyncio.TimeoutError) as e:
            body = {"ok": False, "hata": repr(e)}
        data = json.dumps(body).encode()
        writer.write(f"HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n"
                     f"Content-Length: {len(data)}\r\nConnection: close\r\n\r\n".encode() + data)
        await writer.drain()
        writer.close()

    # 0.0.0.0 so the stream container reaches it via host.docker.internal; izinli() keeps the LAN out.
    server = await asyncio.start_server(handle, "0.0.0.0", PORT)
    async with server:
        await server.serve_forever()


def _self_check() -> None:
    h = Hosts()
    assert not h.aktif()
    h.dokun()
    assert h.aktif()
    assert report(2, 0x0223) == b"\xa1\x02\x23\x02" and release(1) == b"\xa1\x01" + bytes(8)
    assert mouse(-1, 300, 0, 1) == bytes([0xA1, 3, 1, 0xFF, 127, 0])
    steps = split(130, -7)
    assert sum(x for x, _ in steps) == 130 and sum(y for _, y in steps) == -7
    assert all(abs(x) <= ADIM and abs(y) <= ADIM for x, y in steps)
    assert izinli("10.231.0.1") and izinli("127.0.0.1") and not izinli("192.168.0.50")


if __name__ == "__main__":
    _self_check()
    asyncio.run(main())