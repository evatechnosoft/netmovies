# İndirilen filmler (M3U "İndirilenler" grubu) Canlı TV kanal listesine girmez;
# istemciler onları ayrı "Yerel" sekmesinde gösterir (Dean, 4 Ara).

import asyncio
import sys
import types
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import Core  # noqa: E402,F401  (Core wires the routers; importing a router first is circular)
from Public.API.v1.Routers import quick_channels as qc  # noqa: E402


class _M3U:
    main_url  = "m3u://local"
    main_page = {"m3u://group/Haber": "Haber", "m3u://group/İndirilenler": "İndirilenler"}

    async def get_main_page(self, page, url, category):
        return [types.SimpleNamespace(title=f"{category} 1", url=f"http://x/{category}", poster=None, category=category)]


class YerelKanalDegilTest(unittest.TestCase):
    def test_downloads_group_not_listed_as_channel(self):
        pm = types.SimpleNamespace(get_plugin_names=lambda: ["M3UPlaylist"], select_plugin=lambda n: _M3U())
        with mock.patch.object(qc, "plugin_manager", pm):
            kanallar = asyncio.run(qc.collect_live_channels(check_health=False))
        self.assertEqual([k["category"] for k in kanallar], ["Haber"])


if __name__ == "__main__":
    unittest.main()
