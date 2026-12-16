#!/usr/bin/env python3
"""Fake GDPromo server for local testing. Python 3.8+, standard library only.

    python3 server/fake_server.py                 # http://0.0.0.0:8080
    python3 server/fake_server.py --port 9000 --mode slow

Endpoints
    POST /v1/promo      answer built from promo.json (re-read on every request, so edits are live)
    POST /v1/events     accepts an event, drops duplicates by event_id
    GET  /static/*.png  generated promo pictures
    GET  /admin         switch failure modes, edit promo.json and watch incoming events

Admin API (used by the /admin page)
    GET  /admin/state   mode, counters, recent events, promo.json and the answer a game gets now
    POST /admin/mode    {"mode": "slow"}
    POST /admin/slow    {"seconds": 10}
    POST /admin/promo   {"promo": {...}, "version": "<from /admin/state>"} writes promo.json
    POST /admin/reset   clears the counters, the recent events list and the last request

"{base}" inside promo.json is replaced with the address the client used, so the same file
works for an emulator, a USB phone (adb reverse) and a phone on the same Wi-Fi.
"""
import argparse
import hashlib
import json
import math
import os
import struct
import sys
import threading
import time
import zlib
from collections import deque
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

HERE = os.path.dirname(os.path.abspath(__file__))
PROMO_FILE = os.path.join(HERE, "promo.json")
EVENTS_LOG = os.path.join(HERE, "events.log")
ADMIN_PAGE = os.path.join(HERE, "admin.html")

MODES = {
    "normal": "Serve promo.json as it is",
    "slow": "Wait before every answer (default 10 s)",
    "error500": "Answer every request with HTTP 500",
    "broken_json": "Answer /v1/promo with 200 and a cut-off JSON body",
    "missing_images": "Point icon and creative URLs at pictures that do not exist",
    "show_false": "Answer show: false",
    "disabled": "Answer config.enabled: false",
    "holdout": "Put this player in the hold-out group (decision.holdout: true)",
    "server_variant": "Choose the variant on the server (decision.variant)",
    "legacy_backend": "Ask the game to switch back to the C# backend next launch",
    "schema_v2": "Answer schema_version 2, which this SDK must refuse",
}
EVENT_TYPES = {"seen", "tapped", "closed", "error", "holdout"}
BACKENDS = {"kmp", "csharp"}
REQUIRED_EVENT_FIELDS = ("app_key", "player", "type", "target_id", "experiment_id", "variant", "event_id", "ts")
ICON_POSITIONS = ("top_right", "top_left", "bottom_right", "bottom_left")
MAX_SLOW_SECONDS = 120


class State:
    def __init__(self, mode, slow_seconds):
        self.lock = threading.Lock()
        self.mode = mode
        self.slow_seconds = slow_seconds
        self.seen_event_ids = set()
        self.recent_events = deque(maxlen=30)
        self.counts = {"promo_requests": 0, "events": 0, "errors": 0, "holdouts": 0, "duplicates": 0}
        self.last_request = None



def png(width, height, pixel):
    rows = bytearray()
    for y in range(height):
        rows.append(0)
        for x in range(width):
            rows.extend(pixel(x, y))

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(rows), 6)) + chunk(b"IEND", b"")


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def scene(width, height, top, bottom, bubbles, bubble_color):
    def pixel(x, y):
        color = mix(top, bottom, y / max(1, height - 1))
        for cx, cy, r in bubbles:
            d = math.hypot(x - cx * width, y - cy * height) - r * min(width, height)
            if d < 0:
                color = mix(color, bubble_color, 0.85 if d < -6 else 0.5)
                break
        return color
    return pixel


def build_pictures():
    bubbles = [(0.2, 0.3, 0.12), (0.5, 0.55, 0.22), (0.8, 0.35, 0.1), (0.35, 0.8, 0.08), (0.75, 0.78, 0.14)]
    tiles = [(0.25, 0.2, 0.1), (0.7, 0.3, 0.16), (0.5, 0.6, 0.25), (0.3, 0.85, 0.08), (0.8, 0.85, 0.1)]
    return {
        "bubble-icon.png": png(256, 256, scene(256, 256, (255, 94, 135), (255, 178, 70), [(0.5, 0.5, 0.3), (0.28, 0.3, 0.1)], (255, 255, 255))),
        "bubble-landscape.png": png(1280, 720, scene(1280, 720, (52, 120, 246), (255, 94, 135), bubbles, (255, 255, 255))),
        "tile-icon.png": png(256, 256, scene(256, 256, (38, 166, 91), (20, 90, 160), [(0.5, 0.5, 0.32)], (255, 214, 64))),
        "tile-portrait.png": png(720, 1280, scene(720, 1280, (20, 90, 160), (38, 166, 91), tiles, (255, 214, 64))),
    }



