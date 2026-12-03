#!/usr/bin/env python3
"""Fake GDPromo server for local testing. Python 3.8+, standard library only.

    python3 server/fake_server.py                 # http://0.0.0.0:8080
    python3 server/fake_server.py --port 9000 --mode slow

Endpoints
    POST /v1/promo      answer built from promo.json (re-read on every request, so edits are live)
    POST /v1/events     accepts an event, drops duplicates by event_id
    GET  /static/*.png  generated promo pictures
    GET  /admin         switch failure modes and watch incoming events

"{base}" inside promo.json is replaced with the address the client used, so the same file
works for an emulator, a USB phone (adb reverse) and a phone on the same Wi-Fi.
"""
import argparse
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

MODES = {
    "normal": "Serve promo.json as it is",
    "slow": "Wait before every answer (default 10 s)",
    "error500": "Answer every request with HTTP 500",
    "broken_json": "Answer /v1/promo with 200 and a cut-off JSON body",
    "missing_images": "Point icon and creative URLs at pictures that do not exist",
    "show_false": "Answer show: false",
    "disabled": "Answer config.enabled: false",
}
EVENT_TYPES = {"seen", "tapped", "closed"}
REQUIRED_EVENT_FIELDS = ("app_key", "player", "type", "target_id", "experiment_id", "variant", "event_id", "ts")


class State:
    def __init__(self, mode, slow_seconds):
        self.lock = threading.Lock()
        self.mode = mode
        self.slow_seconds = slow_seconds
        self.seen_event_ids = set()
        self.recent_events = deque(maxlen=30)
        self.counts = {"promo_requests": 0, "events": 0, "duplicates": 0}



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
    if mode == "missing_images":
        for item in answer.get("items", []):
            item["icon_url"] = base + "/static/does-not-exist-icon.png"
            for creative in item.get("creatives", []):
                creative["url"] = base + "/static/does-not-exist-promo.png"
    elif mode == "show_false":
        answer["show"] = False
    elif mode == "disabled":
        answer.setdefault("config", {})["enabled"] = False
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
    return None



def make_handler(state, pictures):
    class Handler(BaseHTTPRequestHandler):
        server_version = "GDPromoFake/1.0"

        def log_message(self, fmt, *args):
            sys.stderr.write("%s [%s] %s\n" % (time.strftime("%H:%M:%S"), state.mode, fmt % args))

        def base_url(self):
            host = self.headers.get("Host") or "%s:%d" % self.server.server_address[:2]
            # Hosts like Render end HTTPS at their proxy and forward plain HTTP.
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
                    state.recent_events.appendleft(event)
                    with open(EVENTS_LOG, "a", encoding="utf-8") as log:
                        log.write(json.dumps(event) + "\n")
            print("  event %s%s: %s target=%s variant=%s/%s" % (
                event["type"], " (duplicate, dropped)" if duplicate else "", event.get("placement", ""),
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
                self.send(200, self.admin_page(), "text/html; charset=utf-8")
            elif url.path == "/admin/events":
                with state.lock:
                    self.send(200, json.dumps({"counts": state.counts, "recent": list(state.recent_events)}, indent=2))
            else:
                self.send(404, '{"error": "not found"}')

        def admin_page(self):
            with state.lock:
                counts = dict(state.counts)
                recent = list(state.recent_events)
            buttons = "".join(
                '<a class="mode%s" href="/admin/mode?set=%s"><b>%s</b><span>%s</span></a>'
                % (" on" if name == state.mode else "", name, name, text)
                for name, text in MODES.items())
            rows = "".join(
                "<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s/%s</td><td><code>%s</code></td></tr>"
                % (time.strftime("%H:%M:%S", time.localtime(e["ts"])), e["type"], e.get("placement", ""),
                   e["target_id"], e["experiment_id"] or "-", e["variant"] or "-", e["event_id"][:8])
                for e in recent)
            return ADMIN_HTML % {
                "buttons": buttons, "rows": rows or '<tr><td colspan="6">No events yet</td></tr>',
                "promo": counts["promo_requests"], "events": counts["events"], "dups": counts["duplicates"],
                "slow": state.slow_seconds,
            }

    return Handler


ADMIN_HTML = """<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width">
<meta http-equiv="refresh" content="3"><title>GDPromo fake server</title><style>
body{font:15px system-ui,sans-serif;margin:24px;background:#f6f7f9;color:#1d2330}
.modes{display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:8px;margin:12px 0 24px}
.mode{display:block;padding:10px 12px;border:1px solid #cfd5df;border-radius:8px;background:#fff;color:inherit;text-decoration:none}
.mode span{display:block;font-size:13px;color:#5b6472}.mode.on{border-color:#2bb24c;box-shadow:0 0 0 2px #2bb24c33}
table{border-collapse:collapse;width:100%%;background:#fff}td,th{border-bottom:1px solid #e3e6eb;padding:6px 8px;text-align:left}
</style></head><body><h1>GDPromo fake server</h1>
<p>Promo requests: <b>%(promo)s</b> &middot; events: <b>%(events)s</b> &middot; duplicates dropped: <b>%(dups)s</b>
&middot; slow mode waits %(slow)s s. Edit <code>server/promo.json</code> to change settings live.</p>
<div class="modes">%(buttons)s</div><h2>Recent events</h2>
<table><tr><th>When</th><th>Type</th><th>Placement</th><th>Item</th><th>Experiment/variant</th><th>event_id</th></tr>%(rows)s</table>
</body></html>"""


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
