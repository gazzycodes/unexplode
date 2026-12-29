#!/usr/bin/env bash
# Runs inside the CI emulator with the debug build: walks through every screen, plays, leaves and comes back, and fails on any crash.
set -u
mkdir -p shots
P=com.urujlabs.unexplode.debug
adb install -r out/Unexplode-debug.apk || exit 1
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell svc power stayon true
adb shell wm size 540x1200; adb shell wm density 210          # the emulator draws in software: a smaller screen lets it keep up
sleep 12
adb logcat -G 4M; adb logcat -c
shot() { adb exec-out screencap -p > "shots/$1.png"; }
for t in 1 2 3; do
  adb shell am force-stop $P; adb shell am start -n $P/com.uruj.unexplode.android.StartActivity --ez scenes true
  for i in $(seq 1 40); do adb logcat -d -s Unexplode:I | grep -q "GW scene title" && break 2; sleep 2; done
done
SEEN=0
for i in $(seq 1 700); do
  adb logcat -d -s Unexplode:I | grep -o "GW scene .*" | tr -d '\r' > scenes.txt; N=$(wc -l < scenes.txt)
  if [ "$N" -gt "$SEEN" ]; then SEEN=$N; S=$(tail -1 scenes.txt | sed 's/GW scene //; s/ /_/g'); shot "s$(printf %02d $N)_$S"; echo "$S"; fi; grep -q "all done" scenes.txt && break
  adb logcat -d -b crash | grep -q $P && break
  sleep 0.6
done
cp scenes.txt shots/; sleep 25; shot p1_playing
adb shell svc power stayon false; for r in 1 2 3; do adb shell input keyevent 223; sleep 3; adb shell input keyevent 224; sleep 1; adb shell wm dismiss-keyguard; adb shell input keyevent 82; sleep 4; done; shot p1_after_lock
adb shell input keyevent HOME; sleep 3; adb shell am start -n $P/com.uruj.unexplode.android.StartActivity; sleep 4; shot p2_back_again
adb shell dumpsys meminfo $P | grep -E "TOTAL|Graphics|Native Heap|Java Heap" | head -8 > shots/memory.txt
adb logcat -d > shots/logcat.txt; adb logcat -d -b crash > shots/crash.txt
grep -E "Unexplode|AndroidRuntime|FATAL|libEGL|GLSL" shots/logcat.txt | grep -v "GW buttons" > shots/game.txt || true
tail -40 shots/game.txt; cat shots/memory.txt; head -40 shots/crash.txt
# the hard version: the phone throws the graphics away in the dark ("all"), or has none for the first pictures ("blink")
. tools/hands.sh
for L in all blink; do
  adb shell am force-stop $P; adb logcat -c; adb shell pm clear $P >/dev/null; adb shell am start -n $P/com.uruj.unexplode.android.StartActivity --es lose $L; started; locks ${L}_
  log | grep -E "rebuilt|not ready|dark is over" | sed "s/.*GW/$L:/" | sort | uniq -c | tee -a shots/lost.txt; adb logcat -d > shots/logcat_$L.txt
  [ "$(log | grep -c 'graphics rebuilt')" -ge 6 ] || bad "$L: NOT REBUILT EVERY TIME"
done
adb logcat -d -b crash > shots/crash.txt
grep -q $P shots/crash.txt && { echo CRASHED; exit 1; }
grep -E "NO BUTTON|WRONG SCREEN" scenes.txt && exit 1
grep -q "all done" scenes.txt || { echo "NOT EVERY SCENE CAME"; exit 1; }
exit $BAD
