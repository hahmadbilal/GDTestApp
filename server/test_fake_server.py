import json
import os
import shutil
import tempfile
import threading
import time
import unittest
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer

import fake_server

PNG = b"\x89PNG\r\n\x1a\nfake"


def event(event_id="e-1", **overrides):
    body = {
        "app_key": "test-key", "player": "p-1", "type": "seen", "target_id": 412,
        "experiment_id": "icon_position_test", "variant": "control", "event_id": event_id, "ts": 1796200000,
    }
    body.update(overrides)
    return body


class FakeServerTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.promo_file = os.path.join(self.tmp, "promo.json")
        shutil.copy(fake_server.PROMO_FILE, self.promo_file)
        self.patches = {"PROMO_FILE": fake_server.PROMO_FILE, "EVENTS_LOG": fake_server.EVENTS_LOG}
        fake_server.PROMO_FILE = self.promo_file
        fake_server.EVENTS_LOG = os.path.join(self.tmp, "events.log")

        self.state = fake_server.State("normal", 0.3)
        pictures = {"bubble-icon.png": PNG, "bubble-landscape.png": PNG, "tile-icon.png": PNG, "tile-portrait.png": PNG}
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), fake_server.make_handler(self.state, pictures))
        self.server.daemon_threads = True
        self.base = "http://127.0.0.1:%d" % self.server.server_address[1]
        threading.Thread(target=self.server.serve_forever, daemon=True).start()

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        for name, value in self.patches.items():
            setattr(fake_server, name, value)
        shutil.rmtree(self.tmp, ignore_errors=True)

    def request(self, method, path, body=None, raw=None, headers=None):
        data = raw if raw is not None else (json.dumps(body).encode() if body is not None else None)
        req = urllib.request.Request(self.base + path, data=data, method=method, headers={"Content-Type": "application/json", **(headers or {})})
        try:
            with urllib.request.urlopen(req, timeout=5) as resp:
                return resp.status, resp.read()
        except urllib.error.HTTPError as e:
            return e.code, e.read()

    def promo(self):
        return self.request("POST", "/v1/promo", {"app_key": "test-key", "player": "p-1", "installed": [], "level": 0})

    def test_promo_answer_shape(self):
        status, body = self.promo()
        self.assertEqual(200, status)
        answer = json.loads(body)
        for key in ("show", "refresh_seconds", "retry_seconds", "config", "items"):
            self.assertIn(key, answer)
        for key in ("enabled", "icon_after_level", "close_delay_seconds", "max_fullscreen_per_session", "experiment"):
            self.assertIn(key, answer["config"])
        item = answer["items"][0]
        self.assertTrue(item["icon_url"].startswith(self.base + "/static/"))
        self.assertNotIn("{base}", body.decode())

    def test_promo_urls_follow_forwarded_https(self):
        status, body = self.request("POST", "/v1/promo", {"app_key": "k", "player": "p", "installed": [], "level": 0},
                                    headers={"Host": "gdpromo.onrender.com", "X-Forwarded-Proto": "https"})
        self.assertEqual(200, status)
        self.assertTrue(json.loads(body)["items"][0]["icon_url"].startswith("https://gdpromo.onrender.com/static/"))

    def test_promo_file_is_reread(self):
        with open(self.promo_file, encoding="utf-8") as f:
            data = json.load(f)
        data["config"]["icon_after_level"] = 7
        with open(self.promo_file, "w", encoding="utf-8") as f:
            json.dump(data, f)
        _, body = self.promo()
        self.assertEqual(7, json.loads(body)["config"]["icon_after_level"])

    def test_slow_mode_delays_answer(self):
        self.state.mode = "slow"
        started = time.monotonic()
        status, _ = self.promo()
        self.assertEqual(200, status)
        self.assertGreaterEqual(time.monotonic() - started, 0.3)

    def test_error500_mode(self):
        self.state.mode = "error500"
        self.assertEqual(500, self.promo()[0])
        self.assertEqual(500, self.request("POST", "/v1/events", event())[0])

    def test_broken_json_mode(self):
        self.state.mode = "broken_json"
        status, body = self.promo()
        self.assertEqual(200, status)
        with self.assertRaises(ValueError):
            json.loads(body)

    def test_missing_images_mode(self):
        self.state.mode = "missing_images"
        item = json.loads(self.promo()[1])["items"][0]
        icon_path = item["icon_url"][len(self.base):]
        creative_path = item["creatives"][0]["url"][len(self.base):]
        self.assertEqual(404, self.request("GET", icon_path)[0])
        self.assertEqual(404, self.request("GET", creative_path)[0])

    def test_show_false_and_disabled_modes(self):
        self.state.mode = "show_false"
        self.assertFalse(json.loads(self.promo()[1])["show"])
        self.state.mode = "disabled"
        self.assertFalse(json.loads(self.promo()[1])["config"]["enabled"])

    def test_event_dedupe(self):
        status, body = self.request("POST", "/v1/events", event("same"))
        self.assertEqual(200, status)
        self.assertFalse(json.loads(body)["duplicate"])
        status, body = self.request("POST", "/v1/events", event("same"))
        self.assertEqual(200, status)
        self.assertTrue(json.loads(body)["duplicate"])
        self.assertEqual(1, self.state.counts["events"])
        self.assertEqual(1, self.state.counts["duplicates"])

    def test_invalid_events_rejected(self):
        missing = event()
        del missing["variant"]
        for body in (missing, event(type="clicked"), event(event_id=""), [1, 2]):
            self.assertEqual(400, self.request("POST", "/v1/events", body)[0], body)
        self.assertEqual(400, self.request("POST", "/v1/events", raw=b"{not json")[0])
        self.assertEqual(0, self.state.counts["events"])

    def test_static_pictures(self):
        status, body = self.request("GET", "/static/bubble-icon.png")
        self.assertEqual(200, status)
        self.assertEqual(PNG, body)
        self.assertEqual(404, self.request("GET", "/static/nope.png")[0])

    def test_admin_mode_switch(self):
        self.request("GET", "/admin/mode?set=error500")
        self.assertEqual("error500", self.state.mode)
        self.request("GET", "/admin/mode?set=not_a_mode")
        self.assertEqual("error500", self.state.mode)

    def test_invalid_promo_file(self):
        with open(self.promo_file, "w", encoding="utf-8") as f:
            f.write("{ broken")
        self.assertEqual(500, self.promo()[0])
        shutil.copy(self.patches["PROMO_FILE"], self.promo_file)
        self.assertEqual(200, self.promo()[0])


if __name__ == "__main__":
    unittest.main()
