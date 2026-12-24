P=com.somendraadithya.infinitymoney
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
see(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null; echo "$1: $(adb shell cat /sdcard/u.xml | grep -oE '(OPENED|DRAWN|STATE)[^"]*' | sed 's/&quot;//g' | tr '\n' '|')"; }
spot(){ adb shell dumpsys appwidget | grep -cE "infinitymoney.Widgets"; }
{
adb root; sleep 5; adb wait-for-device
adb shell settings put global hide_error_dialogs 1; sleep 40
adb install -r out/app-debug.apk; open; sleep 25; see start
tap AddCard; sleep 5; shot 1_dialog; tap "Add to home screen"; tap "Add"; sleep 6; see "after add"
tap BuyIt; sleep 3; tap AddWeather; sleep 5; tap "Add to home screen"; tap "Add"; sleep 6
tap AlertsOn; sleep 4; tap Allow; sleep 5; tap BlueIcon; sleep 1
adb shell input keyevent 3; sleep 6; shot 2_home
adb shell input swipe 900 1200 150 1200 200; sleep 4; shot 3_home
echo "widgets known: $(spot)"; adb shell dumpsys appwidget | grep -A3 "Widgets:" | head; adb shell dumpsys appwidget | grep -E "provider=.*infinitymoney" | tail -4
adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null
python3 - <<'P'
import re,subprocess
x=open('/tmp/u.xml').read()
for z in ('z2','z3'):
    m=re.search(r'infinitymoney:id/'+z+r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
    print(z,m and m.groups())
    if m and z=='z2':
        a,b,c,d=map(int,m.groups()); subprocess.run(['adb','shell','input','tap',str((a+c)//2),str((b+d)//2)])
P
sleep 6; see "after widget tap"; shot 4_tapped
adb shell dumpsys notification --noredact | grep -oE 'android.(title|text|subText)=String \([^)]*\)' | sort -u | head
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER 2>/dev/null | grep infinity
adb logcat -d | grep -A6 -E "FATAL EXCEPTION|Error inflating|AppWidgetHostView.*(rror|xception)" | head -30
echo done
} > out/log.txt 2>&1
true
