#!/usr/bin/env bash
# Emulator QA for the Android shell (S4) with the native host and the fake server on port 9000.
# Each scenario: fresh process, host taps the icon itself ("auto"), then adb drives the container.
# Prints the host's messages per scenario; the PASS/FAIL lines check what the SRS asks for.
set -u
ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
PKG=com.gamedistrict.host
fails=0

start() {
  $ADB shell am force-stop $PKG; sleep 1; $ADB logcat -c
  $ADB shell am start -n $PKG/.HostActivity --ez auto true >/dev/null
  for _ in $(seq 1 30); do log | grep -q '"type":"opened"' && return 0; sleep 0.5; done
  echo "  promo did not open"; return 1
}
log() { $ADB logcat -d -s 'GDPromoHost:I' | grep ' message ' | sed 's/.* message //'; }
count() { log | grep -c "$1"; }
check() { if [ "$2" = "$3" ]; then echo "  PASS $1"; else echo "  FAIL $1 (expected $3, got $2)"; fails=$((fails+1)); fi; }
size() { $ADB shell wm size | awk '{print $3}'; }

echo "== 1. back before the close delay is ignored, back after it closes (FR-43)"
start; $ADB shell input keyevent BACK; sleep 1
check "still open after early back" "$(count '"type":"closed"')" 0
sleep 3; $ADB shell input keyevent BACK; sleep 1
check "closed once after back" "$(count '"type":"closed","item_id":412,"reason":"user"')" 1

echo "== 2. Close button after the countdown (FR-43)"
start; sleep 4
W=$(size | cut -dx -f1); $ADB shell input tap $((W - 95)) 97; sleep 1
check "closed by Close" "$(count '"reason":"user"')" 1

echo "== 3. Home with the promo open closes it (FR-45)"
start; $ADB shell input keyevent HOME; sleep 2
check "closed for background" "$(count '"reason":"background"')" 1
$ADB shell am start -n $PKG/.HostActivity >/dev/null; sleep 2
check "no second close on return" "$(count '"type":"closed"')" 1

echo "== 4. rotation keeps the promo open (FR-44)"
start
$ADB shell settings put system accelerometer_rotation 0; $ADB shell settings put system user_rotation 1; sleep 3
check "open after rotation" "$(count '"type":"closed"')" 0
check "opened only once" "$(count '"type":"opened"')" 1
$ADB shell settings put system user_rotation 0; sleep 2
$ADB shell input keyevent BACK; sleep 1

echo "== 5. notification shade does not close it (FR-45)"
start; $ADB shell cmd statusbar expand-notifications; sleep 2; $ADB shell cmd statusbar collapse; sleep 1
check "open after the shade" "$(count '"type":"closed"')" 0
sleep 2; $ADB shell input keyevent BACK; sleep 1

echo "== 6. Install opens the store and the promo closes (FR-50, FR-51, FR-53)"
start
WH=$(size); W=${WH%x*}; H=${WH#*x}
$ADB shell input tap $((W / 2)) $((H - 210)); sleep 3
TOP=$($ADB shell dumpsys activity activities | grep -m1 'topResumedActivity' | sed 's/.*u0 //; s/ .*//')
echo "  top activity after Install: $TOP"
check "store opened (Play or browser)" "$(echo "$TOP" | grep -cE 'vending|chrome|browser')" 1
$ADB shell am start -n $PKG/.HostActivity >/dev/null; sleep 2
check "closed once after the store" "$(count '"type":"closed"')" 1

echo "== result: $fails failed"
exit $fails
