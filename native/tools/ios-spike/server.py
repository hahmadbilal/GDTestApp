# Local stand-in for /v1/promo: logs each request body and answers with the brief's sample.
import http.server, json, sys
ANSWER = {"show": True, "refresh_seconds": 30, "retry_seconds": 60,
  "config": {"enabled": True, "icon_after_level": 3, "close_delay_seconds": 3, "max_fullscreen_per_session": 2,
    "experiment": {"id": "icon_position_test", "variants": [
      {"name": "control", "weight": 50, "icon_position": "top_right"}, {"name": "left", "weight": 50, "icon_position": "top_left"}]}},
  "items": [{"id": 412, "name": "Bubble Pop", "store_id": "com.example.game2", "app_store_id": 1234567890,
    "icon_url": "https://cdn.example.com/icon.png", "creatives": [{"url": "https://cdn.example.com/promo.jpg", "kind": "still"}]}]}
class H(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        body = self.rfile.read(int(self.headers.get("Content-Length", 0))).decode()
        print("REQUEST", self.path, self.headers.get("Content-Type"), body, flush=True)
        out = json.dumps(ANSWER).encode()
        self.send_response(200); self.send_header("Content-Type", "application/json"); self.send_header("Content-Length", str(len(out))); self.end_headers()
        self.wfile.write(out)
    def log_message(self, *a): pass
http.server.HTTPServer(("127.0.0.1", int(sys.argv[1])), H).serve_forever()
