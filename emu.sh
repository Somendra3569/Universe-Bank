P=com.somendraadithya.universevault
shot(){ adb exec-out screencap -p > out/$1.png; }
icon(){ echo "$1 launcher entry: $(adb shell cmd package resolve-activity --brief -c android.intent.category.LAUNCHER $P | tail -1)"; }
all(){ adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | grep $P; }
tap(){ for n in 1 2 3 4 5; do adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml out/u.xml >/dev/null; python3 - "$1" <<'PY' && return; sleep 4; done; }
import re,sys,subprocess
x=open('out/u.xml',encoding='utf8').read()
m=re.search(r'<node[^>]*(?:text|content-desc)="'+sys.argv[1]+r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
print('tap',sys.argv[1],bool(m))
if not m: sys.exit(1)
a,b,c,d=map(int,m.groups()); subprocess.run(['adb','shell','input','tap',str((a+c)//2),str((b+d)//2)])
PY
drawer(){ adb shell input keyevent 3; sleep 4; adb shell input swipe 540 1900 540 500 300; sleep 5; shot $1; adb shell input keyevent 3; sleep 2; }
open(){ adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }
{
adb root; sleep 3; adb wait-for-device
adb shell settings put global hide_error_dialogs 1; sleep 40
adb install /tmp/universal.apk; icon installed; drawer 0_drawer
open; sleep 45; adb shell input tap 540 1000; sleep 3
tap "Aqua"; sleep 3; shot 1_onboard
tap "Open my vault ✦"; sleep 3; adb shell input text Test; sleep 6; adb shell input keyevent 66; sleep 3; adb shell input text User; sleep 5; adb shell input keyevent 66; sleep 6
tap "Allow"; sleep 6; shot 2_home; icon "still open"
drawer 3_drawer; icon "aqua"; all
open; sleep 12; shot 4_reopened
tap "Vault"; sleep 5; tap "Rose"; sleep 4; shot 5_rose
drawer 6_drawer; icon "rose"; all
adb shell am start -n $P/.MainActivity; sleep 5; tap "Home"; sleep 3; adb shell cmd statusbar expand-notifications; sleep 3; shot 7_shade; adb shell cmd statusbar collapse
adb install -r /tmp/universal.apk; icon "after update"; all
adb shell dumpsys alarm | grep -c "RTC_WAKEUP.*$P"
adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime" | head
} > out/log.txt 2>&1
true
