# Shared by the emulator scripts: real touches on the game $P, found by the button names the game writes to the log.
W=540; H=1200; BAD=0; mkdir -p shots
shot() { adb exec-out screencap -p > "shots/$1.png"; }
log() { adb logcat -d -s Unexplode:I | tr -d '\r'; }
bad() { echo "$1" | tee -a shots/wrong.txt; BAD=1; }
alive() { adb shell pidof $P >/dev/null || bad "GONE: $1"; }
started() { for i in $(seq 1 60); do log | grep -q "GW open and drawing" && break; sleep 2; done; sleep 4; }
# a slow emulator sometimes says that its own home screen hangs, and that box lies over the game
calm() { adb shell dumpsys window 2>/dev/null | grep mCurrentFocus | grep -q "Not Responding" && { echo "home screen hung"; adb shell am force-stop com.google.android.apps.nexuslauncher; sleep 2; }; }
press() { calm; for i in $(seq 1 30); do AT=$(log | grep "GW buttons" | tail -1 | sed 's/.*GW buttons //' | tr ';' '\n' | grep -i "^$1" | tail -1 | sed 's/.*=//'); [ -n "$AT" ] && { adb shell input tap ${AT%,*} ${AT#*,}; sleep 3; return 0; }; sleep 1; done; bad "NO BUTTON $1"; return 1; }
waitfor() { for i in $(seq 1 40); do log | grep -q "$1" && return 0; sleep 1.5; done; bad "$2"; }
now() { log | grep "GW buttons" | tail -1; }
holdit() { adb shell input swipe $((W / 2)) $((H / 2)) $((W / 2)) $((H / 2)) ${1:-450}; }
# what crashed the game before this one: the screen goes dark and comes back. No menu key here: it opens an empty Android menu, which eats the next touch
lock() { adb shell input keyevent 223; sleep 3; adb shell input keyevent 224; sleep 1; adb shell wm dismiss-keyguard; sleep 6; alive "after the lock: $1"; shot "lock_$1"; }
ended() { N=$(log | grep -c "GW result"); for i in $(seq 1 ${1:-150}); do [ "$(log | grep -c 'GW result')" -gt "$N" ] && return 0; holdit $((200 + (i * 137) % 500)); sleep 0.4; done; bad "NO RESULT"; }
# locks the screen on every screen of the game, $1 names the pictures
locks() {
  lock $1menu; press Settings; lock $1settings; press Teach; press DONE; press Guide; lock $1guide; press Done
  press PLAY; waitfor "GW run started" "NO RUN"; sleep 8; lock $1play; now | grep -q RESUME || bad "NOT PAUSED BY THE LOCK"; lock $1paused; press RESUME; ended; sleep 4; lock $1result; press AGAIN; now | grep -q pause= || bad "NO NEW RUN AFTER THE LOCK"
}
