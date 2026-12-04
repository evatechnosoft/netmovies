"""Kumanda komut şeması: telefon TV'ye yalnız bilinen bir eylem geçirebilmeli."""

from pathlib import Path
import sys
import time
import unittest


STREAM_ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(STREAM_ROOT))

import Core  # noqa: F401  — uygulamayı önce kurar, dairesel import'u açar
from Public.API.v1.Routers import remote


class RemoteCommandTest(unittest.TestCase):
    def setUp(self) -> None:
        while not remote._queue.empty():
            remote._queue.get_nowait()

    def test_play_needs_plugin_and_url(self) -> None:
        self.assertIsInstance(remote.build_command({"type": "play", "url": "x"}), str)
        self.assertIsInstance(remote.build_command({"type": "play", "plugin": "DiziPal"}), str)

    def test_play_is_the_default_type_for_old_clients(self) -> None:
        cmd = remote.build_command({"plugin": "DiziPal", "url": "https://x/y"})
        self.assertEqual("play", cmd["type"])

    def test_play_force_is_off_unless_exactly_true(self) -> None:
        temel = {"plugin": "DiziAbi", "url": "https://x/y"}
        self.assertFalse(remote.build_command(temel)["force"])
        self.assertFalse(remote.build_command({**temel, "force": "true"})["force"])
        self.assertTrue(remote.build_command({**temel, "force": True})["force"])

    def test_unknown_key_is_rejected(self) -> None:
        self.assertIsInstance(remote.build_command({"type": "key", "key": "POWER_OFF"}), str)
        self.assertEqual("UP", remote.build_command({"type": "key", "key": "up"})["key"])

    def test_unknown_type_is_rejected(self) -> None:
        self.assertIsInstance(remote.build_command({"type": "shell"}), str)

    def test_transport_value_must_be_numeric(self) -> None:
        self.assertIsInstance(remote.build_command({"type": "transport", "action": "seek", "value": "abc"}), str)
        self.assertEqual(-10.0, remote.build_command({"type": "transport", "action": "seek", "value": -10})["value"])

    def test_text_uses_its_own_field_not_value(self) -> None:
        # `value` transport'ta sayısal; aynı ada iki tip sığmadığı için metin
        # ayrı alanda taşınır (istemci modeli tek şema kullanıyor).
        cmd = remote.build_command({"type": "text", "text": "sıcak kafa", "submit": "true"})
        self.assertEqual("sıcak kafa", cmd["text"])
        self.assertTrue(cmd["submit"])
        self.assertNotIn("value", cmd)

    def test_full_queue_drops_oldest_not_newest(self) -> None:
        # Kumandada son basılan tuş, birikmiş eski tuşlardan değerlidir.
        for i in range(remote._QUEUE_MAX + 5):
            remote.enqueue({"type": "key", "key": "UP", "n": i})

        self.assertEqual(remote._QUEUE_MAX, remote._queue.qsize())
        self.assertEqual(remote._QUEUE_MAX + 4, remote._queue._queue[-1]["n"])

    def test_stale_commands_are_skipped(self) -> None:
        remote.enqueue({"type": "key", "key": "UP", "n": "bayat"})
        remote._queue._queue[0]["sent_at"] = int(time.time()) - remote._TTL_SECONDS - 1
        remote.enqueue({"type": "key", "key": "DOWN", "n": "taze"})

        self.assertEqual("taze", remote._next_fresh()["n"])

    def test_web_only_http(self):
        self.assertEqual(remote.build_command({"type": "web", "url": "https://a.b/c"}), {"type": "web", "url": "https://a.b/c"})
        self.assertIsInstance(remote.build_command({"type": "web", "url": "javascript:alert(1)"}), str)
        self.assertIsInstance(remote.build_command({"type": "web", "url": "file:///etc/passwd"}), str)

    def test_notice_text_bounds(self):
        self.assertEqual(remote.build_command({"type": "notice", "text": " Film hazır "}), {"type": "notice", "text": "Film hazır"})
        self.assertIsInstance(remote.build_command({"type": "notice", "text": ""}), str)
        self.assertIsInstance(remote.build_command({"type": "notice", "text": "x" * 201}), str)


class SistemTusuTest(unittest.TestCase):
    """NetMovies önde değilse tuş kuyruğa değil köprüye gider."""

    def test_other_app_in_front_goes_to_bridge(self) -> None:
        self.assertTrue(remote.baska_uygulama_mi({"uyanik": True, "uygulama": "com.google.android.youtube.tv"}))

    def test_netmovies_in_front_stays_in_queue(self) -> None:
        self.assertFalse(remote.baska_uygulama_mi({"uyanik": True, "uygulama": "com.evaitec.netmovies.tv"}))

    def test_sleeping_or_unknown_box_stays_in_queue(self) -> None:
        self.assertFalse(remote.baska_uygulama_mi({"uyanik": False, "uygulama": "com.google.android.youtube.tv"}))
        self.assertFalse(remote.baska_uygulama_mi({"uyanik": True}))

    def test_every_remote_key_has_a_box_key(self) -> None:
        self.assertEqual(remote._KEYS, set(remote._ATV_TUSLARI))


class FarePaketiTest(unittest.TestCase):
    def test_values_are_clamped(self) -> None:
        import json
        paket = json.loads(remote.fare_paketi({"dx": 99999, "dy": -5, "w": -100, "b": 1}))
        self.assertEqual({"dx": 2000, "dy": -5, "w": -20, "b": 1}, paket)

    def test_bad_input_is_rejected(self) -> None:
        self.assertIsInstance(remote.fare_paketi({"dx": "sol"}), str)
        self.assertIsInstance(remote.fare_paketi({"b": 3}), str)

    def test_fare_needs_pin(self) -> None:
        from Core.Modules import _pin
        self.assertIn("/api/v1/remote/fare", _pin._KORUMALI_API)


class ImlecTest(unittest.TestCase):
    def test_moves_add_up_and_reset_on_take(self) -> None:
        im = remote.Imlec()
        im.ekle(dx=5, dy=-2)
        im.ekle(dx=3)
        self.assertEqual({"dx": 8, "dy": -2, "eylem": False}, im.al())
        self.assertEqual({"dx": 0, "dy": 0, "eylem": False}, im.al())
        self.assertFalse(im.olay.is_set())

    def test_click_runs_once_at_next_reported_position(self) -> None:
        im = remote.Imlec()
        im.ekle(b=1)
        im.ekle(b=0)                       # release is not a second click
        self.assertTrue(im.al()["eylem"])
        self.assertEqual([("tik", 0)], im.konumda())
        self.assertEqual([], im.konumda())

    def test_nothing_runs_without_a_click_from_the_remote(self) -> None:
        im = remote.Imlec()
        im.ekle(dx=4)
        im.al()
        self.assertEqual([], im.konumda())


if __name__ == "__main__":
    unittest.main()