def load_promo(base, mode):
    with open(PROMO_FILE, encoding="utf-8") as f:
        raw = f.read().replace("{base}", base)
    answer = json.loads(raw)
    answer.setdefault("schema_version", 1)
    for item in answer.get("items", []):
        item.setdefault("format", "icon_fullscreen")
    if mode == "missing_images":
        for item in answer.get("items", []):
            item["icon_url"] = base + "/static/does-not-exist-icon.png"
            for creative in item.get("creatives", []):
                creative["url"] = base + "/static/does-not-exist-promo.png"
    elif mode == "show_false":
        answer["show"] = False
    elif mode == "disabled":
        answer.setdefault("config", {})["enabled"] = False
    elif mode == "holdout":
        answer["decision"] = {"holdout": True}
    elif mode == "server_variant":
        variants = answer.get("config", {}).get("experiment", {}).get("variants", [])
        if variants:
            answer["decision"] = {"variant": variants[-1]["name"]}
    elif mode == "legacy_backend":
        answer["client"] = {"legacy_backend": True}
    elif mode == "schema_v2":
        answer["schema_version"] = 2
    return answer


def validate_event(event):
    if not isinstance(event, dict):
        return "body must be a JSON object"
    missing = [k for k in REQUIRED_EVENT_FIELDS if k not in event]
    if missing:
        return "missing fields: " + ", ".join(missing)
    if event["type"] not in EVENT_TYPES:
        return "unknown type " + str(event["type"])
    if not event["event_id"]:
        return "empty event_id"
    if event["type"] == "error" and not (isinstance(event.get("reason"), str) and event["reason"]):
        return "error event needs a reason"
    if "backend" in event and event["backend"] not in BACKENDS:
        return "unknown backend " + str(event["backend"])
    return None


def read_promo_file():
    with open(PROMO_FILE, encoding="utf-8") as f:
        text = f.read()
    return text, hashlib.sha1(text.encode("utf-8")).hexdigest()


def write_promo_file(promo):
    text = json.dumps(promo, indent=2, ensure_ascii=False) + "\n"
    tmp = PROMO_FILE + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        f.write(text)
    os.replace(tmp, PROMO_FILE)
    return hashlib.sha1(text.encode("utf-8")).hexdigest()


def is_int(value):
    return isinstance(value, int) and not isinstance(value, bool)


def is_number(value):
    return isinstance(value, (int, float)) and not isinstance(value, bool)


def is_http_url(url):
    url = url.replace("{base}", "http://localhost")
    parsed = urlparse(url)
    return parsed.scheme in ("http", "https") and bool(parsed.netloc)


def is_package_name(name):
    parts = name.split(".")
    if len(parts) < 2:
        return False
    for part in parts:
        if not part or not part[0].isascii() or not part[0].isalpha():
            return False
        if not all(ch.isascii() and (ch.isalnum() or ch == "_") for ch in part):
            return False
    return True


def check_promo(promo):
    """Returns (errors, warnings). Errors block saving; warnings describe what the plug-in will clamp or skip."""
    errors, warnings = [], []
    if not isinstance(promo, dict):
        return ["promo must be a JSON object"], warnings

    def expect(value, test, where, kind):
        if value is not None and not test(value):
            errors.append("%s must be %s" % (where, kind))
            return False
        return value is not None

    expect(promo.get("show"), lambda v: isinstance(v, bool), "show", "true or false")
    for key, low, high in (("refresh_seconds", 30, 86400), ("retry_seconds", 10, 3600)):
        value = promo.get(key)
        if expect(value, is_int, key, "a whole number") and not low <= value <= high:
            warnings.append("%s %d is outside %d-%d; the plug-in clamps it" % (key, value, low, high))

    config = promo.get("config")
    if expect(config, lambda v: isinstance(v, dict), "config", "an object"):
        expect(config.get("enabled"), lambda v: isinstance(v, bool), "config.enabled", "true or false")
        level = config.get("icon_after_level")
        if expect(level, is_int, "config.icon_after_level", "a whole number") and level < 0:
            warnings.append("config.icon_after_level below 0 is treated as 0")
        delay = config.get("close_delay_seconds")
        if expect(delay, is_number, "config.close_delay_seconds", "a number"):
            if delay < 0:
                warnings.append("config.close_delay_seconds below 0 falls back to 3")
            elif delay > 30:
                warnings.append("config.close_delay_seconds above 30 is clamped to 30")
        cap = config.get("max_fullscreen_per_session")
        if expect(cap, is_int, "config.max_fullscreen_per_session", "a whole number"):
            if cap < 0:
                warnings.append("config.max_fullscreen_per_session below 0 falls back to 1")
            elif cap > 100:
                warnings.append("config.max_fullscreen_per_session above 100 is clamped to 100")
        check_experiment(config.get("experiment"), expect, errors, warnings)

    items = promo.get("items")
    if expect(items, lambda v: isinstance(v, list), "items", "a list"):
        for index, item in enumerate(items):
            check_item(item, "items[%d]" % index, expect, errors, warnings)
        if len(items) > 20:
            warnings.append("only the first 20 items are read")
    return errors, warnings


