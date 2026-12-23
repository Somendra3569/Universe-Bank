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
see(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null; echo "$1: $(adb shell cat /sdcard/u.xml | grep -oE '(OPENED|MUSIC|STATE)[^"]*' | sed 's/&quot;//g' | tr '\n' '|')"; }
notes(){ echo "$1: $(adb shell dumpsys notification --noredact | grep -oE 'android.title=String \([^)]*\)|channel=[a-z_]+' | sort | uniq -c | tr '\n' '|')"; }
alarms(){ echo "$1:"; adb shell dumpsys alarm | grep -A6 -E "RTC_WAKEUP.*$P" | grep -oE "tag=[^ ]*Receiver|origWhen=[0-9: .-]+|window=[^ ]+"; }
clock(){ adb shell "su 0 date $1 >/dev/null || date $1"; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null 2>&1; }
{
adb root; sleep 5; adb wait-for-device
adb shell settings put global hide_error_dialogs 1; adb shell settings put global auto_time 0; sleep 40
adb install /tmp/universal.apk; open; sleep 40; see start
tap LoadMusic; sleep 4; see music
tap Awake; sleep 2; echo "screen kept on: $(adb shell dumpsys window | grep -cE 'KEEP_SCREEN_ON|mHoldScreenWindow=Window')"
tap AlertsOn; sleep 4; tap Allow; sleep 4; notes "after alerts on"; adb shell dumpsys notification --noredact | grep -oE "mSound=[^,]*coins" | head -1
adb shell input keyevent 3; clock 122409592026.30; adb shell date; open; sleep 4; adb shell input keyevent 3; alarms "alarms before ten"
sleep 100; adb shell date; notes "after ten"
for i in 1 2 3 4 5 6 7 8 9 10; do adb shell dumpsys notification --noredact | grep -q "gratitude journal" && break; sleep 30; done
adb shell date; notes "reminder"; adb shell cmd statusbar expand-notifications; sleep 3; shot 1_shade
tap "Time for your gratitude journal"; sleep 6; see "after tapping reminder"; shot 2_opened
alarms "alarms after"
adb logcat -d | grep -A3 -E "FATAL EXCEPTION: main|Process: $P" | head -20
echo done
} > out/log.txt 2>&1
true
