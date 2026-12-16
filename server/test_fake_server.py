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
                                    headers={"Host": "example.trycloudflare.com", "X-Forwarded-Proto": "https"})
        self.assertEqual(200, status)
        self.assertTrue(json.loads(body)["items"][0]["icon_url"].startswith("https://example.trycloudflare.com/static/"))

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

    # --- S7 (04-test-plan.md: TC-101, TC-129, hold-out, decision, schema and rollback modes) ---

    def test_new_request_fields_are_accepted_and_recorded(self):
        request = {"app_key": "test-key", "player": "p-1", "installed": [], "level": 0,
                   "sdk_version": "0.2.0", "platform": "android", "host": "unity",
                   "capabilities": {"formats": ["icon_fullscreen"], "creatives": ["still"]}}
        status, body = self.request("POST", "/v1/promo", request)
        self.assertEqual(200, status)
        self.assertEqual("0.2.0", self.state.last_request["sdk_version"])
        state = json.loads(self.request("GET", "/admin/state")[1])
        self.assertEqual("android", state["last_request"]["platform"])
        self.assertEqual(json.loads(self.promo()[1])["items"], json.loads(body)["items"], "the fields change nothing")

    def test_holdout_mode(self):
        self.state.mode = "holdout"
        answer = json.loads(self.promo()[1])
        self.assertTrue(answer["decision"]["holdout"])
        self.assertTrue(answer["show"], "hold-out is the server's decision, the answer stays valid")

    def test_server_variant_mode(self):
        self.state.mode = "server_variant"
        answer = json.loads(self.promo()[1])
        names = [v["name"] for v in answer["config"]["experiment"]["variants"]]
        self.assertIn(answer["decision"]["variant"], names)

    def test_legacy_backend_mode(self):
        self.state.mode = "legacy_backend"
        self.assertTrue(json.loads(self.promo()[1])["client"]["legacy_backend"])

    def test_future_schema_mode(self):
        self.state.mode = "schema_v2"
        self.assertEqual(2, json.loads(self.promo()[1])["schema_version"])

    def test_normal_answer_carries_schema_version_1(self):
        self.assertEqual(1, json.loads(self.promo()[1])["schema_version"])

    def test_items_declare_their_format(self):
        for item in json.loads(self.promo()[1])["items"]:
            self.assertEqual("icon_fullscreen", item["format"])

    def test_holdout_event_accepted(self):
        status, _ = self.request("POST", "/v1/events", event("h-1", type="holdout", target_id=0))
        self.assertEqual(200, status)
        self.assertEqual(1, self.state.counts["holdouts"])

    def test_events_with_kmp_fields_accepted(self):
        status, _ = self.request("POST", "/v1/events", event("k-1", placement="icon", sdk_version="0.2.0", platform="ios", backend="kmp"))
        self.assertEqual(200, status)
        state = json.loads(self.request("GET", "/admin/state")[1])
        self.assertEqual("kmp", state["recent"][0]["backend"])

    def test_v01_events_still_accepted(self):
        # v0.1 C# sent empty placement and reason on every event.
        status, _ = self.request("POST", "/v1/events", event("old-1", placement="", reason=""))
        self.assertEqual(200, status)

    def test_backend_field_must_be_known(self):
        status, _ = self.request("POST", "/v1/events", event("b-1", backend="flash"))
        self.assertEqual(400, status)

    def test_event_dedupe(self):
        status, body = self.request("POST", "/v1/events", event("same"))
        self.assertEqual(200, status)
        self.assertFalse(json.loads(body)["duplicate"])
        status, body = self.request("POST", "/v1/events", event("same"))
        self.assertEqual(200, status)
        self.assertTrue(json.loads(body)["duplicate"])
        self.assertEqual(1, self.state.counts["events"])
        self.assertEqual(1, self.state.counts["duplicates"])

    def test_error_event_accepted_with_reason(self):
        status, _ = self.request("POST", "/v1/events", event("err-1", type="error", reason="http_500", target_id=0))
        self.assertEqual(200, status)
        self.assertEqual(1, self.state.counts["events"])
        self.assertEqual(1, self.state.counts["errors"])
        self.assertEqual("http_500", self.state.recent_events[0]["reason"])

    def test_error_event_needs_a_reason(self):
        for reason in (None, "", 5):
            body = event("err-x", type="error")
            if reason is not None:
                body["reason"] = reason
            self.assertEqual(400, self.request("POST", "/v1/events", body)[0], body)
        self.assertEqual(0, self.state.counts["events"])

    def test_admin_state_counts_errors(self):
        self.request("POST", "/v1/events", event("err-2", type="error", reason="timeout"))
        self.request("POST", "/v1/events", event("ok-1"))
        state = json.loads(self.request("GET", "/admin/state")[1])
        self.assertEqual(1, state["counts"]["errors"])
        self.assertEqual(2, state["counts"]["events"])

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

    def saved_promo(self):
        with open(self.promo_file, encoding="utf-8") as f:
            return json.load(f)

    def admin_state(self):
        status, body = self.request("GET", "/admin/state")
        self.assertEqual(200, status)
        return json.loads(body)

    def test_admin_page_served(self):
        status, body = self.request("GET", "/admin")
        self.assertEqual(200, status)
        self.assertIn(b"/admin/state", body)

    def test_admin_state(self):
        self.request("POST", "/v1/events", event())
        state = self.admin_state()
        self.assertEqual("normal", state["mode"])
        self.assertEqual(set(fake_server.MODES), {m["name"] for m in state["modes"]})
        self.assertEqual(1, state["counts"]["events"])
        self.assertEqual("e-1", state["recent"][0]["event_id"])
        self.assertEqual(self.saved_promo(), state["promo"]["data"])
        self.assertIsNone(state["promo"]["error"])
        self.assertEqual([], state["promo"]["warnings"])
        self.assertTrue(state["answer"]["items"][0]["icon_url"].startswith(self.base + "/static/"))

    def test_admin_state_follows_mode(self):
        self.state.mode = "show_false"
        self.assertFalse(self.admin_state()["answer"]["show"])
        self.state.mode = "error500"
        self.assertIn("note", self.admin_state()["answer"])

    def test_admin_state_reports_broken_file(self):
        with open(self.promo_file, "w", encoding="utf-8") as f:
            f.write("{ broken")
        promo = self.admin_state()["promo"]
        self.assertEqual("{ broken", promo["text"])
        self.assertIsNone(promo["data"])
        self.assertIn("not valid JSON", promo["error"])

    def test_admin_mode_post(self):
        self.assertEqual(200, self.request("POST", "/admin/mode", {"mode": "slow"})[0])
        self.assertEqual("slow", self.state.mode)
        self.assertEqual(400, self.request("POST", "/admin/mode", {"mode": "nope"})[0])
        self.assertEqual("slow", self.state.mode)

    def test_admin_slow_seconds(self):
        self.assertEqual(200, self.request("POST", "/admin/slow", {"seconds": 2.5})[0])
        self.assertEqual(2.5, self.state.slow_seconds)
        for bad in (-1, 1000, "5", True, None):
            self.assertEqual(400, self.request("POST", "/admin/slow", {"seconds": bad})[0], bad)
        self.assertEqual(2.5, self.state.slow_seconds)

    def test_admin_save_promo(self):
        state = self.admin_state()
        promo = state["promo"]["data"]
        promo["config"]["icon_after_level"] = 9
        status, body = self.request("POST", "/admin/promo", {"promo": promo, "version": state["promo"]["version"]})
        self.assertEqual(200, status)
        answer = json.loads(body)
        self.assertEqual([], answer["warnings"])
        self.assertEqual(9, self.saved_promo()["config"]["icon_after_level"])
        self.assertEqual(9, json.loads(self.promo()[1])["config"]["icon_after_level"])
        self.assertEqual(answer["version"], self.admin_state()["promo"]["version"])

    def test_admin_save_reports_warnings(self):
        promo = self.saved_promo()
        promo["refresh_seconds"] = 5
        promo["config"]["close_delay_seconds"] = 60
        promo["config"]["experiment"]["variants"][1]["weight"] = 0
        promo["items"][1]["store_id"] = "not a package"
        status, body = self.request("POST", "/admin/promo", {"promo": promo})
        self.assertEqual(200, status)
        warnings = " | ".join(json.loads(body)["warnings"])
        for text in ("refresh_seconds 5", "close_delay_seconds above 30", "variants[1]", "items[1] (Tile Quest)"):
            self.assertIn(text, warnings)

    def test_admin_save_rejects_wrong_types(self):
        before = self.saved_promo()
        for promo in ([1], {"show": "yes"}, {"config": {"icon_after_level": "3"}}, {"items": [{"id": "412"}]},
                      {"config": {"experiment": {"variants": [{"weight": 1.5}]}}}):
            status, body = self.request("POST", "/admin/promo", {"promo": promo})
            self.assertEqual(400, status, promo)
            self.assertTrue(json.loads(body)["errors"])
        self.assertEqual(before, self.saved_promo())

    def test_admin_save_detects_conflict(self):
        version = self.admin_state()["promo"]["version"]
        promo = self.saved_promo()
        promo["show"] = False
        with open(self.promo_file, "w", encoding="utf-8") as f:
            json.dump(promo, f)
        promo["retry_seconds"] = 20
        status, body = self.request("POST", "/admin/promo", {"promo": promo, "version": version})
        self.assertEqual(409, status)
        self.assertNotIn("retry_seconds\": 20", open(self.promo_file).read())
        self.assertEqual(200, self.request("POST", "/admin/promo", {"promo": promo, "version": json.loads(body)["version"]})[0])
        self.assertEqual(20, self.saved_promo()["retry_seconds"])

    def test_admin_reset(self):
        self.request("POST", "/v1/events", event())
        self.promo()
        self.assertEqual(200, self.request("POST", "/admin/reset", {})[0])
        state = self.admin_state()
        self.assertEqual({"promo_requests": 0, "events": 0, "errors": 0, "holdouts": 0, "duplicates": 0}, state["counts"])
        self.assertEqual([], state["recent"])
        self.assertIsNone(state["last_request"])

    def test_invalid_promo_file(self):
        with open(self.promo_file, "w", encoding="utf-8") as f:
            f.write("{ broken")
        self.assertEqual(500, self.promo()[0])
        shutil.copy(self.patches["PROMO_FILE"], self.promo_file)
        self.assertEqual(200, self.promo()[0])


if __name__ == "__main__":
    unittest.main()
