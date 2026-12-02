"""İndirilenler: klasör tarama → M3U (altyazı, kalite, gürültü dosyaları)."""

import os
import tempfile
import time
import unittest
from pathlib import Path

from Public.Home.Libs import indirilenler


def _dosya(yol: Path, boyut: int = 1, yas: float = 3600) -> None:
    yol.parent.mkdir(parents=True, exist_ok=True)
    yol.write_bytes(b"x" * boyut)
    eski = time.time() - yas
    os.utime(yol, (eski, eski))


class Tarama(unittest.TestCase):
    def setUp(self):
        self.kok = Path(tempfile.mkdtemp())
        k = self.kok / "Whalefall (2026) [2160p] [4K] [WEB] [5.1] [YTS.GG - YTS.BZ]"
        _dosya(k / "Whalefall.2026.2160p.mkv", boyut=100)
        _dosya(k / "Whalefall.2026.2160p.tr.srt")
        _dosya(k / "Whalefall.2026.2160p.srt")
        _dosya(k / "Whalefall.2026.2160p.sample.mkv", boyut=200)
        _dosya(k / "YTSProxies.com.txt")
        _dosya(self.kok / "Allen (2026) [2160p] [4K]" / "Allen.mkv", boyut=10)   # no subtitle
        _dosya(self.kok / "_altyazi" / "x.mkv")
        _dosya(self.kok / "Sadece Yazi" / "not.txt")
        _dosya(self.kok / "Iniyor (2026) [1080p]" / "Iniyor.mkv", yas=5)          # still being written

    def test_tara_ve_m3u(self):
        ogeler = indirilenler.tara({"sata": str(self.kok)}, time.time())
        # "2160p" would be stripped by KekikStream clean_title; the label must survive it.
        self.assertEqual(sorted(o["baslik"] for o in ogeler), ["Allen (2026) · UHD", "Whalefall (2026) · UHD"])

        whale = next(o for o in ogeler if o["ad"] == "Whalefall")
        self.assertTrue(whale["video"].endswith("/Whalefall.2026.2160p.mkv"))   # sample skipped despite size
        self.assertTrue(whale["altyazi"].endswith("/Whalefall.2026.2160p.tr.srt"))
        self.assertEqual(next(o for o in ogeler if o["ad"] == "Allen")["altyazi"], "")

        metin = indirilenler.m3u_metni(ogeler, "http://ev:3310", {"Whalefall": "https://img/w.jpg"})
        self.assertIn('group-title="İndirilenler" tvg-logo="https://img/w.jpg" tvg-subtitle="http://ev:3310/yerel/sata/Whalefall%20%282026%29', metin)
        self.assertIn(",Whalefall (2026) · UHD\nhttp://ev:3310/yerel/sata/Whalefall%20%282026%29%20%5B2160p%5D", metin)
        self.assertEqual(metin.count("tvg-subtitle"), 1)

    def test_olmayan_kok_bos(self):
        self.assertEqual(indirilenler.tara({"usb": str(self.kok / "yok")}, time.time()), [])


if __name__ == "__main__":
    unittest.main()
