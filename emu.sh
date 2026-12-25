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
info(){ echo "$1 | $(adb shell date +%H:%M:%S) | hourly alarms: $(adb shell dumpsys alarm | grep -cE 'tag=.walarm.*AbundanceReceiver|tag=\*walarm\*.*AbundanceReceiver') | $(adb shell dumpsys alarm | grep -B1 -A4 'infinitymoney' | grep -oE 'origWhen=[0-9-]+ [0-9:]+' | sort -u | tr '\n' ' ')| shown: $(adb shell dumpsys notification --noredact | grep -oE 'android.title=String \([^)]*\)' | sort | uniq -c | tr '\n' ' ')| next $(adb shell run-as $P cat shared_prefs/abundance.xml | grep -o 'nextAt" value="[0-9]*' | grep -o '[0-9]*$')"; }
ahead(){ adb shell "su 0 date @$(( $(adb shell date +%s | tr -d '\r') + $1 )) >/dev/null"; }
run(){
adb install -r $1; open; sleep 22; tap AlertsOn; sleep 4; tap Allow; sleep 5; info "alerts on"
adb shell input keyevent 3; sleep 2
ahead 1500; sleep 3; adb shell am broadcast -a android.intent.action.TIME_SET -p $P >/dev/null; sleep 3; info "25 min later, clock sync"
adb shell am force-stop $P; sleep 2; info "app closed by the phone"
open; sleep 12; adb shell input keyevent 3; sleep 2; info "opened again"
ahead 3700; sleep 60; info "an hour later"
}
{
adb root; sleep 5; adb wait-for-device
adb shell settings put global hide_error_dialogs 1; adb shell settings put global auto_time 0; sleep 40
adb shell "su 0 date 122510002026.00"
echo "=== installed version"; run out/old.apk
adb uninstall $P; adb shell "su 0 date 122510002026.00"
echo "=== fixed version"; run out/app-debug.apk
adb shell cmd statusbar expand-notifications; sleep 3; shot 1_shade; adb shell cmd statusbar collapse
echo "job: $(adb shell dumpsys jobscheduler | grep -c 'infinitymoney/.Heartbeat')"
adb shell cmd jobscheduler run -f $P 1; sleep 3; info "job run early"
adb logcat -d | grep -A6 -E "FATAL EXCEPTION" | head -20
echo done
} > out/log.txt 2>&1
true
