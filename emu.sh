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
state(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null; echo "$1: $(adb shell cat /sdcard/u.xml | grep -o 'STATE [^"]*' | sed 's/&quot;//g')"; }
{
adb root; sleep 3; adb wait-for-device
adb shell settings put global hide_error_dialogs 1; sleep 40
adb install /tmp/universal.apk; open; sleep 40; state "release start"; shot 1_release
tap BuyIt; sleep 5; state "release after buy (must stay locked)"
adb install -r out/app-debug.apk; open; sleep 15; state "debug start"
tap BuyIt; sleep 3; state "debug after buy"
adb shell am force-stop $P; open; sleep 10; state "debug after restart"
tap SetWords; tap AlertsOn; sleep 4; tap Allow; sleep 4
adb shell cmd statusbar expand-notifications; sleep 3; shot 2_shade; adb shell cmd statusbar collapse; sleep 2
tap ShareIt; sleep 4; shot 3_share
adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime" | head -20
echo done
} > out/log.txt 2>&1
true
