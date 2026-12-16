#!/usr/bin/env bash
# Simulator QA for the Unity iOS shell (S5): UnityShellHost links the plug-in's own GDPromoCoreBridge.mm and
# GDPromoShell.mm, with the fake server on localhost:9000. The harness fires the container's real controls
# (-scenario); backgrounding is a real app switch to Settings.
set -u
D="${SIM:?set SIM to a booted simulator UDID}"
APP=com.gamedistrict.shellhost
LOG=$(mktemp)
fails=0
xcrun simctl spawn "$D" log stream --style compact --predicate 'eventMessage CONTAINS "GDPromoHarness"' > "$LOG" 2>&1 &
STREAM=$!
trap 'kill $STREAM 2>/dev/null; rm -f "$LOG"' EXIT
sleep 2

run() {
  xcrun simctl terminate "$D" $APP >/dev/null 2>&1; sleep 1; : > "$LOG"
  xcrun simctl launch "$D" $APP -auto "$@" >/dev/null
  for _ in $(seq 1 30); do grep -q '"type":"opened"' "$LOG" && return 0; sleep 0.5; done
  echo "  promo did not open"; return 1
}
count() { grep -c "$1" "$LOG"; }
check() { if [ "$2" = "$3" ]; then echo "  PASS $1"; else echo "  FAIL $1 (expected $3, got $2)"; fails=$((fails+1)); fi; }

echo "== 1. Close is ignored during the countdown, then closes (FR-43)"
run -scenario close; sleep 2
check "open after the early press" "$(count '"type":"closed"')" 0
sleep 3
check "closed once by Close" "$(count '"type":"closed","item_id":412,"reason":"user"')" 1

echo "== 2. leaving the app with the promo open closes it (FR-45)"
run; xcrun simctl launch "$D" com.apple.Preferences >/dev/null; sleep 3
xcrun simctl launch "$D" $APP >/dev/null; sleep 3
check "closed for background" "$(count '"reason":"background"')" 1
check "one close only" "$(count '"type":"closed"')" 1

echo "== 3. Install: App Store sheet or the App Store URL, then the promo closes once (FR-50, FR-52, FR-53)"
run -scenario install; sleep 12
echo "  close reason: $(grep -ao '"type":"closed"[^}]*' "$LOG" | head -1)"
check "closed once after Install" "$(count '"type":"closed"')" 1
check "closed as install or store_failed" "$(grep -cE '"reason":"(install|store_failed)"' "$LOG")" 1
xcrun simctl launch "$D" $APP >/dev/null

echo "== result: $fails failed"
exit $fails