def check_experiment(experiment, expect, errors, warnings):
    if not expect(experiment, lambda v: isinstance(v, dict), "config.experiment", "an object or null"):
        return
    expect(experiment.get("id"), lambda v: isinstance(v, str), "config.experiment.id", "text")
    variants = experiment.get("variants")
    if not expect(variants, lambda v: isinstance(v, list), "config.experiment.variants", "a list"):
        return
    names = set()
    usable = 0
    for index, variant in enumerate(variants):
        where = "config.experiment.variants[%d]" % index
        if not expect(variant, lambda v: isinstance(v, dict), where, "an object"):
            continue
        name_ok = expect(variant.get("name"), lambda v: isinstance(v, str), where + ".name", "text")
        weight_ok = expect(variant.get("weight"), is_int, where + ".weight", "a whole number")
        position = variant.get("icon_position")
        if expect(position, lambda v: isinstance(v, str), where + ".icon_position", "text") and position not in ICON_POSITIONS:
            warnings.append("%s.icon_position '%s' is unknown; the plug-in uses top_right" % (where, position))
        if not name_ok or not variant["name"] or not weight_ok or variant["weight"] <= 0:
            warnings.append("%s needs a name and a weight above 0, so it is skipped" % where)
        elif variant["name"] in names:
            warnings.append("%s repeats the name '%s', so it is skipped" % (where, variant["name"]))
        else:
            names.add(variant["name"])
            usable += 1
    if not experiment.get("id") or usable == 0:
        warnings.append("the experiment needs an id and one usable variant, otherwise no A/B test runs")


def check_item(item, where, expect, errors, warnings):
    if not expect(item, lambda v: isinstance(v, dict), where, "an object"):
        return
    expect(item.get("id"), is_int, where + ".id", "a whole number")
    expect(item.get("app_store_id"), is_int, where + ".app_store_id", "a whole number")
    for key in ("name", "store_id", "store_url", "icon_url"):
        expect(item.get(key), lambda v: isinstance(v, str), where + "." + key, "text")
    creatives = item.get("creatives")
    stills = []
    if expect(creatives, lambda v: isinstance(v, list), where + ".creatives", "a list"):
        for index, creative in enumerate(creatives):
            cwhere = "%s.creatives[%d]" % (where, index)
            if not expect(creative, lambda v: isinstance(v, dict), cwhere, "an object"):
                continue
            url_ok = expect(creative.get("url"), lambda v: isinstance(v, str), cwhere + ".url", "text")
            kind_ok = expect(creative.get("kind"), lambda v: isinstance(v, str), cwhere + ".kind", "text")
            still = not kind_ok or not creative["kind"] or creative["kind"].lower() == "still"
            if url_ok and still and is_http_url(creative["url"]):
                stills.append(creative)

    label = "%s (%s)" % (where, item.get("name") or "no name")
    store_id = item.get("store_id")
    if not isinstance(store_id, str) or not is_package_name(store_id):
        warnings.append(label + " has no valid store_id, so the plug-in skips it")
    icon = item.get("icon_url")
    if not isinstance(icon, str) or not is_http_url(icon):
        warnings.append(label + " has no http(s) icon_url, so the plug-in skips it")
    if not stills:
        warnings.append(label + " has no still creative with an http(s) url, so the plug-in skips it")
    store_url = item.get("store_url")
    if isinstance(store_url, str) and store_url and not store_url.startswith("https://play.google.com/"):
        warnings.append(label + " store_url is not a play.google.com link; Android ignores it")



