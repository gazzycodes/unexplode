#!/usr/bin/env bash
# Runs inside a CI emulator with the exact signed APK people install: real touches only.
set -u
P=com.urujlabs.unexplode; . tools/hands.sh
adb shell settings put secure immersive_mode_confirmations confirmed; adb shell settings put global hide_error_dialogs 1
adb shell wm size ${W}x${H}; adb shell wm density 210; sleep 12
adb logcat -G 8M; adb logcat -c; adb logcat -b crash -c
open() { adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }
# builds 1 to 4 lived under another name: the new app must stand beside them, start fresh, and take the best score out of the copied report
NEWP=$P; OLDP=com.uruj.unexplode
if [ -f out/old.apk ]; then P=$OLDP; adb install -r out/old.apk || exit 1; open; started; press PLAY; ended; WAS=$(log | grep "GW result" | tail -1 | sed 's/.*best=//'); echo "old best $WAS"; adb shell am force-stop $P; adb logcat -c; open; started; press settings; press Copy; sleep 1; adb shell input keyevent HOME; sleep 2; P=$NEWP; fi
adb logcat -c; adb install -r out/new.apk || { echo "DOES NOT INSTALL"; exit 1; }
open; started; shot 1_title; adb shell pidof $P >/dev/null || bad "NOT RUNNING"
if [ -n "${WAS:-}" ]; then
  adb shell pm list packages | tr -d '\r' | grep -x "package:$OLDP" || bad "THE OLD ONE IS GONE"; log | grep "GW started" | grep -q "best=0\b" || bad "NOT A FRESH START"
  press settings; shot 2_bring; press Bring; shot 2_brought; press DONE; adb shell am force-stop $P; adb logcat -c
  # an update with the same key keeps it
  adb install -r out/new.apk || bad "NO UPDATE"; open; started; log | grep "GW started" | tail -1; log | grep "GW started" | grep -q "best=$WAS\b" || bad "BEST SCORE NOT BROUGHT OR LOST"
fi
press settings; shot 2_settings; press Teach; press Copy; shot 2_copied; press DONE
press Guide; sleep 2; shot 2_guide; press Fuel; sleep 5; shot 2_guide_fuel; press next; sleep 4; shot 2_guide_wall; press Done
press PLAY; waitfor "GW run started" "NO RUN"; sleep 9; shot 3_lesson; holdit 900; sleep 1; shot 4_play; press pause; press Main; locks ""; sleep 1; shot 6_again
for t in 1 2 3 4; do now | grep -q AGAIN && press AGAIN; press pause; now | grep -q RESUME && break; done; shot 7_paused;      # nobody holds here, so the run may end first
 adb shell input keyevent HOME; sleep 3; open; sleep 3; shot 8_back; press RESUME
adb shell input keyevent BACK; sleep 1; shot 9_back_key
for r in 1 2 3; do adb shell input keyevent HOME; sleep 2; open; sleep 3; done; adb shell pidof $P >/dev/null || bad "GONE AFTER RESUME"
adb shell am kill $P; adb shell am force-stop $P; open; sleep 12; shot 10_after_kill
adb logcat -d > shots/logcat.txt; adb logcat -b crash -d > shots/crash.txt; grep -E "Unexplode|AndroidRuntime|FATAL" shots/logcat.txt | grep -v "GW buttons" | tail -40
grep -q "$P" shots/crash.txt && { head -40 shots/crash.txt; bad CRASHED; }
adb shell am crash $P; sleep 2; open; sleep 4; shot 11_crash_report
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml | grep -q "Copy report" && echo "REPORT SHOWN" || bad "NO CRASH REPORT"
[ $BAD = 0 ] && echo "SIGNED BUILD CLEAN" | tee shots/clean.txt
exit $BAD