def make_handler(state, pictures):
    class Handler(BaseHTTPRequestHandler):
        server_version = "GDPromoFake/1.0"
        server_state = state

        def log_message(self, fmt, *args):
            sys.stderr.write("%s [%s] %s\n" % (time.strftime("%H:%M:%S"), state.mode, fmt % args))

        def base_url(self):
            host = self.headers.get("Host") or "%s:%d" % self.server.server_address[:2]
            # A Cloudflare tunnel ends HTTPS at Cloudflare and forwards plain HTTP.
            scheme = "https" if self.headers.get("X-Forwarded-Proto") == "https" else "http"
            return scheme + "://" + host

        def send(self, status, body, content_type="application/json"):
            data = body if isinstance(body, bytes) else body.encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", content_type)
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(data)

        def read_json(self):
            length = int(self.headers.get("Content-Length") or 0)
            raw = self.rfile.read(min(length, 64 * 1024)) if length > 0 else b""
            return json.loads(raw.decode("utf-8") or "null")

        def misbehave(self):
            mode = state.mode
            if mode == "slow":
                time.sleep(state.slow_seconds)
            if mode == "error500":
                self.send(500, '{"error": "internal"}')
                return True
            return False

        def do_POST(self):
            path = urlparse(self.path).path
            if path == "/v1/promo":
                self.handle_promo()
            elif path == "/v1/events":
                self.handle_event()
            elif path in ADMIN_ACTIONS:
                try:
                    body = self.read_json()
                except ValueError:
                    self.send(400, '{"error": "invalid JSON"}')
                    return
                status, answer = ADMIN_ACTIONS[path](self, body if isinstance(body, dict) else {})
                self.send(status, json.dumps(answer))
            else:
                self.send(404, '{"error": "not found"}')

        def handle_promo(self):
            with state.lock:
                state.counts["promo_requests"] += 1
            try:
                request = self.read_json()
            except ValueError:
                request = None
            print("  promo request:", json.dumps(request))
            if isinstance(request, dict):
                with state.lock:
                    state.last_request = request
            if self.misbehave():
                return
            if state.mode == "broken_json":
                self.send(200, '{"show": true, "refresh_seconds": 60, "items": [{"id": 412, "name": "Bub')
                return
            try:
                answer = load_promo(self.base_url(), state.mode)
            except (OSError, ValueError) as e:
                print("  promo.json is invalid:", e)
                self.send(500, json.dumps({"error": "promo.json is invalid: %s" % e}))
                return
            self.send(200, json.dumps(answer))

        def handle_event(self):
            if self.misbehave():
                return
            try:
                event = self.read_json()
            except ValueError:
                self.send(400, '{"error": "invalid JSON"}')
                return
            problem = validate_event(event)
            if problem:
                print("  rejected event:", problem)
                self.send(400, json.dumps({"error": problem}))
                return
            with state.lock:
                duplicate = event["event_id"] in state.seen_event_ids
                if duplicate:
                    state.counts["duplicates"] += 1
                else:
                    state.seen_event_ids.add(event["event_id"])
                    state.counts["events"] += 1
                    if event["type"] == "error":
                        state.counts["errors"] += 1
                    elif event["type"] == "holdout":
                        state.counts["holdouts"] += 1
                    state.recent_events.appendleft(event)
                    with open(EVENTS_LOG, "a", encoding="utf-8") as log:
                        log.write(json.dumps(event) + "\n")
            print("  event %s%s: %s target=%s variant=%s/%s" % (
                event["type"], " (duplicate, dropped)" if duplicate else "",
                event.get("reason") if event["type"] == "error" else event.get("placement", ""),
                event["target_id"], event["experiment_id"], event["variant"]))
            self.send(200, json.dumps({"ok": True, "duplicate": duplicate}))

        def do_GET(self):
            url = urlparse(self.path)
            if url.path.startswith("/static/"):
                name = url.path[len("/static/"):]
                if self.misbehave():
                    return
                if name in pictures:
                    self.send(200, pictures[name], "image/png")
                else:
                    self.send(404, '{"error": "no such picture"}')
            elif url.path == "/admin/mode":
                mode = parse_qs(url.query).get("set", [""])[0]
                if mode in MODES:
                    state.mode = mode
                    print("== mode is now", mode)
                self.send_response(303)
                self.send_header("Location", "/admin")
                self.end_headers()
            elif url.path in ("/", "/admin"):
                try:
                    with open(ADMIN_PAGE, "rb") as f:
                        self.send(200, f.read(), "text/html; charset=utf-8")
                except OSError as e:
                    self.send(500, json.dumps({"error": "admin.html is missing: %s" % e}))
            elif url.path == "/admin/state":
                self.send(200, json.dumps(self.admin_state()))
            elif url.path == "/admin/events":
                with state.lock:
                    self.send(200, json.dumps({"counts": state.counts, "recent": list(state.recent_events)}, indent=2))
            else:
                self.send(404, '{"error": "not found"}')

        def admin_state(self):
            with state.lock:
                answer = {
                    "mode": state.mode,
                    "modes": [{"name": name, "text": text} for name, text in MODES.items()],
                    "slow_seconds": state.slow_seconds,
                    "counts": dict(state.counts),
                    "recent": list(state.recent_events),
                    "last_request": state.last_request,
                }
            promo = {"text": None, "version": None, "data": None, "error": None, "warnings": []}
            try:
                promo["text"], promo["version"] = read_promo_file()
                promo["data"] = json.loads(promo["text"])
                errors, promo["warnings"] = check_promo(promo["data"])
                if errors:
                    promo["error"] = "; ".join(errors)
            except OSError as e:
                promo["error"] = "cannot read promo.json: %s" % e
            except ValueError as e:
                promo["error"] = "promo.json is not valid JSON: %s" % e
            answer["promo"] = promo
            if state.mode == "broken_json":
                answer["answer"] = {"note": "broken_json mode: games get a cut-off body"}
            elif state.mode == "error500":
                answer["answer"] = {"note": "error500 mode: games get HTTP 500"}
            elif promo["data"] is not None:
                try:
                    answer["answer"] = load_promo(self.base_url(), state.mode)
                except (OSError, ValueError) as e:
                    answer["answer"] = {"note": "cannot build the answer: %s" % e}
            else:
                answer["answer"] = {"note": "games get HTTP 500 until promo.json is fixed"}
            return answer

    return Handler


def admin_set_mode(handler, body):
    mode = body.get("mode")
    if mode not in MODES:
        return 400, {"error": "unknown mode %r" % (mode,)}
    handler.server_state.mode = mode
    print("== mode is now", mode)
    return 200, {"mode": mode}


def admin_set_slow(handler, body):
    seconds = body.get("seconds")
    if not is_number(seconds) or not 0 <= seconds <= MAX_SLOW_SECONDS:
        return 400, {"error": "seconds must be a number from 0 to %d" % MAX_SLOW_SECONDS}
    handler.server_state.slow_seconds = float(seconds)
    print("== slow mode now waits", seconds, "s")
    return 200, {"slow_seconds": float(seconds)}


def admin_save_promo(handler, body):
    promo = body.get("promo")
    errors, warnings = check_promo(promo)
    if errors:
        return 400, {"error": "promo.json was not saved", "errors": errors, "warnings": warnings}
    with handler.server_state.lock:
        try:
            _, current = read_promo_file()
        except OSError:
            current = None
        if body.get("version") and current and body["version"] != current:
            return 409, {"error": "promo.json changed on disk since you loaded it", "version": current}
        try:
            version = write_promo_file(promo)
        except OSError as e:
            return 500, {"error": "cannot write promo.json: %s" % e}
    print("== promo.json saved from the admin page")
    return 200, {"version": version, "warnings": warnings}


def admin_reset(handler, body):
    state = handler.server_state
    with state.lock:
        state.recent_events.clear()
        state.last_request = None
        for key in state.counts:
            state.counts[key] = 0
    print("== counters reset")
    return 200, {"ok": True}


ADMIN_ACTIONS = {
    "/admin/mode": admin_set_mode,
    "/admin/slow": admin_set_slow,
    "/admin/promo": admin_save_promo,
    "/admin/reset": admin_reset,
}

def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=8080)
    parser.add_argument("--mode", choices=sorted(MODES), default="normal")
    parser.add_argument("--slow-seconds", type=float, default=10.0)
    args = parser.parse_args()

    print("Generating pictures...")
    pictures = build_pictures()
    state = State(args.mode, args.slow_seconds)
    server = ThreadingHTTPServer((args.host, args.port), make_handler(state, pictures))
    server.daemon_threads = True
    print("GDPromo fake server on http://%s:%d  (admin page: /admin, mode: %s)" % (args.host, args.port, args.mode))
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
